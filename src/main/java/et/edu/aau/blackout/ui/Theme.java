package et.edu.aau.blackout.ui;

import javafx.scene.paint.Color;

/** Drawing colors for the JavaFX canvas, which does not inherit CSS text colors. */
record Theme(Color field, Color dots, Color node, Color border, Color text, Color muted,
             Color supply, Color wire, Color tie, Color fault, Color overload, Color selection) {
    static final Theme DARK = new Theme(
            Color.web("#1d2630"), Color.web("#354351"), Color.web("#2b3744"), Color.web("#566677"),
            Color.web("#f0f4f8"), Color.web("#bac8d5"), Color.web("#91cabc"), Color.web("#78aa9f"),
            Color.web("#8595a8"), Color.web("#f19a94"), Color.web("#ebbe7d"), Color.web("#9cbfe8"));
    static final Theme LIGHT = new Theme(
            Color.web("#fafbfd"), Color.web("#dce4ec"), Color.WHITE, Color.web("#bdcbd7"),
            Color.web("#1c2b3b"), Color.web("#526477"), Color.web("#176758"), Color.web("#498376"),
            Color.web("#8092a6"), Color.web("#b73e40"), Color.web("#935b0f"), Color.web("#3168a4"));
}
