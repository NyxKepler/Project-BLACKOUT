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

    ResultsPane(AppController controller) {
        this.controller = controller;
        getStyleClass().add("card");
        var strip = new HBox(6);
        strip.getStyleClass().add("strip");
        for (String name : List.of("Overview", "Loads", "Affected", "Recovery", "Unrestorable")) {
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
        var r = controller.current().result();
        tabs.get(2).setText("Affected   " + r.affected().size());
        tabs.get(3).setText("Recovery" + (r.recoveryRequested() ? "   " + r.plan().size() : ""));
        tabs.get(4).setText("Unrestorable" + (r.recoveryRequested() ? "   " + r.unrestorable().size() : ""));
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).getStyleClass().setAll("button", i == active ? "current" : "tab-button");
        rows.getChildren().clear();
        switch (active) {
            case 0 -> {
                row("Powered", String.join("    ", r.energized()), r.energized().size() + " areas");
                row("No power", String.join("    ", r.affected()), formatMw(r.kpis().unservedKw()));
                row("Faults", String.join("    ", r.basedOn().failed()), r.basedOn().failed().size() + " failed");
                row("Open ties", String.join("    ", r.basedOn().open()), "Demand ×" + r.basedOn().demandScale());
            }
            case 1 -> {
                for (var t : r.loads()) load(r, t.id(), t.loadKw(), t.ratedKw(), t.utilisation());
                for (var s : r.sourceLoads()) load(r, s.id(), s.loadKw(), s.ratedKw(), s.utilisation());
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
                if (!r.recoveryRequested()) empty("Choose Recover to preview feasible routes.");
                else if (r.plan().isEmpty()) empty(r.affected().isEmpty() ? "No areas need recovery." : "No feasible routes. See Unrestorable for details.");
                else if (!r.unrestorable().isEmpty()) {
                    for (var u : r.unrestorable()) row(u.consumerId(), u.detail(), "Unrestorable");
                }
            }
            case 4 -> {
                for (var u : r.unrestorable()) row(u.consumerId(), u.reason().toString().replace('_', ' '), u.detail());
                if (r.unrestorable().isEmpty()) empty(r.recoveryRequested() ? "No blocked areas." : "Run Recover to check each affected area.");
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
                r.allocation().reached().contains(id) ? "Energized" : "No power";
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
