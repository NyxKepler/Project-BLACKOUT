package et.edu.aau.blackout.ui;

import javafx.scene.paint.Color;

/** Okabe–Ito status palette, accompanied by text and shape cues. */
final class Theme {
    private Theme() {}
    static final Color ON = Color.web("#009E73"), OFF = Color.web("#D55E00"),
            OVER = Color.web("#E69F00"), FAILED = Color.web("#6B7280"),
            ROUTE = Color.web("#0072B2"), INK = Color.web("#132B46"),
            MUTED = Color.web("#536A7F"), WIRE = Color.web("#719B9A");
}
