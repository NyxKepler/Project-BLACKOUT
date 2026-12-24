package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.algorithms.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static et.edu.aau.blackout.simulation.AnalysisTest.*;

class RecoveryTest {
    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6})
    void goldenRecovery(int index) throws Exception {
        var expected = fixture(index);
        var before = state(expected);
        var r = SIM.recover(GRID, before);
        assertEquals(before, r.basedOn());
        assertTrue(r.recoveryRequested());
        assertEquals(expected.getProperty("plan"), join(r.plan().stream()
                .map(p -> p.consumerId() + ":" + String.join(",", p.switchesToClose())).toList()));
        assertEquals(expected.getProperty("blocked"), join(r.unrestorable().stream()
                .map(u -> u.consumerId() + ":" + u.reason()).toList()));
        var after = project(r);
        assertEquals(expected.getProperty("projected"), loads(after));
        assertEquals(index == 5 ? 2 : 0, after.kpis().overloads());
        if (index == 1) {
            assertEquals(1, after.loads().get(2).utilisation());
            assertEquals("T3 has 1.0 MW spare, needs 1.2 MW.", r.unrestorable().getFirst().detail());
        }
        assertThrows(UnsupportedOperationException.class, () -> r.plan().clear());
    }

    private AnalysisResult project(AnalysisResult r) {
        var trial = r.basedOn();
        for (var route : r.plan()) {
            assertTrue(Collections.disjoint(trial.failed(), route.nodeIds()));
            assertTrue(Collections.disjoint(trial.failed(), route.lineIds()));
            for (var line : route.switchesToClose()) trial = trial.withClosed(line);
        }
        var result = SIM.analyze(GRID, trial);
        for (var route : r.plan()) {
            assertEquals(route.lineIds(), result.allocation().paths().get(route.consumerId()).lineIds());
        }
        assertEquals(r.energized().size() + r.plan().size(), result.energized().size());
        return result;
    }

    @Test void seededFaultsAndInsertionOrder() {
        long seed = 20261221L;
        System.out.println("Recovery seed = " + seed);
        var rng = new Random(seed);
        var ids = new ArrayList<>(GRID.nodes().keySet());
        ids.addAll(GRID.lines().keySet());
        var builder = new GridBuilder();
        var shuffled = new ArrayList<>(ids);
        Collections.shuffle(shuffled, rng);
        for (var id : shuffled) {
            if (GRID.nodes().containsKey(id)) builder.add(GRID.node(id));
            else builder.add(GRID.line(id));
        }
        var other = builder.build();
        for (int i = 0; i < 1000; i++) {
            var state = GRID.initial();
            int count = 1 + rng.nextInt(10);
            for (int j = 0; j < count; j++) state = state.withFailed(ids.get(rng.nextInt(ids.size())));
            var r = SIM.recover(GRID, state);
            assertEquals(r, SIM.recover(other, state));
            assertEquals(r, SIM.recover(GRID, state));
            var all = new TreeSet<>(r.energized());
            all.addAll(r.affected());
            assertEquals(12, all.size());
            assertTrue(Collections.disjoint(r.affected(), r.energized()));
            assertEquals(r.affected().size(), r.plan().size() + r.unrestorable().size());
            assertEquals(0, project(r).kpis().overloads());
        }
    }
}
