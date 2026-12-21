package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;
import static et.edu.aau.blackout.algorithms.Reason.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Priority-first greedy recovery with capacity reservation and a closed-view replay. */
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

    private record Limits(Map<String, Integer> flow, int demand, boolean checkSources, boolean checkLines) implements RouteConstraint {
        public boolean canTraverse(GridNode node) {
            return !(node instanceof Transformer t) || t.ratedCapacityKw() - flow.getOrDefault(t.id(), 0) >= demand;
        }
        public boolean canUse(PowerLine line) { return !checkLines || line.capacityKw() - flow.getOrDefault(line.id(), 0) >= demand; }
        public boolean canTerminateAt(PowerSource s) {
            return !checkSources || s.capacityKw() - flow.getOrDefault(s.id(), 0) >= demand;
        }
    }

    public Proposal plan(PowerGrid grid, GridState state, Allocation existing) {
        var full = WorkingGraph.full(grid, state);
        var flow = new TreeMap<>(existing.flow());
        var accepted = new ArrayList<Route>();
        var blocked = new ArrayList<Unrestorable>();
        var expected = new TreeMap<>(existing.paths());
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
            var route = finder.find(full, id, new Limits(flow, demand, true, true));
            if (route.isEmpty()) {
                blocked.add(diagnose(full, id, demand, flow));
                continue;
            }

            // Validate each prefix so a rejected route cannot consume capacity or displace a higher priority one.
            Route path = route.get();
            GridState next = trial;
            for (String line : path.switchesToClose()) next = next.withClosed(line);
            expected.put(id, path);
            String conflict = conflict(grid, allocator.allocate(grid, next), expected);
            if (conflict != null) {
                expected.remove(id);
                blocked.add(new Unrestorable(id, ALLOCATION_CONFLICT, conflict));
                continue;
            }
            trial = next;
            SupplyAllocator.reserve(flow, path);
            accepted.add(path);
        }
        return new Proposal(accepted, blocked);
    }

    private static String conflict(PowerGrid grid, Allocation actual, Map<String, Route> expected) {
        if (!actual.paths().keySet().equals(expected.keySet())) return "The switches would change other areas' supply.";
        for (var path : expected.values()) {
            var replay = actual.paths().get(path.consumerId());
            if (!path.lineIds().equals(replay.lineIds())) {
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

    private Unrestorable diagnose(WorkingGraph graph, String id, int demand, Map<String, Integer> flow) {
        var any = finder.find(graph, id, DijkstraRouteFinder.UNLIMITED);
        if (any.isEmpty()) return new Unrestorable(id, NO_PATH, "No healthy path to an active source.");
        var transformersOnly = new Limits(flow, demand, false, false);
        var viable = finder.find(graph, id, transformersOnly);
        if (viable.isEmpty()) {
            for (String node : any.get().nodeIds()) {
                if (graph.grid().node(node) instanceof Transformer t && !transformersOnly.canTraverse(t)) {
                    return capacity(id, TRANSFORMER_CAPACITY, node, t.ratedCapacityKw(), flow, demand);
                }
            }
            throw new IllegalStateException("Inconsistent transformer constraint");
        }
        var withSource = finder.find(graph, id, new Limits(flow, demand, true, false));
        if (withSource.isPresent()) {
            for (String edge : withSource.get().lineIds()) {
                int rating = graph.grid().line(edge).capacityKw();
                if (rating - flow.getOrDefault(edge, 0) < demand)
                    return capacity(id, LINE_CAPACITY, edge, rating, flow, demand);
            }
        }
        var source = (PowerSource) graph.grid().node(viable.get().sourceId());
        return capacity(id, SOURCE_CAPACITY, source.id(), source.capacityKw(), flow, demand);
    }

    private static Unrestorable capacity(String id, Reason reason, String element, int rating,
                                          Map<String, Integer> flow, int demand) {
        int spare = Math.max(0, rating - flow.getOrDefault(element, 0));
        return new Unrestorable(id, reason, element, element + " has " + formatMw(spare) + " spare, needs " + formatMw(demand) + ".");
    }
}
