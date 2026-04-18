package com.sid.onionnetwork.routing;

import com.sid.onionnetwork.config.ConfigurationManager;
import com.sid.onionnetwork.config.NodeInfo;
import com.sid.onionnetwork.crypto.CryptoEngine;
import com.sid.onionnetwork.crypto.KeyManager;
import com.sid.onionnetwork.monitoring.NetworkLogger;
import com.sid.onionnetwork.network.Packet;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.util.List;

/**
 * PacketRouter builds an onion-routed packet from a plaintext message and a routing path.
 *
 * <p>This is the heart of the onion-routing concept. Given:
 * <ul>
 *   <li>A plaintext message: "Hello, anonymous world!"</li>
 *   <li>A routing path: [Relay1, Relay2, ExitNode]</li>
 *   <li>A receiver address: localhost:7000</li>
 * </ul>
 *
 * <p>The PacketRouter builds a nested structure like this (inner to outer):
 * <pre>
 *   LAYER 0 (core): final message → serialized
 *   LAYER 1: Encrypt(LAYER 0) + ExitNode metadata → wrapped in Packet
 *   LAYER 2: Encrypt(LAYER 1 packet) + Relay2 metadata → wrapped in Packet
 *   LAYER 3: Encrypt(LAYER 2 packet) + Relay1 metadata → wrapped in Packet  ← SENT
 * </pre>
 *
 * <p>Each relay node sees only its own layer — it knows its predecessor but cannot
 * see who comes after (since the rest is still encrypted under other keys).
 */
public class PacketRouter {

    private final KeyManager keyManager;
    private final NetworkLogger logger;
    private final ConfigurationManager config;

    public PacketRouter() {
        this.keyManager = KeyManager.getInstance();
        this.logger = NetworkLogger.getInstance();
        this.config = ConfigurationManager.getInstance();
    }

    /**
     * Builds a fully layered onion packet for the given message and route.
     *
     * <p>Process (built from innermost layer outward):
     * <ol>
     *   <li>Start with the plaintext message bytes</li>
     *   <li>For each node from the LAST to the FIRST:</li>
     *   <li>  - Encrypt current payload with this node's key</li>
     *   <li>  - Wrap in a Packet addressed to the NEXT node</li>
     *   <li>  - Serialize the Packet → these bytes become the payload for the next outer layer</li>
     * </ol>
     *
     * @param message   the plaintext message string to send
     * @param route     ordered list of nodes [relay1, relay2, ..., exitNode]
     * @param receiverHost host of the final receiver
     * @param receiverPort port of the final receiver
     * @return the outermost Packet, ready to send to the first relay node
     * @throws Exception if encryption or serialization fails
     */
    public Packet buildOnionPacket(String message, List<NodeInfo> route,
                                   String receiverHost, int receiverPort) throws Exception {
        logger.log("PacketRouter", "Building onion packet for message: \"" + message + "\"");
        logger.log("PacketRouter", "Route has " + route.size() + " nodes (including exit)");

        // Start with the raw message bytes as the innermost payload
        byte[] currentPayload = message.getBytes("UTF-8");

        // Build layers from INNERMOST (exit node) to OUTERMOST (first relay)
        // We iterate the route in reverse order
        Packet currentPacket = null;

        for (int i = route.size() - 1; i >= 0; i--) {
            NodeInfo currentNode = route.get(i);
            int layerNumber = route.size() - i; // Layer 1 = innermost (exit), increases outward

            // Determine what the NEXT address is for this layer:
            // - If this is the exit node (last in route), next = receiver
            // - Otherwise, next = the following relay node in the path
            String nextHost;
            int nextPort;

            if (i == route.size() - 1) {
                // This is the exit node layer — it will deliver to the receiver
                nextHost = receiverHost;
                nextPort = receiverPort;
                logger.logCrypto("PacketRouter",
                        "Layer " + layerNumber + " (exit): points to receiver " + receiverHost + ":" + receiverPort);
            } else {
                // This relay layer will forward to the next relay (i+1 in route)
                NodeInfo nextNode = route.get(i + 1);
                nextHost = nextNode.getHost();
                nextPort = nextNode.getPort();
                logger.logCrypto("PacketRouter",
                        "Layer " + layerNumber + " (relay " + currentNode.getName() + "): points to " + nextNode.getName() + ":" + nextPort);
            }

            // Encrypt the current payload with this node's key
            javax.crypto.SecretKey nodeKey = keyManager.getKeyForPort(currentNode.getPort());
            if (nodeKey == null) {
                throw new IllegalStateException("No encryption key registered for node port: " + currentNode.getPort());
            }

            byte[] encryptedPayload = CryptoEngine.encrypt(currentPayload, nodeKey);
            logger.logCrypto("PacketRouter",
                    "Encrypted " + currentPayload.length + " bytes → " + encryptedPayload.length + " bytes for " + currentNode.getName());

            // Wrap in a Packet addressed to this layer's node
            currentPacket = new Packet(currentNode.getHost(), currentNode.getPort(),
                    encryptedPayload, route.size() - i);

            // Serialize this packet → it becomes the payload for the next outer layer
            if (i > 0) {
                currentPayload = serializePacket(currentPacket);
                logger.log("PacketRouter", "Serialized layer " + layerNumber + " packet: " + currentPayload.length + " bytes");
            }
        }

        logger.log("PacketRouter", "Onion packet built successfully. " +
                "Outermost layer addressed to: " + (currentPacket != null ? currentPacket.getNextNodeHost() + ":" + currentPacket.getNextNodePort() : "N/A"));

        return currentPacket;
    }

    /**
     * Serializes a Packet object into a byte array.
     * Used to nest a packet as the payload of another packet (the layering mechanic).
     *
     * @param packet the Packet to serialize
     * @return serialized byte representation
     * @throws Exception if serialization fails
     */
    public static byte[] serializePacket(Packet packet) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(packet);
        }
        return baos.toByteArray();
    }
}
