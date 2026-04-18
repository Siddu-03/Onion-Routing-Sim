package com.sid.onionnetwork.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConfigurationManager holds global simulation configuration.
 *
 * <p>In a production system, this would load from a config file (YAML/JSON/properties).
 * For this simulation, the configuration is hardcoded for simplicity, but structured
 * so it could easily be read from a file.
 *
 * <p>Design Pattern: Singleton
 * Configuration is a global resource — there should be exactly one instance.
 *
 * <p>Configured nodes:
 * <ul>
 *   <li>RelayNode1 → localhost:5001</li>
 *   <li>RelayNode2 → localhost:5002</li>
 *   <li>RelayNode3 → localhost:5003</li>
 *   <li>ExitNode   → localhost:6000</li>
 *   <li>Receiver   → localhost:7000</li>
 * </ul>
 */
public class ConfigurationManager {

    private static ConfigurationManager instance;

    // ── Relay nodes ──────────────────────────────────────────────────────────
    private final List<NodeInfo> relayNodes = new ArrayList<>();

    // ── Exit node ────────────────────────────────────────────────────────────
    private NodeInfo exitNode;

    // ── Receiver ─────────────────────────────────────────────────────────────
    private NodeInfo receiverNode;

    // ── Routing ──────────────────────────────────────────────────────────────
    /** Default number of relay hops between client and exit node. */
    private int defaultHopCount = 3;

    // Private constructor for Singleton
    private ConfigurationManager() {
        loadDefaultConfig();
    }

    /**
     * Returns the singleton instance.
     *
     * @return the ConfigurationManager singleton
     */
    public static synchronized ConfigurationManager getInstance() {
        if (instance == null) {
            instance = new ConfigurationManager();
        }
        return instance;
    }

    /**
     * Loads default hardcoded configuration.
     * In a production system, this would parse a configuration file.
     */
    private void loadDefaultConfig() {
        // Register relay nodes
        relayNodes.add(new NodeInfo("RelayNode1", "localhost", 5001, NodeInfo.NodeType.RELAY));
        relayNodes.add(new NodeInfo("RelayNode2", "localhost", 5002, NodeInfo.NodeType.RELAY));
        relayNodes.add(new NodeInfo("RelayNode3", "localhost", 5003, NodeInfo.NodeType.RELAY));

        // Register exit node
        exitNode = new NodeInfo("ExitNode", "localhost", 6000, NodeInfo.NodeType.EXIT);

        // Register receiver
        receiverNode = new NodeInfo("Receiver", "localhost", 7000, NodeInfo.NodeType.RELAY);

        System.out.println("[Config] Default configuration loaded.");
        System.out.println("[Config] Relay nodes: " + relayNodes.size());
        System.out.println("[Config] Exit node: " + exitNode);
        System.out.println("[Config] Receiver: " + receiverNode);
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    /**
     * Returns an unmodifiable list of all registered relay nodes.
     */
    public List<NodeInfo> getRelayNodes() {
        return Collections.unmodifiableList(relayNodes);
    }

    public NodeInfo getExitNode() {
        return exitNode;
    }

    public NodeInfo getReceiverNode() {
        return receiverNode;
    }

    public int getDefaultHopCount() {
        return defaultHopCount;
    }

    public void setDefaultHopCount(int count) {
        this.defaultHopCount = count;
    }

    /**
     * Returns a NodeInfo by port number, searching relay nodes and exit node.
     *
     * @param port the port to look up
     * @return the matching NodeInfo, or null if not found
     */
    public NodeInfo getNodeByPort(int port) {
        for (NodeInfo node : relayNodes) {
            if (node.getPort() == port) return node;
        }
        if (exitNode.getPort() == port) return exitNode;
        if (receiverNode.getPort() == port) return receiverNode;
        return null;
    }
}
