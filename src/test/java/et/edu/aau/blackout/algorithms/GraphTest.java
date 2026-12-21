package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.simulation.GridSimulator;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static et.edu.aau.blackout.algorithms.DijkstraRouteFinder.UNLIMITED;

class GraphTest {
    static ConsumerArea area(String id, int demand) {
        return new ConsumerArea(id, id, 1, 1, demand, 1, ConsumerCategory.HOSPITAL);
    }
    static PowerSource source(String id, int capacity) { return new PowerSource(id, id, 0, 0, capacity, true); }
    static Transformer transformer(String id, int rating) { return new Transformer(id, id, 0, 0, rating); }
    static PowerLine edge(String a, String b, double km) { return new PowerLine(a + b, a, b, km, 10000, true); }

    @Test void terminalsAndCascades() {
        var grid = new GridBuilder().add(source("S", 500)).add(transformer("A", 500))
                .add(transformer("B", 600)).add(area("C", 600)).add(area("D", 0))
                .add(edge("S", "A", 1)).add(edge("A", "B", 1)).add(edge("B", "C", 1))
                .add(edge("S", "C", 8)).add(edge("C", "D", 1)).build();
        var result = new GridSimulator().analyze(grid, grid.initial());
        assertEquals(Set.of("C"), result.energized());
        assertEquals("B", result.feederOf().get("C"));
        assertEquals(600, result.allocation().load("A"));
        assertEquals(600, result.allocation().load("BC"));
        assertEquals(0, result.allocation().load("SC"));
        assertEquals(2, result.kpis().overloads());
        assertEquals(3, result.allocation().paths().get("C").lengthKm());
        var graph = WorkingGraph.closed(grid, grid.initial());
        var finder = new DijkstraRouteFinder();
        assertTrue(finder.find(graph, "D", UNLIMITED).isEmpty());
        assertThrows(InvalidGridException.class, () -> finder.find(graph, "S", UNLIMITED));
        assertThrows(UnsupportedOperationException.class, () -> result.affected().clear());
    }

    @Test void equalKmUsesSourceThenFullNodeSequence() {
        var grid = new GridBuilder().add(source("S2", 1)).add(source("S1", 1))
                .add(transformer("Y", 1)).add(transformer("X", 1)).add(area("C", 1))
                .add(edge("C", "S2", 2)).add(edge("C", "Y", 1)).add(edge("Y", "S1", 1))
                .add(edge("C", "X", 1.5)).add(edge("X", "S1", .5000000001)).build();
        var result = new GridSimulator().analyze(grid, grid.initial());
        assertEquals(List.of("C", "X", "S1"), result.allocation().paths().get("C").nodeIds());
    }
}
