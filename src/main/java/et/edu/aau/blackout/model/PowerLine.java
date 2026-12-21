package et.edu.aau.blackout.model;

import static et.edu.aau.blackout.model.InvalidGridException.*;

/** Undirected physical connection. Live switch and damage flags belong to GridState. */
public record PowerLine(String id, String from, String to, double lengthKm,
                        int capacityKw, boolean initiallyClosed) {
    public PowerLine {
        text(id);
        require(!text(from).equals(text(to)), "A line must connect different nodes.");
        require(Double.isFinite(lengthKm) && lengthKm > 0, "Length must be finite and positive.");
        require(capacityKw > 0, "Line capacity must be positive.");
    }

    public String other(String endpoint) {
        if (from.equals(endpoint)) return to;
        if (to.equals(endpoint)) return from;
        throw new ElementNotFoundException(endpoint);
    }
}
