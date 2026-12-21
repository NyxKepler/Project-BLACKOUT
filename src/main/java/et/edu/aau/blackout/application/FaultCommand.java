package et.edu.aau.blackout.application;

import et.edu.aau.blackout.network.GridState;

/** Changes one element while preserving all switch positions. */
public record FaultCommand(String id, boolean fail) implements Command {
    @Override public GridState apply(GridState state) {
        return fail ? state.withFailed(id) : state.withRestored(id);
    }
    @Override public String describe() { return id + (fail ? " failed" : " restored"); }
}
