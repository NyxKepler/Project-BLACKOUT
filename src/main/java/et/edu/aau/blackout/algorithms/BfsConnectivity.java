package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.WorkingGraph;
import java.util.*;

/** Multi-source breadth-first search. Areas receive service but never relay it. */
public final class BfsConnectivity {
    public Set<String> reachable(WorkingGraph graph) {
        var seen = new TreeSet<String>();
        var queue = new ArrayDeque<String>();
        for (var source : graph.grid().ofType(PowerSource.class)) {
            if (graph.contains(source.id())) {
                queue.add(source.id());
                seen.add(source.id());
            }
        }
        while (!queue.isEmpty()) {
            String id = queue.remove();
            if (graph.grid().node(id) instanceof ConsumerArea) continue;
            for (var line : graph.adjacent(id)) {
                String next = line.other(id);
                if (seen.add(next)) queue.add(next);
            }
        }
        return Collections.unmodifiableSet(seen);
    }
}
