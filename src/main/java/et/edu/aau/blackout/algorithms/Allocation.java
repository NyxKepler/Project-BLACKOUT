package et.edu.aau.blackout.algorithms;

import java.util.*;

/** All reached nodes and the unique route and through-load assignments. */
public record Allocation(Set<String> reached, Map<String, Route> paths,
                         Map<String, String> feeders, Map<String, Integer> flow) {
    public Allocation {
        reached = Collections.unmodifiableSet(new TreeSet<>(reached));
        paths = Collections.unmodifiableMap(new TreeMap<>(paths));
        feeders = Collections.unmodifiableMap(new TreeMap<>(feeders));
        flow = Collections.unmodifiableMap(new TreeMap<>(flow));
    }
    public int load(String id) { return flow.getOrDefault(id, 0); }
}
