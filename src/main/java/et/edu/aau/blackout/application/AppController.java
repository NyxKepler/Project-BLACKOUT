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
    private final PowerGrid sample = SampleGridFactory.create();
    private PowerGrid grid = sample;
    private final CommandHistory history = new CommandHistory();
    private final List<String> events = new ArrayList<>();
    private final Set<Long> applied = new HashSet<>();
    private AnalysisResult before, after;
    private boolean previous;
    private long revision;
    private List<ContingencyAnalyzer.Impact> impacts = List.of();
    private final GridSimulator simulator = new GridSimulator();
    private final ReportService reports = new ReportService();
    private final ReadOnlyObjectWrapper<AppState> state = new ReadOnlyObjectWrapper<>();
    private long run;

    private final List<et.edu.aau.blackout.io.Replay.Frame> timeline=new ArrayList<>();
    private boolean replaying;
    public List<et.edu.aau.blackout.io.Replay.Frame> frames(){return List.copyOf(timeline);}
    private void remember(String label,AnalysisResult r){
        if(!replaying)timeline.add(new et.edu.aau.blackout.io.Replay.Frame(label,grid,r.basedOn(),r.recoveryRequested()));
    }
    public void replay(et.edu.aau.blackout.io.Replay.Frame frame){
        replaying=true;
        try{
            transition(frame.grid(),frame.state(),Scenario.G0,null,frame.label(),true);
            if(frame.preview())recover();
        }finally{replaying=false;}
    }
    public AppController() { load(Scenario.G0); }
    public PowerGrid grid() { return grid; }
    public AppState current() { return state.get(); }
    public ReadOnlyObjectProperty<AppState> property() { return state.getReadOnlyProperty(); }
    public boolean changed() { return grid != sample || !current().result().basedOn().equals(grid.initial()); }

    public void load(Scenario scenario) {
        transition(sample, scenario.state(sample), scenario, null, scenario.toString(), true);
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
        transition(grid, command.apply(s.result().basedOn()), s.preset(), s.selected(), command.describe(), true);
    }

    public void recover() {
        var s = current();
        var r = simulator.recover(grid, s.result().basedOn(), ++run);
        String message = r.affected().isEmpty() ? "All areas have power. No recovery is needed." :
                r.plan().size() + " of " + r.affected().size() + " affected areas can be restored. "
                + "The preview leaves all switches unchanged.";
        before = null;
        after = simulator.project(grid, r);
        previous = false;
        remember("Recovery preview",r);
        record(message);
        state.set(new AppState(s.preset(), s.selected(), r, message));
    }

    private CommandHistory.Snapshot snapshot() {
        return new CommandHistory.Snapshot(grid, current().result().basedOn(), current().preset());
    }

    private void transition(PowerGrid g, GridState next, Scenario preset, String id, String event, boolean save) {
        transition(g, next, preset, id, event, save, null);
    }

    private void transition(PowerGrid g, GridState next, Scenario preset, String id, String event,
                            boolean save, AnalysisResult prior) {
        var result = simulator.analyze(g, next, run + 1);
        if(!manual)mission=null;
        if (save && current() != null && (grid != g || !current().result().basedOn().equals(next)))
            history.save(snapshot());
        run++;
        revision++;
        grid = g;
        impacts = List.of();
        previous = false;
        before = prior;
        after = null;
        remember(event,result);
        record(event);
        state.set(new AppState(preset, id, result, summary(event, result)));
    }

    private void record(String event) {
        events.addFirst(event);
        if (events.size() > 200) events.removeLast();
    }

    public List<String> events() { return List.copyOf(events); }
    public boolean canUndo() { return history.canUndo(); }
    public boolean canRedo() { return history.canRedo(); }
    public boolean comparing() { return previous; }
    public boolean canCompare() { return before != null || (after != null && !current().result().plan().isEmpty()); }
    public AnalysisResult display() {
        if (!previous) return current().result();
        return before != null ? before : after;
    }
    public AnalysisResult projection() { return after == null ? current().result() : after; }
    public String toggleLabel() { return previous ? "Show current" : before == null ? "Preview after" : "Show before"; }

    public void compare() {
        if (!canCompare()) return;
        previous = !previous;
        message(previous ? (before == null ? "Preview after switching. The live state is unchanged." :
                "Before switching. Return to current to make changes.") : "Viewing the current grid.");
    }

    public void undo() { move(true); }
    public void redo() { move(false); }
    private void move(boolean undo) {
        if (undo ? !canUndo() : !canRedo()) return;
        var target = history.move(snapshot(), undo);
        transition(target.grid(), target.state(), target.preset(), null, undo ? "Undo" : "Redo", false);
    }

    public boolean apply() { return apply(current().result()); }
    public boolean apply(AnalysisResult plan) {
        if (applied.contains(plan.runNumber())) {
            message("This plan was already applied.");
            return false;
        }
        if (plan != current().result()) {
            message("The grid changed since this plan was made. Run Recover again.");
            return false;
        }
        var command = new ApplyPlanCommand(plan);
        try {
            var next = command.apply(plan.basedOn());
            transition(grid, next, current().preset(), current().selected(), command.describe(), true, plan);
            applied.add(plan.runNumber());
            return true;
        } catch (InvalidGridException ex) {
            message(ex.getMessage());
            return false;
        }
    }

    public long revision() { return revision; }
    public List<ContingencyAnalyzer.Impact> impacts() { return impacts; }
    public boolean publishScan(long version, List<ContingencyAnalyzer.Impact> result) {
        if (version != revision) return false;
        impacts = List.copyOf(result);
        message("Scanned " + result.size() + " further failures. Ranked by weighted unserved demand after recovery.");
        return true;
    }

    public String scenarioName() {
        var s = current();
        return grid != sample ? "Imported grid" :
                s.preset() + (s.preset().state(grid).equals(s.result().basedOn()) ? "" : " (modified)");
    }

    private Mission mission;
    private AnalysisResult start;
    private Strategies.Outcome opponent;
    private int moves;
    private boolean manual;
    private final Set<Mission> completed=EnumSet.noneOf(Mission.class);
    public Set<Mission> completed(){return Set.copyOf(completed);}
    public Mission mission(){return mission;}
    public void begin(Mission goal){
        load(Scenario.G1);scale(goal.scale);mission=goal;moves=0;
        start=current().result();opponent=new Strategies().priority(grid,start);
        message(goal.goal());
    }
    public String challenge(){
        if(mission==null)return "";
        var player=Strategies.measure("Manual",grid,start,current().result());
        return mission.title+"  ·  "+mission.goal()+"   |   "+moves+"/"+mission.budget+" closures   |   You "+player.score()+"  /  Algorithm "+opponent.score();
    }
    public boolean submit(){
        if(mission==null)return false;
        var result=Strategies.measure("Manual",grid,start,current().result());
        boolean pass=mission.passed(result,opponent,moves);
        if(pass)completed.add(mission);
        message((pass?"Passed! ":"Try again. ")+challenge());
        return pass;
    }
    public boolean implement(Strategies.Outcome choice){
        if(choice.base()!=current().result()||choice.result().kpis().overloads()>0)return false;
        transition(grid,choice.result().basedOn(),current().preset(),null,choice.name()+" "+choice.ties(),true,current().result());
        return true;
    }
    public void switchTie(String id) {
        if(comparing() || !grid.lines().containsKey(id) || grid.line(id).initiallyClosed())return;
        var s=current().result().basedOn();
        if(s.failed().contains(id)){message("Restore the failed tie first.");return;}
        boolean close=s.open().contains(id);
        if(mission!=null&&close)moves++;
        manual=true;
        try {
            transition(grid,close?s.withClosed(id):s.withOpen(id),current().preset(),id,
                    (close?"Manual close ":"Manual open ")+id,true);
        } finally {manual=false;}
    }

    public void step(Dynamics clock){
        var old=current().result();
        var next=clock.tick(grid,old);
        if(next!=old.basedOn()){
            var ids=new TreeSet<>(next.failed());ids.removeAll(old.basedOn().failed());
            var ties=new TreeSet<>(old.basedOn().open());ties.removeAll(next.open());
            transition(grid,next,current().preset(),null,"Trip "+ids+" · emergency transfer "+ties,true);
        }
    }

    public void scale(double value) {
        InvalidGridException.require(value >= .8 && value <= 1.5, "Scale must be 0.8 to 1.5.");
        var s = current();
        var old = s.result().basedOn();
        if (old.demandScale() == value) return;
        transition(grid, new GridState(old.failed(), old.open(), value), s.preset(), s.selected(),
                "Demand ×" + value, true);
    }

    public void runDraft(PowerGrid draft){
        Editor.validate(draft);
        transition(draft,draft.initial(),Scenario.G0,null,"Run edited topology",true);
    }

    public boolean openGrid(Path path) {
        try {
            var imported = new et.edu.aau.blackout.io.GridJson().read(path);
            transition(imported.grid(), imported.state(), Scenario.G0, null, "Loaded " + path.getFileName(), true);
            return true;
        } catch (IOException | SecurityException | InvalidGridException e) {
            message(e instanceof InvalidGridException ? e.getMessage() : "Could not read the grid file.");
            return false;
        }
    }

    public boolean saveGrid(Path path) {
        try {
            new et.edu.aau.blackout.io.GridJson().write(path, grid, current().result().basedOn());
            message("Saved grid to " + path.getFileName());
            return true;
        } catch (IOException | SecurityException e) {
            message("Could not write the grid file.");
            return false;
        }
    }

    public List<ConsumerArea> affected() {
        var r = display();
        return grid.ofType(ConsumerArea.class).stream().filter(a -> r.affected().contains(a.id()))
                .sorted(RecoveryPlanner.order(r.basedOn())).toList();
    }

    /** Cumulative load on the route's nearest transformer or direct source. */
    public String effect(Route route) {
        var r = display();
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
        record(text);
        state.set(new AppState(s.preset(), s.selected(), s.result(), text));
    }

    public String report() {
        var s = current();
        String scenario = scenarioName();
        return reports.render(grid, s.result(), scenario, LocalDateTime.now())
                + String.format(Locale.ROOT, "%nResilience now %.2f%%   Projected %.2f%%%n",
                s.result().kpis().resilience(), projection().kpis().resilience());
    }

    public List<String> advice() {
        var r = display();
        var advisor = new LoadShedAdvisor();
        return r.unrestorable().stream().flatMap(u -> advisor.suggest(grid, r.basedOn(), r.allocation(),
                r.plan(), u).stream()).toList();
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
