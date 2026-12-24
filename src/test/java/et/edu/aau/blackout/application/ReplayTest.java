package et.edu.aau.blackout.application;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import et.edu.aau.blackout.io.Replay;
import static org.junit.jupiter.api.Assertions.*;
class ReplayTest{
    @Test void replay()throws Exception{
        var f=Files.createTempFile("blackout","json");
        try{
            var a=new AppController();a.load(Scenario.G1);a.recover();a.apply();a.undo();a.switchTie("TL1");
            Replay.write(f,a.frames());var frames=Replay.read(f);
            var b=new AppController();assertEquals(a.frames().size(),frames.size());
            for(int i=0;i<frames.size();i++){
                b.replay(frames.get(i));
                assertEquals(a.frames().get(i).state(),b.display().basedOn());
                assertEquals(i==2,b.display().recoveryRequested());
            }
            assertEquals(1,b.frames().size());
            Files.writeString(f,"{\"version\":3}");assertThrows(RuntimeException.class,()->Replay.read(f));
        }finally{Files.deleteIfExists(f);}
    }
}
