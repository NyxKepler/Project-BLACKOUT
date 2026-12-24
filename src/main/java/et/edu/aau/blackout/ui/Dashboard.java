package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.services.ReportService;
import javafx.geometry.*;
import et.edu.aau.blackout.simulation.ContingencyAnalyzer;
import et.edu.aau.blackout.network.PowerGrid;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javafx.stage.*;
import java.util.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Presentation and event binding. The controller owns every state transition. */
final class Dashboard extends BorderPane {
    private final AppController controller;
    private final Stage owner;
    final GridCanvas canvas;
    final ResultsPane results;
    private final ComboBox<String> elements = new ComboBox<>();
    private final ComboBox<Scenario> presets = new ComboBox<>();
    private final Button fail, restore;
    private final Label status = label("", "status"), selection = label("", "detail");
    private final Label[] values = new Label[5];
    private final Label scenario = label("", "caption");
    private boolean syncing, dark;
    void setNight(boolean night){dark=night;render();}
    private PowerGrid drawn;
    private final Button apply, compare, undo, redo, scan;
    private final Slider demand = new Slider(80, 150, 100);
    private final ProgressBar gauge = new ProgressBar();
    private final Label multiplier = label("", "caption"), score = label("", "strong");
    private final CheckBox heat = new CheckBox("Heat");
    final CheckBox cascade=new CheckBox("Cascade trip  (3 s)");
    final CheckBox motion=new CheckBox("Animate supply");
    final et.edu.aau.blackout.simulation.Dynamics clock=new et.edu.aau.blackout.simulation.Dynamics();
    private final Label timer = label("", "danger");
    private final Button alarm = new Button();
    private PowerGrid lastGrid;
    private final Button switchTie = Kit.btn("Switch tie", "switchTie", this::switchSelected);

    private void switchSelected() {
        controller.switchTie(controller.current().selected());
    }

    private void startTimers() {
        cascade.setId("cascade");
        cascade.setOnAction(e -> stopClock());
        motion.setSelected(true);
        motion.setOnAction(e -> canvas.animate = motion.isSelected());
        timer.managedProperty().bind(timer.visibleProperty());
        timer.visibleProperty().bind(timer.textProperty().isNotEmpty());
        var tick = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), e -> {
            if (!cascade.isSelected() || controller.comparing()) return;
            controller.step(clock);
            timer.setText(clock.remaining().isEmpty() ? "" : "Trip in seconds " + clock.remaining());
        }));
        var flow = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.millis(50),
                e -> canvas.pulse(System.nanoTime() / 1e9)));
        tick.setCycleCount(-1);
        flow.setCycleCount(-1);
        sceneProperty().addListener((o, old, scene) -> {
            if (scene == null) {
                tick.pause();
                flow.stop();
            } else {
                tick.play();
                flow.play();
            }
        });
    }

    private void stopClock() {
        clock.reset();
        timer.setText("");
    }

    private Task<List<ContingencyAnalyzer.Impact>> running;

    Dashboard(AppController controller, Stage owner) {
        this.owner = owner;
        this.controller = controller;
        canvas = new GridCanvas(controller.grid(), controller::select);
        canvas.setId("grid");
        canvas.switchTie = controller::switchTie;
        startTimers();
        alarm.getStyleClass().add("danger");alarm.setId("hospital");
        alarm.setMaxWidth(Double.MAX_VALUE);alarm.managedProperty().bind(alarm.visibleProperty());
        results = new ResultsPane(controller);
        fail = button("Fail", "fail", () -> change(true));
        restore = button("Restore", "restore", () -> change(false));
        apply = button("Apply plan", "apply", () -> { if (controller.apply()) results.show(1); });
        compare = button("Preview after", "compare", () -> { controller.compare(); results.show(1); });
        undo = button("↶", "undo", controller::undo);
        redo = button("↷", "redo", controller::redo);
        scan = button("N−1 scan", "scan", this::scan);
        heat.setId("heat");
        heat.setOnAction(e -> render());
        var diagram = new VBox(0, diagramTitle(), canvas, legend());
        diagram.getStyleClass().add("card");
        VBox.setVgrow(canvas, Priority.ALWAYS);
        HBox.setHgrow(diagram, Priority.ALWAYS);
        var controlPane=Kit.scroll(controls());controlPane.setMinWidth(186);controlPane.setMaxWidth(186);
        controlPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        var inspectPane=Kit.scroll(inspector());inspectPane.setMinWidth(180);inspectPane.setMaxWidth(180);
        inspectPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        var middle = new HBox(1,controlPane,diagram,inspectPane);
        VBox.setVgrow(middle, Priority.ALWAYS);
        var content = new VBox(6, metrics(), alarm, middle, results);
        content.setPadding(new Insets(9, 9, 4, 9));
        results.prefHeightProperty().bind(heightProperty().multiply(.19));
        setCenter(content);
        var limits = label("Educational simulation only", "limits");
        limits.setWrapText(true);
        var footer = Kit.row(status,Kit.gap(),limits);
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

    HBox header(Workspace workspace, TextField search) {
        presets.getItems().setAll(Scenario.values());
        presets.setValue(Scenario.G0);
        presets.setId("presets");
        presets.setPrefWidth(162);
        var open = new MenuItem("Open grid…");
        var save = new MenuItem("Save grid…");
        open.setOnAction(e -> { workspace.open("Grid"); json(false); });
        save.setOnAction(e -> json(true));
        var files = new MenuButton("File", null, open, save);
        files.setId("files");
        Button theme = button("◐", "theme", () -> workspace.theme(!dark));
        theme.setTooltip(new Tooltip("Light / dark"));
        var export = new MenuButton("Export");
        export.setId("export");
        for (String type : List.of("PNG", "CSV")) {
            MenuItem choice = new MenuItem(type);
            choice.setOnAction(e -> {
                workspace.open("Grid");
                workspace.applyCss();
                workspace.layout();
                export(type);
            });
            export.getItems().add(choice);
        }
        var h = new HBox(6, Kit.art(-1, 30), label("BLACKOUT", "brand"), workspace.page,
                files, presets, button("Load", "load", () -> {
                    load(presets.getValue());
                    workspace.open("Grid");
                }), search, space(), undo, redo, theme, button("Reset", "reset", () -> {
                    workspace.open("Grid");
                    reset();
                }), button("Help", "help", this::help), export);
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
        gauge.setMaxWidth(Double.MAX_VALUE);
        var meter = new VBox(3, label("Resilience", "caption"), score, gauge);
        meter.getStyleClass().addAll("card", "metric");
        meter.setMinWidth(159);
        row.getChildren().add(meter);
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
        apply.setMaxWidth(Double.MAX_VALUE);
        compare.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(recover, Priority.ALWAYS);
        HBox.setHgrow(apply, Priority.ALWAYS);
        demand.setId("demand");
        demand.setBlockIncrement(1);
        demand.valueProperty().addListener((obs, a, b) -> {
            multiplier.setText(String.format(Locale.ROOT, "Demand    ×%.2f", b.doubleValue() / 100));
            if (!syncing && !demand.isValueChanging()) controller.scale(Math.round(b.doubleValue()) / 100.0);
        });
        demand.valueChangingProperty().addListener((obs, a, moving) -> {
            if (!moving && !syncing) controller.scale(Math.round(demand.getValue()) / 100.0);
        });
        var scanRow = new HBox(12, scan, heat);
        scanRow.setAlignment(Pos.CENTER_LEFT);
        var controls = new VBox(5,label("FAULT INJECTION","caption"),elements,buttons,new Separator(),
                label("RECOVERY ENGINE","caption"),new HBox(5,recover,apply),compare,new Separator(),
                multiplier, demand, scanRow, new Separator(), cascade, motion, timer);
        controls.setPrefWidth(184);controls.setMinWidth(184);controls.setMaxWidth(184);
        controls.getStyleClass().addAll("card","controls");
        return controls;
    }

    private final Label info=label("Node inspector","heading"), rating=label("","detail");
    private final ProgressBar usage=new ProgressBar();
    private VBox inspector(){
        selection.setMinHeight(36);selection.setMaxWidth(156);rating.setWrapText(true);
        var b=Kit.card(label("NODE INSPECTOR","caption"),info,usage,selection,rating,
            switchTie);
        b.setPadding(new Insets(13)); b.setMinWidth(178);b.setPrefWidth(178);b.setMaxWidth(178);
        return b;
    }

    private HBox diagramTitle() {
        var box = new HBox(12, label("Network", "heading"), scenario);
        box.getStyleClass().add("diagram-title");
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private HBox legend() {
        var key = new HBox(7);
        key.getStyleClass().add("legend");
        key.setAlignment(Pos.CENTER);
        String[] names = {"●  Energized", "●  No power", "▲  Overload", "×  Failed", "– –  Open tie", "━━  Proposed"};
        for (int i = 0; i < names.length; i++) {
            var text = label(names[i], "key");
            text.getStyleClass().add("cue" + i);
            key.getChildren().add(text);
        }
        key.getChildren().addAll(Kit.btn("−","zoomOut",()->canvas.zoom(.85)),Kit.btn("+","zoomIn",()->canvas.zoom(1.15)),
            Kit.btn("Fit","fit",()->canvas.zoom(0)));
        return key;
    }

    private void render() {
        var state = controller.current();
        var r = controller.display();
        var k = r.kpis();
        if(lastGrid!=controller.grid()){stopClock();lastGrid=controller.grid();}
        clock.reconcile(state.result());
        if(clock.remaining().isEmpty())timer.setText("");
        var critical=controller.grid().ofType(ConsumerArea.class).stream().filter(a->a.priority()==1 &&
                a.category()==ConsumerCategory.HOSPITAL&&state.result().affected().contains(a.id())).map(ConsumerArea::id).toList();
        alarm.setVisible(!critical.isEmpty());alarm.setText("⚠   P1 hospital offline     "+String.join(", ",critical)+"     ·     Locate  →");
        alarm.setOnAction(e->{if(!critical.isEmpty())controller.select(critical.getFirst());});
        canvas.preview(controller.comparing()&&r==controller.projection()&&!r.recoveryRequested()?state.result():null);
        syncing = true;
        presets.setValue(state.preset());
        if (drawn != controller.grid()) {
            drawn = controller.grid();
            elements.getItems().setAll(drawn.nodes().keySet());
            elements.getItems().addAll(drawn.lines().keySet());
        }
        if (controller.impacts().isEmpty()) heat.setSelected(false);
        heat.setDisable(controller.impacts().isEmpty());
        elements.setValue(state.selected());
        demand.setValue(r.basedOn().demandScale() * 100);
        multiplier.setText(String.format(Locale.ROOT, "Demand    ×%.2f", r.basedOn().demandScale()));
        demand.setDisable(controller.comparing());
        syncing = false;
        fail.setDisable(controller.comparing() || !state.canFail());
        restore.setDisable(controller.comparing() || !state.canRestore());
        apply.setDisable(state.result().plan().isEmpty());
        undo.setDisable(!controller.canUndo());
        redo.setDisable(!controller.canRedo());
        compare.setDisable(!controller.canCompare());
        compare.setText(controller.toggleLabel());
        gauge.setProgress(k.resilience() / 100);
        score.setText(String.format(Locale.ROOT, "%.1f%%", k.resilience()) +
                (!controller.comparing() && !r.plan().isEmpty() ?
                String.format(Locale.ROOT, " → %.1f%%", controller.projection().kpis().resilience()) : ""));
        values[0].setText(k.powered() + " / " + (k.powered() + k.affected()));
        values[1].setText(Integer.toString(k.affected()));
        values[2].setText(formatMw(k.suppliedKw()));
        values[3].setText(formatMw(k.unservedKw()));
        values[4].setText(Integer.toString(k.overloads()));
        for (int i : new int[]{1, 3, 4}) values[i].setStyle((i == 4 ? k.overloads() : k.affected()) == 0 ?
                "" : dark ? "-fx-text-fill: #FFB378" : "-fx-text-fill: #B84608");
        scenario.setText(controller.comparing() ? (r.recoveryRequested() ? "Before switching" : "Projected after switching")
                : heat.isSelected() ? "Heat by weighted loss after recovery" : controller.scenarioName());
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
        info.setText(id==null?"Select an asset":id);
        usage.setVisible(id!=null);
        int cap=id==null?0:drawn.lines().containsKey(id)?drawn.line(id).capacityKw():
                switch(drawn.node(id)){
                    case PowerSource s->s.capacityKw();
                    case Transformer t->t.ratedCapacityKw();
                    case ConsumerArea a->r.basedOn().scaled(a.demandKw());
                };
        int load=id==null?0:r.allocation().load(id);
        if(id!=null && drawn.nodes().get(id) instanceof ConsumerArea && r.energized().contains(id))load=cap;
        usage.setProgress(cap>0?Math.min(1,(double)load/cap):0);
        rating.setText(id==null?"":formatMw(load)+" / "+formatMw(cap)+"\n"+r.feederOf().getOrDefault(id,""));
        canvas.configure(drawn, dark, heat.isSelected() ? controller.impacts() : List.of());
        boolean isTie = id != null && drawn.lines().containsKey(id) && !drawn.line(id).initiallyClosed();
        switchTie.setVisible(isTie);
        switchTie.setDisable(!isTie || controller.comparing() || r.basedOn().failed().contains(id));
        switchTie.setText(id != null && r.basedOn().open().contains(id) ? "Close tie" : "Open tie");
        canvas.show(r,id);
        results.render();
        status.setText(state.message());
    }

    void json(boolean save) {
        var chooser = new FileChooser();
        chooser.setTitle(save ? "Save grid" : "Open grid");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Grid JSON", "*.json"));
        if (save) chooser.setInitialFileName("blackout-grid.json");
        var file = save ? chooser.showSaveDialog(owner) : chooser.showOpenDialog(owner);
        if (file == null) return;
        boolean ok = save ? controller.saveGrid(file.toPath()) : controller.openGrid(file.toPath());
        if (!ok) {
            var alert = new Alert(Alert.AlertType.ERROR, controller.current().message());
            alert.initOwner(owner);
            alert.showAndWait();
        } else if (!save) results.show(0);
    }

    private void scan() {
        if (running != null) return;
        long version = controller.revision();
        var grid = controller.grid();
        var state = controller.current().result().basedOn();
        var job = new Task<List<ContingencyAnalyzer.Impact>>() {
            @Override protected List<ContingencyAnalyzer.Impact> call() {
                return new ContingencyAnalyzer().scan(grid, state);
            }
        };
        running = job;
        scan.setDisable(true);
        status.setText("Scanning single failures…");
        job.setOnSucceeded(e -> {
            running = null;
            scan.setDisable(false);
            if (controller.publishScan(version, job.getValue())) {
                heat.setSelected(!job.getValue().isEmpty());
                render();
                results.show(5);
            } else status.setText("The grid changed. Run N−1 scan again.");
        });
        job.setOnFailed(e -> {
            running = null;
            scan.setDisable(false);
            status.setText("The scan could not finish. Check the loaded grid.");
        });
        Thread.ofPlatform().daemon().name("blackout-scan").start(job);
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

    void load(Scenario s) {
        stopClock();controller.load(s);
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

    private void export(String type) {
        var chooser = new FileChooser();
        String suffix = "." + type.toLowerCase(Locale.ROOT);
        chooser.setInitialFileName("BLACKOUT" + suffix);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(type, "*" + suffix));
        var file = chooser.showSaveDialog(owner);
        if (file == null) return;
        try {
            saveReport(file.toPath(), type);
            status.setText("Saved " + file.getName());
        } catch (IOException | SecurityException ex) {
            Kit.notice(owner, "Export failed", "Choose a writable file and try again.");
        }
    }

    void saveReport(Path file, String type) throws IOException {
        if ("CSV".equals(type)) {
            Files.writeString(file, ReportService.csv(controller.grid(), controller.display()));
            return;
        }
        if (!"PNG".equals(type)) throw new IllegalArgumentException("Choose PNG or CSV");
        var image = canvas.snapshot(null, null);
        int width = (int) image.getWidth(), height = (int) image.getHeight();
        var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = new int[width * height];
        image.getPixelReader().getPixels(0, 0, width, height,
                javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, width);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        ImageIO.write(result, "png", file.toFile());
    }

    private void help() {
        var alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner);
        alert.setHeaderText("Using the teaching simulator");
        alert.setContentText("Choose a scenario and press Load. Select equipment and press F to fail or R to restore. "
                + "Space proposes recovery in priority order. Apply closes the suggested ties. "
                + "Ctrl+Z undoes a change and Ctrl+Y redoes it.\n\n"
                + "Export saves the visible grid as PNG or its area data as CSV (Ctrl+E). "
                + "Live telemetry tracks changes in demand and resilience.\n\nEducational simulation only.");
        alert.showAndWait();
    }

    void shortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if(getScene() == null || scene.getFocusOwner() instanceof TextInputControl)return;
            if (presets.isShowing() || elements.isShowing()) return;
            if (event.isControlDown() && event.getCode() == KeyCode.E) export("CSV");
            else if (event.isControlDown() && event.getCode() == KeyCode.Z) controller.undo();
            else if (event.isControlDown() && event.getCode() == KeyCode.Y) controller.redo();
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
