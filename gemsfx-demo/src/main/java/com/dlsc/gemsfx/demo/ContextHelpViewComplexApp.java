package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.IntroductionOverlay;
import com.dlsc.gemsfx.ContextHelpView;
import com.dlsc.gemsfx.ContextHelpView.HelpMarker;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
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
 * Demonstrates context help for several application views.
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
        TabPane tabs = new TabPane(
                new Tab("Editor", client),
                new Tab("Project settings", createProjectSettings()),
                new Tab("Tasks", createTasks()));
        tabs.setId("context-help-tabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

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
        showHelp.setOnAction(event -> contextHelpView.showHelp(tabs));
        CheckBox wrapped = new CheckBox("Wrapped snapshot");
        wrapped.setId("wrapped-snapshot");
        contextHelpView.wrappedProperty().bind(wrapped.selectedProperty());
        HBox controls = new HBox(12, wrapped, showHelp);
        controls.setAlignment(Pos.CENTER_RIGHT);
        controls.setPadding(new Insets(10));

        StackPane root = new StackPane(new VBox(controls, tabs), contextHelpView, introduction);
        stage.setTitle("Context Help View - Complex Editor");
        stage.setScene(new Scene(root, 1100, 700));
        stage.show();
    }

    private static VBox createProjectSettings() {
        TextField name = new TextField("Website redesign");
        HelpMarker.create(name).withTitle("Project name")
                .withDescription("Choose a name for this project.");

        TextField owner = new TextField("Alex Morgan");
        HelpMarker.create(owner).withTitle("Project owner")
                .withDescription("Identify the person responsible for the project.");

        ComboBox<String> priority = new ComboBox<>();
        priority.getItems().addAll("Low", "Normal", "High");
        priority.setValue("Normal");
        HelpMarker.create(priority).withTitle("Priority")
                .withDescription("Set the priority used to organize this project.");

        CheckBox notifications = new CheckBox("Send project notifications");
        notifications.setSelected(true);
        HelpMarker.create(notifications).withTitle("Notifications")
                .withDescription("Choose whether this project sends notifications.");

        Label status = new Label("Changes have not been saved.");
        Button save = new Button("Save settings");
        save.setOnAction(event -> status.setText("Settings saved."));
        HelpMarker.create(save).withTitle("Save settings")
                .withDescription("Save the current project settings.");

        VBox settings = new VBox(10, new Label("Project name"), name, new Label("Project owner"), owner,
                new Label("Priority"), priority, notifications, save, status);
        settings.setPadding(new Insets(20));
        settings.setStyle("-fx-background-color: white;");
        return settings;
    }

    private static VBox createTasks() {
        ListView<String> tasks = new ListView<>();
        tasks.setId("task-list");
        tasks.getItems().addAll("Draft the project brief", "Review the design", "Plan the launch");
        HelpMarker.create(tasks).withTitle("Tasks")
                .withDescription("Select a task to review or complete.");
        VBox.setVgrow(tasks, Priority.ALWAYS);

        TextField newTask = new TextField();
        newTask.setPromptText("New task");
        HelpMarker.create(newTask).withTitle("New task")
                .withDescription("Enter the name of a task to add.");
        HBox.setHgrow(newTask, Priority.ALWAYS);

        Button add = new Button("Add task");
        add.setOnAction(event -> {
            String text = newTask.getText().trim();
            if (!text.isEmpty()) {
                tasks.getItems().add(text);
                newTask.clear();
            }
        });
        HelpMarker.create(add).withTitle("Add task")
                .withDescription("Add the entered task to the list.");

        Button complete = new Button("Complete task");
        complete.setOnAction(event -> {
            String selected = tasks.getSelectionModel().getSelectedItem();
            if (selected != null) {
                tasks.getItems().remove(selected);
            }
        });
        HelpMarker.create(complete).withTitle("Complete task")
                .withDescription("Remove the selected task from the list.");

        VBox content = new VBox(10, new Label("Project tasks"), tasks, new HBox(8, newTask, add, complete));
        content.setPadding(new Insets(20));
        content.setStyle("-fx-background-color: white;");
        return content;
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
