package et.edu.aau.blackout.ui;

import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.image.*;
import javafx.stage.*;
import java.util.*;

final class Kit {
    private Kit() {}
    static final Image LOGO = new Image(Kit.class.getResource("/logo.png").toString());

    static Node icon(String name) {
        var path = new javafx.scene.shape.SVGPath();
        path.setContent(switch (name) {
            case "brand" -> "M14 1 L4 14 H11 L10 23 L20 10 H13 Z";
            case "Home" -> "M3 10 L12 3 L21 10 V21 H15 V14 H9 V21 H3 Z";
            case "Grid" -> "M9 3 H15 V9 H9 Z M12 9 V13 M5 16 V13 H19 V16 M2 16 H8 V22 H2 Z M16 16 H22 V22 H16 Z";
            case "Builder" -> "M4 15 L16 3 Q17 2 18 3 L21 6 Q22 7 21 8 L9 20 L3 21 Z M14 5 L19 10 M14 21 H22";
            case "file" -> "M2 19 V5 H9 L12 8 H22 V19 Z M2 11 H22";
            case "undo" -> "M9 4 L3 10 L9 16 M4 10 H14 Q21 10 21 17 V19";
            case "redo" -> "M15 4 L21 10 L15 16 M20 10 H10 Q3 10 3 17 V19";
            case "sun" -> "M7 12 A5 5 0 1 0 17 12 A5 5 0 1 0 7 12 M12 1 V3 M12 21 V23 M1 12 H3 M21 12 H23 M4 4 L5.5 5.5 M18.5 18.5 L20 20 M20 4 L18.5 5.5 M5.5 18.5 L4 20";
            case "moon" -> "M20 15 A9 9 0 0 1 9 4 A9 9 0 1 0 20 15 Z";
            case "arrow" -> "M3 12 H21 M14 5 L21 12 L14 19";
            default -> throw new IllegalArgumentException(name);
        });
        path.getStyleClass().add("glyph");
        if (name.equals("brand")) path.getStyleClass().add("bolt");
        double scale = name.equals("brand") ? 1 : .8;
        path.setScaleX(scale);
        path.setScaleY(scale);
        path.setMouseTransparent(true);
        return path;
    }

    static Button iconButton(String name, String id, String description, Runnable action) {
        Button b = btn("", id, action);
        b.setGraphic(icon(name));
        b.setAccessibleText(description);
        b.setTooltip(new Tooltip(description));
        return style(b, "icon-button");
    }

    static void prepare(Alert dialog, Window owner) {
        dialog.initOwner(owner);
        var pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(owner.getScene().getStylesheets());
        if (owner.getScene().getRoot().getStyleClass().contains("night")) pane.getStyleClass().add("night");
    }

    static Label txt(String s,String style){
        Label l=new Label(s); l.getStyleClass().add(style); return l;
    }
    static Button btn(String s,String id,Runnable click){
        Button b=new Button(s); b.setId(id); b.setOnAction(e->click.run()); return b;
    }
    static <T extends Node> T style(T n,String css){n.getStyleClass().add(css);return n;}
    static Region gap(){Region g=new Region(); HBox.setHgrow(g,Priority.ALWAYS);return g;}
    static HBox row(Node... nodes){
        var box=new HBox(9,nodes); box.setAlignment(Pos.CENTER_LEFT);return box;
    }
    static VBox card(Node... nodes){
        var v=style(new VBox(12,nodes),"panel"); v.setPadding(new Insets(19)); return v;
    }
    static <T extends Region> T grow(T r){
        HBox.setHgrow(r,Priority.ALWAYS); VBox.setVgrow(r,Priority.ALWAYS);return r;
    }
    static <T extends Region> T wide(T r){r.setMaxWidth(Double.MAX_VALUE);return grow(r);}
    static ScrollPane scroll(Node n){
        var s=new ScrollPane(n);s.setFitToWidth(true);s.setFitToHeight(true);return s;
    }
    static void notice(Window owner,String title,String text){
        var a=new Alert(Alert.AlertType.INFORMATION,text);a.setHeaderText(title);
        prepare(a, owner);a.showAndWait();
    }
    static String fmt(String f,Object... args){return String.format(Locale.ROOT,f,args);}
}
