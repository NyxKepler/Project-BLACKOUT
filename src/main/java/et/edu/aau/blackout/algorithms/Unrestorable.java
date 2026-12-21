package et.edu.aau.blackout.algorithms;

/** A blocked area with an explanation suitable for display. */
public record Unrestorable(String consumerId, Reason reason, String detail) {}
