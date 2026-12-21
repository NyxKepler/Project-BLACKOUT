package et.edu.aau.blackout.application;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Prevent new dependencies on higher layers or JavaFX in the engine. */
class LayerTest {
    @Test void importsRespectLayers() throws Exception {
        var levels = Map.of("model", 0, "network", 1, "algorithms", 2, "simulation", 3,
                "services", 4, "io", 4, "application", 5, "ui", 6);
        var dependency = Pattern.compile("et[.]edu[.]aau[.]blackout[.](\\w+)");
        try (var files = Files.walk(Path.of("src/main/java/et/edu/aau/blackout"))) {
            for (var file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                var layer = file.getParent().getFileName().toString();
                for (String line : Files.readAllLines(file)) {
                    var match = dependency.matcher(line);
                    while (match.find()) {
                        var target = match.group(1);
                        assertTrue(layer.equals(target) || levels.get(layer) > levels.get(target),
                                file + " imports " + target);
                    }
                    if (line.contains("javafx.") && !layer.equals("ui")) {
                        assertTrue(layer.equals("application") && line.contains("javafx.beans."), file + " " + line);
                    }
                }
            }
        }
    }
}
