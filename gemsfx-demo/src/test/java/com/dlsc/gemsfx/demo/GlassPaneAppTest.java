package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.GlassPane;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class GlassPaneAppTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
            assertTrue(started.await(10, TimeUnit.SECONDS));
        } catch (IllegalStateException alreadyStarted) {
            // Another demo test started the toolkit.
        }
        Platform.setImplicitExit(false);
    }

    @Test
    void primaryClickUnblocksButDragDoesNot() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new GlassPaneApp().start(stage);
                GlassPane glassPane = (GlassPane) stage.getScene().getRoot().lookup(".glass-pane");
                ToggleButton blockButton = (ToggleButton) stage.getScene().getRoot().lookup(".toggle-button");
                glassPane.setEnableStageDragging(true);
                blockButton.fire();
                assertFalse(glassPane.isHide());

                click(glassPane, MouseButton.PRIMARY, false);
                assertFalse(glassPane.isHide(), "Dragging must not unblock the UI");
                click(glassPane, MouseButton.SECONDARY, true);
                assertFalse(glassPane.isHide(), "Secondary clicks must not unblock the UI");
                click(glassPane, MouseButton.PRIMARY, true);
                assertTrue(glassPane.isHide());
                assertFalse(blockButton.isSelected());
                finished.complete(null);
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
            } finally {
                stage.hide();
            }
        });
        finished.get(30, TimeUnit.SECONDS);
    }

    private static void click(GlassPane glassPane, MouseButton button, boolean stillSincePress) {
        Event.fireEvent(glassPane, new MouseEvent(MouseEvent.MOUSE_CLICKED, 10, 10, 10, 10, button, 1,
                false, false, false, false, false, false, false,
                false, false, stillSincePress, null));
    }
}
