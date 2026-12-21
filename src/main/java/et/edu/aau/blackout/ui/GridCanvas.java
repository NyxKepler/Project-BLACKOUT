package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.PowerGrid;
import et.edu.aau.blackout.simulation.AnalysisResult;
import javafx.geometry.Point2D;
import javafx.scene.canvas.*;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.*;
import java.util.*;
import java.util.function.Consumer;
import static et.edu.aau.blackout.ui.Theme.*;

/** Resizable circuit drawing with node-first hit testing in display pixels. */
final class GridCanvas extends Region {
    private final Canvas canvas = new Canvas();
    private PowerGrid grid;
    private boolean dark;
    private final Map<String, Double> heat = new HashMap<>();
    private final javafx.scene.control.Tooltip tip = new javafx.scene.control.Tooltip();

    void configure(PowerGrid topology, boolean night, List<et.edu.aau.blackout.simulation.ContingencyAnalyzer.Impact> impacts) {
        grid = topology;
        dark = night;
        heat.clear();
        long max = impacts.stream().mapToLong(i -> i.weightedKw()).max().orElse(0);
        if (max > 0) for (var i : impacts) heat.put(i.id(), (double) i.weightedKw() / max);
    }
    private AnalysisResult result;
    private String selected;
    private double sx, sy, radius;

    GridCanvas(PowerGrid grid, Consumer<String> onSelect) {
        this.grid = grid;
        getChildren().add(canvas);
        setMinSize(650, 265);
        setPrefSize(1000, 440);
        tip.setShowDelay(javafx.util.Duration.millis(250));
        javafx.scene.control.Tooltip.install(canvas, tip);
        canvas.setOnMouseMoved(e -> {
            String id = hit(e.getX(), e.getY());
            canvas.setCursor(id == null ? javafx.scene.Cursor.DEFAULT : javafx.scene.Cursor.HAND);
            if (id == null) {
                tip.hide();
                tip.setText("Select a line or node for details");
            } else if (grid.nodes().containsKey(id)) {
                var n = grid.node(id);
                tip.setText(id + "   " + n.name() + "   " + n.describe());
            } else {
                var line = grid.line(id);
                tip.setText(id + "   " + line.from() + " – " + line.to() + "   " +
                        Units.formatMw(result.allocation().load(id)) + " / " + Units.formatMw(line.capacityKw()));
            }
        });
        canvas.setOnMouseClicked(e -> onSelect.accept(hit(e.getX(), e.getY())));
    }

    void show(AnalysisResult analysis, String selection) {
        result = analysis;
        selected = selection;
        paint();
    }

    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        sx = getWidth() / 1100;
        sy = (getHeight() - 46) / 530;
        radius = Math.max(12, Math.min(19, sy * 25));
        paint();
    }

    private Point2D point(String id) {
        var node = grid.node(id);
        return new Point2D(Math.clamp(node.x() * sx, 42, getWidth() - 42),
                Math.clamp((node.y() - 28) * sy + 8, 27, getHeight() - 60));
    }

    String hit(double x, double y) {
        var p = new Point2D(x, y);
        for (String id : grid.nodes().keySet()) if (point(id).distance(p) <= radius + 7) return id;
        double best = 7;
        String found = null;
        for (var edge : grid.lines().values()) {
            var a = point(edge.from());
            var d = point(edge.to()).subtract(a);
            double t = d.dotProduct(d) == 0 ? 0 : Math.clamp(p.subtract(a).dotProduct(d) / d.dotProduct(d), 0, 1);
            double distance = p.distance(a.add(d.multiply(t)));
            if (distance < best) {
                best = distance;
                found = edge.id();
            }
        }
        return found;
    }

    private void paint() {
        if (result == null || sx == 0 || sy == 0) return;
        var g = canvas.getGraphicsContext2D();
        g.setFill(dark ? Color.web("#142638") : Color.WHITE);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setFill(Color.web(dark ? "#294356" : "#E2EBF1"));
        for (int x = 12; x < getWidth(); x += 22)
            for (int y = 12; y < getHeight(); y += 22) g.fillOval(x, y, 1.5, 1.5);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setTextAlign(TextAlignment.CENTER);
        for (var entry : heat.entrySet()) {
            double severity = entry.getValue();
            if (severity <= 0) continue;
            var shade = Color.rgb(238, 68, 31, .14 + .45 * severity);
            g.setFill(shade);
            g.setStroke(shade);
            if (grid.nodes().containsKey(entry.getKey())) {
                var p = point(entry.getKey());
                double r = radius + 7 + 11 * severity;
                g.fillOval(p.getX() - r, p.getY() - r, 2 * r, 2 * r);
            } else {
                var edge = grid.line(entry.getKey());
                var a = point(edge.from());
                var b = point(edge.to());
                g.setLineWidth(6 + 7 * severity);
                g.strokeLine(a.getX(), a.getY(), b.getX(), b.getY());
            }
        }
        for (var edge : grid.lines().values()) wire(g, edge);
        int index = 0;
        for (var route : result.plan()) {
            g.setStroke(ROUTE);
            g.setLineWidth(4);
            for (String id : route.lineIds()) {
                var edge = grid.line(id);
                var a = point(edge.from());
                var b = point(edge.to());
                g.strokeLine(a.getX(), a.getY(), b.getX(), b.getY());
            }
            var p = point(route.consumerId());
            badge(g, p.getX(), p.getY() - radius - 19, Integer.toString(++index), ROUTE);
        }
        for (var node : grid.nodes().values()) drawNode(g, node);
    }

    private void wire(GraphicsContext g, PowerLine line) {
        var a = point(line.from());
        var b = point(line.to());
        var state = result.basedOn();
        boolean open = state.open().contains(line.id());
        boolean failed = state.failed().contains(line.id());
        boolean inactive = state.failed().contains(line.from()) || state.failed().contains(line.to());
        boolean chosen = line.id().equals(selected);
        if (chosen) {
            g.setStroke(INK);
            g.setLineWidth(7);
            g.strokeLine(a.getX(), a.getY(), b.getX(), b.getY());
        }
        g.setStroke(failed ? FAILED : inactive ? Color.web("#C6CED7") :
                open ? Color.web("#9DABBB") : result.allocation().flow().containsKey(line.id()) ? WIRE : OFF);
        boolean overloaded = result.allocation().load(line.id()) > line.capacityKw();
        if (overloaded) g.setStroke(OVER);
        g.setLineWidth(overloaded ? 4 : open ? 1.5 : 2.4);
        if (open || failed) g.setLineDashes(failed ? 2 : 6, 6);
        g.strokeLine(a.getX(), a.getY(), b.getX(), b.getY());
        g.setLineDashes();
        if (failed || chosen || overloaded) {
            var p = a.midpoint(b);
            badge(g, p.getX(), p.getY(), failed ? "× " + line.id() : overloaded ? line.id() + " overload" : line.id(), INK);
        }
    }

    private static void badge(GraphicsContext g, double x, double y, String text, Color fill) {
        double w = 17 + text.length() * 7;
        g.setFill(fill);
        g.fillRoundRect(x - w / 2, y - 10, w, 20, 10, 10);
        g.setFill(Color.WHITE);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11));
        g.fillText(text, x, y + 4);
    }

    private void drawNode(GraphicsContext g, GridNode node) {
        var p = point(node.id());
        double x = p.getX(), y = p.getY(), r = radius;
        boolean failed = result.basedOn().failed().contains(node.id());
        boolean on = result.allocation().reached().contains(node.id());
        int rated = switch (node) {
            case PowerSource s -> s.capacityKw();
            case Transformer t -> t.ratedCapacityKw();
            case ConsumerArea c -> 0;
        };
        int load = result.allocation().load(node.id());
        boolean over = rated > 0 && load > rated;
        Color color = failed ? FAILED : over ? OVER : on ? ON : OFF;
        String status = failed ? "Failed" : over ? String.format(Locale.ROOT, "%.1f%% overload", 100.0 * load / rated)
                : on ? "Energized" : "No power";
        boolean chosen = node.id().equals(selected);
        g.save();
        g.translate(x, y);
        g.setFill(Color.WHITE);
        g.fillOval(-r - 5, -r - 5, 2 * r + 10, 2 * r + 10);
        if (chosen) {
            g.setStroke(INK);
            g.setLineWidth(2.5);
            g.strokeOval(-r - 5, -r - 5, 2 * r + 10, 2 * r + 10);
        }
        g.scale(r / 18, r / 18);
        g.setFill(color);
        if (node instanceof PowerSource) g.fillRoundRect(-17, -17, 34, 34, 7, 7);
        else g.fillOval(-18, -18, 36, 36);
        g.setFill(Color.WHITE);
        g.setStroke(Color.WHITE);
        g.setLineWidth(2);
        if (failed) {
            g.strokeLine(-7, -7, 7, 7);
            g.strokeLine(7, -7, -7, 7);
        } else icon(g, node);
        g.restore();
        double w = rated > 0 ? 108 : Math.min(74, 86 * sx);
        double labelY = y + r + 8;
        g.setFill(dark ? Color.web("#142638") : Color.rgb(255, 255, 255, .86));
        g.fillRoundRect(x - w / 2, labelY - 1, w, 31, 8, 8);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
        g.setFill(dark ? Color.WHITE : INK);
        String label = node.id() + (node instanceof ConsumerArea c ? "  P" + c.priority() : "   " + Units.formatMw(load));
        g.fillText(label, x, labelY + 11, w - 3);
        g.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 11));
        g.setFill(over || !on ? Color.web(dark ? "#FFB378" : "#984300") : dark ? Color.web("#BBD3E5") : MUTED);
        g.fillText(status, x, labelY + 25, w - 2);
    }

    private static void icon(GraphicsContext g, GridNode node) {
        switch (node) {
            case PowerSource s -> {
                g.beginPath();
                g.appendSVGPath("M2 -12 L-8 2 L-1 2 L-3 12 L8 -2 L1 -2 Z");
                g.fill();
            }
            case Transformer t -> {
                g.strokeOval(-11, -7, 14, 14);
                g.strokeOval(-3, -7, 14, 14);
            }
            case ConsumerArea c -> {
                String path = switch (c.category()) {
                    case HOSPITAL -> "M-3 -10 H3 V-3 H10 V3 H3 V10 H-3 V3 H-10 V-3 H-3 Z";
                    case WATER_PUMP -> "M0 -11 C-5 -3 -8 0 -8 4 A8 8 0 0 0 8 4 C8 0 5 -3 0 -11 Z";
                    case SCHOOL -> "M-11 -7 L-1 -5 V9 L-11 7 Z M11 -7 L1 -5 V9 L11 7 Z";
                    case INDUSTRIAL -> "M-11 9 V-9 H-7 V-1 L0 -6 V-1 L9 -6 V9 Z";
                    case RESIDENTIAL -> "M-11 0 L0 -10 L11 0 H8 V9 H2 V2 H-2 V9 H-8 V0 Z";
                };
                g.beginPath();
                g.appendSVGPath(path);
                g.fill();
            }
        }
    }
}
