package com.sid.onionnetwork.monitoring;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * NetworkLogger provides centralized, timestamped logging for all network events.
 *
 * <p>Every relay node, exit node, client, and receiver reports events through this
 * logger, allowing an observer (instructor, student, monitoring console) to trace
 * the packet's journey through the onion network end to end.
 *
 * <p>Design Pattern: Singleton + Observer
 * The logger is a singleton (one global log). It supports log listeners (observers)
 * that are notified of new log entries — useful for a monitoring UI or console.
 *
 * <p>Log format: [HH:mm:ss.SSS] [NODE_ID] message
 */
public class NetworkLogger {

    private static NetworkLogger instance;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    /** Stored log lines, accessible for monitoring/inspection. */
    private final List<String> logHistory = new ArrayList<>();

    /** Observer pattern: list of listeners that receive new log entries. */
    private final List<LogListener> listeners = new ArrayList<>();

    // ── Singleton ─────────────────────────────────────────────────────────────

    private NetworkLogger() {}

    public static synchronized NetworkLogger getInstance() {
        if (instance == null) {
            instance = new NetworkLogger();
        }
        return instance;
    }

    // ── Observer pattern: LogListener interface ───────────────────────────────

    /**
     * Interface for components that want to be notified of new log entries.
     * Implement this to build a live monitoring console (Observer pattern).
     */
    public interface LogListener {
        void onLogEntry(String entry);
    }

    /**
     * Registers a log listener (observer) that will be notified of every new log entry.
     *
     * @param listener the listener to register
     */
    public void addListener(LogListener listener) {
        listeners.add(listener);
    }

    /**
     * Removes a previously registered log listener.
     *
     * @param listener the listener to remove
     */
    public void removeListener(LogListener listener) {
        listeners.remove(listener);
    }

    // ── Logging methods ───────────────────────────────────────────────────────

    /**
     * Logs a general informational event.
     *
     * @param nodeId  the ID or name of the component logging this event
     * @param message the event description
     */
    public synchronized void log(String nodeId, String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String entry = String.format("[%s] [%-14s] %s", timestamp, nodeId, message);
        logHistory.add(entry);
        System.out.println(entry);
        notifyListeners(entry);
    }

    /**
     * Logs a packet-related event with packet ID included.
     *
     * @param nodeId   the component logging this event
     * @param packetId the short packet UUID for tracking
     * @param message  the event description
     */
    public synchronized void logPacket(String nodeId, String packetId, String message) {
        log(nodeId, "Packet[" + packetId + "] " + message);
    }

    /**
     * Logs a security/crypto event (displayed with encryption marker).
     *
     * @param nodeId  the component logging this event
     * @param message the crypto event description
     */
    public synchronized void logCrypto(String nodeId, String message) {
        log(nodeId, "🔐 " + message);
    }

    /**
     * Logs an error event.
     *
     * @param nodeId  the component reporting the error
     * @param message the error description
     */
    public synchronized void logError(String nodeId, String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String entry = String.format("[%s] [%-14s] ❌ ERROR: %s", timestamp, nodeId, message);
        logHistory.add(entry);
        System.err.println(entry);
        notifyListeners(entry);
    }

    /**
     * Logs a route/path event (displayed with routing marker).
     *
     * @param nodeId  the component logging this event
     * @param message the route description
     */
    public synchronized void logRoute(String nodeId, String message) {
        log(nodeId, "🛣  " + message);
    }

    // ── History access ────────────────────────────────────────────────────────

    /**
     * Returns an unmodifiable view of all log entries so far.
     *
     * @return immutable list of all log lines
     */
    public List<String> getLogHistory() {
        return Collections.unmodifiableList(logHistory);
    }

    /** Clears the log history (for simulation reset). */
    public synchronized void clearHistory() {
        logHistory.clear();
    }

    // ── Internal ──────────────────────────────────────────────────────────────

    private void notifyListeners(String entry) {
        for (LogListener listener : listeners) {
            try {
                listener.onLogEntry(entry);
            } catch (Exception e) {
                // Don't let a bad listener crash the logging system
            }
        }
    }
}
