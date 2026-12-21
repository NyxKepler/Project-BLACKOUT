package et.edu.aau.blackout.network;

import et.edu.aau.blackout.model.*;
import java.util.*;
import static et.edu.aau.blackout.model.InvalidGridException.require;

/** Accepts lines in any order and resolves references at build time. */
public final class GridBuilder {
    private final Map<String, GridNode> nodes = new TreeMap<>();
    private final Map<String, PowerLine> lines = new TreeMap<>();

    private void unique(String id) {
        require(!nodes.containsKey(id) && !lines.containsKey(id), "Duplicate ID " + id);
    }
    public GridBuilder add(GridNode node) {
        require(node != null, "Missing node.");
        unique(node.id());
        nodes.put(node.id(), node);
        return this;
    }
    public GridBuilder add(PowerLine line) {
        require(line != null, "Missing line.");
        unique(line.id());
        lines.put(line.id(), line);
        return this;
    }
    public PowerGrid build() { return new PowerGrid(nodes, lines); }
}
