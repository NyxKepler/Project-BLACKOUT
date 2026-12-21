package et.edu.aau.blackout.application;

import et.edu.aau.blackout.algorithms.*;
import et.edu.aau.blackout.io.SampleGridFactory;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.services.ReportService;
import et.edu.aau.blackout.simulation.*;
import javafx.beans.property.*;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Single owner of the current selection, analysis snapshot and event transitions. */
public final class AppController {
    private final PowerGrid grid = SampleGridFactory.create();
    private final GridSimulator simulator = new GridSimulator();
    private final ReportService reports = new ReportService();
    private final ReadOnlyObjectWrapper<AppState> state = new ReadOnlyObjectWrapper<>();
    private long run;

    public AppController() { load(Scenario.G0); }
    public PowerGrid grid() { return grid; }
    public AppState current() { return state.get(); }
    public ReadOnlyObjectProperty<AppState> property() { return state.getReadOnlyProperty(); }
    public boolean changed() { return !current().result().basedOn().equals(grid.initial()); }

    public void load(Scenario scenario) {
        var result = simulator.analyze(grid, scenario.state(grid), ++run);
        state.set(new AppState(scenario, null, result, summary(scenario.toString(), result)));
    }

    public void select(String id) {
        if (id != null && !grid.nodes().containsKey(id)) grid.line(id);
        var s = current();
        state.set(new AppState(s.preset(), id, s.result(), s.message()));
    }

    private static String summary(String event, AnalysisResult r) {
        var k = r.kpis();
        return event + "  ·  " + (k.affected() == 0 ? "All areas have power" :
                k.affected() + (k.affected() == 1 ? " area without power" : " areas without power"))
                + (k.overloads() == 0 ? "." : "  ·  " + k.overloads() + " overloads.");
    }

    public void fail() { change(true); }
    public void restore() { change(false); }

    private void change(boolean fail) {
        var s = current();
        if (s.selected() == null) return;
        if (fail ? !s.canFail() : !s.canRestore()) {
            message(s.selected() + (fail ? " is already failed." : " is already healthy."));
            return;
        }
        Command command = new FaultCommand(s.selected(), fail);
        var result = simulator.analyze(grid, command.apply(s.result().basedOn()), ++run);
        state.set(new AppState(s.preset(), s.selected(), result, summary(command.describe(), result)));
    }

    public void recover() {
        var s = current();
        var r = simulator.recover(grid, s.result().basedOn(), ++run);
        String message = r.affected().isEmpty() ? "All areas have power. No recovery is needed." :
                r.plan().size() + " of " + r.affected().size() + " affected areas can be restored. "
                + "The preview leaves all switches unchanged.";
        state.set(new AppState(s.preset(), s.selected(), r, message));
    }

    public List<ConsumerArea> affected() {
        var r = current().result();
        return grid.ofType(ConsumerArea.class).stream().filter(a -> r.affected().contains(a.id()))
                .sorted(RecoveryPlanner.order(r.basedOn())).toList();
    }

    /** Cumulative load on the route's nearest transformer or direct source. */
    public String effect(Route route) {
        var r = current().result();
        String id = route.nodeIds().get(1);
        int load = r.allocation().load(id);
        for (var p : r.plan()) {
            if (p.nodeIds().contains(id)) load += p.demandKw();
            if (p.equals(route)) break;
        }
        int rating = grid.node(id) instanceof Transformer t ? t.ratedCapacityKw() : ((PowerSource) grid.node(id)).capacityKw();
        return id + "  " + formatMw(load) + " / " + formatMw(rating);
    }

    private void message(String text) {
        var s = current();
        state.set(new AppState(s.preset(), s.selected(), s.result(), text));
    }

    public String report() {
        var s = current();
        String scenario = s.preset() + (s.preset().state(grid).equals(s.result().basedOn()) ? "" : " (modified)");
        return reports.render(grid, s.result(), scenario, LocalDateTime.now());
    }

    public boolean export(Optional<Path> path) {
        try {
            boolean saved = reports.save(path, report());
            message(saved ? "Saved report to " + path.get() : "Export cancelled.");
            return saved;
        } catch (IOException | SecurityException ex) {
            message("Could not save the report. Choose a writable file and try again.");
            return false;
        }
    }
}
