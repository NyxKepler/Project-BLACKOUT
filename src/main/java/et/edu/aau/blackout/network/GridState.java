package et.edu.aau.blackout.network;

import java.util.*;
import static et.edu.aau.blackout.model.InvalidGridException.*;

/** Value snapshot. Grid membership is validated by PowerGrid before use. */
public record GridState(Set<String> failed, Set<String> open, double demandScale) {
    public GridState {
        failed = sorted(failed);
        open = sorted(open);
        require(Double.isFinite(demandScale) && demandScale > 0, "Demand scale must be finite and positive.");
    }

    private static Set<String> sorted(Set<String> ids) {
        require(ids != null, "Missing ID collection.");
        var result = new TreeSet<String>();
        for (String id : ids) result.add(text(id));
        return Collections.unmodifiableSet(result);
    }

    private static Set<String> change(Set<String> ids, String id, boolean add) {
        var next = new TreeSet<>(ids);
        if (add) next.add(text(id));
        else require(next.remove(text(id)), id + " is already healthy.");
        return next;
    }

    public GridState withFailed(String id) { return new GridState(change(failed, id, true), open, demandScale); }
    public GridState withRestored(String id) { return new GridState(change(failed, id, false), open, demandScale); }
    public GridState withOpen(String id) { return new GridState(failed, change(open, id, true), demandScale); }
    public GridState withClosed(String id) {
        require(!failed.contains(text(id)), "Cannot close failed line " + id);
        var next = new TreeSet<>(open);
        next.remove(id);
        return new GridState(failed, next, demandScale);
    }
    public int scaled(int kw) { return Math.toIntExact(Math.round(kw * demandScale)); }
}
