package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.algorithms.*;
import et.edu.aau.blackout.network.GridState;
import java.util.*;

/** One analysis, with a plan only when recovery was requested. */
public record AnalysisResult(Set<String> energized, Set<String> affected, Map<String, String> feederOf,
        List<TransformerLoad> loads, List<SourceLoad> sourceLoads, List<Route> plan,
        List<Unrestorable> unrestorable, Kpis kpis, GridState basedOn, long runNumber) {}
