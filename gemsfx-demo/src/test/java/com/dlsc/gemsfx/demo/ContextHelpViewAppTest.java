package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.IntroductionOverlay;
import com.dlsc.gemsfx.ContextHelpView;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.layout.StackPane;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.*;

class ContextHelpViewAppTest {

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
    void wrappedSnapshotCheckboxChangesTheNextSnapshot() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new ContextHelpViewApp().start(stage);
                Parent root = stage.getScene().getRoot();
                root.applyCss();
                root.layout();
                CheckBox wrapped = (CheckBox) root.lookup("#wrapped-snapshot");
                assertNotNull(wrapped);
                assertTrue(wrapped.isSelected());
                Button showHelp = (Button) root.lookup("#show-help");
                TabPane tabs = (TabPane) root.lookup("#context-help-tabs");
                VBox content = (VBox) tabs.getParent();
                int tabIndex = content.getChildren().indexOf(tabs);
                assertTrue(tabIndex >= 1 && content.getChildren().get(tabIndex - 1) instanceof Separator,
                        "A separator must appear between the settings and the tabs");
                ContextHelpView help = (ContextHelpView) root.lookup(".context-help-view");
                help.setWrapBorderColor(Color.MAGENTA);
                showHelp.fire();
                ImageView snapshot = (ImageView) help.lookup(".snapshot-image");
                StackPane wrapper = (StackPane) help.lookup(".snapshot");
                double screenshotWidth = snapshot.getImage().getWidth();
                assertEquals(screenshotWidth + 20, wrapper.getWidth(), 0.1);
                assertEquals(Color.MAGENTA, wrapper.getBorder().getStrokes().get(0).getTopStroke());
                help.hideHelp();
                wrapped.fire();
                showHelp.fire();
                assertEquals(screenshotWidth, wrapper.getWidth(), 0.1);
                assertTrue(wrapper.getBorder().getStrokes().isEmpty());
                assertTrue(wrapper.getBackground().getFills().isEmpty());
                help.hideHelp();
                wrapped.fire();
                showHelp.fire();
                assertEquals(screenshotWidth, snapshot.getImage().getWidth(), 0.1);
                assertEquals(screenshotWidth + 20, wrapper.getWidth(), 0.1);
                finished.complete(null);
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
            } finally {
                stage.hide();
            }
        });
        finished.get(30, TimeUnit.SECONDS);
    }

    @Test
    void showsHelpForTheEntireEditor() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new ContextHelpViewApp().start(stage);
                Parent root = stage.getScene().getRoot();
                ToolBar toolbar = (ToolBar) root.lookup("#editor-toolbar");
                assertEquals(10, toolbar.getItems().size());
                int markersWithLinks = 0;
                for (Node node : toolbar.getItems()) {
                    ContextHelpView.HelpMarker marker = assertInstanceOf(ContextHelpView.HelpMarker.class,
                            node.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY));
                    if (marker.getUrl() != null) {
                        markersWithLinks++;
                    }
                }
                assertTrue(markersWithLinks > 0 && markersWithLinks < toolbar.getItems().size(),
                        "Only some toolbar markers should have example URLs");
                TextArea editor = (TextArea) root.lookup("#editor-input");
                assertInstanceOf(ContextHelpView.HelpMarker.class, editor.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY));
                ((Button) toolbar.getItems().get(0)).fire();
                assertTrue(editor.getText().isEmpty());
                for (String id : new String[]{"#left-actions", "#right-actions", "#bottom-actions"}) {
                    Pane group = (Pane) root.lookup(id);
                    assertFalse(group.getChildren().isEmpty());
                    for (Node node : group.getChildren()) {
                        assertInstanceOf(ContextHelpView.HelpMarker.class, node.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY));
                    }
                }
                ((Button) root.lookup("#show-help")).fire();
                ContextHelpView contextHelpView = (ContextHelpView) root.lookup(".context-help-view");
                assertSame(root.lookup("#context-help-tabs"), contextHelpView.getHelpTarget());
                Timeline waitForMarkers = new Timeline();
                waitForMarkers.getKeyFrames().add(new KeyFrame(Duration.millis(50), event -> {
                    if (contextHelpView.lookupAll(".marker-view").size() != 22) {
                        return;
                    }
                    waitForMarkers.stop();
                    try {
                        contextHelpView.requestLayout();
                        contextHelpView.layout();
                        assertFalse(hasHelpTitle(contextHelpView, "Project name"));
                        assertFalse(hasHelpTitle(contextHelpView, "Tasks"));
                        boolean linkSeen = assertVisibleLinesMeetTitles(contextHelpView);
                        Button next = (Button) contextHelpView.lookup(".help-next-page");
                        assertFalse(next.isDisabled());
                        next.fire();
                        contextHelpView.layout();
                        linkSeen |= assertVisibleLinesMeetTitles(contextHelpView);
                        assertTopLaneFollowsTargets(contextHelpView);
                        while (!next.isDisabled()) {
                            next.fire();
                            contextHelpView.layout();
                            linkSeen |= assertVisibleLinesMeetTitles(contextHelpView);
                        }
                        assertTrue(linkSeen, "The Link marker must be checked");
                        finished.complete(null);
                    } catch (Throwable ex) {
                        finished.completeExceptionally(ex);
                    } finally {
                        contextHelpView.hideHelp();
                        stage.hide();
                    }
                }));
                waitForMarkers.setCycleCount(400);
                waitForMarkers.setOnFinished(event -> {
                    finished.completeExceptionally(new AssertionError("Help markers did not appear"));
                    stage.hide();
                });
                waitForMarkers.play();
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
                stage.hide();
            }
        });
        finished.get(30, TimeUnit.SECONDS);
    }

    @Test
    void eachTabShowsItsOwnContextHelp() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new ContextHelpViewApp().start(stage);
                Parent root = stage.getScene().getRoot();
                TabPane tabs = (TabPane) root.lookup("#context-help-tabs");
                assertNotNull(tabs);
                assertEquals(3, tabs.getTabs().size());
                assertSame(root.lookup("#editor-client"), tabs.getTabs().get(0).getContent());
                ContextHelpView help = (ContextHelpView) root.lookup(".context-help-view");
                Button showHelp = (Button) root.lookup("#show-help");
                String[] expectedTitles = {"Project name", "Tasks"};
                int[] index = {1};
                tabs.getSelectionModel().select(index[0]);
                root.applyCss();
                root.layout();
                showHelp.fire();
                assertSame(tabs, help.getHelpTarget());

                Timeline waitForMarkers = new Timeline();
                waitForMarkers.getKeyFrames().add(new KeyFrame(Duration.millis(50), event -> {
                    if (help.lookupAll(".marker-view").isEmpty()) {
                        return;
                    }
                    try {
                        help.requestLayout();
                        help.layout();
                        String expectedTitle = expectedTitles[index[0] - 1];
                        assertFalse(hasHelpTitle(help, "Cut"));
                        assertFalse(hasHelpTitle(help, expectedTitles[2 - index[0]]));
                        Button next = (Button) help.lookup(".help-next-page");
                        boolean found;
                        do {
                            found = help.lookupAll(".text-scroll-pane").stream()
                                    .filter(Node::isVisible)
                                    .map(ScrollPane.class::cast)
                                    .map(scroll -> (Label) ((VBox) scroll.getContent()).getChildren().get(0))
                                    .anyMatch(label -> expectedTitle.equals(label.getText()));
                            if (found || next.isDisabled()) {
                                break;
                            }
                            next.fire();
                            help.layout();
                        } while (true);
                        assertTrue(found, "The selected tab's help should show " + expectedTitle);
                        if (index[0] == 1) {
                            help.hideHelp();
                            index[0] = 2;
                            tabs.getSelectionModel().select(index[0]);
                            root.applyCss();
                            root.layout();
                            showHelp.fire();
                            assertSame(tabs, help.getHelpTarget());
                        } else {
                            waitForMarkers.stop();
                            Node tasks = ((Parent) tabs.getTabs().get(2).getContent()).lookup("#task-list");
                            Node markerView = markerViewForTitle(help, expectedTitle);
                            markerView.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1,
                                    MouseButton.PRIMARY, 1, false, false, false, false,
                                    false, false, false, false, false, false, null));
                            IntroductionOverlay overlay = (IntroductionOverlay) root.lookup(".introduction-overlay");
                            assertTrue(overlay.isVisible());
                            assertNull(help.getHelpTarget());
                            root.applyCss();
                            root.layout();
                            overlay.layout();
                            Node highlight = overlay.lookup(".introduction-highlight");
                            Bounds actual = highlight.localToScene(highlight.getBoundsInLocal());
                            Bounds target = tasks.localToScene(tasks.getBoundsInLocal());
                            assertEquals(target.getMinX() - 3, actual.getMinX(), 1);
                            assertEquals(target.getMinY() - 3, actual.getMinY(), 1);
                            assertEquals(target.getMaxX() + 3, actual.getMaxX(), 1);
                            assertEquals(target.getMaxY() + 3, actual.getMaxY(), 1);
                            overlay.dismiss();
                            finished.complete(null);
                            help.hideHelp();
                            stage.hide();
                        }
                    } catch (Throwable ex) {
                        waitForMarkers.stop();
                        finished.completeExceptionally(ex);
                        help.hideHelp();
                        stage.hide();
                    }
                }));
                waitForMarkers.setCycleCount(400);
                waitForMarkers.setOnFinished(event -> {
                    finished.completeExceptionally(new AssertionError("Tab help markers did not appear"));
                    stage.hide();
                });
                waitForMarkers.play();
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
                stage.hide();
            }
        });
        finished.get(30, TimeUnit.SECONDS);
    }

    @Test
    void resizingDoesNotProduceExcessiveMarkerDetours() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new ContextHelpViewApp().start(stage);
                Parent root = stage.getScene().getRoot();
                ((Button) root.lookup("#show-help")).fire();
                ContextHelpView pane = (ContextHelpView) root.lookup(".context-help-view");
                Timeline waitForMarkers = new Timeline();
                waitForMarkers.getKeyFrames().add(new KeyFrame(Duration.millis(50), event -> {
                    if (pane.lookupAll(".marker-view").size() != 22) {
                        return;
                    }
                    waitForMarkers.stop();
                    stage.setWidth(1350);
                    stage.setHeight(1034);
                    Timeline waitForResize = new Timeline(new KeyFrame(Duration.millis(300), resize -> {
                        try {
                            pane.requestLayout();
                            pane.layout();
                            Button next = (Button) pane.lookup(".help-next-page");
                            boolean cutSeen = false;
                            do {
                                cutSeen |= assertNoExcessiveDetours(pane);
                                if (next.isDisabled()) {
                                    break;
                                }
                                next.fire();
                                pane.layout();
                            } while (true);
                            assertTrue(cutSeen, "The resized Cut marker must be checked");
                            finished.complete(null);
                        } catch (Throwable ex) {
                            finished.completeExceptionally(ex);
                        } finally {
                            pane.hideHelp();
                            stage.hide();
                        }
                    }));
                    waitForResize.play();
                }));
                waitForMarkers.setCycleCount(400);
                waitForMarkers.setOnFinished(event -> {
                    finished.completeExceptionally(new AssertionError("Help markers did not appear"));
                    stage.hide();
                });
                waitForMarkers.play();
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
                stage.hide();
            }
        });
        finished.get(30, TimeUnit.SECONDS);
    }

    @Test
    void clickingMarkerHighlightsLiveEditorControl() throws Exception {
        CompletableFuture<Void> finished = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new ContextHelpViewApp().start(stage);
                Parent root = stage.getScene().getRoot();
                ToolBar toolbar = (ToolBar) root.lookup("#editor-toolbar");
                Node target = toolbar.getItems().get(0);
                ContextHelpView.HelpMarker marker = (ContextHelpView.HelpMarker) target.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY);
                ((Button) root.lookup("#show-help")).fire();
                ContextHelpView pane = (ContextHelpView) root.lookup(".context-help-view");
                Timeline waitForMarkers = new Timeline();
                waitForMarkers.getKeyFrames().add(new KeyFrame(Duration.millis(50), event -> {
                    if (pane.lookupAll(".marker-view").size() != 22) {
                        return;
                    }
                    waitForMarkers.stop();
                    try {
                        pane.requestLayout();
                        pane.layout();
                        Node markerView = markerViewForTitle(pane, marker.getTitle());
                        markerView.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1,
                                MouseButton.PRIMARY, 1, false, false, false, false,
                                false, false, false, false, false, false, null));
                        IntroductionOverlay overlay = (IntroductionOverlay) root.lookup(".introduction-overlay");
                        assertNotNull(overlay);
                        assertTrue(overlay.isVisible());
                        assertNull(pane.getHelpTarget());
                        root.applyCss();
                        root.layout();
                        overlay.layout();
                        assertEquals(marker.getTitle(), ((Label) overlay.lookup(".introduction-title")).getText());
                        assertEquals(marker.getDescription(), ((Label) overlay.lookup(".introduction-description")).getText());
                        Node highlight = overlay.lookup(".introduction-highlight");
                        assertTrue(highlight.isVisible());
                        Bounds highlightBounds = highlight.localToScene(highlight.getBoundsInLocal());
                        Bounds targetBounds = target.localToScene(target.getBoundsInLocal());
                        assertEquals(targetBounds.getMinX() - 3, highlightBounds.getMinX(), 1);
                        assertEquals(targetBounds.getMinY() - 3, highlightBounds.getMinY(), 1);
                        assertEquals(targetBounds.getMaxX() + 3, highlightBounds.getMaxX(), 1);
                        assertEquals(targetBounds.getMaxY() + 3, highlightBounds.getMaxY(), 1);
                        Timeline waitForFade = new Timeline();
                        waitForFade.getKeyFrames().add(new KeyFrame(Duration.millis(50), fadeEvent -> {
                            if (pane.isVisible()) {
                                return;
                            }
                            waitForFade.stop();
                            try {
                                assertTrue(overlay.isVisible());
                                ((Button) overlay.lookup("#introduction-next")).fire();
                                assertFalse(overlay.isVisible());
                                ((Button) root.lookup("#show-help")).fire();
                                assertSame(root.lookup("#context-help-tabs"), pane.getHelpTarget());
                                finished.complete(null);
                            } catch (Throwable ex) {
                                finished.completeExceptionally(ex);
                            } finally {
                                pane.hideHelp();
                                stage.hide();
                            }
                        }));
                        waitForFade.setCycleCount(100);
                        waitForFade.setOnFinished(fadeEvent -> {
                            finished.completeExceptionally(new AssertionError("Help overlay did not fade out"));
                            stage.hide();
                        });
                        waitForFade.play();
                    } catch (Throwable ex) {
                        finished.completeExceptionally(ex);
                        pane.hideHelp();
                        stage.hide();
                    }
                }));
                waitForMarkers.setCycleCount(400);
                waitForMarkers.setOnFinished(event -> {
                    finished.completeExceptionally(new AssertionError("Help markers did not appear"));
                    stage.hide();
                });
                waitForMarkers.play();
            } catch (Throwable ex) {
                finished.completeExceptionally(ex);
                stage.hide();
            }
        });
        finished.get(30, TimeUnit.SECONDS);
    }

    private static boolean hasHelpTitle(ContextHelpView pane, String titleText) {
        return pane.lookupAll(".text-scroll-pane").stream()
                .map(ScrollPane.class::cast)
                .map(scroll -> (Label) ((VBox) scroll.getContent()).getChildren().get(0))
                .anyMatch(label -> titleText.equals(label.getText()));
    }

    private static Node markerViewForTitle(ContextHelpView pane, String titleText) {
        ScrollPane textPane = pane.lookupAll(".text-scroll-pane").stream()
                .filter(Node::isVisible)
                .map(ScrollPane.class::cast)
                .filter(scroll -> titleText.equals(((Label) ((VBox) scroll.getContent()).getChildren().get(0)).getText()))
                .findFirst().orElseThrow();
        textPane.layout();
        VBox box = (VBox) textPane.getContent();
        box.layout();
        Bounds title = box.getChildren().get(0).localToScene(box.getChildren().get(0).getLayoutBounds());
        Path path = pane.lookupAll(".marker-line").stream().filter(Node::isVisible).map(Path.class::cast)
                .filter(line -> {
                    LineTo end = (LineTo) line.getElements().get(line.getElements().size() - 1);
                    return touches(title, line.localToScene(end.getX(), end.getY()));
                }).findFirst().orElseThrow();
        MoveTo start = (MoveTo) path.getElements().get(0);
        Point2D point = path.localToScene(start.getX(), start.getY());
        return pane.lookupAll(".marker-view").stream().filter(Node::isVisible)
                .filter(view -> {
                    Bounds bounds = view.localToScene(view.getLayoutBounds());
                    return Math.abs(bounds.getCenterX() - point.getX()) < 2
                            && Math.abs(bounds.getCenterY() - point.getY()) < 2;
                }).findFirst().orElseThrow();
    }

    private static boolean assertNoExcessiveDetours(ContextHelpView pane) {
        List<Label> titles = new ArrayList<>();
        for (Node node : pane.lookupAll(".text-scroll-pane")) {
            if (node.isVisible()) {
                ScrollPane scrollPane = (ScrollPane) node;
                scrollPane.layout();
                VBox box = (VBox) scrollPane.getContent();
                box.layout();
                titles.add((Label) box.getChildren().get(0));
            }
        }
        boolean cutSeen = false;
        for (Node node : pane.lookupAll(".marker-line")) {
            if (!node.isVisible()) {
                continue;
            }
            Path path = (Path) node;
            MoveTo move = (MoveTo) path.getElements().get(0);
            Point2D start = path.localToScene(move.getX(), move.getY());
            Point2D previous = start;
            double length = 0;
            for (int i = 1; i < path.getElements().size(); i++) {
                LineTo segment = (LineTo) path.getElements().get(i);
                Point2D point = path.localToScene(segment.getX(), segment.getY());
                length += previous.distance(point);
                previous = point;
            }
            Point2D end = previous;
            Label title = titles.stream()
                    .filter(label -> touches(label.localToScene(label.getLayoutBounds()), end))
                    .findFirst().orElseThrow(() -> new AssertionError("No title for line ending at " + end));
            double direct = Math.abs(start.getX() - end.getX()) + Math.abs(start.getY() - end.getY());
            assertTrue(length <= 2 * direct + 100,
                    title.getText() + " has an excessive detour: " + length + " versus " + direct);
            cutSeen |= "Cut".equals(title.getText());
        }
        return cutSeen;
    }

    private static boolean assertVisibleLinesMeetTitles(ContextHelpView pane) {
        List<Label> titles = new ArrayList<>();
        for (Node node : pane.lookupAll(".text-scroll-pane")) {
            if (node.isVisible()) {
                ScrollPane scrollPane = (ScrollPane) node;
                scrollPane.layout();
                VBox box = (VBox) scrollPane.getContent();
                box.layout();
                Label title = (Label) box.getChildren().get(0);
                titles.add(title);
            }
        }
        int lines = 0;
        boolean linkSeen = false;
        for (Node node : pane.lookupAll(".marker-line")) {
            if (node.isVisible()) {
                Path path = (Path) node;
                LineTo end = (LineTo) path.getElements().get(path.getElements().size() - 1);
                Point2D point = path.localToScene(end.getX(), end.getY());
                Label title = titles.stream()
                        .filter(label -> touches(label.localToScene(label.getLayoutBounds()), point))
                        .findFirst().orElseThrow(() -> new AssertionError("Line endpoint does not meet a title: " + point));
                Bounds bounds = title.localToScene(title.getLayoutBounds());
                int last = path.getElements().size() - 1;
                Point2D previous;
                if (last == 1) {
                    MoveTo start = (MoveTo) path.getElements().get(0);
                    previous = path.localToScene(start.getX(), start.getY());
                } else {
                    LineTo prior = (LineTo) path.getElements().get(last - 1);
                    previous = path.localToScene(prior.getX(), prior.getY());
                }
                double stroke = path.getStrokeWidth() / 2;
                boolean vertical = Math.abs(previous.getX() - point.getX()) < .01
                        && (Math.abs(point.getX() - stroke - bounds.getMinX()) < .1
                        || Math.abs(point.getX() + stroke - bounds.getMaxX()) < .1);
                boolean horizontal = Math.abs(previous.getY() - point.getY()) < .01
                        && (Math.abs(point.getY() - stroke - bounds.getMinY()) < .1
                        || Math.abs(point.getY() + stroke - bounds.getMaxY()) < .1);
                assertTrue(vertical || horizontal, "Final line segment does not align with " + title.getText()
                        + ": " + previous + " -> " + point + ", title " + bounds);
                linkSeen |= "Link".equals(title.getText());
                lines++;
            }
        }
        assertTrue(lines > 0);
        return linkSeen;
    }

    private static boolean touches(Bounds bounds, Point2D point) {
        double epsilon = 1.5;
        boolean withinX = point.getX() >= bounds.getMinX() - epsilon && point.getX() <= bounds.getMaxX() + epsilon;
        boolean withinY = point.getY() >= bounds.getMinY() - epsilon && point.getY() <= bounds.getMaxY() + epsilon;
        return withinX && (Math.abs(point.getY() - bounds.getMinY()) <= epsilon
                || Math.abs(point.getY() - bounds.getMaxY()) <= epsilon)
                || withinY && (Math.abs(point.getX() - bounds.getMinX()) <= epsilon
                || Math.abs(point.getX() - bounds.getMaxX()) <= epsilon);
    }

    private static void assertTopLaneFollowsTargets(ContextHelpView pane) {
        ImageView image = pane.lookupAll("*").stream().filter(ImageView.class::isInstance)
                .map(ImageView.class::cast).findFirst().orElseThrow();
        double imageTop = image.localToScene(image.getLayoutBounds()).getMinY();
        List<Bounds> titles = new ArrayList<>();
        for (Node node : pane.lookupAll(".text-scroll-pane")) {
            if (node.isVisible()) {
                ScrollPane scrollPane = (ScrollPane) node;
                VBox box = (VBox) scrollPane.getContent();
                Label title = (Label) box.getChildren().get(0);
                Bounds bounds = title.localToScene(title.getLayoutBounds());
                if (bounds.getMaxY() <= imageTop) {
                    titles.add(bounds);
                }
            }
        }
        List<double[]> positions = new ArrayList<>();
        for (Node node : pane.lookupAll(".marker-line")) {
            if (node.isVisible()) {
                Path path = (Path) node;
                MoveTo start = (MoveTo) path.getElements().get(0);
                LineTo end = (LineTo) path.getElements().get(path.getElements().size() - 1);
                Point2D target = path.localToScene(start.getX(), start.getY());
                Point2D endpoint = path.localToScene(end.getX(), end.getY());
                titles.stream().filter(bounds -> touches(bounds, endpoint)).findFirst()
                        .ifPresent(bounds -> positions.add(new double[]{target.getX(), bounds.getMinX()}));
            }
        }
        positions.sort(Comparator.comparingDouble(position -> position[0]));
        assertTrue(positions.size() >= 2, "The page should contain multiple top-lane markers");
        for (int i = 1; i < positions.size(); i++) {
            assertTrue(positions.get(i - 1)[1] <= positions.get(i)[1],
                    "Top-lane labels must follow their targets from left to right");
        }
    }
}
