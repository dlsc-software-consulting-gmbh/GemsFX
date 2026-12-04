open module com.dlsc.gemsfx.showcase {
    requires java.logging;
    requires java.prefs;
    // PDFBox discovers sun.misc.Unsafe reflectively for direct-buffer cleanup.
    requires jdk.unsupported;

    requires com.dlsc.gemsfx;
    requires com.dlsc.gemsfx.demo;
    requires com.dlsc.pdfviewfx;

    requires atlantafx.base;
    requires com.dlsc.atlantafx.themes;
    requires devtoolsfx.connector;
    requires devtoolsfx.gui;

    requires javafx.controls;
    requires javafx.graphics;

    requires one.jpro.platform.mdfx;

    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.materialdesign;

    exports com.dlsc.gemsfx.showcase;
    exports com.dlsc.gemsfx.showcase.decorations;
}
