package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.AppController;
import et.edu.aau.blackout.application.Scenario;
import et.edu.aau.blackout.model.Units;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.util.List;
import static et.edu.aau.blackout.ui.Kit.*;

/** One application window. All four pages share one controller. */
final class Workspace extends BorderPane {
    final AppController c;
    final Stage owner;
    final Dashboard grid;
    final Telemetry telemetry;
    final Label page = txt("Home", "strong");
    private final VBox rail = new VBox(6);
    private final TextField search = new TextField();
    BuilderPane builder;
    boolean night;

    Workspace(AppController controller, Stage owner) {
        this.c = controller;
        this.owner = owner;
        grid = new Dashboard(c, owner);
        telemetry = new Telemetry(c);
        search.setPromptText("Find node or line…   Ctrl K");
        search.setPrefWidth(170);
        search.setMinWidth(80);
        search.setOnAction(e -> find());
        setTop(grid.header(this, search));
        style(rail, "rail");
        rail.setAlignment(Pos.TOP_CENTER);
        link("Home", "⌂");
        link("Grid", "⊞");
        link("Builder", "✎");
        link("Live telemetry", "∿");
        setLeft(rail);
        open("Home");
    }

    private void find() {
        String id = search.getText().strip();
        for (var ids : List.of(c.grid().nodes().keySet(), c.grid().lines().keySet())) {
            for (String key : ids) {
                if (key.equalsIgnoreCase(id)) {
                    open("Grid");
                    c.select(key);
                    search.clear();
                    grid.requestFocus();
                    return;
                }
            }
        }
        search.setPromptText("Unknown ID");
        search.clear();
    }

    private void link(String name, String glyph) {
        Button b = btn(glyph, "nav" + name.replace(" ", ""), () -> open(name));
        b.setAccessibleText(name);
        b.setTooltip(new Tooltip(name));
        rail.getChildren().add(b);
    }

    void theme(boolean value) {
        night = value;
        getStyleClass().remove("night");
        if (night) getStyleClass().add("night");
        grid.setNight(value);
        if (builder != null) builder.refresh();
        if (page.getText().equals("Home")) open("Home");
    }

    void open(String name) {
        for (Node link : rail.getChildren()) {
            String state = name.equals(link.getAccessibleText()) ? "active" : "inactive";
            link.getStyleClass().setAll("button", state);
        }
        page.setText(name);
        switch (name) {
            case "Grid" -> setCenter(grid);
            case "Builder" -> {
                if (builder == null) builder = new BuilderPane(this);
                builder.refresh();
                setCenter(builder);
            }
            case "Live telemetry" -> setCenter(telemetry);
            default -> setCenter(home());
        }
    }

    private Node home() {
        var k = c.current().result().kpis();
        String name = c.scenarioName().equals("Imported grid") ? "Custom grid" : "AAU Distribution Grid";
        var hero = row(new VBox(18, txt("CURRENT PROJECT", "caption"), txt(name, "title"),
                txt(c.grid().nodes().size() + " nodes      " + c.grid().lines().size() + " lines      "
                        + Units.formatMw(k.suppliedKw()) + " supplied", "heading"),
                style(btn("Open grid    →", "continue", () -> open("Grid")), "primary")),
                gap(), art(night ? 1 : 0, 370));
        hero.setPadding(new Insets(8, 28, 8, 28));
        style(hero, "panel");
        var samples = card(txt("Sample scenarios", "heading"));
        for (Scenario s : List.of(Scenario.G0, Scenario.G1, Scenario.G5)) {
            samples.getChildren().add(row(txt(s.toString(), "strong"), gap(),
                    btn("Load", "sample" + s.name(), () -> { grid.load(s); open("Grid"); })));
        }
        var actions = card(txt("Grid tools", "heading"),
                wide(btn("Open grid file", "open", () -> { open("Grid"); grid.json(false); })),
                wide(btn("Grid builder", "new", () -> open("Builder"))),
                wide(btn("Live telemetry", "telemetry", () -> open("Live telemetry"))));
        samples.setPrefWidth(480);
        actions.setPrefWidth(480);
        var v = new VBox(16, txt("BLACKOUT", "title"), txt("Grid resilience simulator", "hint"),
                hero, row(grow(samples), grow(actions)));
        v.setPadding(new Insets(24, 32, 18, 32));
        v.setMaxWidth(1200);
        return scroll(new StackPane(v));
    }

    void shortcuts(Scene scene) {
        grid.shortcuts(scene);
        scene.getAccelerators().put(javafx.scene.input.KeyCombination.valueOf("Ctrl+K"), () -> {
            search.requestFocus();
            search.selectAll();
        });
    }
}
