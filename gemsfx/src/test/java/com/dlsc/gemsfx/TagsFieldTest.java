package com.dlsc.gemsfx;

import javafx.collections.FXCollections;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link TagsField}.
 */
public class TagsFieldTest extends FxTestBase {

    @Test
    public void initialHeightWithoutWidthDoesNotPutEveryTagOnItsOwnRow() {
        runFx(() -> {
            TagsField<String> field = new TagsField<>();
            field.addTags("alpha", "beta", "gamma", "delta");
            field.setStyle("-fx-padding: 3px 7px 5px 11px;");
            StackPane root = new StackPane(field);
            new Scene(root);
            root.applyCss();

            assertEquals(0, field.getWidth(), 0);
            double initialPref = field.prefHeight(-1);
            double initialMin = field.minHeight(-1);
            assertEquals(field.prefHeight(400), initialPref, 0.01);
            assertEquals(field.minHeight(400), initialMin, 0.01);
            field.resize(400, 200);
            field.layout();

            assertEquals(field.prefHeight(-1), initialPref, 0.01);
            assertEquals(field.minHeight(-1), initialMin, 0.01);
        });
    }

    @Test
    public void heightMeasurementsUseRequestedWidthBeforeAndAfterLayout() {
        runFx(() -> {
            TagsField<String> field = new TagsField<>();
            field.addTags("alpha", "beta", "gamma", "delta", "epsilon", "zeta");
            field.setStyle("-fx-padding: 3px 7px 5px 11px;");
            StackPane root = new StackPane(field);
            new Scene(root);
            root.applyCss();

            double widePref = field.prefHeight(400);
            double narrowPref = field.prefHeight(120);
            double wideMin = field.minHeight(400);
            double narrowMin = field.minHeight(120);
            assertTrue("Tags must wrap at the narrower width", narrowPref > widePref);
            assertTrue("Minimum height must account for wrapping", narrowMin > wideMin);

            field.resize(120, narrowPref);
            field.layout();
            FlowPane flow = (FlowPane) field.lookup(".flow-pane");
            assertTrue(flow.getChildren().stream().allMatch(node ->
                    node.getBoundsInParent().getMaxY() <= flow.getHeight() - flow.getInsets().getBottom() + 0.01));
            assertEquals(widePref, field.prefHeight(400), 0.01);
            assertEquals(narrowPref, field.prefHeight(120), 0.01);
            assertEquals(wideMin, field.minHeight(400), 0.01);
            assertEquals(narrowMin, field.minHeight(120), 0.01);

            field.resize(400, widePref);
            field.layout();
            assertEquals(widePref, field.prefHeight(400), 0.01);
            assertEquals(narrowPref, field.prefHeight(120), 0.01);
        });
    }

    @Test
    public void gridInScrollPaneKeepsFollowingContentStableAfterFirstLayout() {
        runFx(() -> {
            TagsField<String> field = new TagsField<>();
            field.addTags("alpha", "beta", "gamma", "delta", "epsilon", "zeta",
                    "eta", "theta", "iota", "kappa", "lambda", "mu", "nu", "xi", "omicron");
            Label following = new Label("Following content");
            GridPane grid = new GridPane();
            grid.add(field, 0, 0);
            grid.add(following, 0, 1);
            GridPane.setHgrow(field, Priority.ALWAYS);
            ScrollPane scrollPane = new ScrollPane(grid);
            scrollPane.setFitToWidth(true);
            StackPane root = new StackPane(scrollPane);
            new Scene(root, 430, 300);
            root.resize(430, 300);
            root.applyCss();
            root.layout();

            double firstHeight = field.getHeight();
            double firstFollowingY = following.getBoundsInParent().getMinY();
            assertTrue(field.getWidth() > 0);
            root.requestLayout();
            root.layout();

            assertEquals(firstHeight, field.getHeight(), 0.01);
            assertEquals(firstFollowingY, following.getBoundsInParent().getMinY(), 0.01);
        });
    }

    @Test
    public void testDefaultConstruction() {
        TagsField<String> field = invoke(TagsField::new);
        assertNotNull(field);
        assertNotNull(field.getTags());
        assertTrue(field.getTags().isEmpty());
    }

    @Test
    public void testStyleClass() {
        TagsField<String> field = invoke(TagsField::new);
        assertTrue(field.getStyleClass().contains("tags-field"));
    }

    @Test
    public void testGetUserAgentStylesheet() {
        TagsField<String> field = invoke(TagsField::new);
        assertNotNull(field.getUserAgentStylesheet());
    }

    @Test
    public void testCreateDefaultSkin() {
        TagsField<String> field = invoke(TagsField::new);
        layout(field);
        assertNotNull(field.getSkin());
    }

    @Test
    public void testAddTags() {
        TagsField<String> field = invoke(TagsField::new);
        runFx(() -> field.addTags("alpha", "beta"));
        waitForFxEvents();
        assertEquals(2, field.getTags().size());
        assertTrue(field.getTags().contains("alpha"));
        assertTrue(field.getTags().contains("beta"));
    }

    @Test
    public void testRemoveTags() {
        TagsField<String> field = invoke(TagsField::new);
        runFx(() -> field.addTags("alpha", "beta", "gamma"));
        waitForFxEvents();
        runFx(() -> field.removeTags("beta"));
        waitForFxEvents();
        assertFalse(field.getTags().contains("beta"));
        assertEquals(2, field.getTags().size());
    }

    @Test
    public void testClearTags() {
        TagsField<String> field = invoke(TagsField::new);
        runFx(() -> field.addTags("a", "b", "c"));
        waitForFxEvents();
        runFx(field::clearTags);
        waitForFxEvents();
        assertTrue(field.getTags().isEmpty());
    }

    @Test
    public void testSetTagsList() {
        TagsField<String> field = invoke(TagsField::new);
        runFx(() -> field.setTags(FXCollections.observableArrayList("x", "y")));
        waitForFxEvents();
        assertEquals(2, field.getTags().size());
    }

    @Test
    public void testTagSelectionModelNotNull() {
        TagsField<String> field = invoke(TagsField::new);
        assertNotNull(field.getTagSelectionModel());
    }

    @Test
    public void testTagViewFactory() {
        TagsField<String> field = invoke(TagsField::new);
        runFx(() -> field.setTagViewFactory(Label::new));
        assertNotNull(field.getTagViewFactory());
    }

    @Test
    public void testEditorMinWidthProperty() {
        TagsField<String> field = invoke(TagsField::new);
        runFx(() -> field.setEditorMinWidth(50.0));
        assertEquals(50.0, field.getEditorMinWidth(), 0.001);
    }
}
