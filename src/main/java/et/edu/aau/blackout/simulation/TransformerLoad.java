package et.edu.aau.blackout.simulation;

/** Measured load against a transformer rating in whole kW. */
public record TransformerLoad(String id, int loadKw, int ratedKw) {
    public boolean overloaded() { return loadKw > ratedKw; }
    public double utilisation() { return (double) loadKw / ratedKw; }
}
