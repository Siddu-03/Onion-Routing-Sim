package com.sid.onionnetwork.network;

import java.io.Serializable;
import java.util.UUID;

/**
 * Packet represents a single unit of data traveling through the onion network.
 *
 * <p>Each packet carries:
 * <ul>
 *   <li>A unique ID for tracking purposes</li>
 *   <li>The host and port of the NEXT node to forward to</li>
 *   <li>An encrypted payload (which itself contains another nested packet or final message)</li>
 *   <li>The current encryption layer number (for logging/educational display)</li>
 * </ul>
 *
 * <p>Onion Routing Concept:
 * Think of this like a physical onion: the outermost layer is what the first relay node sees.
 * That node peels off its layer (decrypts), revealing the next layer addressed to the next node,
 * and so on until the exit node reaches the final plaintext message.
 */
public class Packet implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Unique identifier for this packet (used for logging/tracking). */
    private final String packetId;

    /** Hostname of the next node this packet should be forwarded to. */
    private String nextNodeHost;

    /** Port number of the next node this packet should be forwarded to. */
    private int nextNodePort;

    /**
     * The encrypted payload. For relay nodes, this is itself a serialized + encrypted Packet.
     * For the exit node, this is the serialized + encrypted final message string.
     */
    private byte[] encryptedPayload;

    /**
     * Layer number: indicates how many encryption layers remain (educational display only).
     * Layer 3 = outermost (first relay sees this), Layer 0 = final plaintext at exit node.
     */
    private int layerNumber;

    /**
     * Constructs a new Packet.
     *
     * @param nextNodeHost    hostname of the next relay or exit node
     * @param nextNodePort    port of the next relay or exit node
     * @param encryptedPayload the encrypted data to carry
     * @param layerNumber      current layer depth (for display)
     */
    public Packet(String nextNodeHost, int nextNodePort, byte[] encryptedPayload, int layerNumber) {
        this.packetId = UUID.randomUUID().toString().substring(0, 8).toUpperCase(); // short ID for readability
        this.nextNodeHost = nextNodeHost;
        this.nextNodePort = nextNodePort;
        this.encryptedPayload = encryptedPayload;
        this.layerNumber = layerNumber;
    }

    // ─── Getters ─────────────────────────────────────────────────────────────

    public String getPacketId() {
        return packetId;
    }

    public String getNextNodeHost() {
        return nextNodeHost;
    }

    public int getNextNodePort() {
        return nextNodePort;
    }

    public byte[] getEncryptedPayload() {
        return encryptedPayload;
    }

    public int getLayerNumber() {
        return layerNumber;
    }

    // ─── Setters ─────────────────────────────────────────────────────────────

    public void setNextNodeHost(String nextNodeHost) {
        this.nextNodeHost = nextNodeHost;
    }

    public void setNextNodePort(int nextNodePort) {
        this.nextNodePort = nextNodePort;
    }

    public void setEncryptedPayload(byte[] encryptedPayload) {
        this.encryptedPayload = encryptedPayload;
    }

    public void setLayerNumber(int layerNumber) {
        this.layerNumber = layerNumber;
    }

    @Override
    public String toString() {
        return String.format("Packet[id=%s, nextNode=%s:%d, layer=%d, payloadBytes=%d]",
                packetId, nextNodeHost, nextNodePort, layerNumber,
                encryptedPayload != null ? encryptedPayload.length : 0);
    }
}