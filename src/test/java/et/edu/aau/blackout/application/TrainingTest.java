package et.edu.aau.blackout.application;
import et.edu.aau.blackout.simulation.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class TrainingTest {
    @Test void outcomes(){
        var c=new AppController();c.load(Scenario.G1);c.scale(1.2);
        var list=new Strategies().compare(c.grid(),c.display());
        assertEquals(3600,list.getFirst().restored());assertEquals(1,list.getFirst().hospitals());
        var max=list.get(1);assertEquals(4440,max.restored());assertEquals(0,max.hospitals());
        assertEquals(3,max.ties().size());assertEquals(0,list.getLast().result().kpis().overloads());
        assertTrue(c.implement(max));assertFalse(c.implement(max));assertTrue(c.display().affected().contains("H1"));
    }
    @Test void allMissions(){
        var c=new AppController();
        for(var m:Mission.values()){
            c.begin(m);assertEquals(m,c.mission());assertFalse(c.submit());
            c.switchTie("TL1");
            if(m==Mission.TWO||m==Mission.CARE||m==Mission.BEAT)c.switchTie("TL2");
            if(m==Mission.BEAT)c.switchTie("TL3");
            assertTrue(c.submit(),m.name());
        }
        assertEquals(6,c.completed().size());
        c.begin(Mission.FIRST);c.switchTie("TL1");c.switchTie("TL1");c.switchTie("TL1");
        assertFalse(c.submit());c.restore();c.scale(1.23);assertNull(c.mission());
    }
}
