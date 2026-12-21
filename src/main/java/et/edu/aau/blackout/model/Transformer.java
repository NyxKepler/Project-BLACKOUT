package et.edu.aau.blackout.model;

/** Intermediate vertex with a through-load rating. */
public final class Transformer extends GridNode {
    private final int ratedCapacityKw;

    public Transformer(String id, String name, double x, double y, int ratedCapacityKw) {
        super(id, name, x, y);
        InvalidGridException.require(ratedCapacityKw > 0, "Rating must be positive.");
        this.ratedCapacityKw = ratedCapacityKw;
    }
    public int ratedCapacityKw() { return ratedCapacityKw; }
    @Override public NodeType getType() { return NodeType.TRANSFORMER; }
    @Override public String describe() { return "Rated " + Units.formatMw(ratedCapacityKw); }
}
