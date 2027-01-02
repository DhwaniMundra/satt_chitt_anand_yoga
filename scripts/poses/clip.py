"""A clip: the poses one after another, how long each move and hold takes, the breath, and what is drawn around them."""

import math
from collections.abc import Callable
from dataclasses import dataclass, field

from poses.body import Body, Pose, solve
from poses.figure import Breath, Camera

FPS = 30
SOFTEN = 0.24  # seconds over which a change of speed is spread


@dataclass(frozen=True)
class Step:
    """Move to `pose` in `move` seconds, then stay `hold` seconds and take `breaths` breaths there. With no hold the
    figure passes through the pose without stopping."""

    pose: Pose
    move: float
    hold: float = 0.0
    breaths: float = 0.0


@dataclass(frozen=True)
class Box:
    """A block from one corner to the opposite one, in metres, in a colour for its side and one for its top, with its edges
    rounded by `soft`."""

    low: tuple
    high: tuple
    side: tuple
    top: tuple
    soft: float = 0.008


def ground(boxes: tuple, x: float, z: float) -> float:
    """The height of what lies under a point of the mat."""
    return max((b.high[1] for b in boxes if b.low[0] <= x <= b.high[0] and b.low[2] <= z <= b.high[2]), default=0.0)


@dataclass(frozen=True)
class Clip:
    key: str
    camera: Camera
    start: Pose
    steps: tuple
    rest: float = 0.5  # seconds in the starting pose before moving; the last step comes back to it
    mat: tuple = (0.95, 0.34)
    mat_at: tuple = (0.0, 0.0)
    breathing: Callable | None = None  # time to Breath, when the breath is the practice itself
    behind: bool = False  # face down, the breath shows in the back
    glow: float = 0.55  # how much the filling belly, ribs and chest light up
    props: tuple = ()  # Boxes on the mat: a folded blanket, a wall
    marks: Callable | None = None  # draws what surrounds the figure: sound, air, a candle
    hands: dict = field(default_factory=dict)  # "hand_r" or "hand_l" to a Grip, or to a function of time giving one
    lifts: dict = field(default_factory=dict)  # parts painted nearer to the camera than they are
    room: tuple = (0.0, 0.0)  # metres kept free above the figure and to each side of it, for the marks
    close: tuple | None = None  # (height in metres, how far along and how high its middle is) of a picture closer than the whole figure
    icon: int = 0  # the step whose pose stands for the whole

    @property
    def seconds(self) -> float:
        return self.rest + sum(s.move + s.hold for s in self.steps)

    @property
    def frames(self) -> int:
        return round(self.seconds * FPS)


def ease(p: float) -> float:
    p = min(1.0, max(0.0, p))
    return 0.5 - 0.5 * math.cos(math.pi * p)


def runs(clip: Clip) -> list:
    """(start, end, [(pose number, time it is passed)]) of every stretch of movement between two stops."""
    found, at, k = [], clip.rest, 0
    poses = 0
    while k < len(clip.steps):
        points, begin = [(poses, at)], at
        while True:
            step = clip.steps[k]
            at += step.move
            k += 1
            points.append((k, at))
            if step.hold > 0 or k == len(clip.steps):
                break
        found.append((begin, at, points))
        poses = k
        at += clip.steps[k - 1].hold
    return found


def raw_weights(clip: Clip, t: float, stretches: list) -> dict:
    last = 0
    for begin, end, points in stretches:
        if t < begin:
            return {last: 1.0}
        if t < end:
            at = begin + ease((t - begin) / (end - begin)) * (end - begin)
            for (a, ta), (b, tb) in zip(points, points[1:]):
                if at <= tb:
                    p = (at - ta) / (tb - ta)
                    return {a: 1 - p, b: p}
        last = points[-1][0]
    return {last: 1.0}


def weights(clip: Clip, t: float, stretches: list) -> dict:
    """How much of each pose there is at t, averaged over SOFTEN so that no movement starts or turns with a jerk."""
    total: dict = {}
    for k in range(7):
        s = min(max(t + (k / 6 - 0.5) * SOFTEN, 0.0), clip.seconds)
        for pose, w in raw_weights(clip, s, stretches).items():
            total[pose] = total.get(pose, 0.0) + w / 7
    return total


def breath_at(clip: Clip, t: float) -> Breath:
    if clip.breathing:
        return clip.breathing(t)
    at = clip.rest
    for step in clip.steps:
        at += step.move
        if step.breaths and at <= t < at + step.hold:
            full = 0.5 - 0.5 * math.cos(2 * math.pi * step.breaths * (t - at) / step.hold)
            return Breath(full, 0.9 * full, 0.8 * full, clip.behind)
        at += step.hold
    return Breath()


def moments(clip: Clip) -> dict:
    """The times of four stills: at the start, going in, in the pose with the breath full, coming out."""
    at, holds = clip.rest, []
    for step in clip.steps:
        at += step.move
        if step.hold:
            holds.append((at, at + step.hold))
        at += step.hold
    if max(end - begin for begin, end in holds) < 1.0:  # a flow, with a short stop in every pose
        stops = [(begin + end) / 2 for begin, end in holds]
        return {"start": 0.0, "entering": stops[len(stops) // 4], "hold": stops[len(stops) // 2], "leaving": stops[len(stops) * 3 // 4]}
    holds = [(begin, end) for begin, end in holds if end - begin >= 1.0]
    begin, end = max(holds, key=lambda h: h[1] - h[0])

    def fullness(t: float) -> float:
        breath = breath_at(clip, t)
        return round(breath.belly + breath.ribs + breath.chest, 3)

    full = max((begin + (end - begin) * k / 60 for k in range(1, 60)), key=fullness)
    if len(clip.steps) == 1:
        return {"start": 0.0, "entering": full / 2, "hold": full, "leaving": (full + clip.seconds) / 2}
    return {"start": 0.0, "entering": (clip.rest + holds[0][0]) / 2, "hold": full, "leaving": (holds[-1][1] + clip.seconds) / 2}


def body_at(clip: Clip, t: float, stretches: list) -> Body:
    poses = (clip.start, *(s.pose for s in clip.steps))
    mix: dict = {}
    for k, w in weights(clip, t, stretches).items():
        p = poses[k]
        for j in mix:
            if poses[j] is p:
                mix[j] += w
                break
        else:
            mix[k] = w
    return solve([(poses[k], w) for k, w in mix.items()])
