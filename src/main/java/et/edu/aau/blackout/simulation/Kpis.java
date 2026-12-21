package et.edu.aau.blackout.simulation;

/** Counts and demand totals before any hypothetical switch changes. */
public record Kpis(int powered, int affected, int suppliedKw, int unservedKw, int overloads, double resilience) {}
