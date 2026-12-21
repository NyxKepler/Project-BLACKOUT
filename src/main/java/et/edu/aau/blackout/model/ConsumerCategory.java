package et.edu.aau.blackout.model;

/** Natural order sets the default recovery priority, highest first. */
public enum ConsumerCategory {
    HOSPITAL, WATER_PUMP, SCHOOL, INDUSTRIAL, RESIDENTIAL;
    public int priority() { return ordinal() + 1; }
}
