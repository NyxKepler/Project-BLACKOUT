package et.edu.aau.blackout.application;

import et.edu.aau.blackout.network.*;
import java.util.*;

/** Undo and redo retain snapshots, including the topology of a loaded grid. */
final class CommandHistory {
    record Snapshot(PowerGrid grid, GridState state, Scenario preset) {}
    private final Deque<Snapshot> past = new ArrayDeque<>(), future = new ArrayDeque<>();
    boolean canUndo() { return !past.isEmpty(); }
    boolean canRedo() { return !future.isEmpty(); }
    void save(Snapshot s) {
        past.push(s);
        if (past.size() > 100) past.removeLast();
        future.clear();
    }
    Snapshot move(Snapshot now, boolean undo) {
        (undo ? future : past).push(now);
        return (undo ? past : future).pop();
    }
}
