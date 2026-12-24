package et.edu.aau.blackout.network;
import et.edu.aau.blackout.io.*;
import et.edu.aau.blackout.model.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EditorTest {
    @Test void dragWireRenameAndDelete()throws Exception{
        var g=SampleGridFactory.create();
        var x=new Transformer("X","Extra",120,180,4000);
        var added=Editor.edit(g,null,x,null);
        assertThrows(InvalidGridException.class,()->Editor.validate(added));
        var moved=Editor.edit(added,"X",Editor.update(x,220,220,5000,"West"),null);
        var tied=Editor.edit(moved,null,null,new PowerLine("LX","X","S1",1,6000,false));
        Editor.validate(tied);assertEquals(220,tied.node("X").x());
        var f=java.nio.file.Files.createTempFile("grid-draft",".json");
        try{
            new GridJson().write(f,tied,tied.initial());
            var c=new et.edu.aau.blackout.application.AppController();c.runDraft(tied);
            assertTrue(c.openGrid(f));assertTrue(c.display().basedOn().open().contains("LX"));
        }finally{java.nio.file.Files.deleteIfExists(f);}
        var clean=Editor.edit(tied,"X",null,null);
        assertEquals(g.nodes(),clean.nodes());assertEquals(g.lines(),clean.lines());
        for(String id:java.util.List.of("H1","S1"))assertEquals(id,Editor.update(g.node(id),20,20,500,id).id());
    }
}
