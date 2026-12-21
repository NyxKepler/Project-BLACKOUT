package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.algorithms.*;
import et.edu.aau.blackout.network.GridState;
import java.util.*;

/** Read-only analysis with a separate optional recovery proposal. */
public record AnalysisResult(Set<String> energized, Set<String> affected, Map<String, String> feederOf,
        List<TransformerLoad> loads, List<SourceLoad> sourceLoads, List<Route> plan,
        List<Unrestorable> unrestorable, Kpis kpis, GridState basedOn, long runNumber,
        Allocation allocation, boolean recoveryRequested) {
    public AnalysisResult {
        energized = Collections.unmodifiableSet(new TreeSet<>(energized));
        affected = Collections.unmodifiableSet(new TreeSet<>(affected));
        feederOf = Collections.unmodifiableMap(new TreeMap<>(feederOf));
        loads = List.copyOf(loads);
        sourceLoads = List.copyOf(sourceLoads);
        plan = List.copyOf(plan);
        unrestorable = List.copyOf(unrestorable);
    }
}
