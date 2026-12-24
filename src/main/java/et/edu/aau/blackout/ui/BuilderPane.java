package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.model.*;
import et.edu.aau.blackout.network.*;
import et.edu.aau.blackout.simulation.*;
import et.edu.aau.blackout.io.GridJson;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import java.util.*;
import static et.edu.aau.blackout.ui.Kit.*;

/** A private editable copy with topology-only undo and redo. */
final class BuilderPane extends BorderPane {
    private final Workspace w;
    PowerGrid draft;
    private final GridCanvas map;
    private final VBox properties=card();
    private final CheckBox snap=new CheckBox("Snap");
    private final Label status=txt("Drag components onto the canvas. Select a wire tool and two endpoints to connect.","hint");
    private final Deque<PowerGrid> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    private final ToggleGroup tools=new ToggleGroup();
    private String tool="",selected,from,moving;
    private boolean dragged;
    BuilderPane(Workspace w){
        this.w=w;draft=w.c.grid();
        map=new GridCanvas(draft,id->{});
        setPadding(new Insets(12));snap.setSelected(true);
        var actions=row(txt("Grid builder","heading"),gap(),btn("Blank","blank",()->commit(new GridBuilder().build(),null)),
            btn("Use live grid","useGrid",()->commit(w.c.grid(),null)),
            iconButton("undo","undoDraft","Undo edit",()->move(past,future)),
            iconButton("redo","redoDraft","Redo edit",()->move(future,past)),
            btn("Open","openDraft",()->file(false)),btn("Validate","validate",()->guard(()->{Editor.validate(draft);status.setText("Topology valid.");})),
            btn("Save","saveDraft",()->file(true)),style(btn("Run","runDraft",()->guard(()->{
                w.c.runDraft(draft);w.open("Grid");
            })),"primary"));
        setTop(new VBox(8,actions,row(status,gap(),snap,btn("−","outDraft",()->map.zoom(.85)),btn("+","inDraft",()->map.zoom(1.15)),btn("Fit","fitDraft",()->map.zoom(0))),new Separator()));
        var palette=card(txt("Components","strong"));
        palette.setPadding(new Insets(12));
        palette.setSpacing(8);
        palette.setMinWidth(145);
        for(String s:List.of("Select","Source","Transformer","Hospital","Water pump","School","Industry","Housing","Line","Tie")){
            var b=new ToggleButton(s);b.setMaxWidth(Double.MAX_VALUE);b.setToggleGroup(tools);b.setId("tool"+s.replace(" ",""));
            b.setOnAction(e->{tool=b.isSelected()?s:"";from=null;
                status.setText(wiring()?"Select two nodes to connect.":placing()?"Click or drop on the canvas.":"Drag to move. Select to edit.");});
            if(!List.of("Select","Line","Tie").contains(s))b.setOnDragDetected(e->{
                var board=b.startDragAndDrop(TransferMode.COPY);var data=new ClipboardContent();data.putString(s);board.setContent(data);e.consume();
            });
            palette.getChildren().add(b);
        }
        map.setOnDragOver(e->{if(e.getGestureSource() instanceof ToggleButton)e.acceptTransferModes(TransferMode.COPY);e.consume();});
        map.setOnDragDropped(e->{
            if(e.getGestureSource() instanceof ToggleButton b){add(b.getText(),at(e.getX(),e.getY()));e.setDropCompleted(true);}e.consume();
        });
        map.setOnMousePressed(e->{if(e.getButton()!=MouseButton.PRIMARY)return;moving=map.hit(e.getX(),e.getY());dragged=false;});
        map.setOnMouseDragged(e->{
            if(!placing()&&!wiring()&&moving!=null&&draft.nodes().containsKey(moving)){
                dragged=true;var p=at(e.getX(),e.getY());var n=draft.node(moving);
                paint(Editor.edit(draft,moving,Editor.update(n,p.getX(),p.getY(),kw(n),n.name()),null),moving);
            }
        });
        map.setOnMouseReleased(e->{
            if(e.getButton()!=MouseButton.PRIMARY)return;
            if(dragged){
                var p=at(e.getX(),e.getY());var n=draft.node(moving);
                commit(Editor.edit(draft,moving,Editor.update(n,p.getX(),p.getY(),kw(n),n.name()),null),moving);
            }
        });
        map.setOnMouseClicked(e->{if(e.getButton()==MouseButton.PRIMARY&&!dragged)guard(()->pick(map.hit(e.getX(),e.getY()),at(e.getX(),e.getY())));});
        properties.setPrefWidth(196);properties.setMinWidth(196);
        var left=scroll(palette);left.setPrefWidth(152);left.setMinWidth(150);
        setMargin(map,new Insets(0,10,0,10));
        setLeft(left);setCenter(map);setRight(scroll(properties));show(null);
    }
    void refresh(){paint(draft,selected);}
    private void paint(PowerGrid g,String id){map.configure(g,w.night,List.of());map.show(new GridSimulator().analyze(g,g.initial()),id);}
    private boolean wiring(){return tool.equals("Line")||tool.equals("Tie");}
    private boolean placing(){return !tool.isEmpty()&&!tool.equals("Select")&&!wiring();}
    private Point2D at(double x,double y){
        var p=map.coordinates(x,y);return snap.isSelected()?new Point2D(Math.round(p.getX()/20)*20,Math.round(p.getY()/20)*20):p;
    }
    private void guard(Runnable r){try{r.run();}catch(RuntimeException ex){status.setText("Check draft   ·   "+ex.getMessage());}}
    private void move(Deque<PowerGrid> a,Deque<PowerGrid> b){
        if(a.isEmpty())return;b.push(draft);draft=a.pop();from=null;show(null);
    }
    private void commit(PowerGrid next,String id){
        past.push(draft);if(past.size()>100)past.removeLast();future.clear();draft=next;from=null;show(id);
        status.setText(next.nodes().size()+" nodes    "+next.lines().size()+" lines   ·   Draft only until Run");
    }
    private String next(String prefix){
        int i=1;while(draft.nodes().containsKey(prefix+i)||draft.lines().containsKey(prefix+i))i++;return prefix+i;
    }
    void add(String kind,Point2D p){
        guard(()->{
            double x=p.getX(),y=p.getY();
            GridNode n=switch(kind){
                case "Source"->new PowerSource(next("S"),kind,x,y,20000,true);
                case "Transformer"->new Transformer(next("T"),kind,x,y,8000);
                default->{
                    int i=List.of("Hospital","Water pump","School","Industry","Housing").indexOf(kind);
                    var cat=ConsumerCategory.values()[i];
                    yield new ConsumerArea(next(List.of("H","W","SC","I","R").get(i)),kind,x,y,1500,cat.priority(),cat);
                }
            };
            commit(Editor.edit(draft,null,n,null),n.id());tool="";tools.selectToggle(null);
        });
    }
    void pick(String id,Point2D pos){
        if(placing()){add(tool,pos);return;}
        if(wiring()&&id!=null&&draft.nodes().containsKey(id)){
            if(from==null){from=id;show(id);status.setText("From "+id+"   ·   Select destination");return;}
            boolean tie=tool.equals("Tie");
            var line=new PowerLine(next(tie?"TL":"L"),from,id,1,6000,!tie);
            commit(Editor.edit(draft,null,null,line),line.id());return;
        }
        show(id);
    }
    private int kw(GridNode n){
        return switch(n){case PowerSource s->s.capacityKw();case Transformer t->t.ratedCapacityKw();case ConsumerArea a->a.demandKw();};
    }
    private void show(String id){
        selected=id;refresh();var ui=properties.getChildren();ui.clear();ui.add(txt("Properties","strong"));
        if(id==null){ui.add(txt("Select an asset","hint"));return;}
        var node=draft.nodes().get(id);var line=draft.lines().get(id);
        ui.add(txt(id,"heading"));var rating=new TextField(""+(node!=null?kw(node):line.capacityKw()));rating.setId("kw");
        var value=new TextField(node!=null?node.name():""+line.lengthKm());
        ui.addAll(txt(node!=null?"Name":"Length (km)","hint"),value,txt(node instanceof ConsumerArea?"Demand (kW)":"Rating (kW)","hint"),rating);
        var closed=new CheckBox("Initially closed");
        if(line!=null){closed.setSelected(line.initiallyClosed());ui.addAll(txt(line.from()+" → "+line.to(),"strong"),closed);}
        ui.addAll(btn("Update","updateAsset",()->guard(()->{
            int capacity=Integer.parseInt(rating.getText());
            if(node!=null)commit(Editor.edit(draft,id,Editor.update(node,node.x(),node.y(),capacity,value.getText()),null),id);
            else commit(Editor.edit(draft,id,null,new PowerLine(id,line.from(),line.to(),Double.parseDouble(value.getText()),capacity,closed.isSelected())),id);
        })),style(btn("Delete","removeAsset",()->commit(Editor.edit(draft,id,null,null),null)),"danger"));
    }
    private void file(boolean save){
        var pick=new FileChooser();pick.getExtensionFilters().add(new FileChooser.ExtensionFilter("Grid","*.json"));
        var file=save?pick.showSaveDialog(w.owner):pick.showOpenDialog(w.owner);if(file==null)return;
        try{
            var io=new GridJson();
            if(save){Editor.validate(draft);io.write(file.toPath(),draft,draft.initial());status.setText("Saved "+file.getName());}
            else commit(io.read(file.toPath()).grid(),null);
        }catch(Exception ex){status.setText(ex.getMessage());}
    }
}
