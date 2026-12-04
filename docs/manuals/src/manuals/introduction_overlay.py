"""Content of the IntroductionOverlay developer manual."""

from manualkit import Bullets, Callout, Chapter, Code, Figure, Manual, PageBreak, Para, Table

G = "introduction-overlay"

MANUAL = Manual(
    control="IntroductionOverlay",
    package="com.dlsc.gemsfx",
    subtitle="A guided tour for JavaFX application interfaces",
    abstract=(
        "IntroductionOverlay presents an ordered series of steps above application content. "
        "It dims the surrounding interface, highlights a target and displays a navigable card."
    ),
    cover_svg=f"{G}/cover.svg",
    cover_caption="A tour highlights application features one step at a time.",
    chapters=[
        Chapter("Introduction", [
            Para("<b>IntroductionOverlay</b> is a Pane that presents a modal tour over a scene subtree. "
                 "Applications supply the targets and content and decide when to start the tour."),
            Bullets([
                "Each step can show a title and description or an arbitrary JavaFX node.",
                "Back, Next, Finish and Skip navigate or dismiss the tour.",
                "The target is supplied dynamically and may be absent.",
                "The application is responsible for first-run detection and persistence.",
            ]),
        ]),
        Chapter("Getting started", [
            Para("Place the overlay last in a StackPane so that it covers the content, then add steps and start the tour."),
            Code("""Button search = new Button("Search");
Button create = new Button("New project");
VBox content = new VBox(10, search, create);

IntroductionOverlay tour = new IntroductionOverlay();
tour.getSteps().addAll(
    new IntroductionOverlay.Step("Search",
        "Find an existing project.", () -> search),
    new IntroductionOverlay.Step("Create",
        "Start a new project.", () -> create)
);
tour.setOnFinished(() -> System.out.println("Tour dismissed"));

StackPane root = new StackPane(content, tour);
stage.setScene(new Scene(root, 800, 500));
stage.show();
Platform.runLater(tour::start);"""),
            Callout("Start the tour after the content has been attached to the scene and laid out "
                    "so the target can be highlighted.", kind="tip"),
            PageBreak(),
        ]),
        Chapter("Anatomy", [
            Figure(f"{G}/anatomy.svg", "A target, a dimmed background and the step card."),
            Table(["Part", "Purpose"], [
                ["Target", "A supplied node whose visible bounds are outlined."],
                ["Veil", "Four regions dim the area surrounding the target."],
                ["Card", "Shows progress, step content and navigation."],
                ["Navigation", "Back, Next or Finish, and Skip control the tour."],
            ]),
        ]),
        Chapter("API and lifecycle", [
            Table(["API", "Behavior"], [
                ["getSteps()", "Returns the modifiable step list; initially empty."],
                ["start()", "Starts at the first step; does nothing when already visible or the list is empty."],
                ["dismiss()", "Hides an active tour and invokes its completion callback once."],
                ["setOnFinished(Runnable)", "Sets a callback for both finishing and dismissing, including Skip and Escape."],
            ]),
            Para("The step list is copied at the start of a run. Changes to the list during a run apply on the next start. "
                 "The callback does not distinguish Finish from Skip or Escape."),
            Code("""tour.setOnFinished(() -> preferences.putBoolean("intro.seen", true));
if (!preferences.getBoolean("intro.seen", false)) {
    tour.start();
}""", caption="The application owns the persistence policy."),
        ]),
        Chapter("Steps and targets", [
            Para("A step accepts either a title and description or a custom node, plus a non-null "
                 "supplier of the target node. The supplier may return null."),
            Code("""TextView details = new TextView(
    "Select a project to see its details.\\n\\n"
    + "The text can wrap across multiple lines.");
tour.getSteps().add(new IntroductionOverlay.Step(
    details, () -> projectList));
tour.getSteps().add(new IntroductionOverlay.Step(
    "Welcome", "Let's get started.", () -> null));"""),
            Para("A custom content node must not already have a parent when its step is displayed. "
                 "The overlay removes the node from its card when switching steps or dismissing the tour."),
            Callout("When the target is missing, invisible, in another scene, or outside the overlay bounds, "
                    "the card is centered and no highlight is shown."),
        ]),
        Chapter("Layout and interaction", [
            Para("The overlay tracks the current target's bounds, scene transform, scene and ancestor visibility. "
                 "The highlight is clipped to the overlay bounds. Its square border is padded by three pixels."),
            Para("The card is up to 320 pixels wide, with a 16-pixel margin when space permits. "
                 "It is positioned beside the target when possible; otherwise it is centered horizontally. "
                 "Its preferred height is measured at the card width."),
            Bullets([
                "The overlay blocks pointer interaction with content beneath it.",
                "Escape dismisses the tour; Tab and Shift-Tab cycle through focusable card content.",
                "Key events directed outside the overlay are consumed while the tour is active.",
                "On dismissal, the overlay attempts to restore the previous focus owner.",
            ]),
        ]),
        Chapter("Styling", [
            Table(["Style class or ID", "Purpose"], [
                [".introduction-overlay", "Root of the tour."],
                [".introduction-veil", "Dimmed background regions."],
                [".introduction-highlight", "Border around the target."],
                [".introduction-card", "Card background and padding."],
                [".introduction-title, .introduction-description", "Standard text content."],
                [".introduction-progress", "Step counter."],
                ["#introduction-back, #introduction-next, #introduction-skip", "Navigation buttons."],
            ]),
            Code(""".introduction-overlay .introduction-highlight {
    -fx-border-color: darkorange;
}
.introduction-overlay .introduction-card {
    -fx-background-color: white;
}"""),
            Para("For AtlantaFX themes, apply the GemsFXAtlantaFX companion stylesheet to the scene. "
                 "It maps the card, text and highlight to AtlantaFX theme colors."),
        ]),
        Chapter("Localization and accessibility", [
            Para("The introduction-overlay resource bundle contains back, next, finish, skip, progress "
                 "and accessible.role-description. Built-in strings are resolved when the overlay is created; "
                 "application-provided step content is localized by the application."),
            Para("The overlay uses AccessibleRole.PARENT and exposes the localized progress as accessible text. "
                 "Application-set accessible text takes precedence over automatic updates."),
        ]),
        Chapter("See also", [
            Bullets([
                "Demo: IntroductionOverlayApp, available in the GemsFX demo launcher and showcase.",
                "Related control: GlassPane for a general-purpose input-blocking overlay.",
                "API: com.dlsc.gemsfx.IntroductionOverlay and IntroductionOverlay.Step.",
            ]),
        ]),
    ],
)
