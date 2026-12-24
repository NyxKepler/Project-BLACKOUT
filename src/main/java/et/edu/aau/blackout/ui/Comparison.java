package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.simulation.*;
import et.edu.aau.blackout.model.Units;
import javafx.concurrent.Task;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;
import static et.edu.aau.blackout.ui.Kit.*;

final class Comparison extends VBox {
    Comparison(Workspace w,boolean popout){
        setSpacing(15);setPadding(new Insets(24));
        var c=w.c;
        var g=c.grid();
        var base=c.current().result();
        var status=txt("Checking feasible tie combinations…","hint");
        var tools=row(txt("Recovery strategies","title"),gap(),btn("Refresh","refresh",()->{
            if(popout) getScene().getWindow().hide();
            w.open("Compare");
        }));
        if(!popout)tools.getChildren().add(btn("↗  Pop out","popCompare",()->w.pop("Comparison",new Comparison(w,true),1080,660)));
        getChildren().addAll(tools,txt(c.scenarioName()+"    /    Demand ×"+base.basedOn().demandScale(),"heading"),status);
        Task<List<Strategies.Outcome>> task=new Task<>(){
            @Override protected List<Strategies.Outcome> call(){return new Strategies().compare(g,base);}
        };
        task.setOnFailed(e->status.setText(task.getException().getMessage()));
        task.setOnSucceeded(e->{
            var columns=row();
            int index=0;
            for(var o:task.getValue()){
                var map=new GridCanvas(g,id->{});
                map.setMinSize(180,130);map.setPrefSize(295,220);map.setMaxHeight(260);
                map.configure(g,w.night,List.of());map.show(o.result(),null);
                var apply=style(btn("Apply plan","choice"+index++,()->{
                    if(c.implement(o)){if(popout)getScene().getWindow().hide();w.open("Grid");}
                    else status.setText("This snapshot is stale or overloaded. Refresh and compare again.");
                }),"primary");
                apply.setDisable(o.ties().isEmpty()||o.result().kpis().overloads()>0);
                var box=card(txt(o.name(),"heading"),map,
                    row(txt("Restored","hint"),gap(),txt(Units.formatMw(o.restored()),"heading")),
                    row(txt("Hospitals restored","hint"),gap(),txt(""+o.hospitals(),"strong")),
                    row(txt("Ties closed","hint"),gap(),txt(""+o.ties().size(),"strong")),
                    row(txt("Peak transformer","hint"),gap(),txt(fmt("%.1f%%",o.peak()*100),"strong")),
                    wide(new ProgressBar(o.peak())),txt(String.join("  ",o.ties()),"detail"),wide(apply));
                box.setPrefWidth(300);columns.getChildren().add(grow(box));
            }
            status.setText("Balanced margin maximizes resilience minus 25 × peak utilization². Applied plans must respect every rating.");
            getChildren().add(columns);
        });
        Thread.ofPlatform().daemon().start(task);
    }
}
