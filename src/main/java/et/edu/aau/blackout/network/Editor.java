package et.edu.aau.blackout.network;

import et.edu.aau.blackout.model.*;
import java.util.*;
import static et.edu.aau.blackout.model.InvalidGridException.require;

/** Immutable topology editing. Running snapshots remain separate from the draft. */
public final class Editor {
    private Editor(){}
    public static PowerGrid edit(PowerGrid g,String replace,GridNode node,PowerLine line){
        var b=new GridBuilder();
        for(var n:g.nodes().values())if(!n.id().equals(replace))b.add(n);
        for(var l:g.lines().values()){
            if(l.id().equals(replace))continue;
            if(node==null&&(l.from().equals(replace)||l.to().equals(replace)))continue;
            b.add(l);
        }
        if(node!=null)b.add(node);
        if(line!=null)b.add(line);
        var next=b.build();
        require(next.nodes().size()<=250&&next.lines().size()<=1000,"Maximum 250 nodes and 1,000 connections.");
        long kw=next.ofType(ConsumerArea.class).stream().mapToLong(a->Math.round(1.5*a.demandKw())).sum();
        require(kw<=Integer.MAX_VALUE,"Excessive total demand.");
        return next;
    }
    public static GridNode update(GridNode n,double x,double y,int kw,String name){
        return switch(n){
            case Transformer t->new Transformer(t.id(),name,x,y,kw);
            case PowerSource s->new PowerSource(s.id(),name,x,y,kw,s.primary());
            case ConsumerArea c->new ConsumerArea(c.id(),name,x,y,kw,c.priority(),c.category());
        };
    }
    public static void validate(PowerGrid g){
        require(!g.ofType(PowerSource.class).isEmpty(),"Add at least one source.");
        require(!g.ofType(ConsumerArea.class).isEmpty(),"Add a load area.");
        for(var n:g.nodes().values()) require(g.lines().values().stream().anyMatch(l->l.from().equals(n.id())||l.to().equals(n.id())),
                n.id()+" has no connections.");
    }
}
