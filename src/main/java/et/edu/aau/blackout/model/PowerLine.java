package et.edu.aau.blackout.model;

/** An undirected edge with a physical length and an initial switch position. */
public record PowerLine(String id, String from, String to, double lengthKm,
                        int capacityKw, boolean initiallyClosed) {}
