"""Content of the ContextHelpView developer manual."""

from manualkit import (
    Bullets, Callout, Chapter, Code, Figure, Manual, PageBreak, Para, Property,
    PropertyTable, Section, Table,
)

G = "context-help-view"

MANUAL = Manual(
    control="ContextHelpView",
    package="com.dlsc.gemsfx",
    subtitle="Annotated snapshots for contextual application help",
    abstract=(
        "ContextHelpView presents an annotated snapshot of a live JavaFX node. "
        "This manual explains how to attach markers, select visible content, "
        "respond to clicks, and style the resulting overlay."
    ),
    cover_svg=f"{G}/cover.svg",
    cover_caption="Help markers explain elements in a snapshot of the application.",
    chapters=[
        Chapter("Introduction", [
            Para(
                "<b>ContextHelpView</b> is an overlay control that snapshots a target node and "
                "discovers help markers attached to that node and its visible descendants. It arranges "
                "annotations around the snapshot and splits them into pages as needed."
            ),
            Bullets([
                "Attach a title, description and optional URL to each annotated node.",
                "Show help for an entire container, including the currently visible content of a tab or scroll pane.",
                "Optionally respond to marker clicks with the original live node.",
                "Customize the wrapper, snapshot, reflection, annotations and pagination with CSS.",
            ]),
            Callout(
                "The help view displays a snapshot, not an interactive copy of the application. "
                "The live UI remains the source of the marker nodes.", kind="note",
            ),
            Section("Maven dependency"),
            Code("""<dependency>
    <groupId>com.dlsc.gemsfx</groupId>
    <artifactId>gemsfx</artifactId>
    <version>4.18.1</version>
</dependency>"""),
        ]),
        Chapter("Getting started", [
            Para("Place the control above your application content in a StackPane. Attach markers "
                 "before showing help, then pass a laid-out node in the scene to showHelp."),
            Code("""import com.dlsc.gemsfx.ContextHelpView;
import com.dlsc.gemsfx.ContextHelpView.HelpMarker;

TextField name = new TextField();
Button save = new Button("Save");
VBox form = new VBox(10, name, save);

HelpMarker.create(name)
        .withTitle("Project name")
        .withDescription("Enter a name for the project.");
HelpMarker.create(save)
        .withTitle("Save")
        .withDescription("Save the changes.");

ContextHelpView help = new ContextHelpView();
Button showHelp = new Button("Show help");
showHelp.setOnAction(event -> help.showHelp(form));
StackPane root = new StackPane(
        new VBox(showHelp, form), help);""",
                 caption="Attach the root to a scene, show and lay out the stage, then open help."),
            Para(
                "Call showHelp on the JavaFX application thread. The target must be non-null, "
                "attached to a scene and laid out. Calling showHelp again for the same target "
                "takes a fresh snapshot; hideHelp closes the overlay. Clicking the overlay "
                "background also hides it."
            ),
        ]),
        Chapter("Anatomy", [
            Figure(f"{G}/cover.svg", "A target snapshot, marker handles, annotations and page controls."),
            Table(["Part", "Purpose"], [
                ["Snapshot", "A captured image of the target, optionally surrounded by a border and background."],
                ["Marker handle", "Marks a node in the snapshot; optional primary-click callback receives the live node."],
                ["Annotation", "Title, description and optional link, connected to a marker by a line."],
                ["Page controls", "Previous and next arrows and page dots appear when annotations need multiple pages."],
            ], widths=[25, 75]),
            Para("The view automatically lays out annotations around the snapshot. Its content retains "
                 "at least 20 pixels of space at the view edges, and the snapshot shrinks when needed."),
        ]),
        Chapter("Markers and interaction", [
            Section("Creating and updating markers"),
            Para(
                "HelpMarker.create(node) stores a new marker in the node's properties under "
                "ContextHelpView.HELP_CONTEXT_KEY, replacing any previous value. The same marker can "
                "be placed in multiple node property maps; each visible node gets its own handle."
            ),
            PropertyTable([
                Property("title", "StringProperty", "Title", "Annotation title; use withTitle to configure."),
                Property("description", "StringProperty", "empty string", "Description text; use withDescription to configure."),
                Property("url", "StringProperty", "null", "Optional URL; use withURL to configure. A valid URL displays a link icon."),
            ]),
            Para("Marker properties are observable. The visible title, description and link update "
                 "when their values change. Remove the property-map entry to detach a marker."),
            Code("""node.getProperties().remove(
        ContextHelpView.HELP_CONTEXT_KEY);
help.showHelp(form); // refresh the snapshot and markers"""),
            Section("Responding to marker clicks"),
            Code("""help.setOnMarkerClicked((node, marker) -> {
    help.hideHelp();
    // Highlight or focus the original live node.
    System.out.println(marker.getTitle());
});"""),
            Para("The callback receives the live node and its marker on primary-button clicks. "
                 "When a callback is installed, handles show a hand cursor and a hover highlight. "
                 "The demo combines this callback with IntroductionOverlay to highlight the node."),
            Callout("A link icon attempts to open its valid URL using the desktop browser; "
                    "opening depends on desktop support.", kind="note"),
        ]),
        Chapter("Traversal and visibility", [
            Figure(f"{G}/traversal.svg", "Discovery follows visible branches and captures marker positions with the snapshot."),
            Para(
                "The default traversal skips invisible or fully transparent nodes and their descendants. "
                "It omits markers outside the snapshot, scene or ancestor clips; partially clipped "
                "markers point to the visible portion. Standard TabPane content wrappers hide inactive "
                "tabs, and scroll-pane viewport clips exclude scrolled-out content."
            ),
            Callout(
                "Clip intersections use axis-aligned bounds, so nonrectangular or transformed clips "
                "are approximate. The traversal does not detect occlusion by overlapping siblings.",
                kind="warning",
            ),
            PageBreak(),
            Section("Custom subtree filtering"),
            Code("""help.setTraversalPredicate(node ->
        !node.getStyleClass().contains("no-context-help"));
help.showHelp(container);

// Remove the additional filter:
help.setTraversalPredicate(null);"""),
            Para(
                "Returning false prunes the node and its whole subtree. The predicate is applied when "
                "showHelp is called; null imposes no extra restriction. Target and marker positions are "
                "captured with the snapshot, so reopen or refresh help after selecting a tab, scrolling, "
                "moving nodes or changing the predicate."
            ),
            Section("Checking whether help exists"),
            Code("""import com.dlsc.gemsfx.util.ContextHelpAvailable;

showHelp.visibleProperty().bind(
        ContextHelpAvailable.helpAvailable(form));"""),
            Para(
                "ContextHelpAvailable observes whether any marker exists in the tree. Its one-time "
                "isHelpAvailable(node) check avoids creating listeners. Both include hidden and "
                "otherwise filtered markers, so availability does not guarantee a visible annotation."
            ),
        ]),
        Chapter("Control API", [
            PropertyTable([
                Property("helpTarget", "ReadOnlyObjectProperty&lt;Node&gt;", "null", "Current target; use showHelp and hideHelp to change it."),
                Property("onMarkerClicked", "ObjectProperty&lt;BiConsumer&lt;Node, HelpMarker&gt;&gt;", "null", "Optional callback for primary clicks on marker handles."),
                Property("traversalPredicate", "ObjectProperty&lt;Predicate&lt;Node&gt;&gt;", "null", "Optional filter that prunes rejected subtrees at snapshot time."),
                Property("wrapped", "BooleanProperty", "true", "Enables the snapshot wrapper; applied next time help is shown."),
                Property("wrapBorderColor", "ObjectProperty&lt;Paint&gt;", "grey", "Wrapper border paint; changes apply to the displayed wrapper."),
                Property("wrapBackgroundColor", "ObjectProperty&lt;Paint&gt;", "white", "Background behind transparent snapshot pixels; changes apply immediately."),
                Property("wrapInsets", "ObjectProperty&lt;Insets&gt;", "10 on each side", "Wrapper border widths at the next snapshot; negative values are treated as zero."),
                Property("snapshotScale", "DoubleProperty", "0.65", "Preferred fraction of the view used for the snapshot; clamped to 0.01–1."),
                Property("reflectionFraction", "DoubleProperty", "0.45", "Fraction of the image reflected; zero hides the reflection."),
                Property("reflectionTopOffset", "DoubleProperty", "20", "Gap between the snapshot and its reflection."),
                Property("reflectionTopOpacity", "DoubleProperty", "0.25", "Opacity at the top of the reflection."),
                Property("reflectionBottomOpacity", "DoubleProperty", "0", "Opacity at the bottom of the reflection."),
            ]),
        ]),
        Chapter("Styling", [
            Para("The root style class is context-help-view. Appearance properties are styleable on the "
                 "control, while substructure selectors customize individual elements."),
            Code(""".context-help-view {
    -fx-wrapped: true;
    -fx-wrap-border-color: #3b4b60;
    -fx-wrap-background-color: white;
    -fx-wrap-insets: 10;
    -fx-snapshot-scale: 0.6;
    -fx-reflection-fraction: 0;
}
.context-help-view .marker-line {
    -fx-stroke: deepskyblue;
}"""),
            Para(
                "Other reflection properties are -fx-reflection-top-offset, "
                "-fx-reflection-top-opacity and -fx-reflection-bottom-opacity. "
                "The snapshot wrapper has style class snapshot; snapshot-image identifies its ImageView. "
                "The wrapper's effect can be replaced using CSS."
            ),
            Bullets([
                "background, marker-view, marker-line, text-scroll-pane and text-box",
                "title, description and link-icon",
                "help-page-controls, help-page-arrow, help-page-dots, help-page-dot and dot",
            ]),
            Para(
                "Marker handles support :clickable:hover, page dots support :selected and text boxes "
                "support :aligned-description. Border and background paints update live; changing "
                "wrapped or wrapInsets requires another showHelp call."
            ),
        ]),
        Chapter("Localization and accessibility", [
            Para(
                "Pagination labels and tooltips are resolved using ResourceBundleManager's "
                "CONTEXT_HELP_VIEW bundle. English and German resource bundles provide "
                "accessible.text.previous-page, accessible.text.next-page, accessible.text.page "
                "and accessible.text.current-page. The view uses the PARENT accessible role."
            ),
        ]),
        Chapter("Recipes", [
            Section("Help for the selected tab"),
            Code("""// Inactive standard TabPane content is hidden automatically.
showHelp.setOnAction(event -> help.showHelp(tabs));"""),
            Para("Reopen help after selecting another tab to capture the new selection."),
            Section("Different backgrounds"),
            Code("""help.setWrapBorderColor(Color.DARKSLATEGRAY);
help.setWrapBackgroundColor(Color.WHITE);
help.setWrapInsets(new Insets(10));
help.showHelp(content);"""),
        ]),
        Chapter("See also", [
            Para(
                "Explore ContextHelpViewApp for a multi-tab example with clickable markers. "
                "IntroductionOverlay provides a guided highlight of a live node. "
                "ContextHelpAvailable observes marker availability."
            ),
        ]),
    ],
)
