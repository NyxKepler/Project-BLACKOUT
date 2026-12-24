package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import et.edu.aau.blackout.model.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import java.util.*;
import static et.edu.aau.blackout.ui.Kit.*;

final class Workspace extends BorderPane {
    final AppController c;
    final Stage owner;
    final Dashboard grid;
    final Map<String,Button> links=new LinkedHashMap<>();
    final Label page=txt("Home","strong");
    final VBox rail=new VBox(6);
    final TextField search=new TextField();
    final Map<String,Stage> windows=new LinkedHashMap<>();
    boolean night;
    BuilderPane builder;
    Reports reports;
    Presenter presenter;
    CityView detached;
    final List<ResultsPane> watchers=new ArrayList<>();
    Workspace(AppController controller,Stage owner){
        this.c=controller; this.owner=owner;
        grid=new Dashboard(c,owner);
        reports=new Reports(this);
        presenter=new Presenter(this);
        detached=new CityView(c);
        command("City view",()->pop("City",detached,960,560));
        command("Live telemetry",()->watch("Live telemetry",0));
        command("Event history",()->watch("Event history",6));
        command("Equipment inspector",()->watch("Inspector",7));
        command("Recovery explanation",()->watch("Recovery",3));
        command("Strategy comparison",()->pop("Comparison",new Comparison(this,true),1080,670));
        command("Presenter console",()->open("Presenter"));
        command("Audience window",()->presenter.audience(false));
        var bar=(HBox)grid.getTop(); grid.setTop(null);
        var items=bar.getChildren();
        items.remove(0,2);
        search.setPromptText("Jump to node or line…     Ctrl K");
        search.setPrefWidth(205);search.setMinWidth(85);
        search.setOnAction(e->{
            var id=search.getText().strip();
            for(var ids:List.of(c.grid().nodes().keySet(),c.grid().lines().keySet()))
                for(String key:ids) if(key.equalsIgnoreCase(id)){
                    open("Grid");c.select(key);search.clear();grid.requestFocus();return;
                }
            search.setPromptText("Unknown ID"); search.clear();
        });
        items.removeFirst();
        items.addAll(0,List.of(art(-1,30),txt("BLACKOUT","brand"),txt("/","hint"),page));
        items.add(7,search);items.add(8,gap());
        var theme=(Button)items.stream().filter(n->"theme".equals(n.getId())).findFirst().orElseThrow();
        theme.setText("◐");theme.setTooltip(new Tooltip("Toggle color theme"));
        theme.setOnAction(e->theme(!night));
        var export=(Button)items.stream().filter(n->"export".equals(n.getId())).findFirst().orElseThrow();
        export.setOnAction(e->open("Reports"));
        var load=(Button)items.stream().filter(n->"load".equals(n.getId())).findFirst().orElseThrow();
        load.addEventHandler(javafx.event.ActionEvent.ACTION,e->open("Grid"));
        setTop(bar);
        style(rail,"rail");rail.setPadding(new Insets(12,6,10,6));
        rail.setAlignment(Pos.TOP_CENTER);setLeft(rail);
        link("Home","⌂");link("Grid","⊞");link("Builder","✎");link("Compare","▥");link("Training","⚑");link("Reports","▤");link("Presenter","▣");
        grid.comparePage.setOnAction(e->open("Compare"));
        rail.getChildren().addAll(spring(),btn("⚙","preferences",this::settings),style(btn("AK","profile",this::profile),"avatar"));
        c.property().addListener((o,a,b)->{
            if(page.getText().equals("Home") && a.result()!=b.result()) open("Home");
            watchers.forEach(ResultsPane::render);detached.paint();
        });
        open("Home");
    }
    void command(String name,Runnable action){
        var item=new MenuItem(name);item.setOnAction(e->action.run());grid.views.getItems().add(item);
    }
    void watch(String title,int tab){
        if(windows.containsKey(title)){windows.get(title).toFront();return;}
        var pane=new ResultsPane(c);pane.historyFrom(grid.results);pane.show(tab);watchers.add(pane);
        var window=pop(title,pane,940,390);
        window.addEventHandler(WindowEvent.WINDOW_HIDDEN,e->watchers.remove(pane));
    }
    void link(String name,String glyph){
        var b=btn(glyph,"nav"+name.replace(" ",""),()->open(name));
        b.setAccessibleText(name);b.setTooltip(new Tooltip(name));links.put(name,b);rail.getChildren().add(b);
    }
    void theme(boolean value){
        night=value;getStyleClass().remove("night"); if(night)getStyleClass().add("night");
        grid.setNight(value);presenter.refresh();reports.refresh();
        for(var w:windows.values()){
            var root=w.getScene().getRoot(); root.getStyleClass().remove("night");if(night)root.getStyleClass().add("night");
        }
        if(builder!=null)builder.refresh();
        if(page.getText().equals("Compare"))open("Compare");
        if(page.getText().equals("Home"))open("Home");
    }
    void open(String name){
        links.forEach((s,b)->b.getStyleClass().setAll("button",s.equals(name)?"active":"inactive"));
        page.setText(name);
        setCenter(switch(name){
            case "Grid" -> grid;
            case "Builder" -> {if(builder==null)builder=new BuilderPane(this);builder.refresh();yield builder;}
            case "Presenter" -> presenter;
            case "Reports" -> {reports.load(c.frames());yield reports;}
            case "Training" -> training();
            case "Compare" -> scroll(new Comparison(this,false));
            default -> home();
        });
        grid.active=getCenter()==grid;
    }
    private Node training(){
        var library=new TilePane(14,14);library.setPrefColumns(3);library.setAlignment(Pos.TOP_CENTER);
        library.prefTileWidthProperty().bind(widthProperty().subtract(160).divide(3));
        for(var m:Mission.values()){
            var start=btn(c.completed().contains(m)?"✓  Passed   ·   Retry":"Start challenge   →","mission"+m.ordinal(),()->{
                grid.stopClock();grid.cascade.setSelected(false);open("Grid");c.begin(m);
            });
            var desc=txt(m.goal(),"hint");desc.setWrapText(true);desc.setMinHeight(36);
            var item=card(art(m.ordinal()+2,191),txt(m.title,"heading"),desc,wide(start));
            item.setAlignment(Pos.TOP_CENTER);item.setMaxWidth(Double.MAX_VALUE);
            library.getChildren().add(item);
        }
        var v=new VBox(14,row(txt("Training Lab","title"),gap(),txt(c.completed().size()+" / 6 completed","heading")),
                txt("Click dashed ties to open or close them. Overloads score zero. Changing the scenario or applying an automatic plan exits the mission.","hint"),library);
        v.setPadding(new Insets(20));return scroll(v);
    }
    private Node home(){
        var k=c.current().result().kpis();
        var title=txt(c.grid().nodes().containsKey("S1")?"AAU Distribution Grid":"Custom grid","title");
        var hero=row(new VBox(19,txt("CURRENT PROJECT","caption"),title,
                txt(c.grid().nodes().size()+" nodes      "+c.grid().lines().size()+" lines      "+Units.formatMw(k.suppliedKw())+" supplied","heading"),
                style(btn("Continue simulation    →","continue",()->open("Grid")),"primary")),gap(),art(night?1:0,390));
        hero.setPadding(new Insets(6,30,6,30));style(hero,"panel");
        var quick=row(wide(btn("＋   Grid Builder","new",()->open("Builder"))),
                wide(btn("▱   Open project","open",()->{grid.json(false);open("Grid");})),
                wide(btn("⚑   Training    "+c.completed().size()+" / 6","training",()->open("Training"))));
        quick.getChildren().forEach(n->n.setStyle("-fx-padding: 13; -fx-font-size: 14px;"));
        var samples=card(txt(grid.recent.isEmpty()?"Sample scenarios":"Recent projects","heading"));
        for(var path:grid.recent.stream().limit(3).toList()){
            samples.getChildren().add(row(txt(path.getFileName().toString(),"strong"),gap(),btn("▶","recent",()->{c.openGrid(path);open("Grid");})));
        }
        if(grid.recent.isEmpty())
        for(var s:List.of(Scenario.G0,Scenario.G1,Scenario.G5)){
            samples.getChildren().add(row(txt(s.toString(),"strong"),gap(),
                btn("▶","sample"+s.name(),()->{grid.load(s);open("Grid");})));
        }
        var focus=card(txt("Current mission","heading"),row(new VBox(10,txt("Critical Care","heading"),
                txt("Restore hospital H1 after T2 fails.","hint"),
                btn("Open G1  →","care",()->{grid.load(Scenario.G1);open("Grid");})),gap(),art(3,170)));
        samples.setPrefWidth(470);focus.setPrefWidth(470);
        var v=new VBox(15,txt("Welcome back, Abdellah","title"),txt("BLACKOUT 2.0    /    Grid resilience simulator and training platform","hint"),
                hero,quick,row(grow(samples),grow(focus)));
        v.setPadding(new Insets(24,32,18,32)); v.setMaxWidth(1320);
        return scroll(new StackPane(v));
    }
    Stage pop(String title,Parent body,int width,int height){
        Stage existing=windows.get(title);
        if(existing!=null){existing.toFront();return existing;}
        var win=new Stage();win.initOwner(owner);win.setTitle("BLACKOUT   /   "+title);
        var root=new StackPane(body);if(night)root.getStyleClass().add("night");
        var scene=new Scene(root,width,height);
        scene.getStylesheets().addAll(owner.getScene().getStylesheets());
        win.setScene(scene);windows.put(title,win);win.setOnHidden(e->{windows.remove(title);root.getChildren().clear();});win.show();return win;
    }
    void settings(){
        var toggle=new CheckBox("Dark appearance");toggle.setSelected(night);
        toggle.setOnAction(e->theme(toggle.isSelected()));
        pop("Settings",card(txt("Preferences","title"),toggle,txt("F   Fail      R   Restore      Space   Recover","hint"),
            txt("Ctrl K   Find equipment     Ctrl E   Export","hint")),400,235);
    }
    void profile(){
        var menu=new ContextMenu();
        var prefs=new MenuItem("Preferences");prefs.setOnAction(e->settings());
        var user=new MenuItem("Abdellah  ·  Local session");user.setDisable(true);
        menu.getItems().addAll(user,prefs);menu.show(rail,Side.RIGHT,0,0);
    }
    void shortcuts(Scene scene){
        grid.shortcuts(scene);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.K,KeyCombination.CONTROL_DOWN),()->{search.requestFocus();search.selectAll();});
    }
}
