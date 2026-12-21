package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.simulation.GridSimulator;
import org.junit.jupiter.api.Test;
import static et.edu.aau.blackout.algorithms.GraphTest.*;
import static org.junit.jupiter.api.Assertions.*;

class LineTest {
    @Test void enforceLineSpareAfterEarlierReservations() {
        var g = new GridBuilder().add(source("S", 20)).add(transformer("T", 20))
                .add(area("C", 5)).add(area("D", 4))
                .add(new PowerLine("trunk", "S", "T", 1, 8, true))
                .add(new PowerLine("L1", "C", "T", 1, 5, false))
                .add(new PowerLine("L2", "D", "T", 1, 5, false)).build();
        var sim = new GridSimulator();
        var r = sim.recover(g, g.initial());
        assertEquals("C", r.plan().getFirst().consumerId());
        assertEquals(Reason.LINE_CAPACITY, r.unrestorable().getFirst().reason());
        assertEquals("trunk", r.unrestorable().getFirst().blocker());
        assertEquals(1, sim.analyze(g, g.initial().withClosed("L1").withClosed("L2")).kpis().overloads());
    }
}
