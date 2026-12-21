package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.io.SampleGridFactory;
import et.edu.aau.blackout.network.GridState;
import et.edu.aau.blackout.simulation.GridSimulator;
import javafx.application.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/** Interactive analysis slice. */
public final class MainApp extends Application {
    private final GridSimulator simulator = new GridSimulator();
    private final et.edu.aau.blackout.network.PowerGrid grid = SampleGridFactory.create();
    private GridState state = grid.initial();
    private final Button fail = new Button("Fail"), restore = new Button("Restore");
    private final Label status = new Label();
    private String selected;
    private GridCanvas canvas;

    private void draw(String id) {
        selected = id;
        var result = simulator.analyze(grid, state);
        canvas.show(result, id);
        fail.setDisable(id == null || state.failed().contains(id));
        restore.setDisable(id == null || !state.failed().contains(id));
        status.setText((id == null ? "Select an element" : id) + "     Affected " + result.affected());
    }

    @Override public void start(Stage stage) {
        canvas = new GridCanvas(grid, this::draw);
        fail.setOnAction(e -> { state = state.withFailed(selected); draw(selected); });
        restore.setOnAction(e -> { state = state.withRestored(selected); draw(selected); });
        var root = new BorderPane(canvas);
        root.setTop(new ToolBar(fail, restore, status));
        root.setBottom(new Label("Green · Energized    Red · No power    Orange · Overload    × Failed    – – Open tie     |     Teaching simulator, not for real grid operation."));
        stage.setTitle("BLACKOUT");
        stage.setScene(new Scene(root, 1100, 675));
        draw(null);
        stage.show();
        if (Boolean.getBoolean("blackout.smoke")) {
            draw(canvas.hit(450 * canvas.getWidth() / 1100, 251 * canvas.getHeight() / 620));
            fail.fire();
            if (!status.getText().contains("[H1, R3, R4, W1]")) throw new AssertionError(status.getText());
            restore.fire();
            if (!state.equals(grid.initial())) throw new AssertionError();
            draw(canvas.hit(200 * canvas.getWidth() / 1100, 161.5 * canvas.getHeight() / 620));
            if (!"S1-T1".equals(selected)) throw new AssertionError(selected);
            System.out.println("PASS: hit-testing, fail, redraw and restore");
            Platform.runLater(Platform::exit);
        }
    }
}
