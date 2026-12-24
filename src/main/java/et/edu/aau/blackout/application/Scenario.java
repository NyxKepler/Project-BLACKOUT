package et.edu.aau.blackout.application;

import et.edu.aau.blackout.network.*;
import java.util.Set;

/** Presets describe faults, never expected answers. */
public enum Scenario {
    G0("Normal supply", 1),
    G1("Transformer T2", 1, "T2"),
    G2("Line S1–T1", 1, "S1-T1"),
    G3("Source S1", 1, "S1"),
    G4("T2 and tie TL1", 1, "T2", "TL1"),
    G5("Demand ×1.4", 1.4),
    G6("Both sources", 1, "S1", "S2");

    private final String label;
    private final double scale;
    private final Set<String> failed;

    Scenario(String label, double scale, String... failed) {
        this.label = label;
        this.scale = scale;
        this.failed = Set.of(failed);
    }
    public GridState state(PowerGrid grid) { return new GridState(failed, grid.initial().open(), scale); }
    public String label() { return label; }
    @Override public String toString() { return name() + "   " + label; }
}
