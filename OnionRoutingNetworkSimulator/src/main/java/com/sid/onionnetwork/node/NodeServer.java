package com.sid.onionnetwork.node;

import com.sid.onionnetwork.monitoring.NetworkLogger;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NodeServer runs the TCP server loop for a relay or exit node.
 *
 * <p>It listens on a specific port and, for each incoming connection, submits
 * a {@link NodeConnectionHandler} to a thread pool for concurrent processing.
 *
 * <p>Threading Architecture:
 * Uses {@link ExecutorService} with a cached thread pool, allowing the node to
 * handle multiple concurrent packet connections without blocking.
 *
 * <p>Design Pattern: Factory (via ExecutorService.submit())
 * The ExecutorService acts as a factory for executing NodeConnectionHandler tasks.
 */
public class NodeServer implements Runnable {

    private final int port;
    private final String nodeName;
    private final boolean isExitNode;
    private final NetworkLogger logger;
    private volatile boolean running = true;

    /** Thread pool to handle multiple concurrent incoming connections. */
    private final ExecutorService threadPool;

    /**
     * Creates a new NodeServer.
     *
     * @param port       the TCP port to listen on
     * @param nodeName   display name for logging
     * @param isExitNode true if this server is for the exit node
     */
    public NodeServer(int port, String nodeName, boolean isExitNode) {
        this.port = port;
        this.nodeName = nodeName;
        this.isExitNode = isExitNode;
        this.logger = NetworkLogger.getInstance();
        this.threadPool = Executors.newCachedThreadPool();
    }

    @Override
    public void run() {
        logger.log(nodeName, "Node server starting on port " + port + "...");

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            logger.log(nodeName, "✓ Node listening on port " + port
                    + (isExitNode ? " [EXIT NODE]" : " [RELAY NODE]"));

            while (running) {
                try {
                    // Accept incoming connection (blocks until a client connects)
                    Socket clientSocket = serverSocket.accept();

                    // Dispatch to thread pool — node can handle the next connection immediately
                    threadPool.submit(new NodeConnectionHandler(
                            clientSocket, port, nodeName, isExitNode));

                } catch (Exception e) {
                    if (running) {
                        logger.logError(nodeName, "Error accepting connection: " + e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            logger.logError(nodeName, "Failed to start server on port " + port + ": " + e.getMessage());
        } finally {
            threadPool.shutdown();
            logger.log(nodeName, "Node server stopped.");
        }
    }

    /** Stops the server gracefully. */
    public void stop() {
        running = false;
        threadPool.shutdownNow();
    }
}
