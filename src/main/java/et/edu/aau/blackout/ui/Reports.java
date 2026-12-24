package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.io.Replay;
import et.edu.aau.blackout.simulation.*;
import javafx.animation.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.transform.Scale;
import javafx.stage.*;
import javafx.util.Duration;
import javafx.concurrent.Task;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static et.edu.aau.blackout.ui.Kit.*;

final class Reports extends BorderPane{
    private final Workspace w;
    private final ListView<String> log=new ListView<>();
    private List<Replay.Frame> frames;
    private final Label status=txt("Replay controls change the live simulation. Undo steps back.","hint");
    private final Timeline clock=new Timeline(new KeyFrame(Duration.seconds(2),e->next()));
    private final ToggleButton play=new ToggleButton("▶   Play");
    private final GridCanvas preview;
    private final TextArea text=new TextArea();
    Reports(Workspace w){
        this.w=w;
        setPadding(new javafx.geometry.Insets(15));
        clock.setCycleCount(-1);
        preview=new GridCanvas(w.c.grid(),id->{});
        text.setEditable(false);text.setStyle("-fx-font-family: Consolas;");
        text.setPrefHeight(196);
        setTop(new VBox(10,row(txt("Reports & replay","title"),gap(),btn("Open log","openReplay",()->file("json",true)),
                btn("Save log","saveReplay",()->file("json",false)),btn("PNG","png",()->file("png",false)),
                btn("CSV","csv",()->file("csv",false)),style(btn("Export HTML","html",()->file("html",false)),"primary")),status,new Separator()));
        setCenter(card(grow(preview),text));
        play.setOnAction(e->{
            if(play.isSelected()){
                if(log.getSelectionModel().getSelectedIndex()>=frames.size()-1)go(0);
                play.setText("Ⅱ   Pause");clock.play();
            }else pause();
        });
        log.setOnMouseClicked(e->{if(e.getClickCount()==2)go(log.getSelectionModel().getSelectedIndex());});
        var side=card(txt("Event history","heading"),grow(log),row(btn("⏮","first",()->go(0)),
                btn("‹","prev",()->go(log.getSelectionModel().getSelectedIndex()-1)),play,btn("Next  ›","next",this::next)));
        side.setPrefWidth(330);setRight(side);
        sceneProperty().addListener((o,a,b)->{if(b==null)pause();});
        w.c.property().addListener((o,a,b)->{if(getScene()!=null)refresh();});
        load(w.c.frames());
    }
    void refresh(){
        preview.configure(w.c.grid(),w.night,List.of());preview.show(w.c.current().result(),null);text.setText(w.c.report());
    }
    void load(List<Replay.Frame> steps){
        pause();frames=steps;log.getItems().setAll(frames.stream().map(Replay.Frame::label).toList());
        log.getSelectionModel().selectLast();refresh();
    }
    void go(int i){
        if(i<0||i>=frames.size()){pause();return;}
        log.getSelectionModel().select(i);log.scrollTo(i);w.c.replay(frames.get(i));refresh();
        status.setText((i+1)+" / "+frames.size()+"    "+frames.get(i).label());
    }
    private void next(){go(log.getSelectionModel().getSelectedIndex()+1);}
    private void pause(){clock.stop();play.setSelected(false);play.setText("▶   Play");}
    void file(String ext,boolean open){
        pause();
        var chooser=new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(ext.toUpperCase(Locale.ROOT),"*."+ext));
        if(!open)chooser.setInitialFileName("BLACKOUT-"+(ext.equals("json")?"replay":"report")+"."+ext);
        var f=open?chooser.showOpenDialog(w.owner):chooser.showSaveDialog(w.owner);if(f==null)return;
        try{
            if(open){load(Replay.read(f.toPath()));go(0);return;}
            if(ext.equals("json")){Replay.write(f.toPath(),frames);status.setText("Saved "+f);return;}
            var g=w.c.grid();var r=w.c.current().result();var report=w.c.report();var events=List.copyOf(log.getItems());
            var image=capture();status.setText("Preparing "+ext+"…");
            Task<Void> job=new Task<>(){
                @Override protected Void call()throws Exception{
                    if(ext.equals("png"))Files.write(f.toPath(),image);
                    else Files.writeString(f.toPath(),render(ext,image,report,events,r,new ContingencyAnalyzer().scan(g,r.basedOn())));
                    return null;
                }
            };
            job.setOnSucceeded(e->status.setText("Saved "+f));job.setOnFailed(e->status.setText("Could not write report. "+job.getException().getMessage()));
            Thread.ofPlatform().daemon().start(job);
        }catch(Exception ex){status.setText("Could not process file. "+ex.getMessage());}
    }
    byte[] capture()throws IOException{
        var options=new SnapshotParameters();options.setTransform(new Scale(2,2));
        var image=preview.snapshot(options,null);
        int width=(int)image.getWidth(),height=(int)image.getHeight();
        var out=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        var pixels=new int[width*height];
        image.getPixelReader().getPixels(0,0,width,height,javafx.scene.image.PixelFormat.getIntArgbInstance(),pixels,0,width);
        out.setRGB(0,0,width,height,pixels,0,width);
        var bytes=new ByteArrayOutputStream();ImageIO.write(out,"png",bytes);return bytes.toByteArray();
    }
    private static String html(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
    private static String cell(String s){return "\""+(s.stripLeading().matches("(?s)^[=+@-].*")?"'":"")+s.replace("\"","\"\"")+"\"";}
    static String render(String ext,byte[] png,String report,List<String> events,AnalysisResult r,List<ContingencyAnalyzer.Impact> impacts){
        var b=new StringBuilder();var k=r.kpis();
        if(ext.equals("csv")){
            b.append("Powered,Affected,Supplied kW,Unserved kW,Overloads,Resilience %\n")
                .append(fmt("%d,%d,%d,%d,%d,%.2f%n",k.powered(),k.affected(),k.suppliedKw(),k.unservedKw(),k.overloads(),k.resilience()))
                .append("\nN-1,Lost kW,Residual kW,Weighted kW\n");
            for(var v:impacts)b.append(fmt("%s,%d,%d,%d%n",cell(v.id()),v.lostKw(),v.residualKw(),v.weightedKw()));
            b.append("\nEvent\n");events.forEach(ev->b.append(cell(ev)).append("\n"));return b.toString();
        }
        b.append("<!doctype html><meta charset=utf-8><title>BLACKOUT • Teaching report</title><style>body{font:15px system-ui;color:#132438;max-width:1080px;margin:4% auto}h1,h2{color:#007857}img,table{width:100%}pre{white-space:pre-wrap;font-size:12px}td,th{padding:6px;border-bottom:1px solid #ddd;text-align:left}tr,img{break-inside:avoid}</style>")
            .append("<h1>BLACKOUT / Grid resilience</h1>").append(fmt("<h3>%d areas powered · %.2f MW served · %.1f%% resilience</h3>",k.powered(),k.suppliedKw()/1000.,k.resilience()))
            .append("<img alt='Network' src='data:image/png;base64,").append(Base64.getEncoder().encodeToString(png)).append("'><pre>").append(html(report))
            .append("</pre><h2>N−1 analysis</h2><table><tr><th>Fault<th>Lost kW<th>Residual kW<th>Weighted kW</tr>");
        for(var v:impacts)b.append(fmt("<tr><td>%s<td>%d<td>%d<td>%d</tr>",html(v.id()),v.lostKw(),v.residualKw(),v.weightedKw()));
        b.append("</table><h2>Event history</h2><ol>");events.forEach(ev->b.append("<li>").append(html(ev)).append("</li>"));return b.append("</ol>").toString();
    }
}
