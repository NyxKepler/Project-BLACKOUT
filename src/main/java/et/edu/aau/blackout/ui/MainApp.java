package et.edu.aau.blackout.ui;

import javafx.application.*;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;

/** JavaFX application root. */
public final class MainApp extends Application {
    @Override public void start(Stage stage) {
        stage.setTitle("BLACKOUT");
        stage.setScene(new Scene(new Label("Teaching simulator, not for real grid operation."), 740, 450));
        stage.show();
        if (Boolean.getBoolean("blackout.smoke")) Platform.runLater(Platform::exit);
    }
}
