module encell.glidenotes {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.web;

    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.bootstrapfx.core;
    requires eu.hansolo.tilesfx;
    requires com.almasb.fxgl.all;
    requires java.desktop;
    requires javafx.swing;
    requires com.formdev.flatlaf;
    requires org.kordamp.ikonli.core;
    requires org.kordamp.ikonli.fontawesome5;
    requires flexmark;
    requires flexmark.util.data;
    requires flexmark.util.ast;
    requires org.fxmisc.richtext;
    requires jdk.jsobject;
    requires org.jsoup;
    requires spring.web;
    requires spring.context;
    requires spring.webmvc;


    opens encell.glidenotes to javafx.fxml, javafx.web;
    exports encell.glidenotes;
}