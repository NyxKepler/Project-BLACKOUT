package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import javafx.application.*;
import javafx.event.Event;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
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
    private static void checkSurface(Region region, boolean dark) {
        region.applyCss();
        var fill = (Color)region.getBackground().getFills().getFirst().getFill();
        if (dark ? fill.getBrightness() > .4 : fill.getBrightness() < .8)
            throw new AssertionError("Wrong surface for " + region.getStyleClass() + " " + fill);
    }

    private static void checkMenus(Scene scene, boolean dark) {
        var menu = (MenuButton)scene.lookup("#files");
        menu.show();
        try {
            checkSurface((Region)menu.getItems().getFirst().getParentPopup().getSkin().getNode(), dark);
        } finally {
            menu.hide();
        }
        var combo = (ComboBox<?>)scene.lookup("#presets");
        combo.show();
        try {
            var skin = (javafx.scene.control.skin.ComboBoxListViewSkin<?>)combo.getSkin();
            checkSurface((Region)skin.getPopupContent(), dark);
        } finally {
            combo.hide();
        }
    }

    private static void checkBrand(Scene scene) {
        var mark = (javafx.scene.image.ImageView)scene.lookup("#brandMark");
        var label = scene.lookup(".brand");
        var icon = mark.getImage();
        check(!icon.isError() && icon.getWidth() == 28 && icon.getHeight() == 28);
        check(icon.getPixelReader().getColor(0, 0).getOpacity() == 0);
        check((mark.getEffect() != null) == scene.getRoot().getStyleClass().contains("night"));
        check(Math.abs(mark.getBoundsInParent().getCenterY() - label.getBoundsInParent().getCenterY()) <= 1);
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
                check(dashboard.night && scene.lookup("#schematic") != null);
                check(scene.getRoot().lookupAll(".rail .button").size() == 3);
                checkSurface((Region)scene.lookup(".panel"), true);
                capture(scene,"-home");
                checkBrand(scene);
                ((Button)scene.lookup("#theme")).fire();
                check(!dashboard.night);
                dashboard.applyCss();
                checkSurface((Region)scene.lookup(".panel"), false);
                capture(scene,"-home-light");
                checkBrand(scene);
                ((Button)scene.lookup("#continue")).fire();
                scene.getRoot().applyCss();scene.getRoot().layout();
                check(scene.lookup("#fail").isDisabled());
                checkMenus(scene, false);
                dashboard.theme(true);
                dashboard.applyCss();
                dashboard.layout();
                checkMenus(scene, true);
                capture(scene, "-grid-dark");
                var target = (ComboBox<?>)scene.lookup("#elements");
                check("Select node or line".equals(target.getButtonCell().getText()));
                dashboard.theme(false);
                dashboard.applyCss();
                dashboard.layout();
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
                dashboard.theme(true);
                capture(scene,"-fault-dark");
                dashboard.open("Home");
                capture(scene,"-home-outage");
                dashboard.open("Grid");
                dashboard.theme(false);
                dashboard.applyCss();
                dashboard.layout();
                check(scene.lookup("#hospital").isVisible());
                capture(scene, "-g1");
                var export = (MenuButton) scene.lookup("#export");
                check(export.getItems().stream().map(MenuItem::getText).toList().equals(List.of("PNG", "CSV")));
                var file = Files.createTempFile("blackout", ".csv");
                var png = Files.createTempFile("blackout", ".png");
                try {
                    dashboard.grid.saveReport(file, "CSV");
                    dashboard.grid.saveReport(png, "PNG");
                    check(Files.readString(file).contains("3000,0,3000,Offline"));
                    check(ImageIO.read(png.toFile()).getWidth() > 300);
                    if (System.getProperty("blackout.capture") != null) {
                        Files.copy(png, Path.of(System.getProperty("blackout.capture") + "-grid.png"), StandardCopyOption.REPLACE_EXISTING);
                        Files.copy(file, Path.of(System.getProperty("blackout.capture") + "-areas.csv"), StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally {
                    Files.delete(file);
                    Files.delete(png);
                }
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
                check(c.projection().affected().contains("H2"));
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
                check(scene.lookup("#play") == null && scene.lookup("#mode") == null);
                check(scene.lookup("#navTraining") == null && scene.lookup("#navReports") == null);
                check(scene.lookup("#navLivetelemetry") == null && scene.lookup("#telemetry") == null);
                ((Button) scene.lookup("#navBuilder")).fire();
                var builder=dashboard.builder;
                dashboard.applyCss();dashboard.layout();
                capture(scene, "-builder-dark");
                dashboard.theme(false);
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
                c.load(Scenario.G0);
                dashboard.open("Grid");dashboard.applyCss();dashboard.layout();
                if(!dashboard.grid.cascade.isSelected())dashboard.grid.cascade.fire();
                c.scale(1.25);
                var timerTest=new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3.6));
                timerTest.setOnFinished(e->Platform.exitNestedEventLoop(timerTest,true));timerTest.play();
                Platform.enterNestedEventLoop(timerTest);
                check(c.display().basedOn().failed().contains("T2"));
                check(!c.display().basedOn().open().contains("TL1"));dashboard.grid.cascade.fire();
                c.load(Scenario.G0);
                dashboard.grid.results.show(0);
                capture(scene,"-overview");dashboard.theme(true);capture(scene,"-night");
                System.out.println("PASS: Home schematic, theme switching, PNG and CSV, grid editor and automatic overload trip");
                System.out.println("PASS: preview, apply, undo/redo, scale, heat, dark, inspector, log");
                System.out.println("PASS: line hit, F, R, scenario load, Space, plan, export, restore, reset, overloads");
            } catch (Throwable ex) {
                failure = ex;
                ex.printStackTrace();
            } finally { Platform.exit(); }
        });
    }
}
