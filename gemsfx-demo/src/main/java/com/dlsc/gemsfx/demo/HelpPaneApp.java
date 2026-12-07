package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.help.HelpPane;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker.Direction;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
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
 * Demonstrates the {@link HelpPane} overlay with markers on a small project settings form.
 */
public class HelpPaneApp extends GemApplication {

    private final HelpPane helpPane = new HelpPane();

    @Override
    public void start(Stage stage) {
        super.start(stage);

        Label heading = new Label("Project settings");
        heading.setStyle("-fx-font-size: 1.5em; -fx-font-weight: bold;");

        TextField projectName = new TextField("Website redesign");
        projectName.setId("project-name");
        projectName.setPromptText("Project name");
        projectName.getProperties().put(HelpPane.HELP_CONTEXT_KEY, HelpMarker.create()
                .setTitle("Project name")
                .setDescription("Use a name that makes this project easy to find.")
                .setTextLocation(Side.RIGHT));

        TextField owner = new TextField("Alex Morgan");
        owner.setId("project-owner");
        owner.setPromptText("Project owner");

        Button save = new Button("Save changes");
        save.setId("save-changes");
        save.setDefaultButton(true);
        save.getProperties().put(HelpPane.HELP_CONTEXT_KEY, HelpMarker.create()
                .setTitle("Save your changes")
                .setDescription("Save when you are finished editing the project details.")
                .setLineDirection(Direction.DOWN)
                .setTextLocation(Side.LEFT));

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

        Button showHelp = new Button("Show help");
        showHelp.setOnAction(evt -> helpPane.showHelp(settings));

        HBox toolbar = new HBox(showHelp);
        toolbar.setAlignment(Pos.CENTER_RIGHT);
        toolbar.setPadding(new Insets(16));

        StackPane content = new StackPane(settings, toolbar);
        StackPane.setAlignment(toolbar, Pos.TOP_RIGHT);
        StackPane.setAlignment(settings, Pos.CENTER);

        StackPane root = new StackPane(content, helpPane);
        stage.setTitle("Help Pane");
        stage.setScene(new Scene(root, 800, 500));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
