package et.edu.aau.blackout.simulation;
import et.edu.aau.blackout.io.SampleGridFactory;
import et.edu.aau.blackout.network.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DynamicsTest {
    final PowerGrid g=SampleGridFactory.create();
    final GridSimulator sim=new GridSimulator();
    @Test void manualAndAutomatic(){
        var c=new et.edu.aau.blackout.application.AppController();c.switchTie("TL1");
        assertFalse(c.display().basedOn().open().contains("TL1"));c.switchTie("TL1");
        assertTrue(c.display().basedOn().open().contains("TL1"));c.scale(1.25);
        var d=new Dynamics();for(int n=0;n<3;n++)c.step(d);
        assertTrue(c.display().basedOn().failed().contains("T2"));
    }
    @Test void dayAndTrace(){
        assertEquals(.80,Dynamics.factor(3));assertEquals(1.36,Dynamics.factor(19));
        assertEquals(Dynamics.factor(0),Dynamics.factor(24));
        assertEquals(Set.of("H1","T2-H1","T2"),Dynamics.faultPath(g,g.initial().withFailed("T2"),"H1"));
        assertEquals(Set.of("H1","T2-H1"),Dynamics.faultPath(g,g.initial().withFailed("T2-H1"),"H1"));
    }
    @Test void tripTransferAndSecondTrip(){
        var d=new Dynamics();var base=new GridState(Set.of(),g.initial().open(),1.25);
        var r=sim.analyze(g,base);
        assertSame(base,d.tick(g,r));assertEquals(2,d.remaining().get("T2"));
        d.reconcile(sim.analyze(g,g.initial()));assertTrue(d.remaining().isEmpty());
        d.tick(g,r);assertSame(base,d.tick(g,r));
        var tripped=d.tick(g,r);
        assertEquals(Set.of("T2"),tripped.failed());assertFalse(tripped.open().contains("TL1"));
        var next=sim.analyze(g,tripped);assertEquals(2,next.kpis().overloads());
        assertEquals(14625,next.allocation().load("T3"));assertEquals(14625,next.allocation().load("S2-T3"));
        d.tick(g,next);d.tick(g,next);assertTrue(d.tick(g,next).failed().contains("T3"));
        d.reset();assertTrue(d.remaining().isEmpty());
    }
}
