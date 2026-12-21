package et.edu.aau.blackout.network;

import et.edu.aau.blackout.model.*;
import java.util.*;

/** Validated, immutable topology in deterministic ID order. */
public final class PowerGrid {
    private final Map<String, GridNode> nodes;
    private final Map<String, PowerLine> lines;

    PowerGrid(Map<String, GridNode> nodes, Map<String, PowerLine> lines) {
        this.nodes = Collections.unmodifiableMap(new TreeMap<>(nodes));
        this.lines = Collections.unmodifiableMap(new TreeMap<>(lines));
        for (var edge : lines.values()) {
            node(edge.from());
            node(edge.to());
        }
    }

    public Map<String, GridNode> nodes() { return nodes; }
    public Map<String, PowerLine> lines() { return lines; }
    public GridNode node(String id) {
        if (!nodes.containsKey(id)) throw new ElementNotFoundException(id);
        return nodes.get(id);
    }
    public PowerLine line(String id) {
        if (!lines.containsKey(id)) throw new ElementNotFoundException(id);
        return lines.get(id);
    }
    public <T extends GridNode> List<T> ofType(Class<T> type) {
        return nodes.values().stream().filter(type::isInstance).map(type::cast).toList();
    }
    public GridState initial() {
        var open = new TreeSet<String>();
        for (var edge : lines.values()) if (!edge.initiallyClosed()) open.add(edge.id());
        return new GridState(Set.of(), open, 1);
    }
    public void validate(GridState state) {
        for (String id : state.failed()) if (!nodes.containsKey(id)) line(id);
        state.open().forEach(this::line);
    }
}
