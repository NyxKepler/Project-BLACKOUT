package et.edu.aau.blackout.io;

import com.google.gson.*;
import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.model.InvalidGridException;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import static et.edu.aau.blackout.model.InvalidGridException.require;

/** Snapshots keep demos deterministic across undo, topology changes and manual switching. */
public final class Replay {
    public record Frame(String label,PowerGrid grid,GridState state,boolean preview){}
    private record Entry(String label,int index,GridState state,boolean preview){}
    private record Document(int version,List<JsonObject> grids,List<Entry> events){}
    private static final Gson JSON=new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final GridJson G=new GridJson();
    private Replay(){}
    public static void write(Path file,List<Frame> frames)throws IOException{
        var grids=new ArrayList<JsonObject>();
        var ids=new IdentityHashMap<PowerGrid,Integer>();
        var events=new ArrayList<Entry>();
        for(var f:frames){
            int index=ids.computeIfAbsent(f.grid,g->{
                grids.add(JsonParser.parseString(G.encode(g,g.initial())).getAsJsonObject());
                return grids.size()-1;
            });
            events.add(new Entry(f.label,index,f.state,f.preview));
        }
        require(!events.isEmpty()&&events.size()<=10000,"Use 1 to 10,000 frames.");
        byte[] bytes=JSON.toJson(new Document(1,grids,events)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        require(bytes.length<=16000000,"Replay exceeds 16 MB.");
        Files.write(file,bytes);
    }
    public static List<Frame> read(Path file)throws IOException{
        require(Files.size(file)<=16000000,"Replay exceeds 16 MB.");
        try{
            var d=JSON.fromJson(Files.readString(file),Document.class);
            require(d.version==1&&!d.events.isEmpty()&&d.events.size()<=10000,"Invalid event count or version.");
            var grids=d.grids.stream().map(o->G.decode(o.toString()).grid()).toList();
            var frames=new ArrayList<Frame>();
            for(var e:d.events){
                var g=grids.get(e.index);
                require(e.label!=null&&e.state.demandScale()>=.8&&e.state.demandScale()<=1.5,"Invalid replay frame.");
                g.validate(e.state);frames.add(new Frame(e.label,g,e.state,e.preview));
            }
            return List.copyOf(frames);
        }catch(RuntimeException ex){throw new InvalidGridException("Invalid BLACKOUT replay.");}
    }
}
