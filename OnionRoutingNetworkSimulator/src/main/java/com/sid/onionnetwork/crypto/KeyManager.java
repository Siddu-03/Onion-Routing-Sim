package com.sid.onionnetwork.crypto;

import javax.crypto.SecretKey;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * KeyManager manages the AES encryption keys for all nodes in the network.
 *
 * <p>Design Pattern: Singleton — one global key store for the simulation.
 *
 * ──────────────────────────────────────────────────────────────────────────
 * BUG FIX: Deterministic Key Derivation
 * ──────────────────────────────────────────────────────────────────────────
 * PROBLEM (was):
 *   Both the Client and each relay node called {@code CryptoEngine.generateKey()},
 *   which uses {@code SecureRandom} internally. Each call produces a DIFFERENT random
 *   key. Because the Client and the relay node run in separate JVM processes, their
 *   KeyManager instances are completely independent — there is no shared memory.
 *   Result: the Client encrypts with key K1, but the relay tries to decrypt with key K2.
 *   AES/CBC decryption with the wrong key produces garbage bytes, and PKCS5 padding
 *   validation on that garbage fails with:
 *       javax.crypto.BadPaddingException: Given final block not properly padded
 *
 * FIX (now):
 *   Key derivation is made DETERMINISTIC from the node's port number.
 *   Algorithm: SHA-256( UTF-8 bytes of port number string ) → first 16 bytes → AES-128 key
 *
 *   SHA-256 is a pure function: the same input ALWAYS produces the same 32-byte digest.
 *   Taking the first 16 bytes gives a valid 128-bit AES key.
 *   Because both the Client and each relay node call {@code deriveKeyForPort(port)}
 *   with the same port number, they ALWAYS derive the identical key — no coordination
 *   or network key-exchange needed for this simulation.
 *
 * SECURITY NOTE (educational):
 *   In a production system, deriving keys solely from a port number would be insecure
 *   (ports are not secret). Real Tor uses Diffie-Hellman key exchange so that only
 *   the two parties involved ever know the shared session key. This deterministic
 *   scheme is intentionally simplified for an educational single-machine simulation.
 * ──────────────────────────────────────────────────────────────────────────
 */
public class KeyManager {

    /** The single instance of KeyManager (Singleton). */
    private static KeyManager instance;

    /**
     * Cache: port → derived SecretKey.
     * Keys are lazily derived on first access and cached for reuse.
     */
    private final Map<Integer, SecretKey> nodeKeys = new HashMap<>();

    // Private constructor (Singleton pattern)
    private KeyManager() {}

    /**
     * Returns the single KeyManager instance, creating it if needed.
     *
     * @return the singleton KeyManager
     */
    public static synchronized KeyManager getInstance() {
        if (instance == null) {
            instance = new KeyManager();
        }
        return instance;
    }

    // ── Core: Deterministic Key Derivation ────────────────────────────────────

    /**
     * Derives a deterministic 128-bit AES key from a node port number.
     *
     * <p>Algorithm:
     * <pre>
     *   input  = UTF-8 bytes of Integer.toString(port)
     *   digest = SHA-256(input)          // 32 bytes
     *   key    = first 16 bytes of digest // 128-bit AES key
     * </pre>
     *
     * <p>This function is pure and side-effect-free: calling it twice with the same
     * port always returns a SecretKey with identical byte content, regardless of which
     * JVM process or thread calls it.
     *
     * @param port the node's TCP port number (e.g. 5001, 6000)
     * @return a deterministic 128-bit AES SecretKey for that port
     * @throws RuntimeException (wrapping NoSuchAlgorithmException) if SHA-256 is unavailable
     */
    public static SecretKey deriveKeyForPort(int port) {
        try {
            // Step 1: Convert port to bytes — the "seed" for key derivation
            byte[] portBytes = Integer.toString(port).getBytes("UTF-8");

            // Step 2: Hash with SHA-256 to spread the input across 32 uniform bytes
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(portBytes);

            // Step 3: Take the first 16 bytes as the 128-bit AES key material
            byte[] keyBytes = Arrays.copyOf(digest, 16);

            // Step 4: Construct the SecretKey from raw bytes
            return CryptoEngine.keyFromBytes(keyBytes);

        } catch (Exception e) {
            // SHA-256 and UTF-8 are guaranteed present in every Java SE runtime
            throw new RuntimeException("Deterministic key derivation failed for port " + port, e);
        }
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Returns the AES key for a port, deriving and caching it if not already present.
     *
     * <p>This replaces the old lookup-only behaviour: any component (Client, RelayNode,
     * ExitNode) can call this method and will always receive the same key for the same
     * port — no prior {@code storeKey} or {@code registerNodeKey} call required.
     *
     * @param port the node's TCP port number
     * @return the deterministic AES SecretKey for that port
     */
    public synchronized SecretKey getKeyForPort(int port) {
        return nodeKeys.computeIfAbsent(port, p -> {
            SecretKey key = deriveKeyForPort(p);
            System.out.printf("[KeyManager] Derived AES key for port %d → %s...%n",
                    p, CryptoEngine.keyToHex(key).substring(0, 16));
            return key;
        });
    }

    /**
     * Explicitly registers a pre-computed key for a port (backwards-compatible).
     *
     * <p>In multi-terminal mode, relay nodes call this after startup so the key
     * is in the local cache. The key value is now always the deterministic derivation,
     * so "storing" it is equivalent to caching a call to {@link #deriveKeyForPort}.
     *
     * @param port the node's TCP port number
     * @param key  the SecretKey — should equal {@code deriveKeyForPort(port)}
     */
    public synchronized void storeKey(int port, SecretKey key) {
        nodeKeys.put(port, key);
    }

    /**
     * Derives and registers the key for a port in one step.
     * Replaces the old random-key variant of {@code registerNodeKey}.
     *
     * @param port the port number of the node
     */
    public synchronized void registerNodeKey(int port) {
        SecretKey key = deriveKeyForPort(port);
        nodeKeys.put(port, key);
        System.out.printf("[KeyManager] Registered deterministic key for port %d → %s...%n",
                port, CryptoEngine.keyToHex(key).substring(0, 8));
    }

    /** Returns true if a key is currently cached for the given port. */
    public boolean hasKey(int port) {
        return nodeKeys.containsKey(port);
    }

    /** Returns the number of keys currently in the cache. */
    public int keyCount() {
        return nodeKeys.size();
    }

    /** Clears the key cache (used for resetting the simulation). */
    public synchronized void clearAll() {
        nodeKeys.clear();
    }
}
