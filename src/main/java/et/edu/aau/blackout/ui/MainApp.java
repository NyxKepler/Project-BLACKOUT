package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.io.SampleGridFactory;
import javafx.application.*;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

/** First vertical slice rendering every sample ID at its data coordinates. */
public final class MainApp extends Application {
    @Override public void start(Stage stage) {
        var pane = new Pane();
        var grid = SampleGridFactory.create();
        for (var node : grid.nodes().values()) {
            var label = new Label(node.id());
            label.relocate(node.x(), node.y());
            pane.getChildren().add(label);
        }
        pane.getChildren().add(new Label("Teaching simulator, not for real grid operation."));
        stage.setTitle("BLACKOUT");
        stage.setScene(new Scene(pane, 1100, 620));
        stage.show();
        if (Boolean.getBoolean("blackout.smoke")) {
            if (pane.getChildren().size() != 19 || !stage.isShowing()) throw new AssertionError();
            System.out.println("PASS: sample window and 18 labels");
            Platform.runLater(Platform::exit);
        }
    }
}
