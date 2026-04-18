package com.sid.onionnetwork.node;

import com.sid.onionnetwork.crypto.CryptoEngine;
import com.sid.onionnetwork.crypto.KeyManager;
import com.sid.onionnetwork.monitoring.NetworkLogger;
import com.sid.onionnetwork.network.Packet;

import javax.crypto.SecretKey;
import java.io.*;
import java.net.Socket;

/**
 * NodeConnectionHandler processes a single incoming packet on a relay node.
 *
 * <p>Each time a relay node receives a connection, it spawns a new
 * NodeConnectionHandler (via the thread pool) to handle it. This allows
 * multiple packets to be processed concurrently.
 *
 * <p>Responsibilities per connection:
 * <ol>
 *   <li>Read the serialized Packet from the socket</li>
 *   <li>Decrypt the encrypted payload using this node's AES key</li>
 *   <li>Deserialize the decrypted bytes back into the inner Packet (or final message)</li>
 *   <li>Forward the inner Packet to the next node (or deliver final message)</li>
 * </ol>
 *
 * <p>Design Pattern: Factory
 * NodeConnectionHandler objects are created by NodeServer's thread pool — the
 * ExecutorService acts as a factory for concurrent task execution.
 *
 * <p>Knowledge Isolation:
 * The handler ONLY knows:
 * <ul>
 *   <li>Where the packet came from (the previous node's socket address)</li>
 *   <li>The next hop address (extracted after decryption)</li>
 * </ul>
 * It does NOT know the origin (client) or final destination (receiver).
 * This is the fundamental anonymity guarantee of onion routing.
 */
public class NodeConnectionHandler implements Runnable {

    private final Socket clientSocket;
    private final int nodePort;
    private final String nodeName;
    private final boolean isExitNode;
    private final NetworkLogger logger;

    /**
     * Creates a handler for one incoming connection.
     *
     * @param clientSocket the socket connected to the previous node/client
     * @param nodePort     the port this node is running on (used to look up the decryption key)
     * @param nodeName     display name for logging
     * @param isExitNode   true if this is the exit node (delivers final message)
     */
    public NodeConnectionHandler(Socket clientSocket, int nodePort, String nodeName, boolean isExitNode) {
        this.clientSocket = clientSocket;
        this.nodePort = nodePort;
        this.nodeName = nodeName;
        this.isExitNode = isExitNode;
        this.logger = NetworkLogger.getInstance();
    }

    @Override
    public void run() {
        String senderAddress = clientSocket.getRemoteSocketAddress().toString();
        logger.log(nodeName, "Incoming connection from " + senderAddress);

        try (ObjectInputStream in = new ObjectInputStream(clientSocket.getInputStream())) {

            // ── Step 1: Read the incoming Packet ─────────────────────────────
            Packet incomingPacket = (Packet) in.readObject();
            logger.logPacket(nodeName, incomingPacket.getPacketId(),
                    "Received | Layer=" + incomingPacket.getLayerNumber()
                    + " | Payload=" + incomingPacket.getEncryptedPayload().length + " bytes");

            // ── Step 2: Decrypt the payload using this node's AES key ────────
            logger.logCrypto(nodeName, "Decrypting layer " + incomingPacket.getLayerNumber()
                    + " using key for port " + nodePort);

            SecretKey myKey = KeyManager.getInstance().getKeyForPort(nodePort);
            if (myKey == null) {
                logger.logError(nodeName, "No decryption key found for port " + nodePort + ". Dropping packet.");
                return;
            }

            byte[] decryptedBytes = CryptoEngine.decrypt(incomingPacket.getEncryptedPayload(), myKey);
            logger.logCrypto(nodeName, "Decryption successful. Decrypted " + decryptedBytes.length + " bytes.");

            // ── Step 3: Process decrypted content ────────────────────────────
            if (isExitNode) {
                // Exit node: decrypted bytes are the final plaintext message
                handleFinalPayload(incomingPacket.getPacketId(), decryptedBytes,
                        incomingPacket.getNextNodeHost(), incomingPacket.getNextNodePort());
            } else {
                // Relay node: decrypted bytes are a serialized inner Packet
                handleRelayForwarding(incomingPacket.getPacketId(), decryptedBytes);
            }

        } catch (Exception e) {
            logger.logError(nodeName, "Error processing packet: " + e.getMessage());
        } finally {
            try { clientSocket.close(); } catch (IOException ignored) {}
        }
    }

    /**
     * Handles a relay node's job: deserialize the inner packet and forward it.
     *
     * @param packetId     the original packet ID for tracking
     * @param decryptedBytes the bytes of the inner (still-encrypted) Packet
     * @throws Exception if deserialization or forwarding fails
     */
    private void handleRelayForwarding(String packetId, byte[] decryptedBytes) throws Exception {
        // Deserialize the inner packet
        Packet innerPacket = deserializePacket(decryptedBytes);
        logger.logPacket(nodeName, packetId,
                "Inner packet revealed → forwarding to " + innerPacket.getNextNodeHost()
                + ":" + innerPacket.getNextNodePort());

        // Forward to next node
        forwardPacket(innerPacket);
        logger.logPacket(nodeName, packetId,
                "Forwarded to " + innerPacket.getNextNodeHost() + ":" + innerPacket.getNextNodePort());
    }

    /**
     * Handles the exit node's job: deliver the final plaintext to the receiver.
     *
     * <p>The exit node decrypts the last layer and sends the final message string
     * to the receiver (not a Packet — just the raw message bytes).
     *
     * @param packetId       the original packet ID for tracking
     * @param decryptedBytes the plaintext message bytes
     * @param receiverHost   the receiver's hostname
     * @param receiverPort   the receiver's port
     * @throws Exception if delivery fails
     */
    private void handleFinalPayload(String packetId, byte[] decryptedBytes,
                                    String receiverHost, int receiverPort) throws Exception {
        String finalMessage = new String(decryptedBytes, "UTF-8");
        logger.log(nodeName, "🎯 Final payload decrypted: \"" + finalMessage + "\"");
        logger.log(nodeName, "Delivering to receiver at " + receiverHost + ":" + receiverPort);

        // Connect to receiver and deliver the plaintext message
        try (Socket receiverSocket = new Socket(receiverHost, receiverPort);
             ObjectOutputStream out = new ObjectOutputStream(receiverSocket.getOutputStream())) {
            out.writeObject(finalMessage);
            out.flush();
            logger.logPacket(nodeName, packetId, "Final payload delivered to receiver.");
        }
    }

    /**
     * Forwards a Packet to the next node in the route.
     *
     * @param packet the Packet to forward
     * @throws Exception if the connection or send fails
     */
    private void forwardPacket(Packet packet) throws Exception {
        try (Socket socket = new Socket(packet.getNextNodeHost(), packet.getNextNodePort());
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            out.writeObject(packet);
            out.flush();
        }
    }

    /**
     * Deserializes a Packet from a byte array.
     *
     * @param data the serialized packet bytes
     * @return the deserialized Packet object
     * @throws Exception if deserialization fails
     */
    private Packet deserializePacket(byte[] data) throws Exception {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(data);
             ObjectInputStream ois = new ObjectInputStream(bais)) {
            return (Packet) ois.readObject();
        }
    }
}
