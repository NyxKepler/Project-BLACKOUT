package et.edu.aau.blackout.model;

import static et.edu.aau.blackout.model.InvalidGridException.require;

/** Demand terminal. Lower priority numbers are more urgent. */
public final class ConsumerArea extends GridNode {
    private final int demandKw, priority;
    private final ConsumerCategory category;

    public ConsumerArea(String id, String name, double x, double y, int demandKw,
                        int priority, ConsumerCategory category) {
        super(id, name, x, y);
        require(demandKw >= 0, "Demand cannot be negative.");
        require(priority >= 1 && priority <= 5, "Priority must be 1 to 5.");
        require(category != null, "Area category is required.");
        this.demandKw = demandKw;
        this.priority = priority;
        this.category = category;
    }
    public int demandKw() { return demandKw; }
    public int priority() { return priority; }
    public ConsumerCategory category() { return category; }
    @Override public NodeType getType() { return NodeType.CONSUMER; }
    @Override public String describe() { return "P" + priority + " · " + Units.formatMw(demandKw); }
}
