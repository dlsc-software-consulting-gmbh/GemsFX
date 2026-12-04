"""Generate illustrations for the IntroductionOverlay manual."""

from pathlib import Path

from manualkit.svgstyle import (
    AMBER, GLASS, INDIGO, INK, INK_SOFT, LABEL_SIZE, MUTED, PAPER,
    SLATE_PALE, TEAL_PALE, TEXT_SIZE, Sketch,
)

OUT = Path(__file__).resolve().parent.parent / "graphics" / "introduction-overlay"


def cover():
    sketch = Sketch(1000, 480, seed=2211)
    sketch.window(55, 35, 890, 400, title="Application", shadow=True)
    sketch.box(70, 90, 280, 280, fill=SLATE_PALE)
    sketch.box(80, 110, 260, 74, fill=TEAL_PALE)
    sketch.text(210, 156, "Search", size=LABEL_SIZE, fill=INK)
    sketch.box(58, 65, 884, 365, fill=GLASS, stroke=None, radius=5, opacity=.55)
    sketch.box(75, 105, 270, 84, fill=TEAL_PALE, stroke=AMBER, radius=0, width=5)
    sketch.text(210, 156, "Search", size=LABEL_SIZE, fill=INK)
    sketch.box(400, 110, 420, 230, fill=PAPER, radius=12, shadow=True)
    sketch.text(440, 155, "1 of 3", size=TEXT_SIZE, anchor="start", fill=INK_SOFT)
    sketch.text(440, 200, "Find your work", size=LABEL_SIZE, anchor="start", fill=INK)
    sketch.text(440, 245, "Search for a project here.", size=TEXT_SIZE, anchor="start", fill=INK_SOFT)
    sketch.text(620, 310, "Skip      Back      Next", size=TEXT_SIZE, fill=INDIGO)
    return sketch


def anatomy():
    sketch = Sketch(1050, 470, seed=2212)
    sketch.window(40, 35, 610, 380, title="Application", shadow=True)
    sketch.box(43, 65, 604, 347, fill=GLASS, stroke=None, radius=5, opacity=.55)
    sketch.box(420, 95, 170, 75, fill=TEAL_PALE, stroke=AMBER, radius=0, width=5)
    sketch.box(75, 155, 270, 190, fill=PAPER, radius=12, shadow=True)
    sketch.text(95, 190, "1 of 3", size=TEXT_SIZE, anchor="start", fill=INK_SOFT)
    sketch.text(95, 235, "Step content", size=LABEL_SIZE, anchor="start", fill=INK)
    sketch.text(95, 310, "Skip    Back    Next", size=TEXT_SIZE, anchor="start", fill=INDIGO)
    labels = [
        (1, "Target highlight", 590, 110, 105),
        (2, "Dimming veil", 620, 190, 190),
        (3, "Content card", 345, 245, 275),
        (4, "Navigation", 345, 310, 360),
    ]
    for number, label, x, y, legend_y in labels:
        sketch.badge(710, legend_y, str(number), fill=INDIGO, size=16)
        sketch.text(745, legend_y + 5, label, size=TEXT_SIZE, anchor="start", fill=INK)
        sketch.arrow(680, legend_y, x, y, bend=.02, stroke=MUTED, width=1.8, head=9)
    return sketch


def generate():
    cover().save(OUT / "cover.svg")
    anatomy().save(OUT / "anatomy.svg")
