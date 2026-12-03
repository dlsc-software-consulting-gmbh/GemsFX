package com.dlsc.gemsfx;

import com.dlsc.gemsfx.util.GemsFXAtlantaFX;
import com.dlsc.gemsfx.util.ResourceBundleManager;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.Locale;

import static org.junit.Assert.*;

public class IntroductionOverlayTest extends FxTestBase {

    @Test
    public void navigatesCustomContentAndFinishes() {
        runFx(() -> {
            Locale original = ResourceBundleManager.getLocale();
            ResourceBundleManager.setLocale(Locale.ENGLISH);
            try {
                Button target = new Button("Target");
                Label custom = new Label("Custom content");
                IntroductionOverlay overlay = new IntroductionOverlay();
                overlay.getSteps().addAll(
                        new IntroductionOverlay.Step("First", "Description", () -> target),
                        new IntroductionOverlay.Step(custom, () -> null));
                AtomicInteger finished = new AtomicInteger();
                overlay.setOnFinished(finished::incrementAndGet);
                StackPane root = new StackPane(target, overlay);
                new Scene(root, 600, 400);
                root.applyCss();
                root.layout();

                overlay.start();
                root.layout();
                assertTrue(overlay.isVisible());
                assertEquals("1 of 2", overlay.getAccessibleText());
                assertTrue(overlay.lookup(".introduction-highlight").isVisible());
                ((Button) overlay.lookup("#introduction-next")).fire();
                root.layout();
                assertEquals("2 of 2", overlay.getAccessibleText());
                assertTrue(custom.isVisible());
                assertSame(overlay, custom.getScene().lookup(".introduction-overlay"));
                assertFalse(overlay.lookup(".introduction-highlight").isVisible());
                ((Button) overlay.lookup("#introduction-back")).fire();
                assertTrue(((Button) overlay.lookup("#introduction-back")).isDisabled());
                ((Button) overlay.lookup("#introduction-next")).fire();
                ((Button) overlay.lookup("#introduction-next")).fire();
                assertFalse(overlay.isVisible());
                assertEquals(1, finished.get());
            } finally {
                ResourceBundleManager.setLocale(original);
            }
        });
    }

    @Test
    public void highlightTracksMovedTargetAndEscapeDismisses() {
        runFx(() -> {
            Button target = new Button("Target");
            target.setLayoutX(40);
            target.setLayoutY(50);
            Pane content = new Pane(target);
            IntroductionOverlay overlay = new IntroductionOverlay();
            overlay.getSteps().add(new IntroductionOverlay.Step("Target", "Description", () -> target));
            StackPane root = new StackPane(content, overlay);
            new Scene(root, 600, 400);
            root.applyCss();
            root.layout();
            overlay.start();
            root.layout();
            double before = overlay.lookup(".introduction-highlight").getLayoutX();
            target.setLayoutX(140);
            root.layout();
            assertEquals(before + 100, overlay.lookup(".introduction-highlight").getLayoutX(), 0.01);
            Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                    false, false, false, false));
            assertFalse(overlay.isVisible());
        });
    }

    @Test
    public void emptyTourDoesNotOpen() {
        runFx(() -> {
            IntroductionOverlay overlay = new IntroductionOverlay();
            overlay.start();
            assertFalse(overlay.isVisible());
        });
    }

    @Test
    public void blocksKeyboardInputAndRestoresFocusAfterDismissal() {
        runFx(() -> {
            Button target = new Button("Target");
            AtomicInteger keyPresses = new AtomicInteger();
            target.addEventHandler(KeyEvent.KEY_PRESSED, event -> keyPresses.incrementAndGet());
            target.addEventHandler(KeyEvent.KEY_TYPED, event -> keyPresses.incrementAndGet());
            IntroductionOverlay overlay = new IntroductionOverlay();
            overlay.getSteps().add(new IntroductionOverlay.Step("Target", "Description", () -> target));
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(target, overlay), 600, 400));
            stage.show();
            try {
                target.requestFocus();
                overlay.start();
                Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "a", "a", KeyCode.A,
                        false, false, false, false));
                Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_TYPED, "a", "", KeyCode.UNDEFINED,
                        false, false, false, false));
                assertEquals(0, keyPresses.get());
                overlay.dismiss();
                assertSame(target, stage.getScene().getFocusOwner());
                Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "a", "a", KeyCode.A,
                        false, false, false, false));
                assertEquals(1, keyPresses.get());
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void movingTargetBetweenParentsTracksNewAncestorVisibility() {
        runFx(() -> {
            Button target = new Button("Target");
            Pane first = new Pane(target);
            Pane second = new Pane();
            IntroductionOverlay overlay = new IntroductionOverlay();
            overlay.getSteps().add(new IntroductionOverlay.Step("Target", "Description", () -> target));
            StackPane root = new StackPane(first, second, overlay);
            new Scene(root, 600, 400);
            root.applyCss();
            root.layout();
            overlay.start();
            root.layout();
            first.getChildren().remove(target);
            second.getChildren().add(target);
            root.layout();
            second.setVisible(false);
            root.layout();
            assertFalse(overlay.lookup(".introduction-highlight").isVisible());
            second.setVisible(true);
            root.layout();
            assertTrue(overlay.lookup(".introduction-highlight").isVisible());
        });
    }

    @Test
    public void atlantaStylingUsesThemeColorsForCardAndHighlight() {
        runFx(() -> {
            Button target = new Button("Target");
            IntroductionOverlay overlay = new IntroductionOverlay();
            overlay.getSteps().add(new IntroductionOverlay.Step("Title", "Description", () -> target));
            StackPane root = new StackPane(target, overlay);
            Scene scene = new Scene(root, 600, 400);
            GemsFXAtlantaFX.applyTo(scene);
            root.setStyle("-color-bg-default: #102030; -color-border-default: #405060;"
                    + " -color-accent-emphasis: #123456; -color-fg-default: #eeeeee;"
                    + " -color-fg-muted: #bbbbbb;");
            root.applyCss();
            root.layout();
            overlay.start();
            root.applyCss();
            root.layout();

            Region card = (Region) overlay.lookup(".introduction-card");
            Region highlight = (Region) overlay.lookup(".introduction-highlight");
            Label title = (Label) overlay.lookup(".introduction-title");
            Label description = (Label) overlay.lookup(".introduction-description");
            Label progress = (Label) overlay.lookup(".introduction-progress");
            assertEquals(Color.web("#102030"), card.getBackground().getFills().get(0).getFill());
            assertEquals(Color.web("#123456"), highlight.getBorder().getStrokes().get(0).getTopStroke());
            assertEquals(Color.web("#eeeeee"), title.getTextFill());
            assertEquals(Color.web("#eeeeee"), description.getTextFill());
            assertEquals(Color.web("#bbbbbb"), progress.getTextFill());

            root.setStyle("-color-bg-default: #f0f0f0; -color-border-default: #cccccc;"
                    + " -color-accent-emphasis: #aa3311; -color-fg-default: #111111;"
                    + " -color-fg-muted: #555555;");
            root.applyCss();
            assertEquals(Color.web("#f0f0f0"), card.getBackground().getFills().get(0).getFill());
            assertEquals(Color.web("#aa3311"), highlight.getBorder().getStrokes().get(0).getTopStroke());
            assertEquals(Color.web("#111111"), title.getTextFill());
            assertEquals(Color.web("#555555"), progress.getTextFill());
        });
    }

    @Test
    public void germanLocaleLocalizesTourNavigationAndProgress() {
        runFx(() -> {
            Locale original = ResourceBundleManager.getLocale();
            try {
                ResourceBundleManager.setLocale(Locale.GERMAN);
                IntroductionOverlay overlay = new IntroductionOverlay();
                overlay.getSteps().add(new IntroductionOverlay.Step("Titel", "Beschreibung", () -> null));
                StackPane root = new StackPane(overlay);
                new Scene(root, 600, 400);
                root.applyCss();
                overlay.start();
                assertEquals("Zurück", ((Button) overlay.lookup("#introduction-back")).getText());
                assertEquals("Fertig", ((Button) overlay.lookup("#introduction-next")).getText());
                assertEquals("Überspringen", ((Button) overlay.lookup("#introduction-skip")).getText());
                assertEquals("1 von 1", overlay.getAccessibleText());
            } finally {
                ResourceBundleManager.setLocale(original);
            }
        });
    }
}
