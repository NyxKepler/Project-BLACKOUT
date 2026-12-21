package et.edu.aau.blackout.algorithms;

import java.util.List;

/** Immutable path in consumer-to-source order. */
public record Route(String consumerId, String sourceId, List<String> nodeIds, List<String> lineIds,
                    List<String> switchesToClose, double lengthKm, int demandKw) {
    public Route {
        nodeIds = List.copyOf(nodeIds);
        lineIds = List.copyOf(lineIds);
        switchesToClose = List.copyOf(switchesToClose);
    }
}
