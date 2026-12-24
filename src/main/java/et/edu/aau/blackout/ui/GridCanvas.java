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


/** Resizable circuit drawing with node-first hit testing in display pixels. */
final class GridCanvas extends Region {
    private final Canvas canvas = new Canvas();
    private PowerGrid grid;
    private Theme colors = Theme.LIGHT;
    private boolean overview;

    static GridCanvas overview(PowerGrid grid, AnalysisResult result, boolean night) {
        var view = new GridCanvas(grid, id -> {});
        view.setId("schematic");
        view.overview = true;
        view.animate = false;
        view.setMouseTransparent(true);
        view.setPrefSize(620, 244);
        view.setMaxHeight(244);
        view.configure(grid, night, List.of());
        view.show(result, null);
        return view;
    }
    private final Map<String, Double> heat = new HashMap<>();
    private final javafx.scene.control.Tooltip tip = new javafx.scene.control.Tooltip();

    void configure(PowerGrid topology, boolean night, List<et.edu.aau.blackout.simulation.ContingencyAnalyzer.Impact> impacts) {
        grid = topology;
        colors = night ? Theme.DARK : Theme.LIGHT;
        heat.clear();
        long max = impacts.stream().mapToLong(i -> i.weightedKw()).max().orElse(0);
        if (max > 0) for (var i : impacts) heat.put(i.id(), (double) i.weightedKw() / max);
    }
    Consumer<String> switchTie;
    boolean animate=true;
    private double zoom=1,panX,panY,anchorX,anchorY;
    void zoom(double factor){
        zoom=factor==0?1:Math.clamp(zoom*factor,.75,3.5);
        if(factor==0){panX=0;panY=0;}
        paint();
    }
    private Point2D model(double x,double y){
        return new Point2D((x-getWidth()/2-panX)/zoom+getWidth()/2,(y-getHeight()/2-panY)/zoom+getHeight()/2);
    }
    private double phase;
    private Set<String> trace=Set.of();
    private String hovered;
    private AnalysisResult preview;
    void preview(AnalysisResult plan){preview=plan;}
    void pulse(double time){phase=time; if(animate&&isVisible()&&getScene()!=null)paint();}
    private AnalysisResult result;
    private String selected;
    private double sx, sy, radius;

    GridCanvas(PowerGrid grid, Consumer<String> onSelect) {
        this.grid = grid;
        getChildren().add(canvas);
        setMinSize(300, 204);
        setPrefSize(1000, 440);
        tip.setShowDelay(javafx.util.Duration.millis(250));
        javafx.scene.control.Tooltip.install(canvas, tip);
        canvas.setOnScroll(e->{zoom(e.getDeltaY()>0?1.1:.91);e.consume();});
        canvas.setOnMousePressed(e->{anchorX=e.getX();anchorY=e.getY();});
        canvas.setOnMouseDragged(e->{
            if(e.isSecondaryButtonDown()||e.isMiddleButtonDown()){
                panX+=e.getX()-anchorX;panY+=e.getY()-anchorY;
                anchorX=e.getX();anchorY=e.getY();paint();e.consume();
            }
        });
        canvas.setOnMouseMoved(e -> {
            String id = hit(e.getX(), e.getY());
            if(!Objects.equals(id,hovered)){
                hovered=id;
                trace=id!=null&&result.affected().contains(id)?
                        et.edu.aau.blackout.simulation.Dynamics.faultPath(grid,result.basedOn(),id):Set.of();
                paint();
            }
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
        canvas.setOnMouseExited(e->{hovered=null;trace=Set.of();paint();});
        canvas.setOnMouseClicked(e -> {
            if(!e.isStillSincePress()||e.getButton()!=javafx.scene.input.MouseButton.PRIMARY)return;
            String id=hit(e.getX(), e.getY());onSelect.accept(id);
            if(id!=null && switchTie!=null && grid.lines().containsKey(id)&&!grid.line(id).initiallyClosed())
                switchTie.accept(id);
        });
    }

    void show(AnalysisResult analysis, String selection) {
        if(result!=analysis){trace=Set.of();hovered=null;}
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

    Point2D point(String id) {
        var node = grid.node(id);
        if (overview) return new Point2D(Math.round(24 + node.x() * (getWidth() - 48) / 1100),
                Math.round(26 + (node.y() - 80) * (getHeight() - 67) / 420));
        return new Point2D(Math.clamp(node.x() * sx, Math.min(42,getWidth()*.045), getWidth()-Math.min(42,getWidth()*.045)),
                Math.clamp((node.y() - 28) * sy + 8, 27, getHeight() - 60));
    }

        Point2D coordinates(double x,double y){
        var location=model(x,y);x=location.getX();y=location.getY();
        return new Point2D(Math.clamp(x/sx,60,1040),Math.clamp((y-8)/sy+28,80,500));
    }

    private double nodeWidth(boolean area) {
        return area ? Math.clamp(64 * sx, 35, 50) : Math.clamp(158 * sx, 95, 124);
    }

    private double nodeScale() {
        return Math.clamp(getWidth() / 535, .5, 1);
    }

    String hit(double x, double y) {
        var p = model(x,y);
        for(String id:grid.nodes().keySet()){
            var d=point(id).subtract(p);boolean small=grid.node(id) instanceof ConsumerArea;
            double scale=nodeScale();
            double w=nodeWidth(small);
            if(Math.abs(d.getX())<=w*scale/2+1 && Math.abs(d.getY())<=(small?28:22)*scale)return id;
        }
        double best = 7;
        String found = null;
        for (var edge : grid.lines().values()) {
            var a = point(edge.from());
            var b = point(edge.to());
            double distance = 100000;
            for(int i=0;i<=60;i++) distance=Math.min(distance,p.distance(along(a,b,i/60.0)));
            if (distance < best) {
                best = distance;
                found = edge.id();
            }
        }
        return found;
    }

    static Point2D along(Point2D a, Point2D b,double t){
        double v=t*t*(3-2*t);
        return new Point2D(a.getX()+(b.getX()-a.getX())*v,a.getY()+(b.getY()-a.getY())*(1.5*t-1.5*t*t+t*t*t));
    }
    static void curve(GraphicsContext g,Point2D a, Point2D b){
        double mid=(a.getY()+b.getY())/2;
        g.beginPath();g.moveTo(a.getX(),a.getY());g.bezierCurveTo(a.getX(),mid,b.getX(),mid,b.getX(),b.getY());g.stroke();
    }
    private void paint() {
        if (result == null || sx == 0 || sy == 0) return;
        var g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        if (!overview) {
            g.setFill(colors.field());
            g.fillRect(0, 0, getWidth(), getHeight());
        }
        g.setFill(colors.dots());
        for (int x = 12; x < getWidth(); x += 22)
            for (int y = 12; y < getHeight(); y += 22) g.fillOval(x, y, 1.5, 1.5);
        g.save();
        g.translate(getWidth()/2+panX,getHeight()/2+panY);g.scale(zoom,zoom);g.translate(-getWidth()/2,-getHeight()/2);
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
                curve(g,a,b);
            }
        }
        for (var edge : grid.lines().values()){
            g.setGlobalAlpha(trace.isEmpty()||trace.contains(edge.id())?1:.17);wire(g,edge);
        }
        g.setGlobalAlpha(1);
        int index = 0;
        var recovery = preview == null ? result : preview;
        if (!overview) for (var route : recovery.plan()) {
            g.setStroke(colors.selection());g.setLineDashes(8,6); g.setLineDashOffset(animate?-phase*25:0);
            g.setLineWidth(4);
            for (String id : route.lineIds()) {
                var edge = grid.line(id);
                var a = point(edge.from());
                var b = point(edge.to());
                curve(g,a,b);
            }
            g.setLineDashes();g.setLineDashOffset(0);
            var p = point(route.consumerId());
            if(preview!=null)badge(g,p.getX(),p.getY()+39,"was off",Color.web("#98484c"));
            badge(g, p.getX(), p.getY() - 39, Integer.toString(++index), Color.web("#3e648c"));
        }
        for (var node : grid.nodes().values()){
            g.setGlobalAlpha(trace.isEmpty()||trace.contains(node.id())?1:.3);
            drawNode(g,node);
        }
        g.restore();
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
            g.setStroke(colors.selection());
            g.setLineWidth(7);
            curve(g,a,b);
        }
        g.setStroke(failed || inactive ? colors.fault() : open ? colors.tie() :
                result.allocation().flow().containsKey(line.id()) ? colors.wire() : colors.fault());
        if (overview) {
            if (!open || failed) {
                g.setLineWidth(2);
                double mid = Math.round((a.getY() + b.getY()) / 2);
                g.beginPath();
                g.moveTo(a.getX(), a.getY());
                g.lineTo(a.getX(), mid);
                g.lineTo(b.getX(), mid);
                g.lineTo(b.getX(), b.getY());
                g.stroke();
            }
            return;
        }
        boolean overloaded = result.allocation().load(line.id()) > line.capacityKw();
        if (overloaded) g.setStroke(colors.overload());
        if(trace.contains(line.id()))g.setStroke(colors.fault());
        g.setLineWidth(overloaded ? 4 : open ? 1.5 : 2.4);
        if (open || failed) g.setLineDashes(failed ? 2 : 6, 6);
        curve(g,a,b);
        g.setLineDashes();
        if(animate&&!open&&result.allocation().load(line.id())>0){
            for(var route:result.allocation().paths().values()){
                int k=route.lineIds().indexOf(line.id()); if(k<0)continue;
                boolean reverse=route.nodeIds().get(k).equals(line.from());
                double t=phase*(.25+.045*result.allocation().load(line.id())/1000)%1;
                var dot=along(a,b,reverse?1-t:t);
                g.setFill(colors.supply());
                g.fillOval(dot.getX()-2.6,dot.getY()-2.6,5.2,5.2);break;
            }
        }
        if (failed || chosen || overloaded) {
            var p = a.midpoint(b);
            badge(g, p.getX(), p.getY(), failed ? "× " + line.id() : overloaded ? line.id() + " overload" : line.id(), Color.web("#435971"));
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
        Color color = failed || !on ? colors.fault() : over ? colors.overload() : colors.supply();
        boolean small=node instanceof ConsumerArea;
        if (overview) {
            drawSymbol(g, node, x, y, color);
            return;
        }
        double w=nodeWidth(small), h=small?55:43;
        g.save();g.translate(x,y);
        g.scale(nodeScale(),nodeScale());
        g.setFill(colors.node());
        g.fillRoundRect(-w/2,-h/2,w,h,12,12);
        g.setLineWidth(node.id().equals(selected)?2.4:1.2);
        g.setStroke(node.id().equals(selected) ? colors.selection() : failed || !on || over ? color : colors.border());
        g.strokeRoundRect(-w/2,-h/2,w,h,13,13);
        g.setFill(color);g.setStroke(color);
        g.save();g.translate(small?0:-w/2+13,small?-13:0);g.scale(.64,.64);g.setLineWidth(2);
        icon(g,node);g.restore();
        g.setFill(colors.text());g.setFont(Font.font("Segoe UI",FontWeight.BOLD,12));
        if(node instanceof ConsumerArea a){
            g.fillText(node.id(),0,7,w-2);
            g.setFill(!on ? colors.fault() : colors.muted());g.setFont(Font.font("Segoe UI", a.priority()==1?FontWeight.BOLD:FontWeight.NORMAL,11));
            g.fillText(!on?"OFF":"P"+a.priority(),0,21);
        }else{
            g.fillText(node.id(),-w/2+32,-1,19);
            g.setFont(Font.font("Consolas",FontWeight.BOLD,12));g.setFill(color);
            g.fillText(failed?"FAILED":Units.formatMw(load),18,-1,w-48);
            g.setFill(colors.border());g.fillRoundRect(-w/2+24,8,w-34,4,4,4);
            g.setFill(color); g.fillRoundRect(-w/2+24,8,(w-34)*Math.min(1,(double)load/rated),4,4,4);
        }
        g.restore();
    }

    private void drawSymbol(GraphicsContext g, GridNode node, double x, double y, Color color) {
        boolean area = node instanceof ConsumerArea;
        double w = area ? Math.min(32, getWidth()/15) : 74;
        double h = area ? 30 : 36;
        g.save();
        g.translate(x, y);
        g.setFill(colors.node());
        g.setStroke(color.equals(colors.supply()) ? colors.border() : color);
        g.setLineWidth(1);
        g.fillRoundRect(-w/2, -h/2, w, h, 12, 12);
        g.strokeRoundRect(-w/2, -h/2, w, h, 12, 12);
        g.setFill(area ? colors.muted() : colors.text());
        g.setFont(Font.font("Segoe UI", area ? FontWeight.NORMAL : FontWeight.BOLD, area ? 13 : 14));
        g.fillText(node.id(), area ? 0 : 12, area ? 32 : 5, area ? w : 40);
        if (!area) g.translate(-16, 0);
        g.scale(.76, .76);
        g.setFill(color);
        g.setStroke(color);
        g.setLineWidth(2);
        icon(g, node);
        g.restore();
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
