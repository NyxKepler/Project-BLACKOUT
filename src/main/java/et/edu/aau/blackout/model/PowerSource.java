package et.edu.aau.blackout.model;

/** Active supply endpoint, including backup generation. */
public final class PowerSource extends GridNode {
    private final int capacityKw;
    private final boolean primary;

    public PowerSource(String id, String name, double x, double y, int capacityKw, boolean primary) {
        super(id, name, x, y);
        InvalidGridException.require(capacityKw > 0, "Source capacity must be positive.");
        this.capacityKw = capacityKw;
        this.primary = primary;
    }
    public int capacityKw() { return capacityKw; }
    public boolean primary() { return primary; }
    @Override public NodeType getType() { return NodeType.SOURCE; }
    @Override public String describe() { return (primary ? "Primary" : "Backup") + " · " + Units.formatMw(capacityKw); }
}
