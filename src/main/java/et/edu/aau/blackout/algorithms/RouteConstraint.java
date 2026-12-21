package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;

/** Element-level filters evaluated during shortest path search. */
public interface RouteConstraint {
    boolean canTraverse(GridNode node);
    boolean canUse(PowerLine line);
    boolean canTerminateAt(PowerSource source);
}
