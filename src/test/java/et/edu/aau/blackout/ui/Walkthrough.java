package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import javafx.application.*;
import javafx.event.Event;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Optional headed UI smoke test. Run with the test classpath and JavaFX controls. */
public final class Walkthrough extends Application {
    private static volatile Throwable failure;

    public static void main(String[] args) {
        launch(args);
        if (failure != null) throw new AssertionError(failure);
    }

    private static void press(Scene scene, KeyCode code) {
        Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected dashboard state");
    }
    private static void capture(Scene scene, String suffix) throws Exception {
        String base = System.getProperty("blackout.capture");
        if (base == null) return;
        var image = scene.snapshot(null);
        int width = (int) image.getWidth(), height = (int) image.getHeight();
        var out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++)
            out.setRGB(x, y, image.getPixelReader().getArgb(x, y));
        ImageIO.write(out, "png", Path.of(base + suffix + ".png").toFile());
    }

    @SuppressWarnings("unchecked")
    @Override public void start(Stage stage) {
        var c = new AppController();
        var dashboard = new Workspace(c, stage);
        var scene = new Scene(dashboard, Integer.getInteger("blackout.width", 1340), Integer.getInteger("blackout.height", 850));
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/blackout.css")).toExternalForm());
        dashboard.shortcuts(scene);
        stage.setScene(scene);
        stage.show();
        Platform.runLater(() -> {
            try {
                capture(scene,"-home");
                ((Button)scene.lookup("#continue")).fire();
                scene.getRoot().applyCss();scene.getRoot().layout();
                check(scene.lookup("#fail").isDisabled());
                var elements = (ComboBox<String>) scene.lookup("#elements");
                var scenarios = (ComboBox<Scenario>) scene.lookup("#presets");
                var grid = (GridCanvas) scene.lookup("#grid");
                String line = grid.hit(200 * grid.getWidth() / 1100, 133.5 * (grid.getHeight() - 46) / 530 + 8);
                check("S1-T1".equals(line));
                elements.setValue(line);
                press(scene, KeyCode.F);
                check(c.affected().size() == 3);
                press(scene, KeyCode.R);
                check(!c.changed());
                capture(scene, "-normal");
                scenarios.setValue(Scenario.G1);
                ((Button) scene.lookup("#load")).fire();
                check(c.affected().getFirst().id().equals("H1"));
                press(scene, KeyCode.SPACE);
                check(c.current().result().plan().size() == 3);
                check(scene.lookup("#hospital").isVisible());
                capture(scene, "-g1");
                var file = Files.createTempFile("blackout-walkthrough", ".txt");
                check(c.export(Optional.of(file)));
                check(Files.readString(file).contains("Close TL3"));
                if (System.getProperty("blackout.capture") != null)
                    Files.copy(file, Path.of(System.getProperty("blackout.capture") + "-G1.txt"), StandardCopyOption.REPLACE_EXISTING);
                Files.delete(file);
                elements.setValue("T2");
                ((Button) scene.lookup("#restore")).fire();
                check(!c.changed());
                ((Button) scene.lookup("#reset")).fire();
                check(c.current().preset() == Scenario.G0);
                scenarios.setValue(Scenario.G5);
                ((Button) scene.lookup("#load")).fire();
                check(c.current().result().kpis().overloads() == 2);
                capture(scene, "-g5");
                var slider = (Slider) scene.lookup("#demand");
                slider.setValue(100);
                check(c.display().kpis().overloads() == 0);
                scenarios.setValue(Scenario.G1);
                ((Button) scene.lookup("#load")).fire();
                ((Button) scene.lookup("#recover")).fire();
                ((Button) scene.lookup("#compare")).fire();
                check(c.display().affected().size() == 1);
                ((Button) scene.lookup("#apply")).fire();
                check(c.display().kpis().suppliedKw() == 20300);
                capture(scene, "-applied");
                ((Button) scene.lookup("#compare")).fire();
                check(c.display().affected().size() == 4);
                ((Button) scene.lookup("#undo")).fire();
                check(c.current().result().affected().size() == 4);
                ((Button) scene.lookup("#redo")).fire();
                check(c.current().result().affected().size() == 1);
                scenarios.setValue(Scenario.G2);
                ((Button) scene.lookup("#load")).fire();
                press(scene, KeyCode.SPACE);
                check(c.advice().getFirst().contains("R4"));
                capture(scene, "-advice");
                scenarios.setValue(Scenario.G0);
                ((Button) scene.lookup("#load")).fire();
                if (System.getProperty("blackout.capture") != null)
                    check(c.saveGrid(Path.of(System.getProperty("blackout.capture") + "-sample.json")));
                ((Button) scene.lookup("#theme")).fire();
                ((Button) scene.lookup("#scan")).fire();
                var timer = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(15));
                Object wait = new Object();
                timer.setOnFinished(e -> Platform.exitNestedEventLoop(wait, false));
                c.property().addListener((o, a, b) -> {
                    if (timer.getStatus() == javafx.animation.Animation.Status.RUNNING && !c.impacts().isEmpty())
                        Platform.runLater(() -> Platform.exitNestedEventLoop(wait, true));
                });
                timer.play();
                check(Boolean.TRUE.equals(Platform.enterNestedEventLoop(wait)));
                timer.stop();
                check(c.impacts().size() == 41);
                capture(scene, "-scan");
                elements.setValue("S1");
                ((Button) scene.lookup("#tab7")).fire();
                capture(scene, "-inspect");
                ((Button) scene.lookup("#tab6")).fire();
                check(!c.events().isEmpty());
                ((Slider)scene.lookup("#hour")).setValue(19);
                check(c.display().basedOn().demandScale()==1.36);
                ((CheckBox)scene.lookup("#cascade")).fire();
                dashboard.open("Training");capture(scene,"-training");
                ((Button)scene.lookup("#mission0")).fire();check(c.mission()==Mission.FIRST);
                c.switchTie("TL1");((Button)scene.lookup("#submit")).fire();check(c.completed().contains(Mission.FIRST));
                c.load(Scenario.G1);c.scale(1.2);dashboard.open("Compare");
                var released=new java.util.concurrent.atomic.AtomicBoolean();
                var waitForPlan=new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.millis(80),ev->{
                    if(scene.lookup("#choice1")!=null&&!released.getAndSet(true))Platform.exitNestedEventLoop(stage,true);
                }));
                waitForPlan.setCycleCount(150);waitForPlan.setOnFinished(ev->Platform.exitNestedEventLoop(stage,false));
                waitForPlan.play();check(Boolean.TRUE.equals(Platform.enterNestedEventLoop(stage)));waitForPlan.stop();
                capture(scene,"-compare");
                ((Button)scene.lookup("#choice1")).fire();check(c.display().affected().contains("H1"));
                dashboard.theme(false);dashboard.open("Builder");var builder=dashboard.builder;
                dashboard.applyCss();dashboard.layout();
                builder.add("Transformer",new javafx.geometry.Point2D(540,155));
                check(builder.draft.nodes().size()==19&&c.grid().nodes().size()==18);
                ((ToggleButton)scene.lookup("#toolTie")).fire();
                builder.pick("S1",null);builder.pick("T5",null);
                check(builder.draft.lines().size()==24);
                ((Button)scene.lookup("#undoDraft")).fire();check(builder.draft.lines().size()==23);
                ((Button)scene.lookup("#redoDraft")).fire();
                ((ToggleButton)scene.lookup("#toolSelect")).fire();builder.pick("T5",null);
                ((Button)scene.lookup("#removeAsset")).fire();check(builder.draft.lines().size()==23);
                ((Button)scene.lookup("#undoDraft")).fire();check(builder.draft.lines().size()==24);
                builder.pick("T5",null);
                capture(scene,"-builder");((Button)scene.lookup("#runDraft")).fire();
                check(c.grid().nodes().size()==19);
                c.load(Scenario.G1);c.recover();c.apply();dashboard.open("Reports");
                var reports=dashboard.reports;capture(scene,"-reports");
                var bytes=reports.capture();check(bytes.length>10000);
                var impacts=new et.edu.aau.blackout.simulation.ContingencyAnalyzer().scan(c.grid(),c.display().basedOn());
                for(String ext:List.of("html","csv")){
                    var report=Reports.render(ext,bytes,c.report(),c.events(),c.display(),impacts);
                    check(report.contains("S1-T1")&&report.contains("20300")==ext.equals("csv"));
                    if(System.getProperty("blackout.capture")!=null)Files.writeString(Path.of(System.getProperty("blackout.capture")+"."+ext),report);
                }
                reports.go(0);check(c.display().kpis().powered()==12);
                reports.go(c.frames().size()-1);check(c.display().kpis().suppliedKw()==20300);
                dashboard.open("Grid");dashboard.grid.mode.setValue("Split");capture(scene,"-split");
                dashboard.grid.mode.setValue("City");dashboard.grid.mode.setValue("Schematic");
                dashboard.open("Presenter");dashboard.presenter.go(1);
                dashboard.presenter.audience(false);dashboard.presenter.mode("Split");dashboard.presenter.mode("City");
                check(dashboard.windows.containsKey("Audience"));
                dashboard.presenter.go(2);capture(scene,"-presenter");dashboard.presenter.go(3);
                check(c.display().kpis().suppliedKw()==20300);
                dashboard.windows.get("Audience").close();dashboard.presenter.audience(false);
                dashboard.watch("History",6);dashboard.watch("Telemetry",0);dashboard.settings();
                check(dashboard.windows.size()==4);c.load(Scenario.G0);
                List.copyOf(dashboard.windows.values()).forEach(Stage::close);
                check(dashboard.windows.isEmpty()&&dashboard.watchers.isEmpty());
                dashboard.open("Grid");dashboard.applyCss();dashboard.layout();
                if(!dashboard.grid.cascade.isSelected())dashboard.grid.cascade.fire();
                c.scale(1.25);
                var timerTest=new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3.6));
                timerTest.setOnFinished(e->Platform.exitNestedEventLoop(timerTest,true));timerTest.play();
                Platform.enterNestedEventLoop(timerTest);
                check(c.display().basedOn().failed().contains("T2"));
                check(!c.display().basedOn().open().contains("TL1"));dashboard.grid.cascade.fire();
                c.load(Scenario.G0);
                capture(scene,"-overview");dashboard.theme(true);capture(scene,"-night");
                System.out.println("PASS: presenter, audience reopen, live pop-outs, split, history, reports, builder and missions");
                System.out.println("PASS: compare, apply, undo/redo, scale, advice, heat, dark, inspector, log");
                System.out.println("PASS: line hit, F, R, scenario load, Space, plan, export, restore, reset, overloads");
            } catch (Throwable ex) {
                failure = ex;
                ex.printStackTrace();
            } finally { Platform.exit(); }
        });
    }
}
