package et.edu.aau.blackout.network;

import java.util.Set;

/** Snapshot of faults, switches and the demand multiplier. */
public record GridState(Set<String> failed, Set<String> open, double demandScale) {
    public GridState withFailed(String id) { throw new UnsupportedOperationException(); }
    public GridState withRestored(String id) { throw new UnsupportedOperationException(); }
    public GridState withOpen(String id) { throw new UnsupportedOperationException(); }
    public GridState withClosed(String id) { throw new UnsupportedOperationException(); }
}
