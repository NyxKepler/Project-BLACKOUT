package et.edu.aau.blackout.simulation;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;

/** Compare priority recovery against capacity-feasible subsets of up to ten open ties. */
public final class Strategies {
    private final GridSimulator sim=new GridSimulator();
    public record Outcome(String name,AnalysisResult base,AnalysisResult result,int hospitals,
                          List<String> ties,double peak) {
        public int restored(){return result.kpis().suppliedKw()-base.kpis().suppliedKw();}
        public int score(){return result.kpis().overloads()>0?0:
                (int)Math.round(result.kpis().resilience()*100)-ties.size();}
        private double balanced(){return result.kpis().resilience()-25*peak*peak;}
    }
    public static Outcome measure(String name,PowerGrid grid,AnalysisResult base,AnalysisResult r){
        int hospitals=(int)grid.ofType(ConsumerArea.class).stream().filter(a->a.category()==ConsumerCategory.HOSPITAL
                &&base.affected().contains(a.id())&&r.energized().contains(a.id())).count();
        double peak=r.loads().stream().mapToDouble(TransformerLoad::utilisation).max().orElse(0);
        var ties=base.basedOn().open().stream().filter(id->!r.basedOn().open().contains(id)).toList();
        return new Outcome(name,base,r,hospitals,ties,peak);
    }
    public Outcome priority(PowerGrid g,AnalysisResult base){
        return measure("Priority first",g,base,sim.project(g,sim.recover(g,base.basedOn())));
    }
    public List<Outcome> compare(PowerGrid g,AnalysisResult base){
        var first=priority(g,base);
        var best=measure("Maximum MW",g,base,base);
        var margin=measure("Balanced margin",g,base,base);
        var options=base.basedOn().open().stream().filter(id->!g.line(id).initiallyClosed()&&!base.basedOn().failed().contains(id)).toList();
        InvalidGridException.require(options.size()<=10,"Compare supports at most 10 healthy open ties.");
        for(int mask=1;mask<(1<<options.size());mask++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            var state=base.basedOn();
            for(int j=0;j<options.size();j++)if((mask&(1<<j))!=0)state=state.withClosed(options.get(j));
            var r=sim.analyze(g,state);
            if(r.kpis().overloads()!=0||!r.energized().containsAll(base.energized()))continue;
            var a=measure("Maximum MW",g,base,r);
            if(a.restored()>best.restored()||a.restored()==best.restored()&&a.ties().size()<best.ties().size())best=a;
            if(a.balanced()>margin.balanced()||a.balanced()==margin.balanced()&&a.ties().size()<margin.ties().size())
                margin=measure("Balanced margin",g,base,r);
        }
        return List.of(first,best,margin);
    }
}
