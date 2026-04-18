package com.sid.onionnetwork.node;

import com.sid.onionnetwork.config.ConfigurationManager;
import com.sid.onionnetwork.config.NodeInfo;
import com.sid.onionnetwork.crypto.CryptoEngine;
import com.sid.onionnetwork.crypto.KeyManager;
import com.sid.onionnetwork.monitoring.NetworkLogger;
import com.sid.onionnetwork.monitoring.NodeRegistry;

import javax.crypto.SecretKey;

/**
 * RelayNode is an intermediate hop in the onion routing network.
 *
 * <p>A relay node's job:
 * <ol>
 *   <li>Start a TCP server on its assigned port</li>
 *   <li>Generate an AES key and register it with the KeyManager</li>
 *   <li>Register itself with the NodeRegistry</li>
 *   <li>Wait for incoming packets</li>
 *   <li>For each packet: decrypt one layer, forward the inner packet onward</li>
 * </ol>
 *
 * <p>Anonymity Property:
 * A relay node only knows:
 * <ul>
 *   <li>Who sent it the packet (previous node's IP)</li>
 *   <li>Where to forward the decrypted packet (next node from inner packet)</li>
 * </ul>
 * It does NOT know the original sender (client) or the final destination (receiver).
 *
 * <p>Usage (from command line):
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.node.RelayNode 5001 RelayNode1
 * </pre>
 *
 * <p>Arguments: [port] [nodeName]
 */
public class RelayNode {

    /**
     * Entry point for running a relay node.
     *
     * @param args args[0] = port number, args[1] = node name (optional)
     */
    public static void main(String[] args) throws Exception {
        // Parse arguments
        if (args.length < 1) {
            System.err.println("Usage: RelayNode <port> [nodeName]");
            System.err.println("Example: RelayNode 5001 RelayNode1");
            System.exit(1);
        }

        int port = Integer.parseInt(args[0]);
        String nodeName = (args.length >= 2) ? args[1] : "RelayNode-" + port;

        NetworkLogger logger = NetworkLogger.getInstance();
        ConfigurationManager config = ConfigurationManager.getInstance();

        printBanner(nodeName, port);

        // ── Step 1: Derive this node's AES key (deterministic — fixes padding error) ──
        // FIX: Use KeyManager.deriveKeyForPort() instead of CryptoEngine.generateKey().
        // generateKey() uses SecureRandom: different key on every JVM start → wrong key
        // at decrypt time → "Given final block not properly padded".
        // deriveKeyForPort() uses SHA-256(port): same port → same key, always, in every
        // process. Client and relay derive identical keys without any network exchange.
        SecretKey nodeKey = KeyManager.deriveKeyForPort(port);
        KeyManager.getInstance().storeKey(port, nodeKey);
        logger.logCrypto(nodeName, "AES key derived (SHA-256 of port) → " + CryptoEngine.keyToHex(nodeKey).substring(0, 16) + "...");

        // ── Step 2: Register with NodeRegistry ───────────────────────────────
        NodeInfo nodeInfo = new NodeInfo(nodeName, "localhost", port, NodeInfo.NodeType.RELAY);
        NodeRegistry.getInstance().register(nodeInfo);

        // ── Step 3: Start the TCP server ─────────────────────────────────────
        NodeServer server = new NodeServer(port, nodeName, false);

        // Add a shutdown hook so the node deregisters gracefully on Ctrl+C
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            NodeRegistry.getInstance().markOffline(port);
            logger.log(nodeName, "Relay node shutting down.");
            server.stop();
        }));

        // Run the server (blocks indefinitely)
        server.run();
    }

    private static void printBanner(String name, int port) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.printf( "║  RELAY NODE: %-28s║%n", name);
        System.out.printf( "║  PORT:       %-28d║%n", port);
        System.out.println("║  TYPE:       Intermediate Relay          ║");
        System.out.println("╚══════════════════════════════════════════╝");
    }
}
