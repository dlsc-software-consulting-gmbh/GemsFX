"""Cartoon illustrations for the ContextHelpView developer manual."""

from pathlib import Path

from manualkit.svgstyle import (
    AMBER, AMBER_PALE, GLASS, INDIGO, INDIGO_PALE, INK, INK_SOFT,
    PAPER, SLATE_PALE, TEAL, TEAL_PALE, Sketch,
)

OUT = Path(__file__).resolve().parent.parent / "graphics" / "context-help-view"


def cover():
    s = Sketch(1000, 500, seed=64)
    s.window(40, 35, 920, 420, title="Context help")
    s.box(50, 70, 900, 375, fill=GLASS, stroke=None, radius=4)
    s.box(270, 125, 460, 245, fill=PAPER, radius=8, shadow=True)
    s.box(292, 145, 416, 205, fill=SLATE_PALE, radius=5)
    s.box(322, 190, 160, 38, fill=TEAL_PALE, stroke=TEAL, radius=5)
    s.text(402, 215, "Project name", size=19, fill=INK)
    s.box(525, 285, 105, 38, fill=INDIGO_PALE, stroke=INDIGO, radius=5)
    s.text(577, 310, "Save", size=19, fill=INK)
    s.box(70, 152, 165, 37, fill=AMBER_PALE, stroke=AMBER, radius=5)
    s.text(152, 177, "Name", size=20, fill=INK)
    s.text(152, 208, "Identify the project", size=16, fill=PAPER)
    s.arrow(235, 170, 321, 205, bend=0, stroke=AMBER, width=3)
    s.box(765, 284, 145, 37, fill=AMBER_PALE, stroke=AMBER, radius=5)
    s.text(838, 309, "Save", size=20, fill=INK)
    s.arrow(765, 302, 632, 303, bend=0, stroke=AMBER, width=3)
    s.badge(463, 205, "1", fill=AMBER, size=14)
    s.badge(615, 304, "2", fill=AMBER, size=14)
    s.text(500, 414, "‹    •  •  •    ›", size=24, fill=PAPER)
    return s


def traversal():
    s = Sketch(1000, 410, seed=65)
    s.box(65, 60, 260, 100, fill=INDIGO_PALE, stroke=INDIGO, radius=10)
    s.text(195, 101, "Target node", size=23, fill=INDIGO)
    s.text(195, 132, "snapshot + traverse", size=18, fill=INK_SOFT)
    s.arrow(326, 110, 388, 110, bend=0, stroke=AMBER)
    s.box(390, 60, 250, 100, fill=TEAL_PALE, stroke=TEAL, radius=10)
    s.text(515, 101, "Visible subtree", size=23, fill=TEAL)
    s.text(515, 132, "clips + predicate", size=18, fill=INK_SOFT)
    s.arrow(641, 110, 703, 110, bend=0, stroke=AMBER)
    s.box(705, 60, 235, 100, fill=AMBER_PALE, stroke=AMBER, radius=10)
    s.text(822, 101, "Markers", size=23, fill=INK)
    s.text(822, 132, "captured positions", size=18, fill=INK_SOFT)
    s.box(390, 245, 250, 85, fill=SLATE_PALE, radius=10)
    s.text(515, 280, "Hidden subtree", size=22, fill=INK)
    s.text(515, 308, "skipped", size=18, fill=INK_SOFT)
    s.arrow(325, 143, 390, 270, bend=0.1, stroke=INK_SOFT)
    return s


def generate():
    cover().save(OUT / "cover.svg")
    traversal().save(OUT / "traversal.svg")
