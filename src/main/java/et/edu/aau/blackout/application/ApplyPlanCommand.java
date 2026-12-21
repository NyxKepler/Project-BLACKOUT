package et.edu.aau.blackout.application;

import et.edu.aau.blackout.model.InvalidGridException;
import et.edu.aau.blackout.network.GridState;
import et.edu.aau.blackout.simulation.AnalysisResult;
import java.util.List;

/** A single atomic switch transition. The controller checks plan identity and reuse. */
public record ApplyPlanCommand(AnalysisResult proposal) implements Command {
    public List<String> switches() {
        return proposal.plan().stream().flatMap(p -> p.switchesToClose().stream()).distinct().toList();
    }

    @Override public GridState apply(GridState state) {
        if (!proposal.basedOn().equals(state)) throw new InvalidGridException("The grid changed since this plan was made. Run Recover again.");
        if (!proposal.recoveryRequested() || switches().isEmpty()) throw new InvalidGridException("No switches to close.");
        var next = state;
        for (String id : switches()) {
            InvalidGridException.require(state.open().contains(id), id + " is already closed.");
            next = next.withClosed(id);
        }
        return next;
    }

    @Override public String describe() { return "Closed " + String.join(", ", switches()); }
}
