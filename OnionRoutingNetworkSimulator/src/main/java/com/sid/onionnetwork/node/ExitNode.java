package com.sid.onionnetwork.node;

import com.sid.onionnetwork.config.NodeInfo;
import com.sid.onionnetwork.crypto.CryptoEngine;
import com.sid.onionnetwork.crypto.KeyManager;
import com.sid.onionnetwork.monitoring.NetworkLogger;
import com.sid.onionnetwork.monitoring.NodeRegistry;

import javax.crypto.SecretKey;

/**
 * ExitNode is the final relay node in the onion-routing path.
 *
 * <p>Unlike relay nodes, the exit node:
 * <ul>
 *   <li>Decrypts the innermost (last) encryption layer</li>
 *   <li>Recovers the plaintext message bytes</li>
 *   <li>Delivers the plaintext directly to the Receiver</li>
 * </ul>
 *
 * <p>In a real Tor network, the exit node connects to the actual Internet service
 * (e.g., a website). In this simulation, it simply connects to the Receiver node.
 *
 * <p>Privacy Note:
 * The exit node DOES see the plaintext message — this is by design. In Tor, the
 * exit node can see the content unless it is separately encrypted (e.g., HTTPS).
 * This is why end-to-end encryption (like TLS) is still important even when using Tor.
 *
 * <p>Usage:
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.node.ExitNode 6000
 * </pre>
 */
public class ExitNode {

    public static void main(String[] args) throws Exception {
        int port = (args.length >= 1) ? Integer.parseInt(args[0]) : 6000;
        String nodeName = (args.length >= 2) ? args[1] : "ExitNode";

        NetworkLogger logger = NetworkLogger.getInstance();

        printBanner(nodeName, port);

        // ── Derive this node's AES key (deterministic — fixes padding error) ────────
        // Same fix as RelayNode: replace random generateKey() with deterministic
        // deriveKeyForPort() so Client and ExitNode always share the same key.
        SecretKey nodeKey = KeyManager.deriveKeyForPort(port);
        KeyManager.getInstance().storeKey(port, nodeKey);
        logger.logCrypto(nodeName, "AES key derived (SHA-256 of port) → " + CryptoEngine.keyToHex(nodeKey).substring(0, 16) + "...");

        // ── Register with NodeRegistry ────────────────────────────────────────
        NodeInfo nodeInfo = new NodeInfo(nodeName, "localhost", port, NodeInfo.NodeType.EXIT);
        NodeRegistry.getInstance().register(nodeInfo);

        // ── Start TCP server (isExitNode = true) ─────────────────────────────
        NodeServer server = new NodeServer(port, nodeName, true);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            NodeRegistry.getInstance().markOffline(port);
            logger.log(nodeName, "Exit node shutting down.");
            server.stop();
        }));

        // Blocks indefinitely
        server.run();
    }

    private static void printBanner(String name, int port) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.printf( "║  EXIT NODE:  %-28s║%n", name);
        System.out.printf( "║  PORT:       %-28d║%n", port);
        System.out.println("║  TYPE:       Final Relay / Exit          ║");
        System.out.println("║  NOTE:       Sees plaintext message!      ║");
        System.out.println("╚══════════════════════════════════════════╝");
    }
}
