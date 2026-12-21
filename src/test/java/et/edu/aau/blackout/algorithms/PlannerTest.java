package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.simulation.GridSimulator;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static et.edu.aau.blackout.algorithms.GraphTest.*;

class PlannerTest {
    private final GridSimulator simulator = new GridSimulator();
    private static PowerLine tie(String a, String b, double km) {
        return new PowerLine(a + b, a, b, km, 10000, false);
    }

    @Test void exactSourceCapacityAndDeterministicIdBreakTies() {
        var g = new GridBuilder().add(source("S", 4)).add(area("B", 4)).add(area("A", 4))
                .add(tie("A", "S", 1)).add(tie("B", "S", 1)).build();
        var r = simulator.recover(g, g.initial());
        assertEquals("A", r.plan().getFirst().consumerId());
        assertEquals(Reason.SOURCE_CAPACITY, r.unrestorable().getFirst().reason());
        assertTrue(r.unrestorable().getFirst().detail().contains("S has 0.0 MW spare"));
        assertEquals(Reason.NODE_FAILED, simulator.recover(g, g.initial().withFailed("A"))
                .unrestorable().getFirst().reason());
    }

    @Test void longerFeasibleRouteAndLineFilter() {
        var g = new GridBuilder().add(source("S", 10)).add(area("C", 4)).add(transformer("A", 3))
                .add(transformer("B", 4)).add(edge("S", "A", 1)).add(edge("S", "B", 3))
                .add(tie("C", "A", 1)).add(tie("C", "B", 2)).build();
        var r = simulator.recover(g, g.initial());
        assertEquals(List.of("C", "B", "S"), r.plan().getFirst().nodeIds());
        assertEquals(5, r.plan().getFirst().lengthKm());
        var filter = new RouteConstraint() {
            public boolean canTraverse(GridNode n) { return true; }
            public boolean canUse(PowerLine line) { return !line.id().equals("CA"); }
            public boolean canTerminateAt(PowerSource s) { return true; }
        };
        var finder = new DijkstraRouteFinder();
        assertEquals(5, finder.find(WorkingGraph.full(g, g.initial()), "C", filter).orElseThrow().lengthKm());
        assertTrue(finder.find(WorkingGraph.full(g, g.initial().withFailed("C")), "C", filter).isEmpty());
    }

    @Test void connectingSharedTieCannotRerouteExistingService() {
        var g = new GridBuilder().add(source("S", 100)).add(area("C", 1)).add(area("D", 1))
                .add(transformer("T", 10)).add(edge("C", "S", 8)).add(edge("C", "T", 1))
                .add(edge("D", "T", 1)).add(tie("T", "S", 1)).build();
        var r = simulator.recover(g, g.initial());
        assertEquals(Set.of("C"), r.energized());
        assertTrue(r.plan().isEmpty());
        assertEquals(Reason.ALLOCATION_CONFLICT, r.unrestorable().getFirst().reason());
        assertTrue(r.unrestorable().getFirst().detail().contains("reroute C"));
    }
}
