package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import et.edu.aau.blackout.simulation.*;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Compact, scrollable views of one immutable result. */
final class ResultsPane extends VBox {
    private final AppController controller;
    private final ScrollPane contents = new ScrollPane();
    private final VBox rows = new VBox();
    private final List<Button> tabs = new ArrayList<>();
    private int active;
    private final Deque<Kpis> trend=new ArrayDeque<>();
    private long last=-1;
    private Node graph(boolean resilience){
        var plot=new javafx.scene.canvas.Canvas(300,52);
        var g=plot.getGraphicsContext2D();
        var color=javafx.scene.paint.Color.web(resilience?"#20ab84":"#e68740");
        g.setStroke(color);g.setFill(color.deriveColor(0,1,1,.16));g.setLineWidth(2);g.beginPath();
        double max=trend.stream().mapToInt(Kpis::unservedKw).max().orElse(0);int i=0;
        double y=0;
        for(var k:trend){
            y=48-44*(resilience?k.resilience()/100:k.unservedKw()/Math.max(max,1));
            g.lineTo(300.0*i++/Math.max(1,trend.size()-1),y);
        }
        g.lineTo(300,y);g.stroke();g.lineTo(300,52);g.lineTo(0,52);g.closePath();g.fill();
        var k=trend.getLast();
        return new VBox(4,Kit.txt(resilience?Kit.fmt("RESILIENCE    %.1f%%",k.resilience()):"UNSERVED    "+formatMw(k.unservedKw()),"caption"),plot);
    }
    void historyFrom(ResultsPane source){trend.addAll(source.trend);last=source.last;}
    private void sample(){
        if(last==controller.revision())return;
        trend.add(controller.current().result().kpis());if(trend.size()>100)trend.removeFirst();
        last=controller.revision();
    }

    ResultsPane(AppController controller) {
        this.controller = controller;
        getStyleClass().add("card");
        var strip = new HBox(6);
        strip.getStyleClass().add("strip");
        for (String name : List.of("Overview", "Loads", "Affected", "Recovery", "Unrestorable", "N−1 ranking", "Event log", "Inspector")) {
            int index = tabs.size();
            var tab = new Button(name);
            tab.setId("tab" + index);
            tab.setOnAction(e -> show(index));
            tabs.add(tab);
            strip.getChildren().add(tab);
        }
        contents.setContent(rows);
        contents.setFitToWidth(true);
        contents.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        contents.setMinHeight(65);
        VBox.setVgrow(contents, Priority.ALWAYS);
        getChildren().addAll(strip, contents);
        setMinHeight(116);
    }

    void show(int index) {
        active = index;
        render();
        contents.setVvalue(0);
    }

    void render() {
        sample();
        var r = controller.display();
        tabs.get(2).setText("Affected   " + r.affected().size());
        tabs.get(3).setText("Recovery" + (r.recoveryRequested() ? "   " + r.plan().size() : ""));
        tabs.get(4).setText("Unrestorable" + (r.recoveryRequested() ? "   " + r.unrestorable().size() : ""));
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).getStyleClass().setAll("button", i == active ? "current" : "tab-button");
        rows.getChildren().clear();
        switch (active) {
            case 0 -> {
                var charts=Kit.row(graph(true),Kit.gap(),graph(false),Kit.gap(),Kit.txt("Snapshots   "+trend.size(),"strong"));
                charts.getStyleClass().add("result-row");rows.getChildren().add(charts);
                row("Powered", String.join("    ", r.energized()), r.energized().size() + " areas");
                row("No power", String.join("    ", r.affected()), formatMw(r.kpis().unservedKw()));
                row("Faults", String.join("    ", r.basedOn().failed()), r.basedOn().failed().size() + " failed");
                row("Open ties", String.join("    ", r.basedOn().open()), "Demand ×" + r.basedOn().demandScale());
            }
            case 1 -> {
                for (var t : r.loads()) load(r, t.id(), t.loadKw(), t.ratedKw(), t.utilisation());
                for (var s : r.sourceLoads()) load(r, s.id(), s.loadKw(), s.ratedKw(), s.utilisation());
                for (var l : controller.grid().lines().values()) {
                    int kw = r.allocation().load(l.id());
                    load(r, l.id(), kw, l.capacityKw(), (double) kw / l.capacityKw());
                }
            }
            case 2 -> {
                for (var c : controller.affected()) row(c.id() + "    P" + c.priority(), c.name(),
                        formatMw(r.basedOn().scaled(c.demandKw())));
                if (r.affected().isEmpty()) empty("All areas have power.");
            }
            case 3 -> {
                int i = 0;
                for (var p : r.plan()) {
                    row(++i + "    " + p.consumerId(), "Close " + String.join(", ", p.switchesToClose())
                            + "      " + String.join("  →  ", p.nodeIds()) + String.format(Locale.ROOT, "      %.2f km", p.lengthKm())
                            + "      +" + formatMw(p.demandKw()), controller.effect(p));
                }
                for (String tip : controller.advice()) row("Advisory", tip, "Hypothetical");
                if (!r.recoveryRequested()) empty("Choose Recover to preview feasible routes.");
                else if (r.plan().isEmpty()) empty(r.affected().isEmpty() ? "No areas need recovery." : "No feasible routes. See Unrestorable for details.");
                else if (!r.unrestorable().isEmpty()) {
                    for (var u : r.unrestorable()) row(u.consumerId(), u.detail(), "Unrestorable");
                }
            }
            case 4 -> {
                for (var u : r.unrestorable()) row(u.consumerId(), u.reason().toString().replace('_', ' '), u.detail());
                for (String tip : controller.advice()) row("Advisory", tip, "Hypothetical");
                if (r.unrestorable().isEmpty()) empty(r.recoveryRequested() ? "No blocked areas." : "Run Recover to check each affected area.");
            }
            case 5 -> {
                if (controller.impacts().isEmpty()) empty("Run N−1 scan to rank further failures by weighted unmet demand.");
                int i = 0;
                for (var item : controller.impacts()) {
                    row(++i + "    " + item.id(), formatMw(item.lostKw()) + " → " + formatMw(item.residualKw())
                            + " unmet    ·    P1/P2 still out   " + (item.critical().isEmpty() ? "None" : String.join(", ", item.critical())),
                            String.format(Locale.ROOT, "%.1f%% → %.1f%%    ·    %,d weighted kW", item.before(), item.after(), item.weightedKw()));
                }
            }
            case 6 -> {
                int count = controller.events().size();
                for (String event : controller.events()) row("#" + count--, event, "");
            }
            case 7 -> {
                String id = controller.current().selected();
                var grid = controller.grid();
                if (id == null) empty("Select a node or line to inspect its connections and load.");
                else if (grid.nodes().containsKey(id)) {
                    var n = grid.node(id);
                    row(id, n.name() + "    ·    " + (n instanceof et.edu.aau.blackout.model.ConsumerArea a ?
                            "P" + a.priority() + " demand " + formatMw(r.basedOn().scaled(a.demandKw())) : n.describe()), r.basedOn().failed().contains(id) ? "Failed" :
                            r.allocation().reached().contains(id) ? "Energized" : "No power");
                    row("Throughput", formatMw(r.allocation().load(id)), n.getType().toString());
                    for (var line : grid.lines().values()) if (id.equals(line.from()) || id.equals(line.to()))
                        row(line.id(), "Connected to " + line.other(id), r.basedOn().failed().contains(line.id()) ? "Failed" :
                                r.basedOn().open().contains(line.id()) ? "Open" : "Closed");
                } else {
                    var line = grid.line(id);
                    row(id, line.from() + " ↔ " + line.to(), String.format(Locale.ROOT, "%.2f km", line.lengthKm()));
                    load(r, id, r.allocation().load(id), line.capacityKw(), (double) r.allocation().load(id) / line.capacityKw());
                }
            }
            default -> throw new IllegalStateException();
        }
    }

    private void empty(String text) { row("Status", text, ""); }

    private void load(AnalysisResult r, String id, int kw, int rating, double ratio) {
        var bar = new ProgressBar(Math.min(1, ratio));
        bar.setMaxWidth(Double.MAX_VALUE);
        if (ratio > 1) bar.getStyleClass().add("over");
        String status = r.basedOn().failed().contains(id) ? "Failed" : ratio > 1 ? "Overloaded" :
                r.basedOn().open().contains(id) ? "Open" :
                r.allocation().reached().contains(id) || r.allocation().flow().containsKey(id) ? "Energized" : "No power";
        var text = new Label(formatMw(kw) + "   /   " + formatMw(rating));
        text.setMinWidth(165);
        cell(id, text, bar, String.format(Locale.ROOT, "%6.2f%%     %s", ratio * 100, status));
    }

    private void row(String name, String detail, String right) {
        var label = new Label(detail.isEmpty() ? "—" : detail);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        cell(name, null, label, right);
    }

    private void cell(String name, Node extra, Node middle, String value) {
        var title = new Label(name);
        title.getStyleClass().add("strong");
        title.setMinWidth(92);
        var right = new Label(value);
        right.setMinWidth(Region.USE_PREF_SIZE);
        right.setAlignment(Pos.CENTER_RIGHT);
        right.getStyleClass().add("data");
        var box = new HBox(12, title);
        if (extra != null) box.getChildren().add(extra);
        HBox.setHgrow(middle, Priority.ALWAYS);
        box.getChildren().addAll(middle, right);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("result-row");
        rows.getChildren().add(box);
    }
}
