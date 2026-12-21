package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.algorithms.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;

/** Stateless facade for deterministic supply analysis. */
public final class GridSimulator {
    private final RouteFinder finder = new DijkstraRouteFinder();
    private final SupplyAllocator allocator = new SupplyAllocator(finder);

    public AnalysisResult analyze(PowerGrid grid, GridState state) {
        return analyze(grid, state, 0);
    }

    /** Caller-provided run numbers keep repeated analyses pure. */
    public AnalysisResult analyze(PowerGrid grid, GridState state, long run) {
        var allocation = allocator.allocate(grid, state);
        var served = allocation.paths().keySet();
        var affected = new TreeSet<String>();
        int supplied = 0, missing = 0;
        long weighted = 0, powered = 0;
        for (var area : grid.ofType(ConsumerArea.class)) {
            int kw = state.scaled(area.demandKw());
            long weight = (6L - area.priority()) * kw;
            weighted += weight;
            if (served.contains(area.id())) {
                supplied = Math.addExact(supplied, kw);
                powered += weight;
            } else {
                affected.add(area.id());
                missing = Math.addExact(missing, kw);
            }
        }
        var loads = grid.ofType(Transformer.class).stream().map(t ->
                new TransformerLoad(t.id(), allocation.load(t.id()), t.ratedCapacityKw())).toList();
        var sources = grid.ofType(PowerSource.class).stream().map(s ->
                new SourceLoad(s.id(), allocation.load(s.id()), s.capacityKw())).toList();
        int overloads = (int) (loads.stream().filter(TransformerLoad::overloaded).count()
                + sources.stream().filter(SourceLoad::overloaded).count());
        overloads += (int) grid.lines().values().stream()
                .filter(l -> allocation.load(l.id()) > l.capacityKw()).count();
        var kpis = new Kpis(served.size(), affected.size(), supplied, missing, overloads,
                weighted == 0 ? 100 : 100.0 * powered / weighted);
        return new AnalysisResult(served, affected, allocation.feeders(), loads, sources,
                List.of(), List.of(), kpis, state, run, allocation, false);
    }

    /** Analyse the hypothetical post-switch snapshot without committing it. */
    public AnalysisResult project(PowerGrid grid, AnalysisResult r) {
        var trial = r.basedOn();
        for (var route : r.plan()) {
            for (var line : route.switchesToClose()) trial = trial.withClosed(line);
        }
        return analyze(grid, trial, r.runNumber());
    }

    /** Preview switch closures without modifying the current network. */
    public AnalysisResult recover(PowerGrid grid, GridState state) {
        return recover(grid, state, 0);
    }

    public AnalysisResult recover(PowerGrid grid, GridState state, long run) {
        var base = analyze(grid, state, run);
        var plan = new RecoveryPlanner(finder).plan(grid, state, base.allocation());
        return new AnalysisResult(base.energized(), base.affected(), base.feederOf(), base.loads(),
                base.sourceLoads(), plan.routes(), plan.blocked(), base.kpis(), state, run, base.allocation(), true);
    }
}
