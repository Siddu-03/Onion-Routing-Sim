package com.sid.onionnetwork.monitoring;

import com.sid.onionnetwork.config.NodeInfo;

import java.util.*;

/**
 * NodeRegistry maintains a real-time registry of all nodes that are active
 * in the simulation network.
 *
 * <p>In a real anonymity network (like Tor), there are "directory authorities" —
 * trusted servers that maintain a list of active relays. The NodeRegistry simulates
 * this concept in a simplified form.
 *
 * <p>Design Pattern: Singleton
 * There is one network-wide registry of active nodes.
 *
 * <p>Usage: Nodes register themselves on startup. The routing manager consults
 * the NodeRegistry to select which nodes to route through.
 */
public class NodeRegistry {

    private static NodeRegistry instance;

    /** Maps port number → NodeInfo for all registered nodes. */
    private final Map<Integer, NodeInfo> registeredNodes = new LinkedHashMap<>();

    /** Tracks whether each node is currently considered "online". */
    private final Map<Integer, Boolean> nodeStatus = new HashMap<>();

    private NodeRegistry() {}

    /**
     * Returns the singleton NodeRegistry instance.
     *
     * @return the NodeRegistry singleton
     */
    public static synchronized NodeRegistry getInstance() {
        if (instance == null) {
            instance = new NodeRegistry();
        }
        return instance;
    }

    /**
     * Registers a node in the registry and marks it as online.
     *
     * @param node the NodeInfo to register
     */
    public synchronized void register(NodeInfo node) {
        registeredNodes.put(node.getPort(), node);
        nodeStatus.put(node.getPort(), true);
        NetworkLogger.getInstance().log("NodeRegistry",
                "Node registered: " + node.getName() + " @ " + node.getHost() + ":" + node.getPort());
    }

    /**
     * Marks a node as offline (it has shut down or disconnected).
     *
     * @param port the port of the node to mark offline
     */
    public synchronized void markOffline(int port) {
        nodeStatus.put(port, false);
        NodeInfo node = registeredNodes.get(port);
        if (node != null) {
            NetworkLogger.getInstance().log("NodeRegistry",
                    "Node marked offline: " + node.getName() + ":" + port);
        }
    }

    /**
     * Returns all currently active (online) RELAY nodes.
     *
     * @return list of active relay NodeInfos
     */
    public synchronized List<NodeInfo> getActiveRelayNodes() {
        List<NodeInfo> active = new ArrayList<>();
        for (Map.Entry<Integer, NodeInfo> entry : registeredNodes.entrySet()) {
            int port = entry.getKey();
            NodeInfo node = entry.getValue();
            if (Boolean.TRUE.equals(nodeStatus.get(port))
                    && node.getType() == NodeInfo.NodeType.RELAY) {
                active.add(node);
            }
        }
        return active;
    }

    /**
     * Returns all currently active (online) EXIT nodes.
     *
     * @return list of active exit NodeInfos
     */
    public synchronized List<NodeInfo> getActiveExitNodes() {
        List<NodeInfo> exits = new ArrayList<>();
        for (Map.Entry<Integer, NodeInfo> entry : registeredNodes.entrySet()) {
            int port = entry.getKey();
            NodeInfo node = entry.getValue();
            if (Boolean.TRUE.equals(nodeStatus.get(port))
                    && node.getType() == NodeInfo.NodeType.EXIT) {
                exits.add(node);
            }
        }
        return exits;
    }

    /**
     * Returns the total number of registered nodes.
     *
     * @return count of all registered nodes
     */
    public int getTotalNodeCount() {
        return registeredNodes.size();
    }

    /**
     * Prints the current state of the registry to the console.
     * Useful for the monitoring/demo launcher.
     */
    public synchronized void printStatus() {
        System.out.println("\n╔══════════════════════════════════╗");
        System.out.println("║       NODE REGISTRY STATUS       ║");
        System.out.println("╠══════════════════════════════════╣");
        for (Map.Entry<Integer, NodeInfo> entry : registeredNodes.entrySet()) {
            int port = entry.getKey();
            NodeInfo node = entry.getValue();
            boolean online = Boolean.TRUE.equals(nodeStatus.get(port));
            System.out.printf("║ %-12s port:%-5d [%s] %-6s ║%n",
                    node.getName(), port,
                    online ? "✓ ONLINE " : "✗ OFFLINE",
                    node.getType());
        }
        System.out.println("╚══════════════════════════════════╝\n");
    }
}
