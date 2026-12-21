package et.edu.aau.blackout.model;

import static et.edu.aau.blackout.model.InvalidGridException.*;

/** Fixed location and identity shared by all grid vertices. */
public abstract sealed class GridNode permits PowerSource, Transformer, ConsumerArea {
    private final String id, name;
    private final double x, y;

    protected GridNode(String id, String name, double x, double y) {
        this.id = text(id);
        this.name = text(name);
        require(Double.isFinite(x) && Double.isFinite(y), "Coordinates must be finite.");
        this.x = x;
        this.y = y;
    }

    public final String id() { return id; }
    public final String name() { return name; }
    public final double x() { return x; }
    public final double y() { return y; }
    public abstract NodeType getType();
    public abstract String describe();
}
