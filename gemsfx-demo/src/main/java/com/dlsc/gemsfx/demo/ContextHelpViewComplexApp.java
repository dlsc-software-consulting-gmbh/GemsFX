package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.IntroductionOverlay;
import com.dlsc.gemsfx.help.ContextHelpView;
import com.dlsc.gemsfx.help.ContextHelpView.HelpMarker;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Demonstrates help markers throughout a crowded editor interface.
 */
public class ContextHelpViewComplexApp extends GemApplication {

    private String savedText = "";

    @Override
    public void start(Stage stage) {
        super.start(stage);

        TextArea editor = new TextArea("Project notes\n\nWrite your notes here.");
        editor.setId("editor-input");
        editor.setWrapText(true);
        HelpMarker.create(editor).withTitle("Document editor")
                .withDescription("Write and edit the document here. Select text to use the toolbar actions.")
                .withURL("https://example.com/help/editor");
        savedText = editor.getText();

        ToolBar toolbar = new ToolBar(
                action("New", "Start a new empty document.", "https://example.com/help/new", editor::clear),
                action("Undo", "Undo the most recent edit.", "https://example.com/help/undo", editor::undo),
                action("Redo", "Redo the most recently undone edit.", editor::redo),
                action("Cut", "Cut the selected text to the clipboard.", editor::cut),
                action("Copy", "Copy the selected text to the clipboard.", editor::copy),
                action("Paste", "Paste text from the clipboard.", editor::paste),
                action("Select all", "Select the entire document.", editor::selectAll),
                action("Uppercase", "Convert the selected text to uppercase.",
                        () -> editor.replaceSelection(editor.getSelectedText().toUpperCase(Locale.ROOT))),
                action("Lowercase", "Convert the selected text to lowercase.",
                        () -> editor.replaceSelection(editor.getSelectedText().toLowerCase(Locale.ROOT))),
                action("Date", "Insert today's date at the caret.", "https://example.com/help/date",
                        () -> editor.insertText(editor.getCaretPosition(), LocalDate.now().toString())));
        toolbar.setId("editor-toolbar");

        VBox left = new VBox(8,
                action("Heading", "Insert a section heading.", () -> insert(editor, "\n# Heading\n")),
                action("Bullet", "Insert a bulleted list item.", () -> insert(editor, "\n- Item")),
                action("Quote", "Insert a quotation.", () -> insert(editor, "\n> Quote")),
                action("Divider", "Insert a section divider.", () -> insert(editor, "\n---\n")));
        left.setId("left-actions");
        left.setPadding(new Insets(10));

        VBox right = new VBox(8,
                action("Task", "Insert a task item.", () -> insert(editor, "\n[ ] Task")),
                action("Note", "Insert a note.", () -> insert(editor, "\nNote: ")),
                action("Link", "Insert a link placeholder.", () -> insert(editor, "[link](https://)")),
                action("Code", "Insert a code block.", () -> insert(editor, "\n```\n\n```\n")));
        right.setId("right-actions");
        right.setPadding(new Insets(10));

        Label status = new Label("Ready");
        HBox bottom = new HBox(8,
                action("Save", "Save the current document in this demo.", () -> {
                    savedText = editor.getText();
                    status.setText("Saved");
                }),
                action("Revert", "Restore the last saved document.", () -> {
                    editor.setText(savedText);
                    status.setText("Restored");
                }),
                action("Clear", "Remove all text from the document.", editor::clear));
        bottom.setId("bottom-actions");
        bottom.setAlignment(Pos.CENTER_RIGHT);
        bottom.setPadding(new Insets(10));
        HBox statusBar = new HBox(status);
        statusBar.setPadding(new Insets(0, 10, 10, 10));

        BorderPane client = new BorderPane(editor, toolbar, right, new VBox(bottom, statusBar), left);
        client.setStyle("-fx-background-color: white;");
        client.setId("editor-client");
        VBox.setVgrow(client, Priority.ALWAYS);

        ContextHelpView contextHelpView = new ContextHelpView();
        IntroductionOverlay introduction = new IntroductionOverlay();
        contextHelpView.setOnMarkerClicked((node, marker) -> {
            contextHelpView.hideHelp();
            introduction.getSteps().setAll(new IntroductionOverlay.Step(
                    marker.getTitle(), marker.getDescription(), () -> node));
            introduction.start();
        });
        Button showHelp = new Button("Show help");
        showHelp.setId("show-help");
        showHelp.setOnAction(event -> contextHelpView.showHelp(client));
        HBox controls = new HBox(12, showHelp);
        controls.setAlignment(Pos.CENTER_RIGHT);
        controls.setPadding(new Insets(10));

        StackPane root = new StackPane(new VBox(controls, client), contextHelpView, introduction);
        stage.setTitle("Context Help View - Complex Editor");
        stage.setScene(new Scene(root, 1100, 700));
        stage.show();
    }

    private static Button action(String title, String description, Runnable runnable) {
        return action(title, description, null, runnable);
    }

    private static Button action(String title, String description, String url, Runnable runnable) {
        Button button = new Button(title);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> runnable.run());
        HelpMarker.create(button).withTitle(title).withDescription(description).withURL(url);
        return button;
    }

    private static void insert(TextArea editor, String text) {
        editor.insertText(editor.getCaretPosition(), text);
        editor.requestFocus();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
