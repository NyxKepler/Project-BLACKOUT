package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.AppController;
import et.edu.aau.blackout.model.Units;
import et.edu.aau.blackout.simulation.Kpis;
import javafx.geometry.Insets;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import static et.edu.aau.blackout.ui.Kit.*;

/** Keeps only numeric samples. Switching pages and selecting nodes add no samples. */
final class Telemetry extends VBox {
    private final XYChart.Series<Number, Number> resilience = new XYChart.Series<>();
    private final XYChart.Series<Number, Number> unserved = new XYChart.Series<>();
    private final Label summary = txt("", "heading");
    private final Label demand = txt("", "strong");
    private long revision = -1;

    Telemetry(AppController controller) {
        setSpacing(12);
        setPadding(new Insets(20));
        getChildren().addAll(row(txt("Live telemetry", "title"), gap(), summary),
                row(txt("Last 50 grid changes", "hint"), gap(),
                        btn("−", "lower", () -> change(controller, -0.05)), demand,
                        btn("+", "raise", () -> change(controller, 0.05))),
                chart("Resilience (%)", resilience), chart("Unserved demand (MW)", unserved));
        controller.property().addListener((o, before, after) -> update(controller));
        update(controller);
    }

    private void change(AppController controller, double step) {
        double scale = controller.current().result().basedOn().demandScale();
        controller.scale(Math.clamp(Math.round((scale + step) * 100) / 100.0, .8, 1.5));
    }

    private LineChart<Number, Number> chart(String name, XYChart.Series<Number, Number> data) {
        NumberAxis x = new NumberAxis();
        x.setForceZeroInRange(false);
        x.setLabel("Grid change");
        NumberAxis y = data == resilience ? new NumberAxis(0, 100, 20) : new NumberAxis();
        y.setLabel(name);
        var chart = new LineChart<Number, Number>(x, y);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setMinHeight(160);
        chart.getData().add(data);
        return grow(style(chart, "panel"));
    }

    private void update(AppController c) {
        if (revision == c.revision()) return;
        revision = c.revision();
        var r = c.current().result();
        Kpis k = r.kpis();
        summary.setText(fmt("%.1f%% resilience    ·    %s unserved", k.resilience(), Units.formatMw(k.unservedKw())));
        demand.setText(fmt("Demand ×%.2f", r.basedOn().demandScale()));
        append(resilience, k.resilience());
        append(unserved, k.unservedKw() / 1000.0);
    }

    private void append(XYChart.Series<Number, Number> series, double value) {
        if (series.getData().size() == 50) series.getData().removeFirst();
        series.getData().add(new XYChart.Data<>(revision, value));
    }
}
