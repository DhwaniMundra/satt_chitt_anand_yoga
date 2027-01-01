"""Single-colour icons from the same poses: each item as an Android vector drawable of a few round strokes.

The far arm and leg are fainter; a tint keeps that, so the icons take any one colour."""

import math
import re
import xml.etree.ElementTree as ET
from collections.abc import Callable
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw

from poses.body import Body, Pose, solve
from poses.figure import Camera

BOX, PAD = 24.0, 1.3
HEAD, TORSO, LEG, ARM, MARK = 1.65, 2.5, 1.85, 1.35, 1.1
FAR = 0.5
BIGGEST = 17.0  # units to a metre: a seated figure fills the box no more than this
ANDROID = "{http://schemas.android.com/apk/res/android}"


@dataclass(frozen=True)
class Stroke:
    points: tuple
    width: float
    alpha: float = 1.0


@dataclass(frozen=True)
class Dot:
    at: tuple
    radius: float
    alpha: float = 1.0


@dataclass(frozen=True)
class Drawn:
    """An icon drawn shape by shape, for what a whole figure is too small to show."""

    shapes: tuple


@dataclass(frozen=True)
class Icon:
    pose: Pose
    camera: Camera
    marks: Callable | None = None  # (places of the joints, in units) to further strokes
    spare: tuple = (0.0, 0.0, 0.0, 0.0)  # units kept free for them: left, top, right, bottom
    even: bool = False  # both sides equally strong, for a figure seen from the front
    biggest: float = BIGGEST
    feet: bool = True


def outline(body: Body, camera: Camera) -> dict:
    """The joints in the camera's plane, in metres, y down."""
    right, up, towards = camera.axes()
    flat = lambda p: np.array([float(p @ right), -float(p @ up)])  # noqa: E731
    places = {"spine": [flat(p) for p, _ in body.spine[:-1:2]] + [flat(body.spine[-1][0])],
              "neck": flat(body.neck_top), "head": flat(body.head), "near": {}}
    for name, limb in body.limbs.items():
        end = limb.tip + limb.toes * (0.13 if name.startswith("leg") else 0.07)
        places[name] = [flat(limb.root), flat(limb.joint), flat(limb.tip), flat(end)]
        places["near"][name] = float(limb.root @ towards)
    return places


def strokes(icon: Icon | Drawn) -> list:
    if isinstance(icon, Drawn):
        return list(icon.shapes)
    body = solve([(icon.pose, 1.0)])
    places = outline(body, icon.camera)
    left, top, right, bottom = icon.spare
    points = [p for key, value in places.items() if key not in ("near", "neck", "head") for p in value]
    head = places["head"]
    low = np.min([*points, head], axis=0)
    high = np.max([*points, head], axis=0)
    room = np.array([BOX - 2 * PAD - left - right, BOX - 2 * PAD - top - bottom])
    scale = icon.biggest
    for _ in range(4):  # the head keeps its size in units, so the fit is found in a few rounds
        reach = HEAD / scale
        wide = LEG / 2 / scale
        small = np.minimum(low - wide, head - reach)
        large = np.maximum(high + wide, head + reach)
        scale = min(icon.biggest, float(min(room / (large - small))))
    middle = (small + large) / 2
    centre = np.array([(PAD + left + BOX - PAD - right) / 2, (PAD + top + BOX - PAD - bottom) / 2])
    place = lambda p: tuple(float(c) for c in (p - middle) * scale + centre)  # noqa: E731
    at = {key: [place(p) for p in value] if isinstance(value, list) else place(value)
          for key, value in places.items() if key != "near"}
    thick = min(1.3, max(1.0, (scale / 11.0) ** 0.5))
    drawn = []
    nearest = {kind: max(places["near"][f"{kind}_r"], places["near"][f"{kind}_l"]) for kind in ("leg", "arm")}
    limbs = []
    for name in ("arm_r", "arm_l", "leg_r", "leg_l"):
        far = not icon.even and places["near"][name] < nearest[name[:3]] - 0.02
        line = at[name] if name.startswith("arm") or icon.feet else at[name][:3]
        limbs.append((far, Stroke(tuple(line), (LEG if name.startswith("leg") else ARM) * thick, FAR if far else 1.0)))
    drawn += [s for far, s in limbs if far]
    spine = [np.array(p) for p in at["spine"]]
    neck = spine[-1]
    drawn.append(Stroke(tuple(tuple(p) for p in spine[:-1]), TORSO * thick))
    drawn += [s for far, s in limbs if not far]
    # The head stands a little clear of the shoulders, in the direction the neck gives it.
    line = np.array(at["head"]) - neck
    away = line / max(1e-6, float(np.linalg.norm(line)))
    distance = max(float(np.linalg.norm(line)), HEAD * thick + 0.9)
    at["head"] = tuple(neck + away * distance)
    drawn.append(Dot(at["head"], HEAD * thick))
    if icon.marks:
        drawn += icon.marks(at)
    return drawn


def arc(centre: tuple, radius: float, start: float, end: float, width: float = MARK, alpha: float = 1.0) -> Stroke:
    """Part of a circle between two angles, 0 to the right and 90 up."""
    turns = np.linspace(math.radians(start), math.radians(end), max(4, int(abs(end - start) / 12)))
    return Stroke(tuple((centre[0] + radius * math.cos(a), centre[1] - radius * math.sin(a)) for a in turns), width, alpha)


def number(x: float) -> str:
    return f"{x:.2f}".rstrip("0").rstrip(".")


def vector(shapes: list) -> str:
    """The XML of a drawable."""
    lines = ['<?xml version="1.0" encoding="utf-8"?>', '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="24dp"', '    android:height="24dp"', '    android:viewportWidth="24"', '    android:viewportHeight="24">']
    for shape in shapes:
        faint = shape.alpha < 1
        if isinstance(shape, Dot):
            x, y, r = (number(v) for v in (shape.at[0] - shape.radius, shape.at[1], shape.radius))
            d = number(2 * shape.radius)
            path = f"M{x},{y}a{r},{r} 0 1,0 {d},0a{r},{r} 0 1,0 -{d},0z"
            alpha = f' android:fillAlpha="{number(shape.alpha)}"' if faint else ""
            lines.append(f'    <path android:fillColor="#FF000000"{alpha} android:pathData="{path}" />')
            continue
        path = "M" + "L".join(f"{number(x)},{number(y)}" for x, y in shape.points)
        alpha = f' android:strokeAlpha="{number(shape.alpha)}"' if faint else ""
        lines.append(f'    <path android:strokeColor="#FF000000"{alpha} android:strokeWidth="{number(shape.width)}" '
                     f'android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{path}" />')
    return "\n".join([*lines, "</vector>", ""])


def picture(path: Path, size: int, colour: tuple, ground: tuple) -> Image.Image:
    """The drawable in `path` as it looks at `size` pixels on `ground`, read back from the file."""
    fine = 8
    k = size * fine / BOX
    cover = Image.new("L", (size * fine, size * fine), 0)
    for node in ET.parse(path).getroot():
        data = node.get(ANDROID + "pathData")
        layer = Image.new("L", cover.size, 0)
        pen = ImageDraw.Draw(layer)
        if node.get(ANDROID + "fillColor"):
            ink = round(255 * float(node.get(ANDROID + "fillAlpha", "1")))
            x, y, r = (float(v) for v in re.match(r"M([-\d.]+),([-\d.]+)a([\d.]+)", data).groups())
            pen.ellipse([x * k, (y - r) * k, (x + 2 * r) * k, (y + r) * k], fill=ink)
        else:
            ink = round(255 * float(node.get(ANDROID + "strokeAlpha", "1")))
            w = float(node.get(ANDROID + "strokeWidth")) * k
            points = [tuple(float(v) * k for v in pair.split(",")) for pair in data[1:].split("L")]
            pen.line(points, fill=ink, width=round(w), joint="curve")
            for x, y in points:
                pen.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=ink)
        rest = ImageChops.multiply(ImageChops.invert(cover), ImageChops.invert(layer))
        cover = ImageChops.invert(rest)
    image = Image.new("RGB", (size, size), ground)
    image.paste(colour, (0, 0), cover.reduce(fine))
    return image


def extent(path: Path) -> tuple:
    """How far the drawable reaches: least x, least y, greatest x, greatest y."""
    box = picture(path, 240, (0, 0, 0), (255, 255, 255)).convert("L").point(lambda v: 255 if v < 250 else 0).getbbox()
    return tuple(v / 10 for v in box)


def alike(masks: dict, limit: float) -> list:
    """Pairs of icons whose dark areas overlap more than `limit`, wherever one is moved by a few pixels over the other."""
    found = []
    dark = {key: 1 - np.asarray(mask, float) / 255 for key, mask in masks.items()}
    keys = list(dark)
    for i, a in enumerate(keys):
        for b in keys[i + 1:]:
            best = 0.0
            for dx in range(-3, 4):
                for dy in range(-3, 4):
                    moved = np.roll(dark[b], (dy, dx), (0, 1))
                    best = max(best, float(np.minimum(dark[a], moved).sum() / np.maximum(dark[a], moved).sum()))
            if best > limit:
                found.append((a, b, best))
    return found
