package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.help.ContextHelpView;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class ContextHelpViewAppTest {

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
    public void markerButtonsControlHelpAvailability() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new ContextHelpViewApp().start(stage);
                Parent root = stage.getScene().getRoot();
                Button show = button(root, "Show help");
                Button add = button(root, "Add help markers");
                Button clear = button(root, "Clear help markers");
                assertTrue(show.isDisabled());
                assertFalse(root.lookup("#project-name").getProperties().containsKey(ContextHelpView.HELP_CONTEXT_KEY));
                assertFalse(root.lookup("#save-changes").getProperties().containsKey(ContextHelpView.HELP_CONTEXT_KEY));

                add.fire();
                assertFalse(show.isDisabled());
                ContextHelpView.HelpMarker projectMarker = assertInstanceOf(ContextHelpView.HelpMarker.class,
                        root.lookup("#project-name").getProperties().get(ContextHelpView.HELP_CONTEXT_KEY));
                ContextHelpView.HelpMarker saveMarker = assertInstanceOf(ContextHelpView.HelpMarker.class,
                        root.lookup("#save-changes").getProperties().get(ContextHelpView.HELP_CONTEXT_KEY));
                assertNotNull(projectMarker.getUrl());
                assertNull(saveMarker.getUrl());

                clear.fire();
                assertTrue(show.isDisabled());
                assertFalse(root.lookup("#project-name").getProperties().containsKey(ContextHelpView.HELP_CONTEXT_KEY));
                assertFalse(root.lookup("#save-changes").getProperties().containsKey(ContextHelpView.HELP_CONTEXT_KEY));
                add.fire();
                assertFalse(show.isDisabled());
                assertNull(root.lookup(".check-box"), "The demo should not expose manual layout");
                finished.complete(null);
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
            } finally {
                stage.hide();
            }
        });
        finished.get(10, TimeUnit.SECONDS);
    }

    private static Button button(Parent root, String text) {
        return root.lookupAll(".button").stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(button -> text.equals(button.getText()))
                .findFirst().orElseThrow();
    }
}
