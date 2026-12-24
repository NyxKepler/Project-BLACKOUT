package et.edu.aau.blackout.algorithms;

/** A blocked area with an explanation suitable for display. */
public record Unrestorable(String consumerId, Reason reason, String blocker, String detail) {
    public Unrestorable(String id, Reason reason, String detail) { this(id, reason, null, detail); }
}
