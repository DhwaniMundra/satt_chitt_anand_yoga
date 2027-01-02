"""Breathing practices and meditation: the pose is still, the breath is what is shown."""

import math

import numpy as np
from PIL import Image, ImageDraw

from poses.body import Body, palm, pose, reach, unit
from poses.clip import Box, Clip, Step, ease
from poses.figure import FLAME, JNANA, LIGHT, Breath, Camera, Grip, Painter
from poses.lying import AT_REST, BENT
from poses.seats import CROSSED

AIR_IN = (92, 132, 104)
AIR_OUT = (212, 132, 76)

FRONT, TURNED = Camera(90, 14), Camera(48, 14)
SEAT_MAT, SEAT_AT = (0.46, 0.50), (0.14, 0.0)


def wave(t: float, start: float, rise: float, stay: float, fall: float) -> float:
    """Up from `start` in `rise` seconds, full for `stay`, down in `fall`."""
    return ease((t - start) / rise) - ease((t - start - rise - stay) / fall)


def whole(full: float) -> Breath:
    return Breath(full, 0.9 * full, 0.85 * full)


def stroke(painter: Painter, points: list, width: float, colour: tuple, strength: float = 1.0) -> None:
    """A line with round ends, `width` in metres, as strong as `strength` over what is already there."""
    w = max(2, width * painter.view.scale * painter.bold)
    left, top = int(min(x for x, _ in points) - w), int(min(y for _, y in points) - w)
    size = int(max(x for x, _ in points) + w) - left + 1, int(max(y for _, y in points) + w) - top + 1
    mask = Image.new("L", size, 0)
    pen, ink = ImageDraw.Draw(mask), round(255 * strength)
    moved = [(x - left, y - top) for x, y in points]
    pen.line(moved, fill=ink, width=round(w), joint="curve")
    for x, y in (moved[0], moved[-1]):
        pen.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=ink)
    painter.image.paste(colour, (left, top, left + size[0], top + size[1]), mask)


def ripples(painter: Painter, centre: np.ndarray, age: float, strength: float, sides: tuple, first: float, colour: tuple = AIR_OUT,
            step: float = 0.075, count: int = 3, half: float = 34) -> None:
    """Arcs spreading from `centre` towards each angle of `sides` (degrees, 0 to the right, 90 up), for a sound."""
    x, y = painter.view.xy(centre)
    for k in range(count):
        out = (age * 0.10 + k * step) % (count * step)
        fade = strength * math.sin(math.pi * min(1.0, out / (count * step)))
        if fade < 0.03:
            continue
        r = (first + out) * painter.view.scale
        for side in sides:
            arc = [(x + r * math.cos(math.radians(side + a)), y - r * math.sin(math.radians(side + a))) for a in np.linspace(-half, half,
                                                                                                                             17)]
            stroke(painter, arc, 0.009, colour, fade)


# ------------------------------------------------------------------------------------------- sectional breathing
HAND_ON_BELLY = reach(("pelvis", 0.125, 0.165, 0.055), (0.35, 0.3, 1), palm((0.1, 0.02, -1), (0, -1, 0)))
HAND_ON_CHEST = reach(("chest", 0.125, -0.135, 0.075), (0.6, -0.5, 1), palm((-0.35, 0.05, -1), (0, -1, 0)))
SECTIONS = pose(BENT, arm_r=HAND_ON_BELLY, arm_l=HAND_ON_CHEST)
CYCLE = 5.6


def in_sections(t: float) -> Breath:
    """Belly, ribs, chest fill one after another and empty in the same order."""
    t -= 0.3 + 1.2
    if not 0 <= t < 2 * CYCLE:
        return Breath()
    t %= CYCLE
    return Breath(wave(t, 0.0, 1.1, 1.5, 1.1), wave(t, 0.75, 1.0, 1.7, 1.0), wave(t, 1.45, 1.0, 1.9, 1.0))


SECTIONAL_BREATHING = Clip("sectional_breathing", Camera(10, 14), BENT, (Step(SECTIONS, 1.2, 2 * CYCLE, 2), Step(BENT, 1.2, 0.2)),
                           rest=0.3, mat=(0.80, 0.36), mat_at=(-0.13, 0.0), breathing=in_sections, glow=1.0, icon=1)

# --------------------------------------------------------------------------------------------- seated, the breath
BOTH_JNANA = {"hand_r": JNANA, "hand_l": JNANA}


def om(t: float) -> Breath:
    """One breath in and one long Om out."""
    return whole(wave(t, 0.2, 2.8, 0.3, 5.4))


def om_sound(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    sounding = ease((t - 3.4) / 0.5) * ease((8.7 - t) / 0.8)
    mouth = body.head + body.head_frame[:, 0] * 0.06 - body.head_frame[:, 1] * 0.06
    ripples(painter, mouth, t, sounding, (0, 180), 0.19)


OMKAR = Clip("omkar", FRONT, CROSSED, (Step(CROSSED, 0.5, 9.0),), rest=0.0, mat=SEAT_MAT, mat_at=SEAT_AT,
             breathing=om, glow=0.9, room=(0.06, 0.06), hands=BOTH_JNANA, marks=om_sound)

DHYANA = Clip("dhyana", FRONT, CROSSED, (Step(CROSSED, 0.5, 9.5),), rest=0.0, mat=SEAT_MAT, mat_at=SEAT_AT,
              breathing=lambda t: whole(wave(t % 5.0, 0.0, 2.2, 0.2, 2.6)), glow=0.6, hands=BOTH_JNANA)

# ------------------------------------------------------------------------------------------------- nadi shodhana
NOSE = reach(("head", 0.140, -0.140, 0.078), (0.3, -1, 0.9), palm((0.0, 0.819, -0.574), (-1, 0.0, 0.0)))
AT_NOSE = pose(CROSSED, arm_r=NOSE)
PHASE = 3.0
RAISE = 1.25


def nadi_phase(t: float) -> tuple:
    """(which quarter of the round, how far through it): in left, out right, in right, out left."""
    at = (t - 0.2 - RAISE) / PHASE
    return (-1, 0.0) if at < 0 else (4, 0.0) if at >= 4 else (int(at), at % 1)


def nadi_breath(t: float) -> Breath:
    quarter, p = nadi_phase(t)
    return whole(0.0 if quarter in (-1, 4) else ease(p) if quarter % 2 == 0 else ease(1 - p))


def nasagra(t: float) -> Grip:
    """Index and middle fingers folded; the thumb closes the right nostril, the ring and little fingers the left."""
    s = t - 0.2 - RAISE
    blend = lambda at: ease((s - at) / 0.3 + 0.5)  # noqa: E731
    thumb = 1 - blend(PHASE - 0.1) * (1 - blend(3 * PHASE - 0.1))  # 1 presses on the nostril, 0 stands clear
    ring = blend(PHASE - 0.25) * (1 - blend(3 * PHASE + 0.15))
    return Grip(index=(85, 105, 0), middle=(85, 105, 0), ring=(10 + 6 * ring, 10 + 14 * ring, 26 * (1 - ring)),
                little=(12 + 6 * ring, 12 + 14 * ring, 30 * (1 - ring)), thumb=(0.128 - 0.02 * (1 - thumb), 0.016 + 0.034 * (1 - thumb),
                                                                                0.026))


def nadi_air(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    quarter, p = nadi_phase(t)
    if quarter in (-1, 4):
        return
    side = -1 if quarter in (0, 3) else 1  # the open nostril: left, right, right, left
    air(painter, body, side, p, inward=quarter % 2 == 0, t=t)


def air(painter: Painter, body: Body, side: int, p: float, inward: bool, t: float) -> None:
    """Short dashes moving along a curve into or out of a nostril."""
    f, u, r = body.head_frame.T
    nostril = body.head + f * 0.11 - u * 0.027 + r * (side * 0.012)
    strength = ease(p / 0.12) * ease((1 - p) / 0.12)
    curve = [nostril + r * (side * (0.004 + 0.16 * q ** 1.4)) - u * (0.004 + 0.13 * q - 0.05 * q * q) for q in np.linspace(0, 1, 40)]
    points = [painter.view.xy(c) for c in curve]
    for k in range(4):
        q = (k / 4 + (-t if inward else t) * 0.45) % 1
        a, b = int(q * 33), int(q * 33) + 6
        fade = strength * math.sin(math.pi * q) ** 0.6
        stroke(painter, points[a:b], 0.009, AIR_IN if inward else AIR_OUT, fade)


NADI_SHODHANA = Clip("nadi_shodhana", Camera(90, 6), CROSSED, (Step(AT_NOSE, RAISE, 4 * PHASE), Step(CROSSED, RAISE, 0.2)),
                     rest=0.2, mat=SEAT_MAT, mat_at=SEAT_AT, breathing=nadi_breath, glow=0.6,
                     hands={"hand_r": nasagra, "hand_l": JNANA}, marks=nadi_air, close=(0.74, 0.0, 0.70),
                     lifts={"hand_r": 0.5, "forearm_r": 0.4}, icon=1)

# ------------------------------------------------------------------------------------------------------- bhramari
OVER_FACE = reach(("head", 0.085, -0.014, 0.160), (0.1, -0.3, 1), palm((0.16, 0.10, -1), (-1, 0, -0.2)))
CLOSED_IN = pose(CROSSED, arms=OVER_FACE)
SHANMUKHI = Grip(index=(8, 6, 2), middle=(10, 8, 10), ring=(12, 10, 24), little=(16, 12, 36), thumb=(0.048, 0.006, 0.088))
HUM = 4.9


def hum(t: float) -> Breath:
    s = t - 0.3 - 1.4
    return whole(0.0 if not 0 <= s < 2 * HUM else wave(s % HUM, 0.0, 1.6, 0.2, 3.0))


def hum_sound(painter: Painter, body: Body, s: float, t: float, begin: float, end: float) -> None:
    """Sound over the head from `begin` to `end` of a breath, `s` seconds into it."""
    ripples(painter, body.head, t, ease((s - begin) / 0.4) * ease((end - s) / 0.5), (52, 128), 0.17, half=24, step=0.05)


def closed_in_hum(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    s = t - 0.3 - 1.4
    if 0 <= s < 2 * HUM:
        hum_sound(painter, body, s % HUM, t, 1.8, HUM)


BHRAMARI = Clip("bhramari", FRONT, CROSSED, (Step(CLOSED_IN, 1.4, 2 * HUM), Step(CROSSED, 1.4, 0.2)), rest=0.3,
                mat=SEAT_MAT, mat_at=SEAT_AT, breathing=hum, glow=0.6, hands={"hand_r": SHANMUKHI, "hand_l": SHANMUKHI},
                marks=closed_in_hum,
                room=(0.17, 0.0),
                lifts={"hand_r": 0.3, "hand_l": 0.3}, icon=1)

# ---------------------------------------------------------------------------------------- kapalabhati and bhastrika
def puffs(painter: Painter, body: Body, strength: float, out: float, colour: tuple) -> None:
    """Three short strokes before the nose: `out` 0 at the nostrils, 1 a hand's breadth away."""
    f, u, r = body.head_frame.T
    for turn in (-16, 0, 16):
        a = math.radians(turn)
        way = (f * 0.72 - u * 0.69) * math.cos(a) + (f * 0.69 + u * 0.72) * math.sin(a)
        start = body.head + f * 0.118 - u * 0.045 + way * (0.018 + 0.060 * out)
        stroke(painter, [painter.view.xy(start), painter.view.xy(start + way * 0.050)], 0.010, colour, strength)


STROKE = 1.0


def snap(t: float) -> Breath:
    """A quick pull of the belly on the out-breath; the breath comes back in by itself. The chest stays still."""
    s = t % STROKE
    return Breath(0.75 - 1.15 * wave(s, 0.10, 0.16, 0.06, 0.60), 0.12, 0.12)


def snap_air(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    s = (t % STROKE - 0.12) / 0.34
    if 0 < s < 1:
        puffs(painter, body, math.sin(math.pi * s) ** 0.7, ease(s), AIR_OUT)


BELLY_VIEW = Camera(30, 10)
KAPALABHATI = Clip("kapalabhati", BELLY_VIEW, CROSSED, (Step(CROSSED, 0.5, 9.5),), rest=0.0, mat=SEAT_MAT, mat_at=SEAT_AT,
                   breathing=snap, glow=0.9, hands=BOTH_JNANA, marks=snap_air)

BELLOWS = 1.25


def bellows(t: float) -> Breath:
    """In and out with equal force, chest and belly together."""
    s = (t % BELLOWS) / BELLOWS
    full = 0.5 - 0.5 * math.cos(2 * math.pi * s)
    return Breath(full, full, full)


def bellows_air(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    s = (t % BELLOWS) / BELLOWS * 2
    p = s % 1
    puffs(painter, body, math.sin(math.pi * p) ** 0.8, ease(1 - p if s < 1 else p), AIR_IN if s < 1 else AIR_OUT)


BHASTRIKA = Clip("bhastrika", BELLY_VIEW, CROSSED, (Step(CROSSED, 0.5, 9.5),), rest=0.0, mat=SEAT_MAT, mat_at=SEAT_AT,
                 breathing=bellows, glow=0.9, hands=BOTH_JNANA, marks=bellows_air)

# --------------------------------------------------------------------------------------------------------- ujjayi
SIGH = 6.5


def long_out(t: float) -> Breath:
    return whole(wave(t % SIGH, 0.0, 2.5, 0.15, 3.85))


def throat_sound(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    """A soft sound at the throat, on the way in and on the way out."""
    s = t % SIGH
    inward = s < 2.5
    strength = ease(s / 0.4) * ease((2.55 - s) / 0.4) if inward else ease((s - 2.65) / 0.4) * ease((SIGH - s) / 0.5)
    throat = (body.spine[-1][0] + body.neck_top) / 2 + body.chest[:, 0] * 0.045
    x, y = painter.view.xy(throat)
    for k in range(3):
        out = (k / 3 + (-t if inward else t) * 0.35) % 1
        r = (0.035 + 0.085 * out) * painter.view.scale
        arc = [(x + r * math.cos(a), y - r * math.sin(a)) for a in np.linspace(math.radians(-48), math.radians(34), 15)]
        stroke(painter, arc, 0.008, AIR_IN if inward else AIR_OUT, strength * math.sin(math.pi * out) ** 0.7)


UJJAYI = Clip("ujjayi", Camera(24, 8), CROSSED, (Step(CROSSED, 0.5, 2 * SIGH - 0.5),), rest=0.0, mat=SEAT_MAT, mat_at=SEAT_AT,
              breathing=long_out, glow=0.7, hands=BOTH_JNANA, marks=throat_sound, close=(0.80, 0.07, 0.66))

# -------------------------------------------------------------------------------------------------------- shitali
TONGUE = (206, 110, 104)
COOL = 6.5


def cooling(t: float) -> Breath:
    return whole(wave(t % COOL, 0.5, 2.4, 0.5, 2.8))


def rolled_tongue(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    """The tongue, its sides rolled up into a tube, out for the in-breath; then the mouth closes and the nose breathes out."""
    s = t % COOL
    shown = ease(s / 0.45) * ease((3.3 - s) / 0.45)
    f, u, r = body.head_frame.T
    lips = body.head + f * 0.098 - u * 0.056
    way = unit(f * 0.94 - u * 0.34)
    if shown > 0.03:
        tip = lips + way * (0.052 * shown)
        painter.paint([[(lips, 0.0095, 0.0), (tip, 0.0105, 0.0)]], TONGUE, edge=False)
        painter.paint([[(tip + way * 0.005, 0.0055, 0.0), (tip + way * 0.007, 0.0055, 0.0)]], (128, 58, 58), edge=False)
    drawing = ease((s - 0.45) / 0.3) * ease((3.0 - s) / 0.3)
    for turn in (-15, 0, 15):
        a = math.radians(turn)
        side = way * math.cos(a) + unit(u * 0.94 + f * 0.34) * math.sin(a)
        for k in range(2):
            out = (k / 2 - t * 0.55) % 1
            start = lips + way * 0.066 + side * (0.012 + 0.12 * out)
            stroke(painter, [painter.view.xy(start), painter.view.xy(start + side * 0.030)], 0.007, AIR_IN,
                   drawing * math.sin(math.pi * out) ** 0.7)
    if s > 3.4:
        nose_out(painter, body, t, ease((s - 3.4) / 0.3) * ease((COOL - 0.1 - s) / 0.4))


def nose_out(painter: Painter, body: Body, t: float, strength: float) -> None:
    f, u, r = body.head_frame.T
    for turn in (-12, 12):
        a = math.radians(turn)
        way = (f * 0.5 - u * 0.87) * math.cos(a) + (f * 0.87 + u * 0.5) * math.sin(a)
        for k in range(2):
            out = (k / 2 + t * 0.5) % 1
            start = body.head + f * 0.118 - u * 0.042 + way * (0.012 + 0.11 * out)
            stroke(painter, [painter.view.xy(start), painter.view.xy(start + way * 0.030)], 0.007, AIR_OUT,
                   strength * math.sin(math.pi * out) ** 0.7)


SHITALI = Clip("shitali", Camera(14, 6), CROSSED, (Step(CROSSED, 0.5, 2 * COOL - 0.5),), rest=0.0, mat=SEAT_MAT, mat_at=SEAT_AT,
               breathing=cooling, glow=0.7, hands=BOTH_JNANA, marks=rolled_tongue, close=(0.62, 0.09, 0.74))

# ------------------------------------------------------------------------------------------------------ yoga nidra
ROUTE = (("arm_r", "tip"), ("arm_r", "joint"), ("arm_r", "root"), ("leg_r", "root"), ("leg_r", "joint"), ("leg_r", "tip"),
         ("arm_l", "tip"), ("arm_l", "joint"), ("arm_l", "root"), ("leg_l", "root"), ("leg_l", "joint"), ("leg_l", "tip"))
PASSING = 12.0
REST_BREATH = 6.0


def attention(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    """A soft light that goes round the body as the attention does: the right side, then the left."""
    at = (t % PASSING) / PASSING * len(ROUTE)
    for k, (limb, joint) in enumerate(ROUTE):
        near = max(0.0, 1 - abs((at - k - 0.5 + len(ROUTE) / 2) % len(ROUTE) - len(ROUTE) / 2) / 0.95)
        if near:
            x, y = painter.view.xy(getattr(body.limbs[limb], joint))
            for size, strength in ((0.105, 0.16), (0.090, 0.18), (0.072, 0.22), (0.052, 0.28), (0.032, 0.35)):
                stroke(painter, [(x - 0.5, y), (x + 0.5, y)], 2 * size, (255, 236, 176), strength * ease(near))


YOGA_NIDRA = Clip("yoga_nidra", Camera(28, 42), AT_REST, (Step(AT_REST, 0.5, PASSING - 0.5),), rest=0.0, mat=(0.98, 0.50),
                  breathing=lambda t: whole(0.9 * wave(t % REST_BREATH, 0.0, 2.5, 0.1, 3.4)), glow=0.6, marks=attention)

# -------------------------------------------------------------------------------------------------------- trataka
CANDLE_X = 0.74
STAND_BOX = Box((CANDLE_X - 0.075, 0.0, -0.075), (CANDLE_X + 0.075, 0.62, 0.075), (206, 178, 150), LIGHT)


def candle(painter: Painter, body: Body, breath: Breath, t: float) -> None:
    """A candle at the height of the eyes with a steady flame, and the line of the gaze."""
    view = painter.view
    foot, wick = np.array([CANDLE_X, 0.63, 0.0]), np.array([CANDLE_X, 0.785, 0.0])
    (x, y0), (_, y1) = view.xy(foot), view.xy(wick)
    w = 0.019 * view.scale
    pen = ImageDraw.Draw(painter.image)
    pen.rounded_rectangle([x - w, y1, x + w, y0], radius=w * 0.5, fill=(255, 252, 246), outline=(222, 212, 194), width=3)
    sway = 0.0022 * math.sin(2 * math.pi * t / 2.5) * view.scale
    for size, colour in ((1.0, FLAME), (0.55, (250, 214, 140))):
        h, b = 0.062 * size * view.scale, 0.0165 * size * view.scale
        drop = [(x + sway * (1 - math.cos(a)) / 2 + b * math.sin(a) * (1 + math.cos(a)) / 1.3,
                 y1 - h * (1 - math.cos(a)) / 2 - 3) for a in np.linspace(0, 2 * math.pi, 40)]
        pen.polygon(drop, fill=colour)
    eye = body.head + body.head_frame[:, 0] * 0.15 + body.head_frame[:, 1] * 0.022
    flame = np.array([CANDLE_X - 0.05, 0.815, 0.0])
    for k in range(8):
        a, b = eye + (flame - eye) * ((k + 0.2) / 8), eye + (flame - eye) * ((k + 0.65) / 8)
        stroke(painter, [view.xy(a), view.xy(b)], 0.006, FLAME, 0.55)


TRATAKA = Clip("trataka", Camera(16, 10), CROSSED, (Step(CROSSED, 0.5, 9.5),), rest=0.0, mat=(0.62, 0.42), mat_at=(0.28, 0.0),
               breathing=lambda t: whole(wave(t % 5.0, 0.0, 2.2, 0.2, 2.6)), glow=0.5, hands=BOTH_JNANA, props=(STAND_BOX,), marks=candle)

CLIPS = (SECTIONAL_BREATHING, OMKAR, NADI_SHODHANA, BHRAMARI, DHYANA, KAPALABHATI, BHASTRIKA, UJJAYI, SHITALI, YOGA_NIDRA, TRATAKA)
