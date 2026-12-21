package et.edu.aau.blackout.application;

import et.edu.aau.blackout.network.GridState;

/** A pure transition and the text that explains it. */
public interface Command {
    GridState apply(GridState current);
    String describe();
}
