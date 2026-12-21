package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;

/** Independent N−1 trials. Rank by priority-weighted unserved kW after feasible recovery. */
public final class ContingencyAnalyzer {
    public record Impact(String id, int lostKw, int residualKw, long weightedKw,
                         List<String> critical, double before, double after) {}

    public List<Impact> scan(PowerGrid grid, GridState state) {
        var ids = new TreeSet<>(grid.nodes().keySet());
        ids.addAll(grid.lines().keySet());
        ids.removeAll(state.failed());
        var result = new ArrayList<Impact>();
        var sim = new GridSimulator();
        for (var id : ids) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            var r = sim.recover(grid, state.withFailed(id));
            var after = sim.project(grid, r);
            long weighted = 0;
            var critical = new ArrayList<String>();
            for (String lost : after.affected()) {
                var c = (ConsumerArea) grid.node(lost);
                weighted += (6L - c.priority()) * state.scaled(c.demandKw());
                if (c.priority() <= 2) critical.add(lost);
            }
            result.add(new Impact(id, r.kpis().unservedKw(), after.kpis().unservedKw(), weighted,
                    List.copyOf(critical), r.kpis().resilience(), after.kpis().resilience()));
        }
        return result.stream().sorted(Comparator.comparingLong(Impact::weightedKw).reversed()
                .thenComparing(Impact::id)).toList();
    }
}
