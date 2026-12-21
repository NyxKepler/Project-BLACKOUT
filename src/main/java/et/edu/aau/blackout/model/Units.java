package et.edu.aau.blackout.model;

import java.util.Locale;

/** Shared formatting for whole-kW values. */
public final class Units {
    private Units() {}
    public static String formatMw(int kw) {
        return String.format(Locale.ROOT, "%.3f", kw / 1000.0).replaceFirst("0{1,2}$", "") + " MW";
    }
}
