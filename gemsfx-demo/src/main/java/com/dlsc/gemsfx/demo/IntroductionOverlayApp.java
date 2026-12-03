package com.dlsc.gemsfx.demo;

import com.dlsc.gemsfx.IntroductionOverlay;
import com.dlsc.gemsfx.TextView;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Demonstrates a guided introduction over a small application layout.
 */
public class IntroductionOverlayApp extends GemApplication {

    @Override
    public void start(Stage stage) {
        super.start(stage);

        TextField search = new TextField();
        search.setPromptText("Search projects");
        Button create = new Button("New project");
        Button introduction = new Button("Show introduction");
        HBox toolbar = new HBox(10, search, create, introduction);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(16));

        ListView<String> projects = new ListView<>();
        projects.getItems().addAll("Website redesign", "Product launch", "Customer research");
        Label heading = new Label("Your projects");
        VBox content = new VBox(10, heading, projects);
        content.setPadding(new Insets(16));
        BorderPane application = new BorderPane(content);
        application.setTop(toolbar);

        TextView customContent = new TextView(
                "Your projects are listed here. Select one to see its details and continue where you left off.\n\n"
                + "This introduction step uses a TextView with multiple lines of text. "
                + "Resize the window to see how its height changes as the text wraps.");

        IntroductionOverlay overlay = new IntroductionOverlay();
        overlay.getSteps().addAll(
                new IntroductionOverlay.Step("Find your work", "Search for a project here.", () -> search),
                new IntroductionOverlay.Step("Start something new", "Create a project with this button.", () -> create),
                new IntroductionOverlay.Step(customContent, () -> projects),
                new IntroductionOverlay.Step("You're ready", "A step can also be shown without a target.", () -> null));
        introduction.setOnAction(event -> overlay.start());

        StackPane root = new StackPane(application, overlay);
        stage.setTitle("Introduction Overlay");
        stage.setScene(new Scene(root, 800, 500));
        stage.show();
        Platform.runLater(overlay::start);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
