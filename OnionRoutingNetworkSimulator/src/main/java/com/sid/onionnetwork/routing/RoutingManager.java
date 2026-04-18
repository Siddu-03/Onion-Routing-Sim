package com.sid.onionnetwork.routing;

import com.sid.onionnetwork.config.ConfigurationManager;
import com.sid.onionnetwork.config.NodeInfo;
import com.sid.onionnetwork.monitoring.NetworkLogger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * RoutingManager selects the path a packet will travel through the network.
 *
 * <p>In onion routing (Tor), the client selects 3 relay nodes:
 * <ol>
 *   <li>Guard/Entry Node — the first node the client connects to</li>
 *   <li>Middle Relay — intermediate hop</li>
 *   <li>Exit Node — the node that actually connects to the destination</li>
 * </ol>
 *
 * <p>In this simulation:
 * <ul>
 *   <li>Relay nodes are randomly shuffled and N are selected</li>
 *   <li>The exit node is fixed (for simplicity)</li>
 *   <li>The receiver is the final destination</li>
 * </ul>
 *
 * <p>Design Pattern: Strategy
 * The routing algorithm is encapsulated here. You could swap in a different
 * RoutingStrategy (e.g., latency-based, geographically-diverse) by implementing
 * a RoutingStrategy interface — the pattern makes that substitution clean.
 *
 * <p>Path structure:
 * <pre>
 *   [Client] → [Relay1] → [Relay2] → [Relay3] → [ExitNode] → [Receiver]
 * </pre>
 */
public class RoutingManager {

    private final ConfigurationManager config;
    private final NetworkLogger logger;

    public RoutingManager() {
        this.config = ConfigurationManager.getInstance();
        this.logger = NetworkLogger.getInstance();
    }

    /**
     * Builds a complete routing path from available relay nodes + exit node.
     *
     * <p>Algorithm:
     * <ol>
     *   <li>Shuffle all available relay nodes</li>
     *   <li>Take the first N (hopCount) relay nodes</li>
     *   <li>Append the exit node at the end</li>
     * </ol>
     *
     * @param hopCount how many relay nodes to route through (typically 3)
     * @return ordered list of NodeInfo representing the path
     *         (indices 0..N-1 are relays, index N is the exit node)
     */
    public List<NodeInfo> buildRoute(int hopCount) {
        List<NodeInfo> allRelays = new ArrayList<>(config.getRelayNodes());

        // Ensure we don't ask for more hops than available relays
        int actualHops = Math.min(hopCount, allRelays.size());

        // Shuffle to randomize — key to anonymity!
        Collections.shuffle(allRelays);

        // Select first N relays
        List<NodeInfo> selectedRelays = new ArrayList<>(allRelays.subList(0, actualHops));

        // Append the exit node
        selectedRelays.add(config.getExitNode());

        // Log the chosen route
        logRoute(selectedRelays);

        return selectedRelays;
    }

    /**
     * Builds a route using the default hop count from configuration.
     *
     * @return ordered routing path
     */
    public List<NodeInfo> buildDefaultRoute() {
        return buildRoute(config.getDefaultHopCount());
    }

    /**
     * Logs a visual representation of the chosen route for educational display.
     *
     * @param route the list of nodes in the chosen path
     */
    private void logRoute(List<NodeInfo> route) {
        StringBuilder sb = new StringBuilder();
        sb.append("[CLIENT]");
        for (NodeInfo node : route) {
            sb.append(" → [").append(node.getName()).append(":").append(node.getPort()).append("]");
        }
        sb.append(" → [RECEIVER:7000]");
        logger.logRoute("RoutingManager", "Selected route: " + sb);
    }

    /**
     * Prints a visual ASCII-art style route diagram to stdout.
     * Used by the monitoring console for educational display.
     *
     * @param route the list of nodes in the chosen path
     */
    public void printRouteVisualization(List<NodeInfo> route) {
        System.out.println();
        System.out.println("╔════════════════════════════════════════════════════════════════╗");
        System.out.println("║              ONION ROUTING PATH VISUALIZATION                 ║");
        System.out.println("╠════════════════════════════════════════════════════════════════╣");
        System.out.print("║  [CLIENT]");
        for (NodeInfo node : route) {
            System.out.printf(" ──► [%s:%d]", node.getName(), node.getPort());
        }
        System.out.println(" ──► [RECEIVER:7000] ║");
        System.out.println("╠════════════════════════════════════════════════════════════════╣");
        System.out.println("║  Encryption layers (outermost → innermost):                   ║");
        int layer = route.size();
        for (NodeInfo node : route) {
            System.out.printf("║    Layer %d: encrypted for %-30s  ║%n", layer, node.getName() + ":" + node.getPort());
            layer--;
        }
        System.out.println("║    Core:    final message (visible only to exit node)          ║");
        System.out.println("╚════════════════════════════════════════════════════════════════╝");
        System.out.println();
    }
}
