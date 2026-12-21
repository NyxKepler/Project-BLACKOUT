package et.edu.aau.blackout.io;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import static et.edu.aau.blackout.model.ConsumerCategory.*;

/** Section 6 fixture. Coordinates use an 1100 by 620 logical canvas. */
public final class SampleGridFactory {
    private SampleGridFactory() {}

    public static PowerGrid create() {
        var b = new GridBuilder();
        b.add(new PowerSource("S1", "West station", 265, 72, 20000, true));
        b.add(new PowerSource("S2", "East station", 835, 72, 20000, false));
        int[] positions = {135, 450, 765, 1000};
        int[] ratings = {8000, 8000, 10500, 6000};
        for (int i = 0; i < 4; i++) {
            String id = "T" + (i + 1);
            String source = i < 2 ? "S1" : "S2";
            b.add(new Transformer(id, "Transformer " + (i + 1), positions[i], 251, ratings[i]));
            b.add(new PowerLine(source + "-" + id, source, id, 1 + i * .25, 12000, true));
        }
        area(b, "R1",  RESIDENTIAL, 2000, "T1", 0);
        area(b, "SC1", SCHOOL,      1500, "T1", 1);
        area(b, "H2",  HOSPITAL,    2500, "T1", 2);
        area(b, "H1",  HOSPITAL,    3000, "T2", 3);
        area(b, "W1",  WATER_PUMP,  1500, "T2", 4);
        area(b, "R3",  RESIDENTIAL, 1000, "T2", 5);
        area(b, "R4",  RESIDENTIAL, 1200, "T2", 6);
        area(b, "W2",  WATER_PUMP,  1500, "T3", 7);
        area(b, "SC2", SCHOOL,      1000, "T3", 8);
        area(b, "I1",  INDUSTRIAL,  2500, "T3", 9);
        area(b, "R2",  RESIDENTIAL, 1800, "T4", 10);
        area(b, "I2",  INDUSTRIAL,  2000, "T4", 11);
        String[] consumers = {"H1", "W1", "R3", "R4", "H2", "R2", "SC1"};
        String[] feeders = {"T3", "T3", "T3", "T3", "T2", "T3", "T4"};
        double[] km = {2.5, 2, 1.8, 1.5, 2, 1.6, 4};
        for (int i = 0; i < consumers.length; i++) {
            b.add(new PowerLine("TL" + (i + 1), consumers[i], feeders[i], km[i], 6000, false));
        }
        return b.build();
    }

    private static void area(GridBuilder b, String id, ConsumerCategory category, int kw, String feeder, int index) {
        String label = switch (category) {
            case HOSPITAL -> "Hospital";
            case SCHOOL -> "School";
            case INDUSTRIAL -> "Industry";
            case WATER_PUMP -> "Water pump";
            case RESIDENTIAL -> "Residential";
        };
        b.add(new ConsumerArea(id, label + " " + id, 55 + index * 90, 490, kw, category.priority(), category));
        b.add(new PowerLine(feeder + "-" + id, feeder, id, .5 + index % 4 * .2, 6000, true));
    }
}
