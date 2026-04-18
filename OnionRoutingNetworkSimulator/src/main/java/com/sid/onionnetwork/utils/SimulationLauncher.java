package com.sid.onionnetwork.utils;

import com.sid.onionnetwork.config.ConfigurationManager;
import com.sid.onionnetwork.config.NodeInfo;
import com.sid.onionnetwork.crypto.CryptoEngine;
import com.sid.onionnetwork.crypto.KeyManager;
import com.sid.onionnetwork.monitoring.NetworkLogger;
import com.sid.onionnetwork.monitoring.NodeRegistry;
import com.sid.onionnetwork.network.Packet;
import com.sid.onionnetwork.node.NodeServer;
import com.sid.onionnetwork.routing.PacketRouter;
import com.sid.onionnetwork.routing.RoutingManager;
import com.sid.onionnetwork.receiver.Receiver;

import javax.crypto.SecretKey;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * SimulationLauncher starts the entire onion-routing network in a single JVM process.
 *
 * <p>This is the all-in-one demo runner for educational purposes. It:
 * <ol>
 *   <li>Starts the Receiver on port 7000</li>
 *   <li>Starts ExitNode on port 6000</li>
 *   <li>Starts RelayNode1, RelayNode2, RelayNode3 on ports 5001–5003</li>
 *   <li>Waits for all nodes to initialize</li>
 *   <li>Sends a test message through the network as the Client</li>
 *   <li>Waits and prints the complete log</li>
 * </ol>
 *
 * <p>Usage:
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.utils.SimulationLauncher
 * </pre>
 *
 * <p>Or with a custom message:
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.utils.SimulationLauncher "My secret message"
 * </pre>
 */
public class SimulationLauncher {

    private static final int STARTUP_DELAY_MS = 1200;

    public static void main(String[] args) throws Exception {
        NetworkLogger logger = NetworkLogger.getInstance();
        ConfigurationManager config = ConfigurationManager.getInstance();

        printSimulationHeader();

        String testMessage = (args.length >= 1)
                ? String.join(" ", args)
                : "Hello from the anonymous onion network! This message was routed through 3 relay nodes.";

        // ── Phase 1: Initialize encryption keys for all nodes ────────────────
        System.out.println("\n[ PHASE 1: Key Initialization ]\n");
        KeyManager keyManager = KeyManager.getInstance();
        for (NodeInfo relay : config.getRelayNodes()) {
            SecretKey key = CryptoEngine.generateKey();
            keyManager.storeKey(relay.getPort(), key);
            logger.logCrypto("Launcher", "Key registered for " + relay.getName() + ":" + relay.getPort());
        }
        SecretKey exitKey = CryptoEngine.generateKey();
        keyManager.storeKey(config.getExitNode().getPort(), exitKey);
        logger.logCrypto("Launcher", "Key registered for ExitNode:" + config.getExitNode().getPort());

        // ── Phase 2: Start all network nodes in background threads ───────────
        System.out.println("\n[ PHASE 2: Starting Network Nodes ]\n");
        ExecutorService nodePool = Executors.newCachedThreadPool();
        CountDownLatch startupLatch = new CountDownLatch(5); // 3 relays + 1 exit + 1 receiver

        // Start Receiver
        nodePool.submit(() -> {
            startupLatch.countDown();
            startReceiver(7000);
        });

        // Start ExitNode
        nodePool.submit(() -> {
            startupLatch.countDown();
            NodeInfo exitNodeInfo = config.getExitNode();
            NodeRegistry.getInstance().register(
                    new NodeInfo("ExitNode", "localhost", 6000, NodeInfo.NodeType.EXIT));
            new NodeServer(6000, "ExitNode", true).run();
        });

        // Start Relay Nodes
        for (NodeInfo relay : config.getRelayNodes()) {
            final NodeInfo r = relay;
            nodePool.submit(() -> {
                startupLatch.countDown();
                NodeRegistry.getInstance().register(r);
                new NodeServer(r.getPort(), r.getName(), false).run();
            });
        }

        // Wait for all threads to submit then give servers time to bind ports
        System.out.println("[Launcher] Waiting for nodes to start...");
        Thread.sleep(STARTUP_DELAY_MS);

        // ── Phase 3: Show node registry status ───────────────────────────────
        System.out.println("\n[ PHASE 3: Node Registry Status ]\n");
        NodeRegistry.getInstance().printStatus();

        // ── Phase 4: Build and send onion packet ─────────────────────────────
        System.out.println("\n[ PHASE 4: Sending Anonymous Message ]\n");
        System.out.println("Message: \"" + testMessage + "\"");
        System.out.println();

        RoutingManager routingManager = new RoutingManager();
        List<NodeInfo> route = routingManager.buildDefaultRoute();
        routingManager.printRouteVisualization(route);

        PacketRouter packetRouter = new PacketRouter();
        NodeInfo receiver = config.getReceiverNode();
        Packet onionPacket = packetRouter.buildOnionPacket(
                testMessage, route, receiver.getHost(), receiver.getPort());

        logger.log("Launcher", "Dispatching onion packet to first relay: "
                + route.get(0).getName() + ":" + route.get(0).getPort());

        sendPacket(onionPacket, route.get(0).getHost(), route.get(0).getPort());

        // ── Phase 5: Wait for delivery and print results ─────────────────────
        System.out.println("\n[ PHASE 5: Awaiting Delivery... ]\n");
        Thread.sleep(2000); // Give packets time to propagate

        System.out.println("\n[ SIMULATION COMPLETE ]\n");
        System.out.println("Full network log (" + logger.getLogHistory().size() + " entries):");
        System.out.println("─".repeat(70));
        for (String entry : logger.getLogHistory()) {
            System.out.println(entry);
        }
        System.out.println("─".repeat(70));

        // Graceful shutdown
        nodePool.shutdownNow();
        System.exit(0);
    }

    private static void startReceiver(int port) {
        NetworkLogger logger = NetworkLogger.getInstance();
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            logger.log("Receiver", "Listening on port " + port);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                String from = clientSocket.getRemoteSocketAddress().toString();
                try (java.io.ObjectInputStream in = new java.io.ObjectInputStream(
                        clientSocket.getInputStream())) {
                    Object msg = in.readObject();
                    if (msg instanceof String message) {
                        System.out.println();
                        System.out.println("╔══════════════════════════════════════════════════════╗");
                        System.out.println("║  📨  ANONYMOUS MESSAGE DELIVERED TO RECEIVER         ║");
                        System.out.println("╠══════════════════════════════════════════════════════╣");
                        System.out.printf( "║  From (exit node): %-33s║%n", from);
                        System.out.printf( "║  Message: %-42s║%n",
                                message.length() > 40 ? message.substring(0, 37) + "..." : message);
                        System.out.println("╚══════════════════════════════════════════════════════╝");
                        logger.log("Receiver", "✓ Anonymous message received: \"" + message + "\"");
                    }
                }
            }
        } catch (Exception e) {
            if (!e.getMessage().contains("closed")) {
                logger.logError("Receiver", e.getMessage());
            }
        }
    }

    private static void sendPacket(Packet packet, String host, int port) throws Exception {
        try (Socket socket = new Socket(host, port);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            out.writeObject(packet);
            out.flush();
        }
    }

    private static void printSimulationHeader() {
        System.out.println();
        System.out.println("═".repeat(65));
        System.out.println("   ONION ROUTING NETWORK SIMULATOR — Educational Demo");
        System.out.println("   A Tor-inspired anonymous communication simulation");
        System.out.println("═".repeat(65));
        System.out.println();
        System.out.println("  Network topology:");
        System.out.println("  [CLIENT] → [Relay1:5001] → [Relay2:5002] → [Relay3:5003]");
        System.out.println("          → [ExitNode:6000] → [Receiver:7000]");
        System.out.println();
        System.out.println("  Each relay node only knows:");
        System.out.println("    • The node that sent it the packet (previous hop)");
        System.out.println("    • The node to forward the decrypted packet to (next hop)");
        System.out.println("  No node knows both the original sender AND final destination.");
        System.out.println();
        System.out.println("═".repeat(65));
        System.out.println();
    }
}
