package com.dlsc.gemsfx;

import com.dlsc.gemsfx.skins.SearchFieldPopupSkin;
import com.dlsc.gemsfx.util.GemsFXAtlantaFX;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link SearchField}.
 */
public class SearchFieldTest extends FxTestBase {

    @Test
    public void atlantaPopupDistinguishesSelectedSuggestionsForBothFieldTypes() {
        runFx(() -> {
            for (boolean dark : List.of(false, true)) {
                assertAtlantaPopupSelection(new SearchField<>(), dark);
                assertAtlantaPopupSelection(new TagsField<>(), dark);
            }
        });
    }

    private static void assertAtlantaPopupSelection(SearchField<String> field, boolean dark) {
        StackPane root = new StackPane(field);
        String palette = dark
                ? "-color-bg-default: #101010; -color-bg-subtle: #202020;"
                + " -color-fg-default: #eeeeee; -color-fg-subtle: #aaaaaa;"
                + " -color-fg-muted: #aaaaaa; -color-border-default: #444444;"
                + " -color-cell-bg-selected: #ffcc00; -color-cell-fg-selected: #111111;"
                : "-color-bg-default: #ffffff; -color-bg-subtle: #eeeeee;"
                + " -color-fg-default: #222222; -color-fg-subtle: #777777;"
                + " -color-fg-muted: #777777; -color-border-default: #cccccc;"
                + " -color-cell-bg-selected: #336699; -color-cell-fg-selected: #ffffff;";
        Color selectedBackground = Color.web(dark ? "#ffcc00" : "#336699");
        Color selectedForeground = Color.web(dark ? "#111111" : "#ffffff");
        Color foreground = Color.web(dark ? "#eeeeee" : "#222222");
        root.setStyle(palette);
        Scene scene = new Scene(root, 400, 200);
        GemsFXAtlantaFX.applyTo(scene);
        Stage stage = new Stage();
        stage.setScene(scene);
        stage.show();
        try {
            field.update(new ArrayList<>(List.of("alpha", "beta")));
            field.getPopup().show(field);
            @SuppressWarnings("unchecked")
            ListView<String> list = (ListView<String>) ((SearchFieldPopupSkin<?>) field.getPopup().getSkin()).getNode();
            list.getSelectionModel().select(0);
            field.getPopup().getScene().getRoot().applyCss();
            field.getPopup().getScene().getRoot().layout();
            ListCell<?> cell = (ListCell<?>) list.lookupAll(".list-cell").stream()
                    .filter(node -> node instanceof ListCell && ((ListCell<?>) node).getIndex() == 0)
                    .findFirst().orElseThrow(AssertionError::new);
            assertTrue(cell.isSelected());
            assertEquals(selectedBackground, cell.getBackground().getFills().get(0).getFill());
            assertEquals(selectedForeground, cell.getTextFill());
            assertEquals(3, cell.lookupAll(".text").size());
            for (Node text : cell.lookupAll(".text")) {
                assertEquals(selectedForeground, ((Text) text).getFill());
            }
            cell.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), true);
            cell.applyCss();
            assertEquals(selectedBackground, cell.getBackground().getFills().get(0).getFill());
            for (Node text : cell.lookupAll(".text")) {
                assertEquals(selectedForeground, ((Text) text).getFill());
            }
            cell.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), false);
            list.getSelectionModel().select(1);
            cell.applyCss();
            for (Node text : cell.lookupAll(".text")) {
                assertEquals(foreground, ((Text) text).getFill());
            }
        } finally {
            field.getPopup().hide();
            stage.close();
        }
    }

    @Test
    public void testDefaultConstruction() {
        SearchField<String> field = invoke(SearchField::new);
        assertNotNull(field);
        assertNull(field.getSelectedItem());
    }

    @Test
    public void testStyleClass() {
        SearchField<String> field = invoke(SearchField::new);
        assertTrue(field.getStyleClass().contains("search-field"));
    }

    @Test
    public void testGetUserAgentStylesheet() {
        SearchField<String> field = invoke(SearchField::new);
        assertNotNull(field.getUserAgentStylesheet());
    }

    @Test
    public void testCreateDefaultSkin() {
        SearchField<String> field = invoke(SearchField::new);
        layout(field);
        assertNotNull(field.getSkin());
    }

    @Test
    public void testEditorNotNullAfterLayout() {
        SearchField<String> field = invoke(SearchField::new);
        layout(field);
        assertNotNull(field.getEditor());
    }

    @Test
    public void testSelectedItemProperty() {
        SearchField<String> field = invoke(SearchField::new);
        runFx(() -> field.setSelectedItem("hello"));
        assertEquals("hello", field.getSelectedItem());
        assertEquals("hello", field.selectedItemProperty().get());
    }

    @Test
    public void testSuggestions() {
        SearchField<String> field = invoke(SearchField::new);
        // the suggestions list is filled by the search service and exposed read-only
        assertTrue(field.getSuggestions().isEmpty());
        try {
            runFx(() -> field.getSuggestions().add("alpha"));
            fail("the suggestions list must be unmodifiable");
        } catch (UnsupportedOperationException e) {
            // expected
        }
    }

    @Test
    public void testDefaultAddingItemToHistoryOnEnter() {
        SearchField<String> field = invoke(SearchField::new);
        assertTrue(field.isAddingItemToHistoryOnEnter());
    }

    @Test
    public void testDefaultAddingItemToHistoryOnFocusLost() {
        SearchField<String> field = invoke(SearchField::new);
        assertTrue(field.isAddingItemToHistoryOnFocusLost());
    }

    @Test
    public void testDefaultAddingItemToHistoryOnCommit() {
        SearchField<String> field = invoke(SearchField::new);
        assertTrue(field.isAddingItemToHistoryOnCommit());
    }

    @Test
    public void testConverterNotNull() {
        SearchField<String> field = invoke(SearchField::new);
        assertNotNull(field.getConverter());
    }

    @Test
    public void testCustomConverter() {
        SearchField<String> field = invoke(SearchField::new);
        StringConverter<String> conv = new StringConverter<String>() {
            @Override
            public String toString(String object) {
                return object == null ? "" : object.toUpperCase();
            }

            @Override
            public String fromString(String string) {
                return string;
            }
        };
        runFx(() -> field.setConverter(conv));
        assertEquals(conv, field.getConverter());
    }

    @Test
    public void testSearchingFalseByDefault() {
        SearchField<String> field = invoke(SearchField::new);
        assertFalse(field.isSearching());
    }

    @Test
    public void testClear() {
        SearchField<String> field = invoke(SearchField::new);
        runFx(() -> {
            field.getEditor().setText("test");
            field.clear();
        });
        waitForFxEvents();
        assertEquals("", field.getEditor().getText());
    }
}
