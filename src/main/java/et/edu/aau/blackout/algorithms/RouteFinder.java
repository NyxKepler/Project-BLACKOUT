package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.network.WorkingGraph;
import java.util.Optional;

/** Finds the shortest admissible supply route, starting at an area. */
public interface RouteFinder {
    Optional<Route> find(WorkingGraph graph, String consumerId, RouteConstraint constraint);
}
