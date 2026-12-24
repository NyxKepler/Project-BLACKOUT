package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;
import static et.edu.aau.blackout.algorithms.Reason.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Priority-first greedy recovery with capacity reservation and a final capacity check. */
public final class RecoveryPlanner {
    /** Ordered outcomes. Switches remain open in the caller's state. */
    public record Proposal(List<Route> routes, List<Unrestorable> blocked) {
        public Proposal {
            routes = List.copyOf(routes);
            blocked = List.copyOf(blocked);
        }
    }

    private final RouteFinder finder;
    private final SupplyAllocator allocator;

    public RecoveryPlanner(RouteFinder finder) {
        this.finder = finder;
        allocator = new SupplyAllocator(finder);
    }

    public static Comparator<ConsumerArea> order(GridState state) {
        return Comparator.comparingInt(ConsumerArea::priority)
                .thenComparing(Comparator.comparingInt((ConsumerArea a) -> state.scaled(a.demandKw())).reversed())
                .thenComparing(ConsumerArea::id);
    }

    private record Limits(Allocation current, int demand) implements RouteConstraint {
        public boolean canTraverse(GridNode node) {
            return !(node instanceof Transformer t) || t.ratedCapacityKw() - current.load(t.id()) >= demand;
        }
        public boolean canUse(PowerLine line) { return line.capacityKw() - current.load(line.id()) >= demand; }
        public boolean canTerminateAt(PowerSource s) {
            return s.capacityKw() - current.load(s.id()) >= demand;
        }
    }

    public Proposal plan(PowerGrid grid, GridState state, Allocation existing) {
        var full = WorkingGraph.full(grid, state);
        Allocation current = existing;
        var accepted = new ArrayList<Route>();
        var blocked = new ArrayList<Unrestorable>();
        GridState trial = state;
        var areas = grid.ofType(ConsumerArea.class).stream()
                .filter(a -> !existing.paths().containsKey(a.id())).sorted(order(state)).toList();
        for (var area : areas) {
            String id = area.id();
            if (state.failed().contains(id)) {
                blocked.add(new Unrestorable(id, NODE_FAILED, id + " has failed. Restore this area first."));
                continue;
            }
            int demand = state.scaled(area.demandKw());
            var route = finder.find(full, id, new Limits(current, demand));
            if (route.isEmpty()) {
                blocked.add(diagnose(full, id, demand, current));
                continue;
            }

            // Try closing the ties on a copy. Keep the change only if earlier routes still work.
            Route path = route.get();
            GridState next = trial;
            for (String line : path.switchesToClose()) next = next.withClosed(line);
            Allocation proposed = allocator.allocate(grid, next);
            String conflict = conflict(grid, proposed, current, path);
            if (conflict != null) {
                blocked.add(new Unrestorable(id, ALLOCATION_CONFLICT, conflict));
                continue;
            }
            trial = next;
            current = proposed;
            accepted.add(path);
        }
        return new Proposal(accepted, blocked);
    }

    private static String conflict(PowerGrid grid, Allocation actual, Allocation previous, Route addition) {
        var expected = new TreeMap<>(previous.paths());
        expected.put(addition.consumerId(), addition);
        if (!actual.paths().keySet().equals(expected.keySet())) return "The switches would change other areas' supply.";
        for (var path : expected.values()) {
            var assigned = actual.paths().get(path.consumerId());
            if (!path.lineIds().equals(assigned.lineIds())) {
                return "Closing these switches would reroute " + path.consumerId() + ".";
            }
        }
        for (var t : grid.ofType(Transformer.class)) {
            if (actual.load(t.id()) > t.ratedCapacityKw()) return t.id() + " would be overloaded.";
        }
        for (var s : grid.ofType(PowerSource.class)) {
            if (actual.load(s.id()) > s.capacityKw()) return s.id() + " would be overloaded.";
        }
        for (var line : grid.lines().values()) {
            if (actual.load(line.id()) > line.capacityKw()) return line.id() + " would be overloaded.";
        }
        return null;
    }

    // Explain the first bottleneck on the shortest healthy route.
    private Unrestorable diagnose(WorkingGraph graph, String id, int demand, Allocation current) {
        var route = finder.find(graph, id, DijkstraRouteFinder.UNLIMITED);
        if (route.isEmpty()) return new Unrestorable(id, NO_PATH, "No healthy path to an active source.");

        var limits = new Limits(current, demand);
        for (String nodeId : route.get().nodeIds()) {
            GridNode node = graph.grid().node(nodeId);
            if (node instanceof Transformer t && !limits.canTraverse(t)) {
                return capacity(id, TRANSFORMER_CAPACITY, nodeId, t.ratedCapacityKw(), current, demand);
            }
            if (node instanceof PowerSource s && !limits.canTerminateAt(s)) {
                return capacity(id, SOURCE_CAPACITY, nodeId, s.capacityKw(), current, demand);
            }
        }
        for (String lineId : route.get().lineIds()) {
            PowerLine line = graph.grid().line(lineId);
            if (!limits.canUse(line)) {
                return capacity(id, LINE_CAPACITY, lineId, line.capacityKw(), current, demand);
            }
        }
        return new Unrestorable(id, NO_PATH, "No available route.");
    }

    private static Unrestorable capacity(String id, Reason reason, String element, int rating,
                                          Allocation current, int demand) {
        int spare = Math.max(0, rating - current.load(element));
        return new Unrestorable(id, reason, element, element + " has " + formatMw(spare) + " spare, needs " + formatMw(demand) + ".");
    }
}
