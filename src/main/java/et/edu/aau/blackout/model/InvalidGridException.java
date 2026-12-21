package et.edu.aau.blackout.model;

/** Invalid topology, state or transition. */
public class InvalidGridException extends IllegalArgumentException {
    public InvalidGridException(String message) { super(message); }

    public static void require(boolean valid, String message) {
        if (!valid) throw new InvalidGridException(message);
    }

    public static String text(String value) {
        require(value != null && !value.isBlank(), "Enter a nonblank name or ID.");
        return value;
    }
}
