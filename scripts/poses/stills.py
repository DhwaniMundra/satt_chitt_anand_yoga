"""One picture per item, in colour on a transparent ground: the figure in the pose, square and with even padding."""

import math
from dataclasses import dataclass

import numpy as np
from PIL import Image, ImageDraw

from poses import figure
from poses.body import Body, Pose, pose, solve, swing
from poses.breathing import AIR_OUT, TONGUE, stroke
from poses.clip import Box, Clip
from poses.figure import FLAME, SHIRT, Breath, Camera, Painter, View, draw_body, draw_mat, draw_props, every_ball
from poses.library import CLIPS
from poses.seats import CROSSED

SIDE, PAD, FINE = 256, 10, 4  # pixels; drawn FINE times larger, then reduced
LARGEST = 250  # pixels to a metre, so that a seated figure stays in proportion to the others
BOLD = 1.9

# Seen so small, a few poses are clearer from another side than in their clip.
VIEWS = {"vakrasana": Camera(60, 16), "ardha_matsyendrasana": Camera(66, 16), "makarasana": Camera(24, 34), "nadi_shodhana": Camera(90, 10),
         "nadi_shodhana__pain_management": Camera(62, 12), "vakrasana__pain_management": Camera(64, 12)}
# When the sound, the air or the light that tells a practice apart is plainest, in seconds.
MOMENTS = {"omkar": 5.5, "nadi_shodhana": 2.6, "bhramari": 5.0, "trataka": 2.0}
# The step whose pose is shown, where it is not the one the icon shows: the lunge hides its front leg behind the arms.
STEPS = {"surya_namaskar": 1}
FULL = {"sectional_breathing": Breath(1.0, 0.75, 0.25)}
PROPS = {"trataka"}
# Lying figures seen from above look tilted, or like another pose, unless the mat shows how they lie.
ON_MAT = {"makarasana", "shavasana", "yoga_nidra"}
MAT_COLOURS = ((250, 246, 238), (214, 204, 184))
PALE = ((221, 230, 216), (246, 241, 231))  # a shirt and trousers that stand out on the app's moss card


# The air and the sound that are fine lines in a clip are drawn larger here; offsets are metres from the middle of the head.


def near(painter: Painter, body: Body, points: tuple, colour: tuple, width: float = 0.022) -> None:
    x, y = painter.view.xy(body.head)
    k = painter.view.scale
    stroke(painter, [(x + across * k, y - up * k) for across, up in points], width, colour)


def quick_out(painter: Painter, body: Body) -> None:
    """Three sharp strokes out of the nose."""
    for start, end in (((0.165, -0.055), (0.285, -0.075)), ((0.150, -0.095), (0.245, -0.165)), ((0.120, -0.125), (0.170, -0.225))):
        near(painter, body, (start, end), AIR_OUT)


def in_and_out(painter: Painter, body: Body) -> None:
    """An arrow out and an arrow in, equally long."""
    near(painter, body, ((0.155, -0.035), (0.320, -0.035)), AIR_OUT)
    near(painter, body, ((0.275, 0.010), (0.320, -0.035), (0.275, -0.080)), AIR_OUT)
    near(painter, body, ((0.155, -0.155), (0.320, -0.155)), SHIRT)
    near(painter, body, ((0.200, -0.110), (0.155, -0.155), (0.200, -0.200)), SHIRT)


def throat(painter: Painter, body: Body) -> None:
    """Arcs of sound spreading from the throat."""
    for r in (0.12, 0.18, 0.24):
        turns = (math.radians(a) for a in range(-36, 33, 6))
        near(painter, body, tuple((0.02 + r * math.cos(a), -0.165 + r * math.sin(a)) for a in turns), SHIRT, 0.02)


def cool_in(painter: Painter, body: Body) -> None:
    """The rolled tongue, and air drawn in along it."""
    near(painter, body, ((0.095, -0.062), (0.160, -0.080)), TONGUE, 0.030)
    for start, end in (((0.215, -0.060), (0.330, -0.030)), ((0.215, -0.098), (0.335, -0.125)), ((0.200, -0.135), (0.300, -0.215))):
        near(painter, body, (start, end), SHIRT, 0.018)


def one_nostril(painter: Painter, body: Body) -> None:
    """Air at the nostril that is open."""
    for start, end in (((0.120, -0.055), (0.175, -0.085)), ((0.215, -0.105), (0.275, -0.125))):
        near(painter, body, (start, end), SHIRT)


def moon(painter: Painter, body: Body) -> None:
    """A crescent over the sleeper."""
    x, y = painter.view.xy(body.spine[0][0])
    k = painter.view.scale
    cx, cy, r = x + 0.16 * k, y - 0.42 * k, 0.16 * k
    outer = [(cx + r * math.cos(a), cy - r * math.sin(a)) for a in np.linspace(math.radians(50), math.radians(310), 40)]
    inner = [(cx + 0.30 * r + 0.84 * r * math.cos(a), cy - 0.84 * r * math.sin(a))
             for a in np.linspace(math.radians(294), math.radians(66), 40)]
    ImageDraw.Draw(painter.image).polygon(outer + inner, fill=FLAME)


MARKS = {"kapalabhati": quick_out, "bhastrika": in_and_out, "ujjayi": throat, "shitali": cool_in,
         "nadi_shodhana": one_nostril, "yoga_nidra": moon}


@dataclass(frozen=True)
class Scene:
    pose: Pose
    camera: Camera
    clip: Clip | None = None

    @property
    def key(self) -> str:
        """The item shown; a version for one sequence has the marks of the item itself."""
        return self.clip.key.partition("__")[0] if self.clip else "generic"


def scene(key: str) -> Scene:
    if key == "generic":
        return Scene(pose(CROSSED, arms=swing(0, 140, 6)), Camera(90, 12))
    clip = CLIPS[key]
    held = (clip.start, *(step.pose for step in clip.steps))[STEPS.get(key, clip.icon)]
    return Scene(held, VIEWS.get(key, clip.camera), clip)


def paint(image: Image.Image, view: View, shown: Scene, body: Body, boxes: tuple) -> None:
    if shown.key in ON_MAT:
        draw_mat(image, view, shown.clip.mat, shown.clip.mat_at, MAT_COLOURS)
    draw_props(image, view, boxes)
    clip, t = shown.clip, MOMENTS.get(shown.key, 0.0)
    breath = FULL.get(shown.key, Breath())
    if not clip:
        draw_body(image, view, body, breath)
        return
    hands = {name: grip(t) if callable(grip) else grip for name, grip in clip.hands.items()}
    painter = draw_body(image, view, body, breath, clip.glow, hands, clip.lifts, BOLD)
    if shown.key in MARKS:
        MARKS[shown.key](painter, body)
    elif clip.marks:
        clip.marks(painter, body, breath, t)


def cut_out(view: View, shown: Scene, body: Body, boxes: tuple) -> np.ndarray:
    """Colour weighted by cover, and cover, 0 to 1: what differs between a black and a white ground is the ground."""
    black, white = (Image.new("RGB", (view.size, view.size), ground) for ground in ((0, 0, 0), (255, 255, 255)))
    for image in (black, white):
        paint(image, view, shown, body, boxes)
    dark, light = (np.asarray(image, np.float32) / 255 for image in (black, white))
    cover = 1 - (light - dark).mean(axis=2, keepdims=True)
    return np.concatenate([dark, cover], axis=2)


def still(key: str, side: int = SIDE) -> Image.Image:
    shown = scene(key)
    body = solve([(shown.pose, 1.0)])
    boxes: tuple[Box, ...] = shown.clip.props if key in PROPS or "__" in key else ()
    right, up, _ = shown.camera.axes()
    points = np.array([(p @ right, p @ up) for p, _ in every_ball(body, Breath())])
    middle = (points.min(axis=0) + points.max(axis=0)) / 2
    # A wide view finds how far the figure and its marks reach; the second fits them to the square.
    wide = View(shown.camera, 300, tuple(middle), 1500)
    rows, columns = np.nonzero(cut_out(wide, shown, body, boxes)[:, :, 3] > 0.04)
    left, high, far, low = columns.min(), rows.min(), columns.max() + 1, rows.max() + 1
    centre = (middle[0] + ((left + far) / 2 - 750) / 300, middle[1] - ((high + low) / 2 - 750) / 300)
    scale = min(LARGEST, (SIDE - 2 * PAD) * 300 / max(far - left, low - high)) * side / SIDE
    view = View(shown.camera, scale * FINE, centre, side * FINE)
    fine = cut_out(view, shown, body, boxes).reshape(side, FINE, side, FINE, 4).mean(axis=(1, 3))
    cover = fine[:, :, 3:]
    colour = np.divide(fine[:, :, :3], cover, out=np.zeros_like(fine[:, :, :3]), where=cover > 0)
    return Image.fromarray((np.concatenate([colour, cover], axis=2).clip(0, 1) * 255).round().astype(np.uint8), "RGBA")


def seated() -> Image.Image:
    """Someone sitting as in dhyana, in pale clothes: larger than a still, for the app's card of the next class."""
    worn = figure.SHIRT, figure.TROUSERS
    figure.SHIRT, figure.TROUSERS = PALE
    try:
        return still("dhyana", SIDE * 2)
    finally:
        figure.SHIRT, figure.TROUSERS = worn
