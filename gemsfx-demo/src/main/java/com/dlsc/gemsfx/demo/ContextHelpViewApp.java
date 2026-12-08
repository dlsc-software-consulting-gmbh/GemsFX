package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.help.ContextHelpAvailable;
import com.dlsc.gemsfx.help.ContextHelpView;
import com.dlsc.gemsfx.help.ContextHelpView.HelpMarker;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Demonstrates the {@link ContextHelpView} overlay with markers on a small project settings form.
 */
public class ContextHelpViewApp extends GemApplication {

    private final ContextHelpView contextHelpView = new ContextHelpView();

    @Override
    public void start(Stage stage) {
        super.start(stage);

        Label heading = new Label("Project settings");
        heading.setStyle("-fx-font-size: 1.5em; -fx-font-weight: bold;");

        TextField projectName = new TextField("Website redesign");
        projectName.setId("project-name");
        projectName.setPromptText("Project name");
        TextField owner = new TextField("Alex Morgan");
        owner.setId("project-owner");
        owner.setPromptText("Project owner");

        Button save = new Button("Save changes");
        save.setId("save-changes");
        save.setDefaultButton(true);
        VBox settings = new VBox(12,
                heading,
                new Label("Project name"), projectName,
                new Label("Project owner"), owner,
                save);
        settings.setStyle("-fx-background-color: white; -fx-border-color: grey;");
        settings.setAlignment(Pos.CENTER_LEFT);
        settings.setPadding(new Insets(24));
        settings.setMaxWidth(420);
        settings.setMaxHeight(Region.USE_PREF_SIZE);

        Button addMarkers = new Button("Add help markers");
        addMarkers.setOnAction(evt -> {
            HelpMarker.create(projectName)
                    .withTitle("Project name")
                    .withDescription("Use a name that makes this project easy to find.")
                    .withURL("https://example.com/help/project-name");
            HelpMarker.create(save)
                    .withTitle("Save your changes")
                    .withDescription("Save when you are finished editing the project details.");
        });

        Button clearMarkers = new Button("Clear help markers");
        clearMarkers.setOnAction(evt -> {
            projectName.getProperties().remove(ContextHelpView.HELP_CONTEXT_KEY);
            save.getProperties().remove(ContextHelpView.HELP_CONTEXT_KEY);
        });

        Button showHelp = new Button("Show help");
        showHelp.disableProperty().bind(ContextHelpAvailable.helpAvailable(settings).not());
        showHelp.setOnAction(evt -> contextHelpView.showHelp(settings));

        HBox toolbar = new HBox(10, addMarkers, clearMarkers, showHelp);
        toolbar.setAlignment(Pos.TOP_RIGHT);
        toolbar.setPadding(new Insets(16));

        StackPane content = new StackPane(settings, toolbar);
        StackPane.setAlignment(toolbar, Pos.TOP_RIGHT);
        StackPane.setAlignment(settings, Pos.CENTER);

        StackPane root = new StackPane(content, contextHelpView);
        stage.setTitle("Context Help View");
        stage.setScene(new Scene(root, 800, 500));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
