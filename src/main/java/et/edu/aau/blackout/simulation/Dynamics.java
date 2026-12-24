package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;

/** Teaching model. Trips occur after three consecutive simulated seconds of excess load.
 * A deliberately unprotected emergency transfer can overload another transformer. */
public final class Dynamics {
    private static final double[] DAY={.88,.84,.82,.80,.82,.87,.97,1.10,1.14,1.1,1.05,1.01,.98,1,1.05,1.08,1.12,1.18,1.24,1.36,1.29,1.11,1,.92};
    private final Map<String,Integer> timers=new TreeMap<>();
    public static double factor(int hour){return DAY[Math.floorMod(hour,24)];}
    public Map<String,Integer> remaining(){return Map.copyOf(timers);}
    public void reset(){timers.clear();}
    public void reconcile(AnalysisResult r){
        timers.keySet().removeIf(id->r.loads().stream().noneMatch(t->t.id().equals(id)&&t.overloaded()));
    }
    public GridState tick(PowerGrid g, AnalysisResult r){
        reconcile(r);
        GridState s=r.basedOn();
        for(var t:r.loads()) if(t.overloaded() && timers.merge(t.id(),2,(n,v)->n-1)<=0){
            s=s.withFailed(t.id());timers.remove(t.id());
        }
        if(s==r.basedOn())return s;
        var sim=new GridSimulator();
        var lost=new TreeSet<>(sim.analyze(g,s).affected());
        lost.retainAll(r.energized());
        for(String line:s.open()){
            var l=g.line(line);
            if(l.initiallyClosed() || s.failed().contains(line))continue;
            if(!lost.contains(l.from())&&!lost.contains(l.to()))continue;
            var trial=s.withClosed(line);
            var a=sim.analyze(g,trial);
            if(lost.removeAll(a.energized()))s=trial;
        }
        return s;
    }
    public static Set<String> faultPath(PowerGrid g,GridState s,String id){
        var sim=new GridSimulator();
        var path=sim.analyze(g,new GridState(Set.of(),s.open(),s.demandScale())).allocation().paths().get(id);
        if(path==null)path=sim.analyze(g,g.initial()).allocation().paths().get(id);
        var ids=new LinkedHashSet<String>();ids.add(id);
        if(path!=null)for(int i=0;i<path.lineIds().size();i++){
            if(s.failed().contains(path.nodeIds().get(i)))break;
            String line=path.lineIds().get(i);ids.add(line);
            if(s.failed().contains(line)||s.open().contains(line))break;
            ids.add(path.nodeIds().get(i+1));
        }
        return ids;
    }
}
