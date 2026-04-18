package com.sid.onionnetwork.client;
import javax.crypto.SecretKey;
import com.sid.onionnetwork.config.ConfigurationManager;
import com.sid.onionnetwork.config.NodeInfo;
import com.sid.onionnetwork.crypto.CryptoEngine;
import com.sid.onionnetwork.crypto.KeyManager;
import com.sid.onionnetwork.monitoring.NetworkLogger;
import com.sid.onionnetwork.network.Packet;
import com.sid.onionnetwork.routing.PacketRouter;
import com.sid.onionnetwork.routing.RoutingManager;

import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.List;
import java.util.Scanner;

/**
 * Client is the message originator in the onion-routing simulation.
 *
 * <p>The client is responsible for:
 * <ol>
 *   <li>Obtaining the message to send (from command line or interactive input)</li>
 *   <li>Fetching all node keys from the KeyManager (simulates key exchange)</li>
 *   <li>Selecting a random route via RoutingManager</li>
 *   <li>Building a layered onion packet via PacketRouter</li>
 *   <li>Sending the outermost packet to the first relay node</li>
 * </ol>
 *
 * <p>In a real Tor client:
 * <ul>
 *   <li>The client fetches a "consensus" from directory authorities listing all relays</li>
 *   <li>It performs Diffie-Hellman key exchanges with each selected relay</li>
 *   <li>It builds the circuit hop by hop</li>
 * </ul>
 * This simulation simplifies key exchange by using the shared KeyManager.
 *
 * <p>Usage (interactive mode):
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.client.Client
 * </pre>
 *
 * <p>Usage (single message):
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.client.Client "Hello anonymous world!"
 * </pre>
 */
public class Client {

    public static void main(String[] args) throws Exception {
        NetworkLogger logger = NetworkLogger.getInstance();
        ConfigurationManager config = ConfigurationManager.getInstance();

        printBanner();

        // ── Initialize keys for all nodes (simulates key exchange) ───────────
        initializeNodeKeys(config, logger);

        // ── Determine message to send ─────────────────────────────────────────
        String message;
        if (args.length >= 1) {
            // Message passed as command-line argument
            message = String.join(" ", args);
        } else {
            // Interactive mode
            Scanner scanner = new Scanner(System.in);
            System.out.print("\nEnter your anonymous message: ");
            message = scanner.nextLine().trim();
            if (message.isEmpty()) {
                message = "Hello from the anonymous network!";
                System.out.println("(Using default message: " + message + ")");
            }
        }

        System.out.println();
        logger.log("Client", "Preparing to send anonymous message...");
        logger.log("Client", "Message length: " + message.length() + " characters");

        // ── Build route ───────────────────────────────────────────────────────
        RoutingManager routingManager = new RoutingManager();
        List<NodeInfo> route = routingManager.buildDefaultRoute();
        routingManager.printRouteVisualization(route);

        // ── Build onion packet ────────────────────────────────────────────────
        PacketRouter packetRouter = new PacketRouter();
        NodeInfo receiver = config.getReceiverNode();

        logger.log("Client", "Building layered onion packet...");
        Packet onionPacket = packetRouter.buildOnionPacket(
                message, route, receiver.getHost(), receiver.getPort());

        logger.log("Client", "Onion packet built: " + onionPacket);

        // ── Send to first relay node ──────────────────────────────────────────
        NodeInfo firstNode = route.get(0);
        logger.log("Client", "Sending to first relay: "
                + firstNode.getName() + " @ " + firstNode.getHost() + ":" + firstNode.getPort());

        sendPacket(onionPacket, firstNode.getHost(), firstNode.getPort());

        logger.log("Client", "✓ Packet dispatched. Message is now traveling anonymously through the network.");
        logger.log("Client", "  The client has no further visibility into the packet's journey.");

        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════╗");
        System.out.println("║  ✓ Message sent anonymously!                         ║");
        System.out.println("║  Check the Receiver console to see delivery.         ║");
        System.out.println("╚══════════════════════════════════════════════════════╝");
    }

    /**
     * Initializes AES keys for every node by DERIVING them deterministically from port numbers.
     *
     * <p>FIX: Replaced {@code CryptoEngine.generateKey()} (random, different every run) with
     * {@code KeyManager.deriveKeyForPort(port)} (deterministic SHA-256 derivation).
     * The Client and relay nodes now independently arrive at the same key for each port,
     * eliminating the key mismatch that caused {@code BadPaddingException}.
     *
     * @param config the configuration manager listing all nodes
     * @param logger the network logger
     */
    private static void initializeNodeKeys(ConfigurationManager config, NetworkLogger logger) {
        logger.log("Client", "Deriving encryption keys for all nodes (deterministic SHA-256)...");
        KeyManager keyManager = KeyManager.getInstance();

        // Derive deterministic key for each relay node
        for (NodeInfo relay : config.getRelayNodes()) {
            SecretKey key = KeyManager.deriveKeyForPort(relay.getPort());
            keyManager.storeKey(relay.getPort(), key);
            logger.logCrypto("Client",
                    "Key for " + relay.getName() + ":" + relay.getPort()
                    + " → " + CryptoEngine.keyToHex(key).substring(0, 16) + "...");
        }

        // Derive deterministic key for exit node
        NodeInfo exitNode = config.getExitNode();
        SecretKey exitKey = KeyManager.deriveKeyForPort(exitNode.getPort());
        keyManager.storeKey(exitNode.getPort(), exitKey);
        logger.logCrypto("Client",
                "Key for " + exitNode.getName() + ":" + exitNode.getPort()
                + " → " + CryptoEngine.keyToHex(exitKey).substring(0, 16) + "...");

        logger.log("Client", "Keys derived for "
                + (config.getRelayNodes().size() + 1) + " nodes.");
    }

    /**
     * Sends a Packet to the specified host/port via TCP.
     *
     * @param packet the Packet to send
     * @param host   destination hostname
     * @param port   destination port
     * @throws Exception if the connection or send fails
     */
    private static void sendPacket(Packet packet, String host, int port) throws Exception {
        try (Socket socket = new Socket(host, port);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            out.writeObject(packet);
            out.flush();
        }
    }

    private static void printBanner() {
        System.out.println("╔══════════════════════════════════════════════════════╗");
        System.out.println("║         ONION ROUTING CLIENT                         ║");
        System.out.println("║         Anonymous Message Sender                     ║");
        System.out.println("╠══════════════════════════════════════════════════════╣");
        System.out.println("║  This client will:                                   ║");
        System.out.println("║  1. Select a random route through relay nodes        ║");
        System.out.println("║  2. Wrap message in multiple encryption layers       ║");
        System.out.println("║  3. Send the packet to the first relay node          ║");
        System.out.println("║  No single node can see both origin AND destination. ║");
        System.out.println("╚══════════════════════════════════════════════════════╝");
    }
}
