package com.sid.onionnetwork.monitoring;

import java.util.List;

/**
 * MonitoringConsole demonstrates the Observer pattern in action.
 *
 * <p>It registers itself as a {@link NetworkLogger.LogListener} and prints
 * a live feed of log events with color-coded categorization.
 *
 * <p>In an educational demo, this console can be run in a separate window
 * alongside the relay nodes to show a "bird's eye view" of the network —
 * something that no individual node could ever see.
 *
 * <p>Design Pattern: Observer
 * MonitoringConsole = Observer
 * NetworkLogger = Subject
 */
public class MonitoringConsole implements NetworkLogger.LogListener {

    private static final String ANSI_RESET  = "\u001B[0m";
    private static final String ANSI_CYAN   = "\u001B[36m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_GREEN  = "\u001B[32m";
    private static final String ANSI_RED    = "\u001B[31m";
    private static final String ANSI_PURPLE = "\u001B[35m";

    private int eventCount = 0;

    /**
     * Starts the monitoring console and registers it as a log observer.
     */
    public void start() {
        System.out.println(ANSI_CYAN + "╔══════════════════════════════════════════════╗" + ANSI_RESET);
        System.out.println(ANSI_CYAN + "║    NETWORK MONITORING CONSOLE (Observer)     ║" + ANSI_RESET);
        System.out.println(ANSI_CYAN + "║    Observing all network events live...      ║" + ANSI_RESET);
        System.out.println(ANSI_CYAN + "╚══════════════════════════════════════════════╝" + ANSI_RESET);
        System.out.println();

        // Register as observer — we will be notified of every log event
        NetworkLogger.getInstance().addListener(this);
        System.out.println("[Monitor] Observer registered with NetworkLogger.");
    }

    /**
     * Stops the monitoring console and deregisters the observer.
     */
    public void stop() {
        NetworkLogger.getInstance().removeListener(this);
        System.out.println(ANSI_CYAN + "[Monitor] Observer deregistered. Monitoring stopped." + ANSI_RESET);
        printSummary();
    }

    /**
     * Called by NetworkLogger whenever a new log entry is created.
     * This is the Observer callback.
     *
     * @param entry the new log entry string
     */
    @Override
    public void onLogEntry(String entry) {
        eventCount++;
        String colored = colorize(entry);
        System.out.println(ANSI_PURPLE + "[MONITOR #" + eventCount + "] " + ANSI_RESET + colored);
    }

    /**
     * Prints a summary of the most recent log history.
     */
    public void printSummary() {
        List<String> history = NetworkLogger.getInstance().getLogHistory();
        System.out.println();
        System.out.println(ANSI_CYAN + "═══ MONITORING SUMMARY ═══════════════════════" + ANSI_RESET);
        System.out.println("Total events observed: " + eventCount);
        System.out.println("Total log entries:     " + history.size());
        System.out.println(ANSI_CYAN + "════════════════════════════════════════════" + ANSI_RESET);
    }

    /**
     * Applies color coding to log entries based on content keywords.
     *
     * @param entry the raw log entry
     * @return the entry with ANSI color codes applied
     */
    private String colorize(String entry) {
        if (entry.contains("🔐") || entry.contains("Decrypt") || entry.contains("Encrypt")) {
            return ANSI_YELLOW + entry + ANSI_RESET;
        } else if (entry.contains("ERROR") || entry.contains("❌")) {
            return ANSI_RED + entry + ANSI_RESET;
        } else if (entry.contains("delivered") || entry.contains("received") || entry.contains("✓")) {
            return ANSI_GREEN + entry + ANSI_RESET;
        } else if (entry.contains("Forward") || entry.contains("🛣")) {
            return ANSI_CYAN + entry + ANSI_RESET;
        }
        return entry;
    }

    /**
     * Main entry: starts the monitoring console in standalone mode.
     * Listens for keyboard input to stop.
     *
     * @param args not used
     */
    public static void main(String[] args) throws Exception {
        MonitoringConsole console = new MonitoringConsole();
        console.start();
        System.out.println("[Monitor] Press ENTER to stop monitoring...");
        System.in.read();
        console.stop();
    }
}
