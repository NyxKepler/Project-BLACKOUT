package et.edu.aau.blackout.network;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.io.SampleGridFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DomainTest {
    private final PowerGrid grid = SampleGridFactory.create();
    private final GridState initial = grid.initial();

    private static void invalid(Executable... cases) {
        for (var test : cases) assertThrows(InvalidGridException.class, test);
    }

    private static ConsumerArea area(int demand, int priority) {
        return new ConsumerArea("C", "Area", 0, 0, demand, priority, ConsumerCategory.HOSPITAL);
    }

    @Test void nodeValidation() {
        invalid(() -> new Transformer("", "x", 1, 1, 1),
                () -> new Transformer("T", null, 1, 1, 1),
                () -> new Transformer("T", " ", 0, 0, 1),
                () -> new Transformer("T", "x", Double.NaN, 0, 1),
                () -> new Transformer("T", "x", 0, Double.NEGATIVE_INFINITY, 1),
                () -> new Transformer("T", "x", 1, 1, 0),
                () -> new PowerSource("S", "x", 1, 1, -2, false),
                () -> area(-1, 1), () -> area(1, 0), () -> area(1, 6),
                () -> new ConsumerArea("C", "x", 1, 1, 1, 1, null));
        assertEquals(0, area(0, 1).demandKw());
    }

    @Test void linesAndTopology() {
        var line = grid.line("TL1");
        var node = grid.node("H1");
        invalid(() -> new PowerLine("", "A", "B", 1, 1, true),
                () -> new PowerLine("E", "A", "A", 1, 1, true),
                () -> new PowerLine("E", "A", "B", 0, 1, true),
                () -> new PowerLine("E", "A", "B", Double.NaN, 1, true),
                () -> new PowerLine("E", "A", "B", 1, 0, true),
                () -> new GridBuilder().add(node).add(node),
                () -> new GridBuilder().add(line).add(line),
                () -> new GridBuilder().add((PowerLine) null),
                () -> new GridBuilder().add((GridNode) null),
                () -> new GridBuilder().add(node).add(new PowerLine("H1", "A", "B", 1, 1, true)),
                () -> new GridBuilder().add(line).build(),
                () -> new GridBuilder().add(line).add(node).build(),
                () -> grid.line("T1"), () -> line.other("T1"));
        assertEquals("T3", line.other("H1"));
        assertEquals("H1", line.other("T3"));
        assertThrows(UnsupportedOperationException.class, () -> grid.nodes().clear());
        assertThrows(UnsupportedOperationException.class, () -> grid.lines().clear());
    }

    @Test void sampleDataAndPolymorphism() {
        assertEquals(18, grid.nodes().size());
        assertEquals(23, grid.lines().size());
        assertEquals(7, initial.open().size());
        assertEquals(12, grid.ofType(ConsumerArea.class).size());
        assertEquals(21500, grid.ofType(ConsumerArea.class).stream().mapToInt(ConsumerArea::demandKw).sum());
        for (var node : grid.nodes().values()) {
            assertTrue(node.x() > 0 && node.y() > 0);
            assertFalse(node.name().isBlank());
            assertTrue(node.describe().contains("MW"));
            switch (node) {
                case PowerSource s -> {
                    assertEquals(NodeType.SOURCE, s.getType());
                    assertEquals(20000, s.capacityKw());
                    assertEquals(s.id().equals("S1"), s.primary());
                }
                case ConsumerArea c -> {
                    assertEquals(NodeType.CONSUMER, c.getType());
                    assertEquals(c.category().priority(), c.priority());
                }
                case Transformer t -> {
                    assertEquals(NodeType.TRANSFORMER, t.getType());
                    assertTrue(t.ratedCapacityKw() >= 6000);
                }
            }
        }
        assertEquals("9.38 MW", Units.formatMw(9380));
        assertEquals("0.001 MW", Units.formatMw(1));
        assertEquals("6.0 MW", Units.formatMw(6000));
        for (var line : grid.lines().values()) {
            assertTrue(line.capacityKw() >= (line.id().startsWith("S") ? 12000 : 6000));
            assertTrue(line.lengthKm() >= .5 && line.lengthKm() <= 4);
        }
    }

    @Test void independentFlagsAndDefensiveCopies() {
        var state = initial.withFailed("TL1").withFailed("T2");
        assertEquals(Set.of("T2", "TL1"), state.failed());
        assertEquals(initial.open(), state.open());
        assertEquals(state, state.withFailed("T2"));
        assertEquals(initial, state.withRestored("T2").withRestored("TL1"));
        assertEquals(initial, initial.withClosed("TL1").withOpen("TL1"));
        assertEquals(101, new GridState(Set.of(), Set.of(), 1.01).scaled(100));
        assertEquals(2, new GridState(Set.of(), Set.of(), 1.5).scaled(1));
        var input = new HashSet<String>();
        var copy = new GridState(input, input, 1);
        input.add("T1");
        assertTrue(copy.open().isEmpty() && copy.failed().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> state.failed().clear());
        assertThrows(UnsupportedOperationException.class, () -> state.open().clear());
        invalid(() -> initial.withRestored("H1"), () -> state.withClosed("TL1"),
                () -> initial.withFailed(" "), () -> new GridState(null, Set.of(), 1),
                () -> new GridState(Set.of(), Set.of(), Double.POSITIVE_INFINITY),
                () -> new GridState(Set.of(), Set.of(), 0),
                () -> grid.validate(initial.withFailed("missing")),
                () -> grid.validate(initial.withOpen("T1")));
    }

    @Test void graphViewsExcludeDamagedEndpointsAndFailedLines() {
        var closed = WorkingGraph.closed(grid, initial);
        assertSame(grid, closed.grid());
        assertSame(initial, closed.state());
        assertEquals(1, closed.adjacent("H1").size());
        assertEquals(2, WorkingGraph.full(grid, initial).adjacent("H1").size());
        var failed = initial.withFailed("T2").withFailed("TL1");
        var full = WorkingGraph.full(grid, failed);
        assertFalse(full.contains("T2"));
        assertTrue(full.adjacent("T2").isEmpty());
        assertTrue(full.adjacent("H1").isEmpty());
        assertFalse(full.adjacent("T3").contains(grid.line("TL1")));
        assertThrows(UnsupportedOperationException.class, () -> full.adjacent("T3").clear());
        assertTrue(WorkingGraph.closed(grid, initial.withFailed("T2-H1")).adjacent("H1").isEmpty());
    }
}
