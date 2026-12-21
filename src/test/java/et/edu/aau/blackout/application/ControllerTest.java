package et.edu.aau.blackout.application;

import et.edu.aau.blackout.services.ReportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ControllerTest {
    @Test void recoveryPreviewAndFreshExport(@TempDir Path temp) throws Exception {
        var c = new AppController();
        assertFalse(c.changed());
        assertFalse(c.current().canFail());
        c.fail();
        c.select("T2");
        c.restore();
        assertTrue(c.current().message().contains("already healthy"));
        c.fail();
        c.fail();
        assertTrue(c.current().message().contains("already failed"));
        assertTrue(c.changed());
        var before = c.current().result().basedOn();
        assertEquals("H1", c.affected().getFirst().id());
        c.recover();
        assertEquals(before, c.current().result().basedOn());
        assertTrue(c.effect(c.current().result().plan().getLast()).contains("10.5 MW / 10.5 MW"));
        var file = temp.resolve("power.txt");
        assertTrue(c.export(Optional.of(file)));
        String text = Files.readString(file);
        for (String part : List.of("1. Close TL1", "3. Close TL3", "Projected T3   10.5 MW / 10.5 MW", "H1 → T3 → S2", "TRANSFORMER_CAPACITY",
                ReportService.LIMITS, ReportService.GREEDY, "T3 has 1.0 MW spare")) assertTrue(text.contains(part), part);
        c.restore();
        assertFalse(c.changed());
        assertTrue(c.export(Optional.of(file)));
        assertFalse(Files.readString(file).contains("Close TL1"));
        assertTrue(Files.readString(file).contains("21.5 MW"));
        assertFalse(c.export(Optional.empty()));
        assertFalse(c.export(Optional.of(temp)));
        assertTrue(c.current().message().contains("writable file"));
        c.load(Scenario.G6);
        c.recover();
        assertTrue(c.report().contains("No feasible switching steps"));
        c.load(Scenario.G0);
        c.recover();
        assertTrue(c.report().contains("UNRESTORABLE"));
        for (var scenario : Scenario.values()) {
            c.load(scenario);
            assertSame(scenario, c.property().get().preset());
            assertTrue(c.report().contains(scenario.toString()));
        }
    }
}
