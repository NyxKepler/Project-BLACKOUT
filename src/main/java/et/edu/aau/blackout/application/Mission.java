package et.edu.aau.blackout.application;

import et.edu.aau.blackout.simulation.*;
import java.util.*;

/** Goals use the starting state and count every closure, including reclosures. */
public enum Mission {
    FIRST("First Response","Restore H1 with one tie.",1,1),
    CARE("Critical Care","Restore H1 and W1.",2,1),
    TWO("Two Switches","Restore 4.5 MW in two closures.",2,1),
    PEAK("Evening Peak","At ×1.20 restore H1 without overload.",1,1.2),
    MARGIN("Reserve Margin","Restore H1 and leave T3 at or below 80%.",2,1),
    BEAT("Beat the Algorithm","Match or beat priority recovery in three moves.",3,1);
    public final String title,goal;
    public final int budget;
    public final double scale;
    Mission(String name,String statement,int budget,double factor){
        title=name;goal=statement;this.budget=budget;scale=factor;
    }
    public String goal(){return goal;}
    public boolean passed(Strategies.Outcome player,Strategies.Outcome target,int moves){
        var r=player.result();
        if(moves>budget||r.kpis().overloads()>0||!r.energized().contains("H1"))return false;
        return switch(this){
            case CARE -> r.energized().contains("W1");
            case TWO -> player.restored()>=4500;
            case BEAT -> player.score()>=target.score();
            case MARGIN -> player.peak()<=.8;
            default -> true;
        };
    }
}
