package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.services.ReportService;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.stage.*;
import java.util.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Presentation and event binding. The controller owns every state transition. */
final class Dashboard extends BorderPane {
    private final AppController controller;
    private final Stage owner;
    private final GridCanvas canvas;
    private final ResultsPane results;
    private final ComboBox<String> elements = new ComboBox<>();
    private final ComboBox<Scenario> presets = new ComboBox<>();
    private final Button fail, restore;
    private final Label status = label("", "status"), selection = label("", "detail");
    private final Label[] values = new Label[5];
    private final Label scenario = label("", "caption");
    private boolean syncing;

    Dashboard(AppController controller, Stage owner) {
        this.owner = owner;
        this.controller = controller;
        canvas = new GridCanvas(controller.grid(), controller::select);
        canvas.setId("grid");
        results = new ResultsPane(controller);
        fail = button("Fail", "fail", () -> change(true));
        restore = button("Restore", "restore", () -> change(false));
        setTop(header());
        var diagram = new VBox(0, diagramTitle(), canvas, legend());
        diagram.getStyleClass().add("card");
        VBox.setVgrow(canvas, Priority.ALWAYS);
        HBox.setHgrow(diagram, Priority.ALWAYS);
        var middle = new HBox(12, controls(), diagram);
        VBox.setVgrow(middle, Priority.ALWAYS);
        var content = new VBox(10, metrics(), middle, results);
        content.setPadding(new Insets(12, 16, 8, 16));
        results.prefHeightProperty().bind(heightProperty().multiply(.214));
        setCenter(content);
        var limits = label(ReportService.LIMITS, "limits");
        limits.setWrapText(true);
        var footer = new VBox(3, status, limits);
        footer.setPadding(new Insets(0, 18, 8, 18));
        setBottom(footer);
        controller.property().addListener((obs, previous, next) -> render());
        render();
    }

    private static Label label(String text, String css) {
        var label = new Label(text);
        label.getStyleClass().add(css);
        return label;
    }

    private static Button button(String text, String id, Runnable handler) {
        var b = new Button(text);
        b.setId(id);
        b.setOnAction(e -> handler.run());
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    private static Region space() {
        var gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        return gap;
    }

    private HBox header() {
        var bolt = new SVGPath();
        bolt.setContent("M16 0 L1 17 H10 L7 30 L24 11 H14 Z");
        bolt.setFill(javafx.scene.paint.Color.web("#65E5C5"));
        presets.getItems().setAll(Scenario.values());
        presets.setValue(Scenario.G0);
        presets.setId("presets");
        presets.setPrefWidth(200);
        var h = new HBox(10, bolt, label("BLACKOUT", "brand"), label("GRID SIMULATOR", "subtitle"),
                space(), presets, button("Load", "load", () -> load(presets.getValue())),
                button("Reset", "reset", this::reset), button("Help", "help", this::help),
                button("Export report", "export", this::export));
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("header");
        return h;
    }

    private HBox metrics() {
        var row = new HBox(10);
        int i = 0;
        for (String name : List.of("Powered areas", "Affected areas", "Supplied", "Unserved", "Overloads")) {
            values[i] = label("", "value");
            values[i].setId("value" + i);
            var card = new VBox(0, label(name, "caption"), values[i++]);
            card.getStyleClass().addAll("card", "metric");
            card.setPrefWidth(1);
            card.setMinWidth(120);
            HBox.setHgrow(card, Priority.ALWAYS);
            row.getChildren().add(card);
        }
        return row;
    }

    private VBox controls() {
        elements.getItems().addAll(controller.grid().nodes().keySet());
        elements.getItems().addAll(controller.grid().lines().keySet());
        elements.setId("elements");
        elements.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(item == null ? "Select node or line" : item);
            }
        });
        elements.setMaxWidth(Double.MAX_VALUE);
        elements.setOnAction(e -> { if (!syncing) controller.select(elements.getValue()); });
        selection.setWrapText(true);
        selection.setMinHeight(44);
        selection.setMaxWidth(190);
        var buttons = new HBox(7, fail, restore);
        for (var b : List.of(fail, restore)) {
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
        }
        var recover = button("Recover", "recover", this::recover);
        recover.setMaxWidth(Double.MAX_VALUE);
        var note = label("Priority-first greedy heuristic. A large load can block smaller ones. The preview leaves switches unchanged.", "hint");
        note.setWrapText(true);
        note.setMinHeight(Region.USE_PREF_SIZE);
        var controls = new VBox(9, label("Fault controls", "heading"), elements, selection,
                buttons, new Separator(), recover, note);
        controls.setPrefWidth(220);
        controls.setMinWidth(206);
        controls.setMaxWidth(220);
        controls.getStyleClass().addAll("card", "controls");
        return controls;
    }

    private HBox diagramTitle() {
        var box = new HBox(12, label("Network", "heading"), scenario, space(),
                label(ReportService.NOTICE, "hint"));
        box.getStyleClass().add("diagram-title");
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private HBox legend() {
        var key = new HBox(16);
        key.getStyleClass().add("legend");
        key.setAlignment(Pos.CENTER);
        String[] names = {"●  Energized", "●  No power", "▲  Overload", "×  Failed", "– –  Open tie", "━━  Proposed"};
        String[] colors = {"#007856", "#B64600", "#975500", "#596471", "#54677E", "#0072B2"};
        for (int i = 0; i < names.length; i++) {
            var text = label(names[i], "key");
            text.setStyle("-fx-text-fill: " + colors[i]);
            key.getChildren().add(text);
        }
        return key;
    }

    private void render() {
        var state = controller.current();
        var r = state.result();
        var k = r.kpis();
        syncing = true;
        elements.setValue(state.selected());
        syncing = false;
        fail.setDisable(!state.canFail());
        restore.setDisable(!state.canRestore());
        values[0].setText(k.powered() + " / " + (k.powered() + k.affected()));
        values[1].setText(Integer.toString(k.affected()));
        values[2].setText(formatMw(k.suppliedKw()));
        values[3].setText(formatMw(k.unservedKw()));
        values[4].setText(Integer.toString(k.overloads()));
        for (int i : new int[]{1, 3, 4}) values[i].setStyle((i == 4 ? k.overloads() : k.affected()) == 0 ?
                "" : "-fx-text-fill: #B84608");
        scenario.setText(state.preset().toString() + (state.preset().state(controller.grid()).equals(r.basedOn()) ? "" : "   ·   Modified"));
        String id = state.selected();
        if (id == null) selection.setText("Click a symbol or line on the map, or use the list above.");
        else if (controller.grid().nodes().containsKey(id)) {
            var node = controller.grid().node(id);
            selection.setText(node.name() + (state.canRestore() ? "  × Failed" : "") + "\n" +
                    (node instanceof ConsumerArea a ? "P" + a.priority() + " · " + formatMw(r.basedOn().scaled(a.demandKw())) : node.describe()));
        } else {
            var line = controller.grid().line(id);
            String position = r.basedOn().open().contains(id) ? "Open" : "Closed";
            selection.setText(line.from() + " – " + line.to() + "   " + position + (state.canRestore() ? " × Failed" : "")
                    + "\n" + String.format(Locale.ROOT, "%.2f km   ·   ", line.lengthKm()) + formatMw(line.capacityKw()));
        }
        canvas.show(r, id);
        results.render();
        status.setText(state.message());
    }

    private void change(boolean failing) {
        if (failing ? fail.isDisabled() : restore.isDisabled()) return;
        if (failing) controller.fail(); else controller.restore();
        results.show(controller.current().result().affected().isEmpty() ? 0 : 2);
    }

    private void recover() {
        controller.recover();
        results.show(3);
    }

    private void load(Scenario s) {
        controller.load(s);
        presets.setValue(s);
        var r = controller.current().result();
        results.show(r.kpis().overloads() > 0 ? 1 : r.affected().isEmpty() ? 0 : 2);
    }

    private void reset() {
        if (controller.changed() || controller.current().result().recoveryRequested()) {
            var confirm = new Alert(Alert.AlertType.CONFIRMATION, "Discard the current scenario and recovery preview?",
                    ButtonType.CANCEL, ButtonType.OK);
            confirm.initOwner(owner);
            confirm.setHeaderText("Reset sample grid");
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        }
        load(Scenario.G0);
    }

    private void export() {
        var chooser = new FileChooser();
        chooser.setTitle("Export latest analysis");
        chooser.setInitialFileName("BLACKOUT-" + controller.current().preset().name() + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text report", "*.txt"));
        var file = chooser.showSaveDialog(owner);
        if (!controller.export(Optional.ofNullable(file).map(java.io.File::toPath)) && file != null) {
            var alert = new Alert(Alert.AlertType.ERROR, controller.current().message());
            alert.initOwner(owner);
            alert.showAndWait();
        }
    }

    private void help() {
        var alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner);
        alert.setHeaderText("Using the teaching simulator");
        alert.setContentText("Load a scenario or select equipment and press F to fail it. R restores only the selection. "
                + "Use Space to preview recovery and Ctrl+E to export. P1 is the highest priority. "
                + "Current loads stay unchanged. Blue routes show hypothetical switches.\n\n"
                + ReportService.GREEDY + "\n\n" + ReportService.LIMITS);
        alert.showAndWait();
    }

    void shortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (presets.isShowing() || elements.isShowing()) return;
            if (event.isControlDown() && event.getCode() == KeyCode.E) export();
            else if (!event.isControlDown() && !event.isAltDown()) {
                switch (event.getCode()) {
                    case F -> change(true);
                    case R -> change(false);
                    case SPACE -> recover();
                    default -> { return; }
                }
            } else return;
            event.consume();
        });
    }
}
