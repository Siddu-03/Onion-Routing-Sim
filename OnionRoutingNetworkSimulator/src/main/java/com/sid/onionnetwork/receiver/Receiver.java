package com.sid.onionnetwork.receiver;

import com.sid.onionnetwork.monitoring.NetworkLogger;

import java.io.ObjectInputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Receiver is the final destination in the onion-routing simulation.
 *
 * <p>The Receiver:
 * <ul>
 *   <li>Listens on a TCP port (default: 7000)</li>
 *   <li>Accepts connections from the exit node</li>
 *   <li>Receives and displays the final plaintext message</li>
 *   <li>Logs all received messages with timestamps</li>
 * </ul>
 *
 * <p>Privacy Properties:
 * The receiver knows someone sent them a message, but:
 * <ul>
 *   <li>The sender's identity is completely hidden</li>
 *   <li>The connection appears to come from the exit node, not the original client</li>
 *   <li>There's no way to trace back to the original sender</li>
 * </ul>
 *
 * <p>Usage:
 * <pre>
 *   java -cp target/*.jar com.sid.onionnetwork.receiver.Receiver 7000
 * </pre>
 */
public class Receiver {

    private static final int DEFAULT_PORT = 7000;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    /** Log of all received messages for this session. */
    private static final List<String> receivedMessages = new ArrayList<>();

    public static void main(String[] args) {
        int port = (args.length >= 1) ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        NetworkLogger logger = NetworkLogger.getInstance();

        printBanner(port);

        ExecutorService threadPool = Executors.newCachedThreadPool();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n[Receiver] Shutting down. Messages received this session: "
                    + receivedMessages.size());
            threadPool.shutdownNow();
        }));

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            logger.log("Receiver", "Listening for anonymous messages on port " + port);

            while (true) {
                Socket clientSocket = serverSocket.accept();

                threadPool.submit(() -> {
                    String senderAddress = clientSocket.getRemoteSocketAddress().toString();
                    logger.log("Receiver", "Incoming connection from " + senderAddress);

                    try (ObjectInputStream in = new ObjectInputStream(clientSocket.getInputStream())) {
                        // The exit node sends a plain String (the final message)
                        Object received = in.readObject();

                        if (received instanceof String message) {
                            String timestamp = LocalDateTime.now().format(FORMATTER);
                            recordAndDisplayMessage(message, timestamp, senderAddress);
                            logger.log("Receiver", "Message received and logged. Total: " + receivedMessages.size());
                        } else {
                            logger.logError("Receiver", "Unexpected data type received: " + received.getClass());
                        }

                    } catch (Exception e) {
                        logger.logError("Receiver", "Error receiving message: " + e.getMessage());
                    } finally {
                        try { clientSocket.close(); } catch (Exception ignored) {}
                    }
                });
            }

        } catch (Exception e) {
            logger.logError("Receiver", "Server error: " + e.getMessage());
        }
    }

    /**
     * Records and displays a received anonymous message.
     *
     * @param message       the plaintext message content
     * @param timestamp     the timestamp of receipt
     * @param senderAddress the network address of the sender (exit node's address)
     */
    private static synchronized void recordAndDisplayMessage(String message, String timestamp, String senderAddress) {
        String logEntry = "[" + timestamp + "] " + message;
        receivedMessages.add(logEntry);

        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════╗");
        System.out.println("║         📨  ANONYMOUS MESSAGE RECEIVED               ║");
        System.out.println("╠══════════════════════════════════════════════════════╣");
        System.out.printf( "║  Time:    %-42s║%n", timestamp);
        System.out.printf( "║  From:    %-42s║%n", senderAddress + " (exit node)");
        System.out.printf( "║  Content: %-42s║%n", message.length() > 40
                ? message.substring(0, 37) + "..." : message);
        System.out.printf( "║  Total received: %-34d║%n", receivedMessages.size());
        System.out.println("╚══════════════════════════════════════════════════════╝");
        System.out.println();
    }

    private static void printBanner(int port) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║  ANONYMOUS MESSAGE RECEIVER              ║");
        System.out.printf( "║  PORT:  %-33d║%n", port);
        System.out.println("║  Waiting for anonymous messages...       ║");
        System.out.println("╚══════════════════════════════════════════╝");
    }
}
