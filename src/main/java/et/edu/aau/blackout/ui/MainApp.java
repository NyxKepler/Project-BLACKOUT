package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.AppController;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.*;
import java.util.Objects;

/** Creates a responsive desktop dashboard sized to the current display. */
public final class MainApp extends Application {
    @Override public void start(Stage stage) {
        var bounds = Screen.getPrimary().getVisualBounds();
        var dashboard = new Dashboard(new AppController(), stage);
        var scene = new Scene(dashboard, Math.min(1400, bounds.getWidth() - 24),
                Math.min(940, bounds.getHeight() - 54));
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/blackout.css")).toExternalForm());
        dashboard.shortcuts(scene);
        stage.setTitle("BLACKOUT  /  Grid simulator");
        stage.setMinWidth(Math.min(1040, bounds.getWidth()));
        stage.setMinHeight(Math.min(710, bounds.getHeight()));
        stage.setScene(scene);
        stage.show();
        if (Boolean.getBoolean("blackout.smoke")) javafx.application.Platform.runLater(javafx.application.Platform::exit);
    }
}
