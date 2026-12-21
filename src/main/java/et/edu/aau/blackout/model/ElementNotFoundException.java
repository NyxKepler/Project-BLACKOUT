package et.edu.aau.blackout.model;

/** A reference does not resolve in this topology. */
public final class ElementNotFoundException extends InvalidGridException {
    public ElementNotFoundException(String id) { super("Unknown element " + id); }
}
