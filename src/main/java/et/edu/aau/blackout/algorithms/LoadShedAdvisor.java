package et.edu.aau.blackout.algorithms;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.util.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** Advisory only. Minimise the number of displaced areas, then prefer lower service priority. */
public final class LoadShedAdvisor {
    public Optional<String> suggest(PowerGrid grid, GridState state, Allocation allocation,
                                    List<Route> plan, Unrestorable blocked) {
        if (blocked.reason() != Reason.TRANSFORMER_CAPACITY || blocked.blocker() == null) return Optional.empty();
        var transformer = (Transformer) grid.node(blocked.blocker());
        var target = (ConsumerArea) grid.node(blocked.consumerId());
        int spare = transformer.ratedCapacityKw() - allocation.load(transformer.id());
        for (var p : plan) if (p.nodeIds().contains(transformer.id())) spare -= p.demandKw();
        int need = state.scaled(target.demandKw()) - spare;
        if (need <= 0) return Optional.empty();
        var choices = grid.ofType(ConsumerArea.class).stream()
                .filter(c -> c.priority() > target.priority() && allocation.paths().containsKey(c.id()))
                .filter(c -> allocation.paths().get(c.id()).nodeIds().contains(transformer.id()))
                .sorted(Comparator.comparingInt(ConsumerArea::priority).reversed()
                        .thenComparing(Comparator.comparingInt(ConsumerArea::demandKw).reversed())
                        .thenComparing(ConsumerArea::id)).toList();
        int count = 0;
        var sizes = choices.stream().map(c -> state.scaled(c.demandKw())).sorted(Comparator.reverseOrder()).toList();
        int possible = 0;
        while (count < sizes.size() && possible < need) possible += sizes.get(count++);
        if (possible < need) return Optional.empty();
        var ids = new ArrayList<String>();
        int freed = 0;
        for (int i = 0; i < choices.size() && freed < need; i++) {
            var c = choices.get(i);
            int kw = state.scaled(c.demandKw());
            int remaining = choices.subList(i + 1, choices.size()).stream().map(a -> state.scaled(a.demandKw()))
                    .sorted(Comparator.reverseOrder()).limit(count - ids.size() - 1L).mapToInt(x -> x).sum();
            if (freed + kw + remaining >= need) {
                ids.add(c.id());
                freed += kw;
            }
        }
        return Optional.of("What if " + String.join(", ", ids) + " went offline? " + transformer.id()
                + " would free " + formatMw(freed) + " for " + target.id() + ". Advice only.");
    }
}
