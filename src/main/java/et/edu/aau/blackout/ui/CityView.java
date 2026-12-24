package et.edu.aau.blackout.ui;

import et.edu.aau.blackout.application.*;
import et.edu.aau.blackout.model.*;
import javafx.geometry.Point2D;
import javafx.scene.canvas.*;
import javafx.scene.layout.Region;
import javafx.scene.paint.*;
import javafx.scene.text.*;
import java.util.*;
import java.util.function.Consumer;

/** A schematic diorama. Every structure and cable maps to a real topology ID. */
final class CityView extends Region {
    private final Canvas canvas=new Canvas();
    private final Map<String,Point2D> spots=new LinkedHashMap<>();
    private final AppController c;
    private final GraphicsContext g=canvas.getGraphicsContext2D();
    private double zoom=1,dx,dy,lastX,lastY;
    private boolean drag;
    CityView(AppController controller){
        c=controller;getChildren().add(canvas);
        setMinSize(210,180);setPrefSize(900,500);
        setOnMousePressed(e->{lastX=e.getX();lastY=e.getY();drag=false;});
        setOnMouseDragged(e->{drag=true;dx+=e.getX()-lastX;dy+=e.getY()-lastY;lastX=e.getX();lastY=e.getY();paint();});
        setOnScroll(e->{zoom=Math.clamp(zoom*(e.getDeltaY()>0?1.12:.89),.75,3);paint();e.consume();});
        setOnMouseClicked(e->{
            if(drag)return;
            if(e.getClickCount()>1){zoom=1;dx=dy=0;paint();return;}
            String hit=null;double d=49;
            for(var v:spots.entrySet()){
                double next=v.getValue().distance((e.getX()-dx-getWidth()/2)/zoom+getWidth()/2,
                        (e.getY()-dy-getHeight()/2)/zoom+getHeight()/2+9);
                if(next<d){hit=v.getKey();d=next;}
            }
            c.select(hit);
        });
    }
    @Override protected void layoutChildren(){canvas.setWidth(getWidth());canvas.setHeight(getHeight());paint();}
    private void poly(String color,double... xy){
        g.setFill(Color.web(color));g.beginPath();g.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)g.lineTo(xy[i],xy[i+1]);
        g.closePath();g.fill();
    }
    private void block(double x,double y,double a,double h,boolean lit,boolean hospital){
        double b=a*.48;
        poly(lit?"#36506a":"#162030",x-a,y,x,y+b,x,y+b-h,x-a,y-h);
        poly(lit?"#24354c":"#0e1926",x+a,y,x,y+b,x,y+b-h,x+a,y-h);
        poly(lit?"#76899f":"#2d3a49",x-a,y-h,x,y-b-h,x+a,y-h,x,y+b-h);
        for(int i=5;i<h-2;i+=6)for(int j=3;j<a-2;j+=5){
            g.setFill(Color.web(lit&&((int)(i*j+x))%4!=0?"#ffd995":"#101e32"));
            for(int dir:new int[]{-1,1})g.fillRect(x+j*dir-1,y+b-j*.48-i,2.7,3);
        }
        if(hospital){g.setFill(Color.web("#ff635e"));g.fillRect(x-6,y-h-1.5,12,3);g.fillRect(x-2,y-h-5,4,10);}
    }
    private void line(String color,double size,double x,double y,double ex,double ey){
        g.setStroke(Color.web(color));g.setLineWidth(size);g.strokeLine(x,y,ex,ey);
    }
    private void tower(double x,double y){
        for(int dir:new int[]{-1,1}){
            line("#adc9dc",1.6,x+dir*11,y,x,y-52);
            for(int k=0;k<4;k++)line("#85a2bd",1,x+dir*(10-2*k),y-10*k,x-dir*(8-2*k),y-10*k-10);
        }
        line("#bfd4df",2,x-15,y-34,x+15,y-34);line("#bfd4df",2,x-11,y-43,x+11,y-43);
    }
    void paint(){
        double w=getWidth(),h=getHeight();if(w<100||h<90)return;
        var r=c.display();var grid=c.grid();spots.clear();
        g.setFill(Color.web("#091321"));g.fillRect(0,0,w,h);
        g.save();g.translate(dx+w/2,dy+h/2);g.scale(zoom,zoom);g.translate(-w/2,-h/2);
        var random=new Random(2711);
        for(int j=-20;j<h+80;j+=34)for(int i=-30;i<w+100;i+=66){
            double x=i+(j/34%2)*33;
            poly("#122434",x-31,j,x,j-15,x+31,j,x,j+15);
            g.setGlobalAlpha(.42);block(x,j,random.nextInt(6,14),random.nextInt(5,32),random.nextBoolean(),false);g.setGlobalAlpha(1);
        }
        int i=0;
        for(var n:grid.nodes().values()){
            double x=30+n.x()*(w-60)/1100;
            double y=58+Math.clamp(n.y()/580,0,1)*(h-103);
            if(n instanceof ConsumerArea)y+=(i++%2==0?-1:1)*Math.min(24,h*.06);
            spots.put(n.id(),new Point2D(x,y));
        }
        for(var l:grid.lines().values()){
            var a=spots.get(l.from());var b=spots.get(l.to());
            boolean on=r.allocation().load(l.id())>0;
            boolean proposal=r.plan().stream().anyMatch(p->p.lineIds().contains(l.id()));
            if(!on&&!proposal&&r.basedOn().open().contains(l.id()))continue;
            String wire=proposal?"#3fb9ff":on?"#42efbe":"#f75e66";
            g.setStroke(Color.web(wire,.14));g.setLineWidth(8);GridCanvas.curve(g,a,b);
            g.setStroke(Color.web(wire));g.setLineWidth(1.6);GridCanvas.curve(g,a,b);
            for(double k=.2;k<1;k+=.2){
                var p=GridCanvas.along(a,b,k);g.setFill(Color.web(wire));g.fillOval(p.getX()-2,p.getY()-2,4,4);
            }
        }
        for(var entry:spots.entrySet()){
            String id=entry.getKey();var n=grid.node(id);double x=entry.getValue().getX(),y=entry.getValue().getY();
            boolean on=r.allocation().reached().contains(id);boolean selected=id.equals(c.current().selected());
            String edge=selected?"#31c6ff":on?"#44d8ae":"#ff6267";
            g.save();g.translate(x,y);
            double z=Math.clamp(w/740,.56,1.4);g.scale(z,z);
            poly(edge,-31,0,0,-15,31,0,0,15);poly("#172636",-28,0,0,-13,28,0,0,13);
            if(n instanceof PowerSource){block(-6,0,15,18,on,false);tower(8,3);}
            else if(n instanceof Transformer){block(-8,0,12,21,on,false);block(9,1,11,16,on,false);tower(0,-4);}
            else {
                var a=(ConsumerArea)n;
                block(-8,0,14,24+Math.abs(id.hashCode()%20),on,a.category()==ConsumerCategory.HOSPITAL);block(9,2,12,18,on,false);
            }
            g.restore();double width=Math.min(w/13,60);
            g.setFill(Color.web("#081322"));g.fillRoundRect(x-width/2,y+13,width,20,7,7);
            g.setStroke(Color.web(edge));g.setLineWidth(1);g.strokeRoundRect(x-width/2,y+13,width,20,7,7);
            g.setFill(Color.web(edge));g.setFont(Font.font("Consolas",FontWeight.BOLD,12));g.setTextAlign(TextAlignment.CENTER);g.fillText(id,x,y+27,width-3);
        }
        g.restore();
    }
}
