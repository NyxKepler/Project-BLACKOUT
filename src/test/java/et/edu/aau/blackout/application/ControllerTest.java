package et.edu.aau.blackout.application;

import et.edu.aau.blackout.services.ReportService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ControllerTest {
    @Test void recoveryPreviewAndFreshExport() {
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
        String csv = ReportService.csv(c.grid(), c.display());
        assertEquals(13, csv.lines().count());
        assertTrue(csv.contains("\"H1\",\"Hospital H1\",1,3000,0,3000,Offline"));
        c.restore();
        assertFalse(c.changed());
        String after = ReportService.csv(c.grid(), c.display());
        assertFalse(after.contains("Offline"));
        assertTrue(after.contains("3000,3000,0,Powered"));
        for (var scenario : Scenario.values()) {
            c.load(scenario);
            assertSame(scenario, c.property().get().preset());
            assertEquals(13, ReportService.csv(c.grid(), c.display()).lines().count());
        }
    }
}
