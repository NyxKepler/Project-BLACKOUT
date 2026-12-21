package et.edu.aau.blackout.application;

import et.edu.aau.blackout.io.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.simulation.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class EnhancedTest {
    private final AppController c = new AppController();

    @Test void compareApplyAndTimeTravel() {
        c.undo();
        c.redo();
        c.compare();
        assertFalse(c.apply());
        c.load(Scenario.G1);
        c.recover();
        var plan = c.current().result();
        assertEquals(List.of("TL1", "TL2", "TL3"), new ApplyPlanCommand(plan).switches());
        assertTrue(c.canCompare());
        assertEquals("Preview after", c.toggleLabel());
        c.compare();
        assertTrue(c.comparing());
        assertEquals("Show current", c.toggleLabel());
        assertEquals(Set.of("R4"), c.display().affected());
        assertEquals(4, c.current().result().affected().size());
        assertTrue(c.apply(plan));
        var applied = c.current().result().basedOn();
        assertEquals(Set.of("T2"), applied.failed());
        assertEquals(4, applied.open().size());
        assertEquals(10500, c.display().allocation().load("T3"));
        assertFalse(c.apply(plan));
        assertTrue(c.current().message().contains("already applied"));
        assertEquals("Show before", c.toggleLabel());
        c.compare();
        assertSame(plan, c.display());
        c.compare();
        assertTrue(c.canUndo());
        c.undo();
        assertTrue(c.canRedo());
        assertEquals(plan.basedOn(), c.display().basedOn());
        c.redo();
        assertEquals(applied, c.display().basedOn());
        assertTrue(c.events().stream().anyMatch(s -> s.contains("Closed TL1")));
        assertThrows(UnsupportedOperationException.class, () -> c.events().clear());
    }

    @Test void scalingInvalidatesAPlan() {
        c.load(Scenario.G1);
        c.recover();
        var plan = c.current().result();
        c.scale(1);
        assertSame(plan, c.current().result());
        c.scale(1.4);
        assertFalse(c.apply(plan));
        assertTrue(c.current().message().contains("changed"));
        assertThrows(InvalidGridException.class, () -> new ApplyPlanCommand(plan).apply(c.display().basedOn()));
        assertEquals(8400, c.display().allocation().load("T1"));
        assertEquals(1.4, c.display().basedOn().demandScale());
        c.undo();
        c.scale(.8);
        assertFalse(c.canRedo());
        assertThrows(InvalidGridException.class, () -> c.scale(1.51));
        assertEquals(4800, c.display().allocation().load("T1"));
    }

    @Test void independentScanAndWeightedResilience() {
        var initial = c.display();
        long version = c.revision();
        var list = new ContingencyAnalyzer().scan(c.grid(), initial.basedOn());
        assertEquals(41, list.size());
        var t2 = list.stream().filter(i -> i.id().equals("T2")).findFirst().orElseThrow();
        assertEquals(6700, t2.lostKw());
        assertEquals(1200, t2.residualKw());
        assertEquals(1200, t2.weightedKw());
        assertEquals(100.0 * (62000 - 1200) / 62000, t2.after(), 1e-8);
        assertTrue(t2.after() > t2.before());
        assertTrue(t2.critical().isEmpty());
        for (int i = 1; i < list.size(); i++) assertTrue(list.get(i - 1).weightedKw() >= list.get(i).weightedKw());
        assertTrue(c.publishScan(version, list));
        assertEquals(list, c.impacts());
        assertSame(initial, c.display());
        c.load(Scenario.G3);
        assertFalse(c.publishScan(version, list));
        assertTrue(c.impacts().isEmpty());
        assertEquals(40, new ContingencyAnalyzer().scan(c.grid(), c.display().basedOn()).size());
    }

    @Test void adviceIsOptionalAndDoesNotMutate() {
        c.load(Scenario.G2);
        c.recover();
        assertEquals(1, c.advice().size());
        assertTrue(c.advice().getFirst().contains("R4"));
        assertTrue(c.report().contains("free 1.2 MW for H2"));
        assertTrue(c.current().result().energized().contains("R4"));
        c.load(Scenario.G1);
        c.recover();
        assertTrue(c.advice().isEmpty());
    }

    @Test void persistenceIsAtomic(@TempDir Path temp) throws Exception {
        var file = temp.resolve("grid.json");
        c.load(Scenario.G1);
        c.recover();
        c.apply();
        c.scale(.9);
        var before = c.display();
        assertTrue(c.saveGrid(file));
        var data = Files.readString(file);
        c.load(Scenario.G0);
        assertTrue(c.openGrid(file));
        assertEquals("Imported grid", c.scenarioName());
        assertTrue(c.changed());
        assertEquals(before.basedOn(), c.display().basedOn());
        assertEquals(before.allocation(), c.display().allocation());
        assertEquals(data, new GridJson().encode(c.grid(), c.display().basedOn()));
        var imported = c.display();
        assertFalse(c.saveGrid(temp));
        assertFalse(c.openGrid(temp.resolve("missing")));
        for (String bad : List.of("[]", "{bad}", "{}", data.replace("T2", "S1"),
                data.replace("0.9", "2.0"), data.replace("initiallyClosed", "unknown"),
                data.replace("\"version\": 1", "\"version\": 99"))) {
            Files.writeString(file, bad);
            assertFalse(c.openGrid(file), bad.substring(0, Math.min(60, bad.length())));
            assertSame(imported, c.display());
        }
        c.undo();
        assertTrue(c.scenarioName().startsWith("G0"));
        c.redo();
        assertEquals("Imported grid", c.scenarioName());
    }
}
