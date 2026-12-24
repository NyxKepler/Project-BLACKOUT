package et.edu.aau.blackout.services;

import et.edu.aau.blackout.model.ConsumerArea;
import et.edu.aau.blackout.network.PowerGrid;
import et.edu.aau.blackout.simulation.AnalysisResult;

/** A single spreadsheet-friendly row per area, all from the same grid snapshot. */
public final class ReportService {
    private ReportService() {}

    public static String csv(PowerGrid grid, AnalysisResult result) {
        var csv = new StringBuilder("Area,Name,Priority,Demand kW,Served kW,Unserved kW,Status,Feeder\r\n");
        for (ConsumerArea area : grid.ofType(ConsumerArea.class)) {
            int demand = result.basedOn().scaled(area.demandKw());
            boolean on = result.energized().contains(area.id());
            csv.append(quote(area.id())).append(',').append(quote(area.name())).append(',')
                    .append(area.priority()).append(',').append(demand).append(',')
                    .append(on ? demand : 0).append(',').append(on ? 0 : demand).append(',')
                    .append(on ? "Powered" : "Offline").append(',')
                    .append(quote(result.feederOf().getOrDefault(area.id(), ""))).append("\r\n");
        }
        return csv.toString();
    }

    private static String quote(String text) {
        String value = text.stripLeading();
        if (!value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
