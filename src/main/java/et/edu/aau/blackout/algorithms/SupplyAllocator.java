package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;

/** Allocate served demand by kilometres, including every upstream transformer. */
public final class SupplyAllocator {
    private final RouteFinder finder;
    public SupplyAllocator(RouteFinder finder) { this.finder = finder; }

    public Allocation allocate(PowerGrid grid, GridState state) {
        var closed = WorkingGraph.closed(grid, state);
        var reached = new BfsConnectivity().reachable(closed);
        var paths = new TreeMap<String, Route>();
        var feeders = new TreeMap<String, String>();
        var flow = new TreeMap<String, Integer>();
        for (var area : grid.ofType(ConsumerArea.class)) {
            if (!reached.contains(area.id())) continue;
            var route = finder.find(closed, area.id(), DijkstraRouteFinder.UNLIMITED).orElseThrow();
            paths.put(area.id(), route);
            for (String id : route.nodeIds()) {
                if (grid.node(id) instanceof Transformer) feeders.putIfAbsent(area.id(), id);
            }
            reserve(flow, route);
        }
        return new Allocation(reached, paths, feeders, flow);
    }

    /** Charge every component on this route exactly once, including its endpoint. */
    public static void reserve(Map<String, Integer> flow, Route route) {
        for (String id : route.nodeIds()) flow.merge(id, route.demandKw(), Math::addExact);
        for (String id : route.lineIds()) flow.merge(id, route.demandKw(), Math::addExact);
    }
}
