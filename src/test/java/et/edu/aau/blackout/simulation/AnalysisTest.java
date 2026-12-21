package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.io.SampleGridFactory;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import java.util.*;
import java.util.stream.*;
import static org.junit.jupiter.api.Assertions.*;

class AnalysisTest {
    static final PowerGrid GRID = SampleGridFactory.create();
    static final GridSimulator SIM = new GridSimulator();

    static Properties fixture(int index) throws Exception {
        var values = new Properties();
        try (var input = AnalysisTest.class.getResourceAsStream("/golden/G" + index + ".properties")) {
            values.load(Objects.requireNonNull(input));
        }
        return values;
    }

    static GridState state(Properties p) {
        var faults = p.getProperty("failed");
        return new GridState(faults.equals("-") ? Set.of() : Set.of(faults.split(" ")),
                GRID.initial().open(), Double.parseDouble(p.getProperty("scale")));
    }

    static String join(Collection<String> items) {
        return items.isEmpty() ? "-" : String.join(" ", items);
    }

    static String loads(AnalysisResult result) {
        return Stream.concat(result.loads().stream().map(TransformerLoad::loadKw),
                result.sourceLoads().stream().map(SourceLoad::loadKw))
                .map(Object::toString).collect(Collectors.joining(" "));
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6})
    void goldenAnalysis(int index) throws Exception {
        var expected = fixture(index);
        var result = SIM.analyze(GRID, state(expected));
        assertEquals(expected.getProperty("affected"), join(result.affected()));
        assertEquals(expected.getProperty("loads"), loads(result));
        assertEquals(index == 5 ? 2 : 0, result.kpis().overloads());
        assertEquals(index == 5 ? 30100 : 21500, result.kpis().suppliedKw() + result.kpis().unservedKw());
        assertFalse(result.recoveryRequested());
        assertTrue(result.plan().isEmpty());
        assertEquals(result, SIM.analyze(GRID, result.basedOn()));
        if (index == 0) {
            assertEquals(.8375, result.loads().get(1).utilisation(), 1e-8);
            assertEquals(100, result.kpis().resilience());
            assertEquals(.635, result.sourceLoads().getFirst().utilisation(), 1e-8);
        }
    }

    // Independent hand-entered dependency groups and kW for each radial branch.
    static Stream<Arguments> singleFaults() {
        var cases = Stream.<Arguments>builder();
        String[] groups = {"H2 SC1 R1", "H1 W1 R3 R4", "W2 SC2 I1", "I2 R2"};
        int[][] demands = {{2500, 1500, 2000}, {3000, 1500, 1000, 1200}, {1500, 1000, 2500}, {2000, 1800}};
        int[] normal = {6000, 6700, 5000, 3800};
        cases.add(Arguments.of("S1", groups[0] + " " + groups[1], new int[]{0, 0, 5000, 3800}));
        cases.add(Arguments.of("S2", groups[2] + " " + groups[3], new int[]{6000, 6700, 0, 0}));
        for (int i = 0; i < 4; i++) {
            String t = "T" + (i + 1);
            int[] lost = normal.clone();
            lost[i] = 0;
            cases.add(Arguments.of(t, groups[i], lost));
            cases.add(Arguments.of((i < 2 ? "S1-" : "S2-") + t, groups[i], lost));
            String[] ids = groups[i].split(" ");
            for (int j = 0; j < ids.length; j++) {
                int[] partial = normal.clone();
                partial[i] -= demands[i][j];
                cases.add(Arguments.of(ids[j], ids[j], partial));
                cases.add(Arguments.of(t + "-" + ids[j], ids[j], partial));
            }
        }
        for (int i = 1; i <= 7; i++) cases.add(Arguments.of("TL" + i, "", normal));
        return cases.build();
    }

    @ParameterizedTest @MethodSource("singleFaults")
    void singleFault(String fault, String lost, int[] kw) {
        var result = SIM.analyze(GRID, GRID.initial().withFailed(fault));
        assertEquals(lost.isEmpty() ? Set.of() : Set.of(lost.split(" ")), result.affected());
        assertEquals(12 - result.affected().size(), result.energized().size());
        assertArrayEquals(kw, result.loads().stream().mapToInt(TransformerLoad::loadKw).toArray());
        assertEquals(kw[0] + kw[1], result.sourceLoads().getFirst().loadKw());
        assertEquals(kw[2] + kw[3], result.sourceLoads().getLast().loadKw());
    }

    @Test void noConsumers() {
        var empty = new GridBuilder().build();
        assertEquals(100, SIM.analyze(empty, empty.initial()).kpis().resilience());
    }
}
