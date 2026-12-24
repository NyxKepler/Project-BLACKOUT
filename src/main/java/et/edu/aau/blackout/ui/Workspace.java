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

/** One application window. All three pages share one controller. */
final class Workspace extends BorderPane {
    final AppController c;
    final Stage owner;
    final Dashboard grid;
    final Label page = txt("Home", "strong");
    private final VBox rail = new VBox(6);
    private final TextField search = new TextField();
    BuilderPane builder;
    boolean night;

    Workspace(AppController controller, Stage owner) {
        this.c = controller;
        this.owner = owner;
        grid = new Dashboard(c, owner);
        search.setPromptText("Find node or line...   Ctrl K");
        search.setPrefWidth(206);
        search.widthProperty().addListener((o, before, width) -> search.setPromptText(
                width.doubleValue() < 178 ? "Find ID" : "Find node or line...   Ctrl K"));
        search.setMinWidth(80);
        search.setOnAction(e -> find());
        setTop(grid.header(this, search));
        style(rail, "rail");
        rail.setAlignment(Pos.TOP_CENTER);
        for (String name : List.of("Home", "Grid", "Builder")) {
            Button b = iconButton(name, "nav" + name, name, () -> open(name));
            b.setText(name);
            b.setContentDisplay(ContentDisplay.TOP);
            rail.getChildren().add(b);
        }
        setLeft(rail);
        theme(true);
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
            link.getStyleClass().remove("active");
            if (name.equals(link.getAccessibleText())) link.getStyleClass().add("active");
        }
        page.setText(name);
        switch (name) {
            case "Grid" -> {
                setCenter(grid);
                grid.requestFocus();
            }
            case "Builder" -> {
                if (builder == null) builder = new BuilderPane(this);
                builder.refresh();
                setCenter(builder);
            }
            default -> setCenter(home());
        }
    }

    private Node home() {
        var result = c.current().result();
        var k = result.kpis();
        String name = c.scenarioName().equals("Imported grid") ? "Custom grid" : "AAU Distribution Grid";
        var diagram = GridCanvas.overview(c.grid(), result, night);
        var start = style(btn("Open grid", "continue", () -> open("Grid")), "primary");
        start.setGraphic(icon("arrow"));
        start.setContentDisplay(ContentDisplay.RIGHT);
        var facts = new HBox(32,
                fact("Nodes", String.valueOf(c.grid().nodes().size())),
                fact("Lines", String.valueOf(c.grid().lines().size())),
                fact("Supplied", Units.formatMw(k.suppliedKw())));
        var summary = new VBox(24, new VBox(6, txt("CURRENT PROJECT", "caption"), txt(name, "title")),
                facts, start);
        summary.setAlignment(Pos.CENTER_LEFT);
        summary.setMinWidth(338);
        var hero = style(new HBox(32, summary, grow(diagram)), "panel");
        hero.setPadding(new Insets(30, 32, 30, 32));

        var samples = card(txt("Sample scenarios", "heading"));
        for (Scenario s : List.of(Scenario.G0, Scenario.G1, Scenario.G5)) {
            samples.getChildren().addAll(new Separator(), row(txt(s.name(), "code"),
                    txt(s.label(), "body"), gap(),
                    btn("Load", "sample" + s.name(), () -> { grid.load(s); open("Grid"); })));
        }
        var actions = card(txt("Grid tools", "heading"), new Separator(),
                tool("file", "Open grid file", "Load a saved JSON grid", "open",
                        () -> { open("Grid"); grid.json(false); }),
                new Separator(), tool("Builder", "Grid builder", "Edit nodes and connections", "new",
                        () -> open("Builder")));
        for (VBox box : List.of(samples, actions)) {
            box.setPrefWidth(480);
            box.setPadding(new Insets(22, 24, 22, 24));
        }
        var v = new VBox(20, hero, new HBox(20, grow(samples), grow(actions)));
        v.setPadding(new Insets(24, 36, 32, 36));
        v.setMaxSize(1216, Region.USE_PREF_SIZE);
        return new StackPane(v);
    }

    private VBox fact(String title, String value) {
        return new VBox(3, txt(title, "hint"), txt(value, "value"));
    }

    private Button tool(String symbol, String name, String hint, String id, Runnable action) {
        var b = style(btn("", id, action), "tool-row");
        b.setAccessibleText(name);
        b.setMaxWidth(Double.MAX_VALUE);
        var content = new HBox(16, icon(symbol), new VBox(4, txt(name, "strong"), txt(hint, "hint")),
                gap(), icon("arrow"));
        content.setAlignment(Pos.CENTER_LEFT);
        b.setGraphic(content);
        return b;
    }

    void shortcuts(Scene scene) {
        grid.shortcuts(scene);
        scene.getAccelerators().put(javafx.scene.input.KeyCombination.valueOf("Ctrl+K"), () -> {
            search.requestFocus();
            search.selectAll();
        });
    }
}
