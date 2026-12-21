package et.edu.aau.blackout.services;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.PowerGrid;
import et.edu.aau.blackout.simulation.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static et.edu.aau.blackout.model.Units.formatMw;

/** UTF-8 snapshot report. No analysis is run during formatting. */
public final class ReportService {
    public static final String NOTICE = "Teaching simulator, not for real grid operation.";
    public static final String LIMITS = "BLACKOUT is an educational network-connectivity and capacity simulation. "
            + "It is not an electrical load-flow tool and does not provide real-world grid switching or operational safety advice.";
    public static final String GREEDY = "Recovery uses a priority-first greedy heuristic. A large critical load can block "
            + "two smaller ones. Global optimality is not guaranteed. Planning enforces source, transformer and line ratings.";

    public String render(PowerGrid grid, AnalysisResult r, String scenario, LocalDateTime time) {
        var b = new StringBuilder();
        var k = r.kpis();
        try (var f = new Formatter(b, Locale.ROOT)) {
            f.format("BLACKOUT  /  Grid simulation     %s     Run %d%n", time.withNano(0), r.runNumber());
            f.format("Scenario     %s%nFailed       %s%nDemand       ×%s%n%n", scenario,
                    r.basedOn().failed().isEmpty() ? "None" : String.join(", ", r.basedOn().failed()), r.basedOn().demandScale());
            f.format("CURRENT SUPPLY%nPowered %d   Affected %d   Supplied %s   Unserved %s   Overloads %d%n%n",
                    k.powered(), k.affected(), formatMw(k.suppliedKw()), formatMw(k.unservedKw()), k.overloads());
            f.format("%-12s %12s %12s %11s  %s%n", "ASSET", "LOAD", "RATING", "USE", "STATE");
            for (var t : r.loads()) row(f, r, t.id(), t.loadKw(), t.ratedKw());
            for (var s : r.sourceLoads()) row(f, r, s.id(), s.loadKw(), s.ratedKw());
            for (var l : grid.lines().values()) row(f, r, l.id(), r.allocation().load(l.id()), l.capacityKw());
            f.format("%nAFFECTED AREAS%n");
            if (r.affected().isEmpty()) f.format("None%n");
            for (var a : grid.ofType(ConsumerArea.class).stream().filter(c -> r.affected().contains(c.id()))
                    .sorted(et.edu.aau.blackout.algorithms.RecoveryPlanner.order(r.basedOn())).toList()) {
                f.format("%-8s P%d   %-22s %10s%n", a.id(), a.priority(), a.name(), formatMw(r.basedOn().scaled(a.demandKw())));
            }
            f.format("%nRECOVERY PREVIEW  /  No switches changed%n");
            if (!r.recoveryRequested()) f.format("Run Recover to generate a proposal.%n");
            else {
                if (r.plan().isEmpty()) f.format("No feasible switching steps.%n");
                var steps = new LinkedHashSet<String>();
                var projected = new TreeMap<>(r.allocation().flow());
                for (var route : r.plan()) {
                    for (String id : route.switchesToClose()) {
                        if (steps.add(id)) f.format("%d. Close %s%n", steps.size(), id);
                    }
                    f.format("   %-23s %5.2f km   +%s%n", String.join(" → ", route.nodeIds()),
                            route.lengthKm(), formatMw(route.demandKw()));
                    et.edu.aau.blackout.algorithms.SupplyAllocator.reserve(projected, route);
                    for (String id : route.nodeIds()) {
                        if (grid.node(id) instanceof Transformer t) {
                            f.format("   Projected %s   %s / %s%n", id, formatMw(projected.get(id)), formatMw(t.ratedCapacityKw()));
                        }
                    }
                }
                f.format("%nUNRESTORABLE%n");
                if (r.unrestorable().isEmpty()) f.format("None%n");
                for (var u : r.unrestorable()) f.format("%-6s %-23s %s%n", u.consumerId(), u.reason(), u.detail());
            }
            var advisor = new et.edu.aau.blackout.algorithms.LoadShedAdvisor();
            for (var u : r.unrestorable()) advisor.suggest(grid, r.basedOn(), r.allocation(), r.plan(), u)
                    .ifPresent(advice -> f.format("%n%s%n", advice));
            f.format("%n%s%n%s%n%s%n", NOTICE, GREEDY, LIMITS);
        }
        return b.toString();
    }

    private static void row(Formatter f, AnalysisResult r, String id, int load, int rating) {
        String status = r.basedOn().failed().contains(id) ? "Failed" : load > rating ? "Overloaded" :
                r.basedOn().open().contains(id) ? "Open" :
                r.allocation().reached().contains(id) || r.allocation().flow().containsKey(id) ? "Energized" : "No power";
        f.format("%-12s %12s %12s %10.2f%%  %s%n", id, formatMw(load), formatMw(rating), 100.0 * load / rating, status);
    }

    /** Cancellation does not touch the filesystem. */
    public boolean save(Optional<Path> destination, String report) throws IOException {
        if (destination.isEmpty()) return false;
        Files.writeString(destination.get(), report, StandardCharsets.UTF_8);
        return true;
    }
}
