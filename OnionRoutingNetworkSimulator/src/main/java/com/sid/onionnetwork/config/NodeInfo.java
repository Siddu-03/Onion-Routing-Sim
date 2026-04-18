package com.sid.onionnetwork.config;

import java.io.Serializable;

/**
 * NodeInfo is a simple value object holding the identity details of a network node.
 *
 * <p>Each node in the simulation is described by:
 * <ul>
 *   <li>A human-readable name (e.g., "RelayNode1")</li>
 *   <li>A hostname (typically "localhost" in this simulation)</li>
 *   <li>A TCP port it listens on</li>
 *   <li>A type flag: RELAY or EXIT</li>
 * </ul>
 */
public class NodeInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Node type enumeration. */
    public enum NodeType {
        RELAY,  // Intermediate relay node - peels one layer and forwards
        EXIT    // Final relay node - peels last layer and delivers to receiver
    }

    private final String name;
    private final String host;
    private final int port;
    private final NodeType type;

    /**
     * Constructs a NodeInfo.
     *
     * @param name  display name of the node
     * @param host  hostname (e.g., "localhost")
     * @param port  TCP port this node listens on
     * @param type  RELAY or EXIT
     */
    public NodeInfo(String name, String host, int port, NodeType type) {
        this.name = name;
        this.host = host;
        this.port = port;
        this.type = type;
    }

    public String getName()    { return name; }
    public String getHost()    { return host; }
    public int getPort()       { return port; }
    public NodeType getType()  { return type; }

    @Override
    public String toString() {
        return String.format("NodeInfo[name=%s, host=%s, port=%d, type=%s]",
                name, host, port, type);
    }
}