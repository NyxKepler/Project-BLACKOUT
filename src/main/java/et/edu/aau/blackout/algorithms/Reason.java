package et.edu.aau.blackout.algorithms;

/** First failing stage of the recovery search. */
public enum Reason { NODE_FAILED, NO_PATH, TRANSFORMER_CAPACITY, SOURCE_CAPACITY, LINE_CAPACITY, ALLOCATION_CONFLICT }
