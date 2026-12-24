package et.edu.aau.blackout.io;

import com.google.gson.*;
import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import static et.edu.aau.blackout.model.InvalidGridException.require;

/** Versioned JSON boundary. Only validated snapshots are returned to the caller. */
public final class GridJson {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();

    public record Snapshot(PowerGrid grid, GridState state) {}
    private record Vertex(String id, String name, Double x, Double y, NodeType type, Integer kw,
                          Boolean primary, Integer priority, ConsumerCategory category) {
        static Vertex from(GridNode n) {
            return new Vertex(n.id(), n.name(), n.x(), n.y(), n.getType(), switch (n) {
                case Transformer t -> t.ratedCapacityKw();
                case PowerSource s -> s.capacityKw();
                case ConsumerArea a -> a.demandKw();
            }, n instanceof PowerSource s ? s.primary() : null,
               n instanceof ConsumerArea c ? c.priority() : null, n instanceof ConsumerArea c ? c.category() : null);
        }

        GridNode build() {
            require(x >= 0 && x <= 1100 && y >= 0 && y <= 620, "Coordinates must fit the 1100 × 620 canvas.");
            return switch (type) {
                case SOURCE -> new PowerSource(id, name, x, y, kw, primary);
                case TRANSFORMER -> new Transformer(id, name, x, y, kw);
                case CONSUMER -> new ConsumerArea(id, name, x, y, kw, priority, category);
            };
        }
    }
    private record Document(int version, List<Vertex> nodes, List<PowerLine> lines, GridState state) {}

    public String encode(PowerGrid grid, GridState state) {
        grid.validate(state);
        return JSON.toJson(new Document(1, grid.nodes().values().stream().map(Vertex::from).toList(),
                List.copyOf(grid.lines().values()), state));
    }

    public Snapshot read(Path path) throws IOException {
        require(Files.size(path) <= 2_000_000, "Grid file exceeds 2 MB.");
        return decode(Files.readString(path));
    }
    public Snapshot decode(String source){
        try {
            var tree = JSON.fromJson(source, JsonObject.class);
            for (var l : tree.getAsJsonArray("lines")) {
                require(l.getAsJsonObject().has("initiallyClosed") &&
                        l.getAsJsonObject().get("initiallyClosed").getAsJsonPrimitive().isBoolean(),
                        "Every line needs a boolean initiallyClosed field.");
            }
            var data = JSON.fromJson(source, Document.class);
            require(data.version == 1, "Unsupported grid format.");
            require(!data.nodes.isEmpty() && data.nodes.size() <= 250 && data.lines.size() <= 1000,
                    "Use 1–250 nodes and at most 1,000 lines.");
            var builder = new GridBuilder();
            for (var n : data.nodes) builder.add(n.build());
            data.lines.forEach(builder::add);
            var grid = builder.build();
            grid.validate(data.state);
            require(data.state.demandScale() >= .8 && data.state.demandScale() <= 1.5,
                    "Demand must be between 0.8 and 1.5.");
            long total = grid.ofType(ConsumerArea.class).stream().mapToLong(a -> Math.round(1.5 * a.demandKw())).sum();
            require(total <= Integer.MAX_VALUE, "Total demand is too large.");
            return new Snapshot(grid, data.state);
        } catch (InvalidGridException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new InvalidGridException("Malformed grid. Check the JSON fields and types.");
        }
    }

    public void write(Path path, PowerGrid grid, GridState state) throws IOException {
        Files.writeString(path, encode(grid, state));
    }
}
