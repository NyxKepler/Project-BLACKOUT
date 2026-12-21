package et.edu.aau.blackout.application;

import et.edu.aau.blackout.simulation.AnalysisResult;

/** Complete view snapshot. A null selection means that no element is selected. */
public record AppState(Scenario preset, String selected, AnalysisResult result, String message) {
    public boolean canFail() { return selected != null && !result.basedOn().failed().contains(selected); }
    public boolean canRestore() { return selected != null && result.basedOn().failed().contains(selected); }
}
