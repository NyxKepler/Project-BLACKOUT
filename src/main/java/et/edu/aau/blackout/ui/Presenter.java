package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import et.edu.aau.blackout.model.*;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;
import static et.edu.aau.blackout.ui.Kit.*;

/** The projection stage contains only the public view and KPIs. */
final class Presenter extends BorderPane {
    private final Workspace w;
    private final CityView preview,city;
    private final GridCanvas schematic;
    private final Label elapsed=txt("00:00","heading"), summary=txt("","heading"), publicKpi=txt("","heading");
    private final Label instruction=txt("Select Start demo to load the normal grid.","detail");
    private final VBox projection;
    private final StackPane viewport=new StackPane();
    private final Timeline time=new Timeline(new KeyFrame(Duration.seconds(1),e->tick()));
    private int seconds,step;
    Presenter(Workspace w){
        this.w=w;setPadding(new Insets(16));
        city=new CityView(w.c);preview=new CityView(w.c);
        schematic=new GridCanvas(w.c.grid(),id->{});
        projection=card(row(art(-1,30),txt("BLACKOUT","brand"),gap(),publicKpi),grow(viewport),
                txt("Educational grid resilience simulation","hint"));
        projection.setMouseTransparent(true);
        var view=new ComboBox<String>();view.getItems().addAll("City","Schematic","Split");view.setValue("City");
        view.setOnAction(e->mode(view.getValue()));mode("City");
        var notes=new TextArea("Explain why H1 is served before residential loads.\n\nAsk why R4 is still offline.");
        notes.setWrapText(true);notes.setPrefRowCount(6);
        instruction.setWrapText(true);
        var right=card(txt("Presenter notes","heading"),txt("PRIVATE   /   Only visible here","caption"),notes,
            txt("LIVE DEMO","caption"),instruction,
            btn("1    Normal supply","demo0",()->go(0)),btn("2    Trip T2","demo1",()->go(1)),
            btn("3    Preview recovery","demo2",()->go(2)),btn("4    Apply plan","demo3",()->go(3)));
        right.setMinWidth(254);right.setPrefWidth(270);
        time.setCycleCount(-1);
        setTop(row(txt("Presenter Mode","title"),gap(),view,btn("Audience window","audience",()->audience(false)),
            style(btn("Full screen  ↗","fullscreen",()->audience(true)),"primary")));
        setCenter(card(txt("City preview","heading"),grow(preview),summary));
        setRight(scroll(right));
        var bar=row(btn("▶ / Ⅱ   Timer","time",()->{
            if(time.getStatus()==Animation.Status.RUNNING)time.pause();else time.play();
        }),elapsed,btn("Reset clock","rewind",()->{seconds=-1;tick();}),gap(),
            btn("Start demo","startDemo",()->go(0)),style(btn("Next step  →","nextDemo",()->go(Math.min(3,step+1))),"primary"));
        bar.setPadding(new Insets(10));setBottom(bar);
        w.c.property().addListener((o,a,b)->refresh());refresh();
    }
    private void tick(){seconds++;elapsed.setText(fmt("%02d:%02d",seconds/60,seconds%60));}
    void go(int n){
        w.grid.stopClock();
        if(n==0||n==1)w.c.load(n==0?Scenario.G0:Scenario.G1);
        if(n==2)w.c.recover();
        if(n==3&&!w.c.apply()){instruction.setText("Preview a feasible plan first.");return;}
        step=n;instruction.setText(new String[]{"Normal supply. All areas connected.","T2 offline. Four areas disconnected.",
                "Review priority and remaining capacity.","Show which areas are still offline."}[n]);
    }
    void mode(String name){
        viewport.getChildren().clear();
        if(city.getParent() instanceof HBox old)old.getChildren().clear();
        viewport.getChildren().add(switch(name){
            case "City"->city;
            case "Schematic"->schematic;
            default->row(grow(schematic),grow(city));
        });
        refresh();
    }
    void refresh(){
        var r=w.c.display();var k=r.kpis();
        String s=k.affected()+" affected     ·     "+Units.formatMw(k.suppliedKw())+" supplied     ·     "+fmt("%.1f%%",k.resilience());
        publicKpi.setText(s);summary.setText(s);
        preview.paint();city.paint();schematic.configure(w.c.grid(),w.night,java.util.List.of());schematic.show(r,null);
    }
    void audience(boolean full){
        var stage=w.pop("Audience",projection,1050,650);
        if(full){
            var screens=Screen.getScreens();
            var display=screens.stream().filter(s->!s.getBounds().contains(w.owner.getX()+50,w.owner.getY()+50)).findFirst().orElse(Screen.getPrimary());
            stage.setX(display.getVisualBounds().getMinX()+5);stage.setY(display.getVisualBounds().getMinY()+5);
            stage.setFullScreen(true);
        }
    }
}
