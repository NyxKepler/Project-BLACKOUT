package et.edu.aau.blackout.application;

import et.edu.aau.blackout.simulation.TransformerLoad;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The numerical boundary in the public load contract. */
class ContractTest {
    @Test void exactRatingIsAllowed() {
        var load = new TransformerLoad("T3", 10500, 10500);
        assertEquals(1, load.utilisation());
        assertFalse(load.overloaded());
        assertTrue(new TransformerLoad("T3", 10501, 10500).overloaded());
    }
}
