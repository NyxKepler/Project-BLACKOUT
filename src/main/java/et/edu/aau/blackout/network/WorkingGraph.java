package et.edu.aau.blackout.network;

import et.edu.aau.blackout.model.*;
import java.util.*;

/** Healthy adjacency. Full views include open switches, closed views exclude them. */
public final class WorkingGraph {
    private final PowerGrid grid;
    private final GridState state;
    private final Map<String, List<PowerLine>> edges = new TreeMap<>();

    private WorkingGraph(PowerGrid grid, GridState state, boolean full) {
        grid.validate(state);
        this.grid = grid;
        this.state = state;
        for (var id : grid.nodes().keySet()) {
            if (!state.failed().contains(id)) edges.put(id, new ArrayList<>());
        }
        for (var line : grid.lines().values()) {
            if (state.failed().contains(line.id()) || !contains(line.from()) || !contains(line.to())) continue;
            if (!full && state.open().contains(line.id())) continue;
            edges.get(line.from()).add(line);
            edges.get(line.to()).add(line);
        }
        edges.replaceAll((id, adjacent) -> List.copyOf(adjacent));
    }

    public static WorkingGraph closed(PowerGrid grid, GridState state) { return new WorkingGraph(grid, state, false); }
    public static WorkingGraph full(PowerGrid grid, GridState state) { return new WorkingGraph(grid, state, true); }
    public PowerGrid grid() { return grid; }
    public GridState state() { return state; }
    public boolean contains(String id) { return edges.containsKey(id); }
    public List<PowerLine> adjacent(String id) { return edges.getOrDefault(id, List.of()); }
}
