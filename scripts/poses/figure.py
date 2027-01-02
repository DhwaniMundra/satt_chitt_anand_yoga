"""Draws a solved body as a flat, faceless figure on a mat, seen by a fixed camera.

Every part is a chain of balls; a part's outline is the hull of its neighbouring balls after projection, so the same
body can be drawn from any side. Parts are painted from the farthest to the nearest. Where one part crosses another a
thin darker edge separates them; against the background there is none."""

import math
from dataclasses import dataclass

import numpy as np
from PIL import Image, ImageChops, ImageDraw

from poses.body import Body, Limb, across, unit

CREAM = (246, 241, 231)
MAT = (221, 230, 216)
MAT_EDGE = (200, 213, 194)
SHADOW = (190, 204, 184)
SHIRT = (63, 91, 69)
TROUSERS = (194, 106, 45)
SKIN = (176, 124, 88)
HAIR = (43, 42, 38)
FLAME = (232, 150, 60)
LIGHT = (246, 224, 204)

SMOOTH = [(math.cos(a), math.sin(a)) for a in np.linspace(0, 2 * math.pi, 56, endpoint=False)]  # for large curves
ROUND = [(math.cos(a), math.sin(a)) for a in np.linspace(0, 2 * math.pi, 20, endpoint=False)]


@dataclass(frozen=True)
class Camera:
    """`yaw` 0 looks at the body's right side, 90 at its front; `height` is the angle it looks down from."""

    yaw: float = 15.0
    height: float = 10.0

    def axes(self) -> tuple:
        y, h = math.radians(self.yaw), math.radians(self.height)
        right = np.array([math.cos(y), 0.0, -math.sin(y)])
        up = np.array([-math.sin(y) * math.sin(h), math.cos(h), -math.cos(y) * math.sin(h)])
        towards = np.array([math.sin(y) * math.cos(h), math.sin(h), math.cos(y) * math.cos(h)])
        return right, up, towards


@dataclass
class Breath:
    """How full the belly, ribs and chest are, 0 to 1."""

    belly: float = 0.0
    ribs: float = 0.0
    chest: float = 0.0
    behind: bool = False  # the back swells rather than the front


@dataclass
class Part:
    name: str
    colour: tuple
    chains: list  # lists of (point, radius, edge 0 to 1)
    depth: float = 0.0  # added to the part's own depth when sorting
    over: tuple = ()  # further (colour, chains) painted on top of this part


def hull(points: list) -> list:
    """The convex hull of 2D points."""
    points = sorted(set(points))
    if len(points) < 3:
        return points
    halves = []
    for run in (points, points[::-1]):
        side = []
        for p in run:
            while len(side) > 1 and ((side[-1][0] - side[-2][0]) * (p[1] - side[-2][1])
                                     - (side[-1][1] - side[-2][1]) * (p[0] - side[-2][0])) <= 0:
                side.pop()
            side.append(p)
        halves.append(side[:-1])
    return halves[0] + halves[1]


# Half the body's breadth and its depth to the front and the back, from below the hips (0) to the base of the neck.
TRUNK = (  # place along the spine, breadth, front, back
    (-0.13, 0.060, 0.050, 0.060), (-0.07, 0.125, 0.080, 0.100), (0.0, 0.158, 0.090, 0.112), (0.10, 0.160, 0.092, 0.104),
    (0.22, 0.146, 0.090, 0.082), (0.36, 0.134, 0.088, 0.074), (0.50, 0.138, 0.094, 0.080), (0.65, 0.150, 0.102, 0.090),
    (0.78, 0.158, 0.100, 0.092), (0.90, 0.150, 0.080, 0.082), (0.97, 0.100, 0.060, 0.066), (1.0, 0.062, 0.052, 0.056),
)
WAIST = 0.20


def trunk_at(t: float, breath: Breath) -> tuple:
    k = max(i for i, row in enumerate(TRUNK) if row[0] <= t + 1e-9)
    a, b = TRUNK[k], TRUNK[min(k + 1, len(TRUNK) - 1)]
    p = (t - a[0]) / (b[0] - a[0]) if b[0] > a[0] else 0.0
    p = p * p * (3 - 2 * p) if 0.9 > t > 0 else p
    wide, front, back = (a[i] + (b[i] - a[i]) * p for i in (1, 2, 3))
    bump = lambda centre, reach: max(0.0, 1 - ((t - centre) / reach) ** 2)  # noqa: E731
    belly, ribs, chest = bump(0.30, 0.24), bump(0.56, 0.20), bump(0.80, 0.20)
    swell = 0.042 * belly * breath.belly + 0.022 * ribs * breath.ribs + 0.026 * chest * breath.chest
    if breath.behind:
        back += 0.6 * swell
    else:
        front += swell
    wide += 0.006 * belly * breath.belly + 0.018 * ribs * breath.ribs + 0.006 * chest * breath.chest
    back += 0.006 * ribs * breath.ribs
    return wide, front, back


def ring(point: np.ndarray, frame: np.ndarray, wide: float, front: float, back: float) -> list:
    r = 0.016
    balls = []
    for c, s in ROUND:
        depth = (front if c > 0 else back) - r
        balls.append((point + frame[:, 0] * (c * depth) + frame[:, 2] * (s * (wide - r)), r))
    return balls


def trunk(body: Body, breath: Breath, low: float, high: float) -> list:
    """Rings of balls from `low` to `high` along the spine; each pair of neighbours makes one hull."""
    spine, n = body.spine, len(body.spine) - 1
    places = [t for t, *_ in TRUNK if low < t < 0] + [k / n for k in range(n + 1) if low < k / n < high]
    places = sorted({low, *places, high})
    rings = []
    for t in places:
        if t <= 0:
            point, frame = spine[0]
            point = point + frame[:, 1] * (t * 0.52)
        else:
            k = min(int(t * n), n - 1)
            (a, fa), (b, fb) = spine[k], spine[k + 1]
            p = t * n - k
            point, frame = a + (b - a) * p, fa + (fb - fa) * p
        rings.append(ring(point, frame, *trunk_at(t, breath)))
    return rings


def along(a: np.ndarray, b: np.ndarray, profile: tuple) -> list:
    return [(a + (b - a) * t, r, edge) for t, r, edge in profile]


THIGH_SHAPE = ((0.0, 0.082, 0.0), (0.15, 0.080, 0.3), (0.5, 0.069, 1.0), (0.85, 0.056, 0.8), (1.0, 0.053, 0.0))
SHIN_SHAPE = ((0.0, 0.053, 0.0), (0.12, 0.053, 0.3), (0.32, 0.054, 1.0), (0.7, 0.043, 1.0), (0.9, 0.038, 1.0))
ANKLE_SHAPE = ((0.85, 0.034, 0.0), (1.0, 0.032, 0.0))
UPPER_ARM_SHAPE = ((0.0, 0.048, 0.0), (0.2, 0.046, 0.3), (0.55, 0.041, 1.0), (0.85, 0.036, 0.8), (1.0, 0.035, 0.0))
SLEEVE_SHAPE = ((0.0, 0.053, 0.0), (0.2, 0.053, 0.3), (0.50, 0.049, 1.0))
FOREARM_SHAPE = ((0.0, 0.035, 0.0), (0.15, 0.036, 0.3), (0.35, 0.036, 1.0), (1.0, 0.025, 0.6))


def foot(leg: Limb) -> list:
    a, d, s = leg.tip, leg.toes, leg.sole
    b = np.cross(d, s)
    ball, tip = a + d * 0.125 + s * 0.054, a + d * 0.172 + s * 0.060
    if ball[1] < 0.09 and tip[1] < 0.014:  # with the heel up the toes bend and stay on the floor
        level = unit(np.array([d[0], 0.0, d[2]]))
        drop = 0.014 - float(ball[1])
        tip = ball + level * math.sqrt(max(0.0, 0.047**2 - drop**2)) + np.array([0.0, drop, 0.0])
    return [[(a, 0.033, 0.0), (a - d * 0.045 + s * 0.042, 0.032, 0.6), (a + d * 0.055 + s * 0.030, 0.034, 0.6)],
            [(a - d * 0.045 + s * 0.050, 0.024, 0.6), (a + d * 0.055 + s * 0.022, 0.034, 0.6),
             (ball + b * 0.022, 0.020, 1.0), (ball - b * 0.022, 0.020, 1.0)],
            [(ball + b * 0.022, 0.020, 1.0), (ball - b * 0.022, 0.020, 1.0), (tip + b * 0.016, 0.014, 1.0), (tip - b * 0.016, 0.014, 1.0)]]


def hand(arm: Limb) -> list:
    """A mitten: palm, fingers together, and a thumb."""
    w, d, s = arm.tip, arm.toes, arm.sole
    fold = unit(arm.tip - arm.joint)
    beside = across(np.cross(d, s), d, fold)
    thumb = beside * arm.thumb
    return [[(w, 0.025, 0.0), (w + d * 0.030 + beside * 0.016, 0.018, 0.5), (w + d * 0.030 - beside * 0.016, 0.018, 0.5),
             (w + d * 0.085 + beside * 0.022, 0.016, 1.0), (w + d * 0.085 - beside * 0.022, 0.016, 1.0)],
            [(w + d * 0.085 + beside * 0.022, 0.016, 1.0), (w + d * 0.085 - beside * 0.022, 0.016, 1.0),
             (w + d * 0.160 + beside * 0.012, 0.012, 1.0), (w + d * 0.160 - beside * 0.012, 0.012, 1.0)],
            [(w + d * 0.030 + thumb * 0.022, 0.014, 0.0), (w + d * 0.080 + thumb * 0.052 + s * 0.012, 0.010, 0.6)]]


@dataclass(frozen=True)
class Grip:
    """The shape of a hand: how far each finger is folded at its two joints and how far it leans away from the thumb, in
    degrees, and where the tip of the thumb is, in metres towards the fingers, towards its own side and before the palm."""

    index: tuple = (8, 8, 0)
    middle: tuple = (6, 8, 0)
    ring: tuple = (8, 8, 0)
    little: tuple = (10, 8, 0)
    thumb: tuple = (0.075, 0.062, 0.012)


JNANA = Grip(index=(62, 112, 0), middle=(10, 10, 0), ring=(12, 10, 2), little=(16, 10, 6), thumb=(0.080, 0.034, 0.046))


def paint_hand(painter: "Painter", arm: Limb, grip: Grip, shade: float) -> None:
    """A hand with separate fingers, for the practices where they matter."""
    w, d, s = arm.tip, arm.toes, arm.sole
    b = across(np.cross(d, s), d, unit(arm.tip - arm.joint)) * arm.thumb
    at = lambda x, y, z: w + d * x + b * y + s * z  # noqa: E731
    skin = dim(SKIN, shade)
    palm = [[(w, 0.025, 0.0), (at(0.022, 0.018, 0), 0.016, 0.3), (at(0.022, -0.018, 0), 0.016, 0.3),
             (at(0.088, 0.028, 0), 0.012, 1.0), (at(0.088, -0.028, 0), 0.012, 1.0)]]
    digits = []
    for k, (name, size) in enumerate((("index", 0.072), ("middle", 0.080), ("ring", 0.074), ("little", 0.058))):
        first, second, lean = (math.radians(a) for a in getattr(grip, name))
        ahead = d * math.cos(lean) - b * math.sin(lean)
        root = at(0.088, 0.027 - 0.018 * k, 0)
        mid = root + (ahead * math.cos(first) + s * math.sin(first)) * (size * 0.55)
        tip = mid + (ahead * math.cos(first + second) + s * math.sin(first + second)) * (size * 0.45)
        digits.append([[(root, 0.0105, 0.3), (mid, 0.0098, 1.0)], [(mid, 0.0098, 1.0), (tip, 0.0085, 1.0)]])
    base, tip = at(0.030, 0.026, 0.004), at(*grip.thumb)
    knuckle = (base + tip) / 2 + b * 0.012
    digits.insert(0, [[(base, 0.015, 0.0), (knuckle, 0.0115, 1.0)], [(knuckle, 0.0115, 1.0), (tip, 0.0098, 1.0)]])
    shown = [palm, *digits[:0:-1], digits[0]]
    for chains in shown if float(s @ painter.view.towards) > 0 else shown[::-1]:
        painter.paint(chains, skin)


def cap(centre: np.ndarray, frame: np.ndarray, radius: float, towards: np.ndarray) -> list:
    """The hair: small patches of a sphere over the top and back of the head, those that face the camera."""
    pole = unit(frame[:, 1] * 0.66 - frame[:, 0] * 0.75)
    east = frame[:, 2]
    north = np.cross(pole, east)
    rows, turns = np.linspace(0, math.radians(93), 8), np.linspace(0, 2 * math.pi, 49)
    grid = [[pole * math.cos(a) + (east * math.cos(b) + north * math.sin(b)) * math.sin(a) for b in turns] for a in rows]
    patches = []
    for i in range(len(rows) - 1):
        for k in range(len(turns) - 1):
            corners = [grid[i][k], grid[i][k + 1], grid[i + 1][k + 1], grid[i + 1][k]]
            if max(float(c @ towards) for c in corners) > 0:
                shown = []
                for c in corners:  # a corner behind the horizon is drawn on it
                    d = float(c @ towards)
                    shown.append(centre + (c if d >= 0 else unit(c - towards * d)) * radius)
                patches.append(shown)
    return patches


def parts(body: Body, breath: Breath) -> list:
    lift = 0.006 * breath.chest
    out = []
    shirt = trunk(body, breath, WAIST, 1.0)
    hips = trunk(body, breath, -0.13, WAIST)
    out.append(Part("hips", TROUSERS, [[(p, r, 0.0) for b in pair for p, r in b] for pair in zip(hips, hips[1:])]))
    yoke = [[(body.spine[-1][0] - body.chest[:, 1] * 0.030, 0.046, 0.0), (body.limbs["arm_" + side].root + body.chest[:, 1] * lift, 0.052,
                                                                          0.0)]
            for side in "rl"]
    out.append(Part("trunk", SHIRT, [[(p, r, 0.5) for b in pair for p, r in b] for pair in zip(shirt, shirt[1:])] + yoke, 0.01))
    for side in "rl":
        leg, arm = body.limbs["leg_" + side], body.limbs["arm_" + side]
        up = body.chest[:, 1] * lift
        shoulder = arm.root + up
        out.append(Part("thigh_" + side, TROUSERS, pairs(along(leg.root, leg.joint, THIGH_SHAPE))))
        out.append(Part("foot_" + side, SKIN, [*pairs(along(leg.joint, leg.tip, ANKLE_SHAPE)), *foot(leg)], -0.004))
        out.append(Part("shin_" + side, TROUSERS, pairs(along(leg.joint, leg.tip, SHIN_SHAPE))))
        out.append(Part("upper_arm_" + side, SKIN, pairs(along(shoulder, arm.joint, UPPER_ARM_SHAPE)), 0.0,
                        ((SHIRT, pairs(along(shoulder, arm.joint, SLEEVE_SHAPE))),)))
        out.append(Part("forearm_" + side, SKIN, pairs(along(arm.joint, arm.tip, FOREARM_SHAPE))))
        out.append(Part("hand_" + side, SKIN, hand(arm)))
    base = body.spine[-1][0]
    f = body.chest[:, 0]
    out.append(Part("neck", SKIN, [[(base + f * 0.006, 0.052, 0.0), (body.neck_top + body.head_frame[:, 0] * 0.0, 0.050, 0.0)]]))
    return out


def pairs(chain: list) -> list:
    return [list(p) for p in zip(chain, chain[1:])]


def head(body: Body) -> tuple:
    """The balls of the skull, jaw and nose, and the two ears as (point, outward)."""
    c, (f, u, r) = body.head, body.head_frame.T
    skull = [(c + u * 0.012 - f * 0.010, 0.1015, 1.0), (c + u * 0.0 + f * 0.018, 0.089, 1.0)]
    jaw = [(c + f * 0.018, 0.086, 1.0), (c + f * 0.040 - u * 0.066, 0.048, 1.0), (c - f * 0.020 - u * 0.030, 0.066, 1.0)]
    nose = [(c + f * 0.098 + u * 0.018, 0.008, 0.0), (c + f * 0.118 - u * 0.016, 0.011, 0.0), (c + f * 0.100 - u * 0.020 + r * 0.010,
                                                                                               0.0085, 0.0),
                                                                                               (c + f * 0.100 - u * 0.020 - r * 0.010,
                                                                                                0.0085, 0.0)]
    ears = [(c - f * 0.006 - u * 0.010 + r * (s * 0.088), r * s) for s in (1, -1)]
    return [skull, jaw, nose], ears


def every_ball(body: Body, breath: Breath) -> list:
    """(point, radius) of everything drawn, for the checks and the framing."""
    balls = [(p, r) for part in parts(body, breath) for chain in part.chains for p, r, _ in chain]
    return balls + [(p, r) for chain in head(body)[0] for p, r, _ in chain]


def dim(colour: tuple, k: float) -> tuple:
    return tuple(int(c * k) for c in colour)


class View:
    """Projects the world onto a square picture: `scale` pixels to a metre, `centre` in the camera's plane at its middle."""

    def __init__(self, camera: Camera, scale: float, centre: tuple, size: int) -> None:
        self.right, self.up, self.towards = camera.axes()
        self.scale, self.centre, self.size = scale, centre, size

    def xy(self, p: np.ndarray) -> tuple:
        return (self.size / 2 + (float(p @ self.right) - self.centre[0]) * self.scale,
                self.size / 2 - (float(p @ self.up) - self.centre[1]) * self.scale)

    def shape(self, chain: list, wider: float = 0.0) -> list:
        points = []
        for p, r, edge in chain:
            x, y = self.xy(p)
            q = (r + wider * edge) * self.scale
            points += [(x + q * c, y + q * s) for c, s in (ROUND if q < 45 else SMOOTH)]
        return hull(points)


EDGE = 0.0065
OUTLINE = 0.72  # an edge's shade of the part's own colour


class Painter:
    """Paints parts onto `image`; `bold` widens the lines drawn around the figure, for a picture seen small."""

    def __init__(self, image: Image.Image, view: View, bold: float = 1.0) -> None:
        self.image, self.view, self.bold = image, view, bold
        self.draw = ImageDraw.Draw(image)
        self.figure = Image.new("L", image.size, 0)
        self.figure_draw = ImageDraw.Draw(self.figure)

    def paint(self, chains: list, colour: tuple, edge: bool = True) -> None:
        shapes = [self.view.shape(c) for c in chains]
        if edge:
            wide = [self.view.shape(c, EDGE) for c in chains]
            xs, ys = [x for s in wide for x, _ in s], [y for s in wide for _, y in s]
            box = (max(0, int(min(xs)) - 1), max(0, int(min(ys)) - 1),
                   min(self.image.width, int(max(xs)) + 2), min(self.image.height, int(max(ys)) + 2))
            if box[2] > box[0] and box[3] > box[1]:
                rim = Image.new("L", (box[2] - box[0], box[3] - box[1]), 0)
                pen = ImageDraw.Draw(rim)
                for s in wide:
                    pen.polygon([(x - box[0], y - box[1]) for x, y in s], fill=255)
                self.image.paste(dim(colour, OUTLINE), box, ImageChops.darker(rim, self.figure.crop(box)))
        for s in shapes:
            self.draw.polygon(s, fill=colour)
            self.figure_draw.polygon(s, fill=255)

    def patch(self, points: list, colour: tuple) -> None:
        self.draw.polygon([self.view.xy(p) for p in points], fill=colour)
        self.figure_draw.polygon([self.view.xy(p) for p in points], fill=255)


def draw_mat(image: Image.Image, view: View, half: tuple, centre: tuple = (0.0, 0.0), colours: tuple = (MAT, MAT_EDGE)) -> None:
    """A mat on the floor, `half` its size along x and z, its `colours` above and at the edge."""
    pen = ImageDraw.Draw(image)
    cx, cz = centre
    corners = [(-half[0], -half[1]), (half[0], -half[1]), (half[0], half[1]), (-half[0], half[1])]
    for drop, colour in ((-0.018, colours[1]), (0.0, colours[0])):
        balls = [(np.array([cx + x * 0.985, drop, cz + z * 0.97]), 0.008, 0.0) for x, z in corners]
        pen.polygon(view.shape(balls), fill=colour)


def draw_props(image: Image.Image, view: View, boxes: tuple) -> None:
    """Blocks, the farthest first: the outline of each, then its upper face."""
    pen = ImageDraw.Draw(image)
    for box in sorted(boxes, key=lambda b: float((np.array(b.low) + np.array(b.high)) @ view.towards)):
        r = box.soft
        corners = [np.array([x, y, z]) for x in (box.low[0] + r, box.high[0] - r) for y in (box.low[1] + r, box.high[1] - r)
                   for z in (box.low[2] + r, box.high[2] - r)]
        level = max(c[1] for c in corners)
        for chosen, colour in ((corners, box.side), ([c for c in corners if c[1] == level], box.top)):
            pen.polygon(view.shape([(c, r, 0.0) for c in chosen]), fill=colour)


def draw_shadow(image: Image.Image, view: View, body: Body, breath: Breath) -> None:
    """The shadow, straight below, of whatever is close to the floor."""
    pen = ImageDraw.Draw(image)
    for part in parts(body, breath):
        for chain in part.chains:
            if min(float(p[1]) for p, _, _ in chain) > 0.5:
                continue
            points = []
            for p, r, _ in chain:
                r = r * max(0.35, 1 - 0.45 * max(0.0, float(p[1]) - 0.1))
                points += [view.xy(np.array([p[0] + r * c, 0.0, p[2] + r * s])) for c, s in ROUND[::2]]
            pen.polygon(hull(points), fill=SHADOW)


def draw_body(image: Image.Image, view: View, body: Body, breath: Breath, glow: float = 0.0,
              hands: dict | None = None, lifts: dict | None = None, bold: float = 1.0) -> Painter:
    """Paints the figure. `glow` lights up the belly, ribs and chest as they fill, `hands` gives a hand its own grip,
    `lifts` moves a part (by name) towards the camera in the order of painting."""
    painter = Painter(image, view, bold)
    lifts, hands = lifts or {}, hands or {}
    todo = []
    middle = float(body.spine[len(body.spine) // 2][0] @ view.towards)
    for part in parts(body, breath):
        points = [p for chain in part.chains for p, _, _ in chain]
        depth = float(sum(p @ view.towards for p in points)) / len(points)
        todo.append((depth + part.depth + lifts.get(part.name, 0.0), part, depth))
    balls, ears = head(body)
    at = float(body.head @ view.towards)
    todo.append((at + lifts.get("head", 0.0), None, at))
    for _, part, depth in sorted(todo, key=lambda t: t[0]):
        shade = 1 - 0.17 * min(1.0, max(0.0, (middle - depth - 0.02) / 0.16))
        if part is None:
            draw_head(painter, view, body, balls, ears, shade)
            continue
        if part.name in hands:
            paint_hand(painter, body.limbs["arm_" + part.name[-1]], hands[part.name], shade)
            continue
        painter.paint(part.chains, dim(part.colour, shade))
        if part.name == "trunk" and glow:
            light_up(painter, body, breath, glow * shade)
        for colour, chains in part.over:
            painter.paint(chains, dim(colour, shade))
    return painter


def light_up(painter: Painter, body: Body, breath: Breath, glow: float) -> None:
    """Paints the front of the trunk lighter where the breath is."""
    bands = 22
    edges = [WAIST + 0.01 + (0.93 - WAIST) * k / bands for k in range(bands + 1)]
    for a, b in zip(edges, edges[1:]):
        t = (a + b) / 2
        belly, ribs, chest = bell(t, 0.31, 0.11), bell(t, 0.56, 0.10), bell(t, 0.79, 0.11)
        full = (breath.belly * belly + breath.ribs * ribs + breath.chest * chest) / (belly + ribs + chest)
        if full * glow < 0.02:
            continue
        colour = tuple(int(c + (w - c) * 0.62 * glow * full) for c, w in zip(SHIRT, (178, 205, 160), strict=True))
        rings = trunk(body, breath, a, b)
        front = [k for k, (c, _) in enumerate(ROUND) if (-c if breath.behind else c) > -0.01]
        painter.paint([[(*one[k], 0.0) for one in rings for k in front]], colour, edge=False)


def bell(t: float, centre: float, width: float) -> float:
    return math.exp(-(((t - centre) / width) ** 2))


def draw_head(painter: Painter, view: View, body: Body, balls: list, ears: list, shade: float) -> None:
    skin = dim(SKIN, shade)
    facing = [float(out @ view.towards) for _, out in ears]
    for (point, _), f in zip(ears, facing, strict=True):
        if f <= 0.12:
            painter.paint([[(point, 0.021, 1.0)]], dim(skin, 0.88))
    painter.paint(balls, skin)
    f, u = body.head_frame[:, 0], body.head_frame[:, 1]
    if float(f @ view.towards) > 0.35:  # seen from the front the nose does not stand out from the face
        painter.paint([balls[2]], dim(skin, 0.88), edge=False)
        r = body.head_frame[:, 2]
        for s in (1, -1):
            painter.paint([[(body.head + f * 0.112 - u * 0.026 + r * (s * 0.0105), 0.0042, 0.0)]], dim(skin, 0.55), edge=False)
    for patch in cap(body.head + u * 0.012 - f * 0.010, body.head_frame, 0.1021, view.towards):
        painter.patch(patch, dim(HAIR, 1.0))
    for (point, _), f in zip(ears, facing, strict=True):
        if f > 0.12:
            painter.paint([[(point, 0.021, 0.4)]], dim(skin, 0.88))
