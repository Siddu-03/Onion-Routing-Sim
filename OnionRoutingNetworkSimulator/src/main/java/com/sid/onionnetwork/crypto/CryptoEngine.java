package com.sid.onionnetwork.crypto;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;

/**
 * CryptoEngine provides AES-CBC symmetric encryption and decryption utilities.
 *
 * <p>In an onion-routing network, each relay node has its own secret AES key.
 * The client knows ALL of these keys upfront (via key exchange — simplified here
 * to a shared KeyManager). The client wraps the message in multiple encryption layers,
 * one per relay node. Each relay node can only peel off its own layer.
 *
 * <p>Algorithm: AES/CBC/PKCS5Padding
 * - AES: Advanced Encryption Standard (128-bit key)
 * - CBC: Cipher Block Chaining mode (each block depends on the previous)
 * - PKCS5Padding: Standard padding to align block sizes
 * - IV: Initialization Vector prepended to ciphertext for security
 */
public class CryptoEngine {

    private static final String ALGORITHM = "AES";
    private static final String CIPHER_TRANSFORMATION = "AES/CBC/PKCS5Padding";
    private static final int KEY_SIZE_BITS = 128;
    private static final int IV_SIZE_BYTES = 16;

    /**
     * Generates a new random 128-bit AES secret key.
     *
     * @return a new SecretKey for AES encryption
     * @throws Exception if key generation fails
     */
    public static SecretKey generateKey() throws Exception {
        KeyGenerator keyGen = KeyGenerator.getInstance(ALGORITHM);
        keyGen.init(KEY_SIZE_BITS, new SecureRandom());
        return keyGen.generateKey();
    }

    /**
     * Encrypts plaintext bytes using the given AES key.
     *
     * <p>The returned byte array is structured as:
     * [16-byte IV] + [encrypted ciphertext]
     * The IV is prepended so the receiver can extract it for decryption.
     *
     * @param data   the plaintext bytes to encrypt
     * @param key    the AES SecretKey to encrypt with
     * @return       IV-prepended ciphertext as byte array
     * @throws Exception if encryption fails
     */
    public static byte[] encrypt(byte[] data, SecretKey key) throws Exception {
        // Generate a random IV for this encryption
        byte[] iv = new byte[IV_SIZE_BYTES];
        new SecureRandom().nextBytes(iv);
        IvParameterSpec ivSpec = new IvParameterSpec(iv);

        // Initialize cipher in ENCRYPT mode
        Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key, ivSpec);

        byte[] encryptedData = cipher.doFinal(data);

        // Prepend IV to ciphertext: [IV (16 bytes)] + [ciphertext]
        byte[] result = new byte[IV_SIZE_BYTES + encryptedData.length];
        System.arraycopy(iv, 0, result, 0, IV_SIZE_BYTES);
        System.arraycopy(encryptedData, 0, result, IV_SIZE_BYTES, encryptedData.length);

        return result;
    }

    /**
     * Decrypts an IV-prepended ciphertext using the given AES key.
     *
     * <p>Expects input in the format produced by {@link #encrypt}:
     * [16-byte IV] + [encrypted ciphertext]
     *
     * @param encryptedData  the IV-prepended ciphertext bytes
     * @param key            the AES SecretKey to decrypt with
     * @return               the original plaintext bytes
     * @throws Exception if decryption fails (wrong key, corrupted data, etc.)
     */
    public static byte[] decrypt(byte[] encryptedData, SecretKey key) throws Exception {
        // Extract IV from the first 16 bytes
        byte[] iv = new byte[IV_SIZE_BYTES];
        System.arraycopy(encryptedData, 0, iv, 0, IV_SIZE_BYTES);
        IvParameterSpec ivSpec = new IvParameterSpec(iv);

        // Extract actual ciphertext (everything after IV)
        byte[] ciphertext = new byte[encryptedData.length - IV_SIZE_BYTES];
        System.arraycopy(encryptedData, IV_SIZE_BYTES, ciphertext, 0, ciphertext.length);

        // Initialize cipher in DECRYPT mode
        Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, ivSpec);

        return cipher.doFinal(ciphertext);
    }

    /**
     * Converts a SecretKey to a Base64-like hex string for display/logging.
     *
     * @param key the SecretKey to encode
     * @return hex representation of the key bytes (for educational display)
     */
    public static String keyToHex(SecretKey key) {
        byte[] encoded = key.getEncoded();
        StringBuilder sb = new StringBuilder();
        for (byte b : encoded) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    /**
     * Reconstructs a SecretKey from raw bytes (used by nodes that receive keys
     * via the KeyManager in this simulation).
     *
     * @param keyBytes the raw 16-byte AES key
     * @return reconstructed SecretKey
     */
    public static SecretKey keyFromBytes(byte[] keyBytes) {
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }
}