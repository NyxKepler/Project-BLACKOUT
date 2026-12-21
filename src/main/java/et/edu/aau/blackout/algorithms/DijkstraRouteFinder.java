package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.WorkingGraph;
import java.util.*;

/** Positive-weight Dijkstra with path labels for deterministic equal-distance choices. */
public final class DijkstraRouteFinder implements RouteFinder {
    public static final double EPS = 1e-9;
    public static final RouteConstraint UNLIMITED = new RouteConstraint() {
        public boolean canTraverse(GridNode node) { return true; }
        public boolean canUse(PowerLine line) { return true; }
        public boolean canTerminateAt(PowerSource source) { return true; }
    };

    private record Label(String id, double km, List<String> nodes, List<String> lines) {
        Label extend(String next, PowerLine line) {
            var path = new ArrayList<>(nodes);
            var via = new ArrayList<>(lines);
            path.add(next);
            via.add(line.id());
            return new Label(next, km + line.lengthKm(), path, via);
        }
    }

    private static int compareIds(List<String> a, List<String> b) {
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            int order = a.get(i).compareTo(b.get(i));
            if (order != 0) return order;
        }
        return Integer.compare(a.size(), b.size());
    }

    private static boolean better(Label candidate, Label old) {
        if (old == null || candidate.km < old.km - EPS) return true;
        if (candidate.km > old.km + EPS) return false;
        int order = candidate.id.compareTo(old.id);
        if (order == 0) order = compareIds(candidate.nodes, old.nodes);
        if (order == 0) order = compareIds(candidate.lines, old.lines);
        return order < 0;
    }

    @Override public Optional<Route> find(WorkingGraph graph, String id, RouteConstraint constraint) {
        if (!(graph.grid().node(id) instanceof ConsumerArea area)) {
            throw new InvalidGridException("A route must start at a consumer.");
        }
        if (!graph.contains(id)) return Optional.empty();
        var queue = new PriorityQueue<>(Comparator.comparingDouble(Label::km).thenComparing(Label::id));
        var best = new HashMap<String, Label>();
        var start = new Label(id, 0, List.of(id), List.of());
        best.put(id, start);
        queue.add(start);
        Label winner = null;
        while (!queue.isEmpty()) {
            Label here = queue.remove();
            if (best.get(here.id) != here) continue;
            if (winner != null && here.km > winner.km + EPS) break;
            if (graph.grid().node(here.id) instanceof PowerSource source) {
                if (constraint.canTerminateAt(source) && better(here, winner)) winner = here;
                continue;
            }
            for (var line : graph.adjacent(here.id)) {
                var next = graph.grid().node(line.other(here.id));
                if (next instanceof ConsumerArea || here.nodes.contains(next.id())) continue;
                if (!constraint.canUse(line) || !constraint.canTraverse(next)) continue;
                var label = here.extend(next.id(), line);
                if (better(label, best.get(next.id()))) {
                    best.put(next.id(), label);
                    queue.add(label);
                }
            }
        }
        if (winner == null) return Optional.empty();
        var switches = winner.lines.stream().filter(graph.state().open()::contains).toList();
        return Optional.of(new Route(id, winner.id, winner.nodes, winner.lines, switches,
                winner.km, graph.state().scaled(area.demandKw())));
    }
}
