"""The body: a 3D skeleton of fixed proportions, posed by joint angles or by where the hands and feet are.

The body faces +x, up is +y, and its right side is +z; lengths are in metres for a person 1.69 m tall. A pose says
where the pelvis is and how it is turned, how the spine bends, and what each limb does:

  reach(...)  puts a wrist or ankle at a point (on the floor, on a knee, on the chest); knee and elbow follow.
  swing(...)  sets a limb by its joint angles.

Sideways distances in a limb are always counted outward from the body, so one definition serves both sides and
`mirror` swaps them. Moving from one pose to another blends joint angles and reach points, never joint positions:
bones keep their length, and a planted hand or foot stays planted."""

import math
from dataclasses import dataclass, field, replace
from functools import lru_cache

import numpy as np

THIGH, SHIN, UPPER_ARM, FOREARM = 0.42, 0.41, 0.28, 0.25
SPINE, NECK, HEAD_UP = 0.52, 0.085, 0.09  # hips to the base of the neck, up to the skull, up to the middle of the head
HIP_OUT, SHOULDER_OUT, SHOULDER_AT = 0.088, 0.160, 0.90
VERTEBRAE = 14
SOLE = 0.075  # the ankle's height over the floor when the foot is flat

ZERO = np.zeros(3)
UP = np.array([0.0, 1.0, 0.0])


def unit(v: np.ndarray) -> np.ndarray:
    n = math.sqrt(float(v @ v))
    return v / n if n > 1e-9 else v


def across(v: np.ndarray, axis: np.ndarray, otherwise: np.ndarray) -> np.ndarray:
    """The part of v square to `axis`, as a unit vector; `otherwise` stands in when v runs along the axis."""
    w = v - axis * float(v @ axis)
    if float(w @ w) < 1e-6:
        w = otherwise - axis * float(otherwise @ axis)
    return unit(w)


# ---------------------------------------------------------------------------------------------- what a limb does


@dataclass(frozen=True)
class Reach:
    """The wrist or ankle at `at` = (anchor, x, y, outward), the knee or elbow pointing towards `bend` (x, y, outward).

    Anchors: "floor" is the world itself; "pelvis", "chest" and "head" are frames that turn with the body (forward, up,
    outward); "own_knee", "other_ankle" and the like are joints, with the offset in world directions."""

    at: tuple
    bend: tuple
    end: tuple | None = None


@dataclass(frozen=True)
class Swing:
    """Joint angles in degrees: `forward` in the body's fore-and-aft plane (0 hangs down, 90 points ahead, 180 up),
    `out` to the side, `bend` of the knee or elbow, `turn` about the limb's own length (outward positive)."""

    forward: float = 0.0
    out: float = 0.0
    bend: float = 0.0
    turn: float = 0.0
    end: tuple | None = None


def reach(at: tuple, bend: tuple, end: tuple | None = None) -> Reach:
    return Reach(at, bend, end)


def swing(forward: float = 0.0, out: float = 0.0, bend: float = 0.0, turn: float = 0.0, end: tuple | None = None) -> Swing:
    return Swing(forward, out, bend, turn, end)


# A foot or hand: ("joint", degrees pointed or flexed, degrees turned out) follows the limb;
# ("world", direction of toes or fingers, direction the sole or palm faces) does not.


def flat(out: float = 0.0, heel: float = 0.0) -> tuple:
    """A foot on the floor, toes turned `out` degrees, the heel lifted by `heel` degrees."""
    o, h = math.radians(out), math.radians(heel)
    return ("world", (math.cos(o) * math.cos(h), -math.sin(h), math.sin(o) * math.cos(h)),
            (-math.cos(o) * math.sin(h), -math.cos(h), -math.sin(o) * math.sin(h)))


def toes_down(out: float = 0.0) -> tuple:
    """A foot resting on its upper side, toes pointing back."""
    o = math.radians(out)
    return ("world", (-math.cos(o) * 0.94, -0.34, math.sin(o) * 0.94), (-0.34 * math.cos(o), 0.94, 0.34 * math.sin(o)))


def pointed(degrees: float = 0.0, out: float = 0.0) -> tuple:
    return ("joint", degrees, out)


def palm(fingers: tuple, faces: tuple) -> tuple:
    return ("world", fingers, faces)


PALM_DOWN = palm((1, 0, 0), (0, -1, 0))
HAND = ("joint", 0.0, 80.0)  # in line with the forearm, the palm turned in


@dataclass(frozen=True)
class Pose:
    at: tuple = (0.0, 0.905, 0.0)  # the middle of the hips
    pitch: float = 0.0  # the pelvis: 0 upright, 90 face down, -90 on the back
    roll: float = 0.0  # leaning to the right
    yaw: float = 0.0  # turned to the right
    low: float = -6.0  # bend of the lower spine, forward positive
    high: float = 10.0  # bend of the upper spine
    side: float = 0.0  # bend of the whole spine to the right
    twist: float = 0.0  # turn of the whole spine to the right
    neck: float = 4.0
    nod: float = -8.0
    look: float = 0.0  # the head turned to the right
    tilt: float = 0.0  # the head leaning to the right
    shrug: float = 0.0  # the shoulders drawn up towards the ears, in metres
    leg_r: Reach | Swing = field(default_factory=Swing)
    leg_l: Reach | Swing = field(default_factory=Swing)
    arm_r: Reach | Swing = field(default_factory=Swing)
    arm_l: Reach | Swing = field(default_factory=Swing)
    pivot: str | None = None  # "neck", "shoulder" or "head": what stays in place while moving to or from this pose


SCALARS = ("pitch", "roll", "yaw", "low", "high", "side", "twist", "neck", "nod", "look", "tilt", "shrug")


def pose(base: Pose | None = None, *, legs: Reach | Swing | None = None, arms: Reach | Swing | None = None, **changes) -> Pose:
    """A pose from `base`, with `legs` and `arms` setting both sides at once."""
    for both, names in ((legs, ("leg_r", "leg_l")), (arms, ("arm_r", "arm_l"))):
        if both is not None:
            for name in names:
                changes.setdefault(name, both)
    return replace(base or Pose(), **changes)


def mirror(p: Pose) -> Pose:
    return replace(p, at=(p.at[0], p.at[1], -p.at[2]), roll=-p.roll, yaw=-p.yaw, side=-p.side, twist=-p.twist,
                   look=-p.look, tilt=-p.tilt, leg_r=p.leg_l, leg_l=p.leg_r, arm_r=p.arm_l, arm_l=p.arm_r)


# ------------------------------------------------------------------------------------------------- solving a pose


def rotation(pitch: float, lean: float, turn: float) -> np.ndarray:
    """A small turn in a frame whose columns are forward, up and right: pitching forward, leaning right, turning right."""
    p, s, t = math.radians(pitch), math.radians(lean), math.radians(turn)
    cp, sp, cs, ss, ct, st = math.cos(p), math.sin(p), math.cos(s), math.sin(s), math.cos(t), math.sin(t)
    pitched = np.array([[cp, sp, 0.0], [-sp, cp, 0.0], [0.0, 0.0, 1.0]])
    leaned = np.array([[1.0, 0.0, 0.0], [0.0, cs, -ss], [0.0, ss, cs]])
    turned = np.array([[ct, 0.0, -st], [0.0, 1.0, 0.0], [st, 0.0, ct]])
    return turned @ pitched @ leaned


@dataclass
class Limb:
    root: np.ndarray
    joint: np.ndarray  # knee or elbow
    tip: np.ndarray  # ankle or wrist
    front: np.ndarray  # the way the shin faces; for an arm, the outer side of the forearm
    toes: np.ndarray  # the direction of the toes or fingers
    sole: np.ndarray  # the direction the sole or palm faces
    thumb: int  # the side of the hand the thumb is on
    miss: float  # how far the tip is from the point it was to reach


@dataclass
class Body:
    spine: list  # (point, frame) from the hips to the base of the neck
    chest: np.ndarray
    neck_top: np.ndarray
    head: np.ndarray
    head_frame: np.ndarray
    limbs: dict


def two_bones(root: np.ndarray, target: np.ndarray, bend: np.ndarray, a: float, b: float) -> tuple:
    line = target - root
    wanted = math.sqrt(float(line @ line))
    far = min(max(wanted, abs(a - b) + 0.002), (a + b) * 0.9995)
    along = unit(line)
    out = across(bend, along, UP)
    x = (a * a - b * b + far * far) / (2 * far)
    h = math.sqrt(max(a * a - x * x, 0.0))
    return root + along * x + out * h, root + along * far, out, abs(wanted - far)


def swung(s: Swing, frame: np.ndarray, side: int, leg: bool) -> tuple:
    """The directions of a limb's two bones and of its knee or elbow, from joint angles."""
    f, o, t = math.radians(s.forward), math.radians(s.out), math.radians(s.turn)
    upper = np.array([math.cos(o) * math.sin(f), -math.cos(o) * math.cos(f), side * math.sin(o)])
    front = np.array([math.cos(f), math.sin(f), 0.0])
    beside = np.cross(upper, front)
    front = front * math.cos(t) + beside * (math.sin(t) * (1 if float(beside[2]) * side > 0 else -1))
    b = math.radians(s.bend)
    lower = upper * math.cos(b) + front * (math.sin(b) * (-1 if leg else 1))
    facing = front if leg else -front
    return frame @ upper, frame @ lower, frame @ facing


def weighted(vectors: list, weights: list) -> np.ndarray:
    return sum((v * w for v, w in zip(vectors, weights, strict=True)), ZERO)


def turned(vectors: list, weights: list, about: np.ndarray) -> np.ndarray:
    """The weighted mean of directions, turning evenly from one to the next; opposite ones turn `about` an axis."""
    mean, total = vectors[0], weights[0]
    for v, w in zip(vectors[1:], weights[1:], strict=True):
        total += w
        cosine = min(1.0, max(-1.0, float(mean @ v)))
        angle = math.acos(cosine)
        if angle > 1e-4 and total > 1e-9:
            side = unit(np.cross(about, mean)) if angle > 3.0 else unit(v - mean * cosine)
            part = angle * w / total
            mean = unit(mean * math.cos(part) + side * math.sin(part))
    return mean


@lru_cache(maxsize=512)
def landmark(p: Pose, part: str) -> tuple:
    """Where the base of the neck, the shoulders or the head of `p` are."""
    body = solve([(replace(p, pivot=None), 1.0)])
    return tuple({"neck": body.spine[-1][0], "head": body.head, "shoulder": body.spine[int(SHOULDER_AT * VERTEBRAE)][0]}[part])


def solve(mix: list) -> Body:
    """The body for `mix`, a list of (pose, weight) whose weights add up to 1."""
    poses, weights = [p for p, _ in mix], [w for _, w in mix]
    v = {name: sum(getattr(p, name) * w for p, w in mix) for name in SCALARS}
    at = weighted([np.array(p.at, float) for p in poses], weights)
    pivot = next((p.pivot for p in poses if p.pivot), None)
    if pivot and len(poses) > 1:
        loose = replace(poses[0], at=tuple(at), pivot=None, **v)
        at = at + weighted([np.array(landmark(p, pivot)) for p in poses], weights) - np.array(landmark(loose, pivot))
    frame = rotation(v["pitch"], v["roll"], v["yaw"])
    spine, point = [(at, frame)], at
    step = SPINE / VERTEBRAE
    for k in range(VERTEBRAE):
        bend = (v["low"] if k < VERTEBRAE / 2 else v["high"]) / (VERTEBRAE / 2)
        half = rotation(bend / 2, v["side"] / VERTEBRAE / 2, v["twist"] / VERTEBRAE / 2)
        point = point + (frame @ half)[:, 1] * step
        frame = frame @ half @ half
        spine.append((point, frame))
    base, chest = spine[-1]
    neck = chest @ rotation(v["neck"], v["tilt"] / 2, v["look"] / 2)
    head_frame = neck @ rotation(v["nod"], v["tilt"] / 2, v["look"] / 2)
    neck_top = base + neck[:, 1] * NECK
    head = neck_top + head_frame[:, 1] * HEAD_UP
    pelvis = spine[0][1]
    joints = {}
    limbs = {}
    for kind, sides in (("leg", (("r", 1), ("l", -1))), ("arm", (("r", 1), ("l", -1)))):
        leg = kind == "leg"
        a, b = (THIGH, SHIN) if leg else (UPPER_ARM, FOREARM)
        for name, side in sides:
            specs = [getattr(p, f"{kind}_{name}") for p in poses]
            body_frame = pelvis if leg else chest
            outward = np.array([1.0, 1.0, float(side)])

            def place(anchor: tuple, side: int = side, name: str = name) -> np.ndarray:
                where, *offset = anchor
                offset = np.array(offset, float) * np.array([1.0, 1.0, float(side)])
                if where == "floor":
                    return offset
                if where == "pelvis":
                    return at + pelvis @ offset
                if where == "chest":
                    return base + chest @ offset
                if where == "head":
                    return head + head_frame @ offset
                whose, joint = where.split("_")
                return joints[joint + "_" + (name if whose == "own" else "rl"["lr".index(name)])] + offset

            reaching = all(isinstance(s, Reach) for s in specs)
            swinging = all(isinstance(s, Swing) for s in specs)
            if leg:
                root = at + pelvis[:, 2] * (side * HIP_OUT)
            else:
                k = int(SHOULDER_AT * VERTEBRAE)
                point, where = spine[k]
                # The shoulder blade lifts and draws in as the arm goes up.
                aim = [unit(place(s.at) - point) if isinstance(s, Reach) else swung(s, chest, side, False)[0] for s in specs]
                up = max(0.0, float(weighted(aim, weights) @ where[:, 1]))
                root = point + where[:, 2] * (side * (SHOULDER_OUT - 0.02 * up)) + where[:, 1] * (0.05 * up + v["shrug"])
            miss = 0.0
            if reaching:
                target = weighted([place(s.at) for s in specs], weights)
                bend = weighted([unit(np.array(s.bend, float) * outward) for s in specs], weights)
                joint, tip, front, miss = two_bones(root, target, bend, a, b)
            else:
                if swinging:
                    blended = Swing(*(sum(getattr(s, n) * w for s, w in zip(specs, weights, strict=True))
                                      for n in ("forward", "out", "bend", "turn")))
                    upper, lower, front = swung(blended, body_frame, side, leg)
                else:
                    parts = []
                    for s in specs:
                        if isinstance(s, Swing):
                            parts.append(swung(s, body_frame, side, leg))
                        else:
                            j, t, n, _ = two_bones(root, place(s.at), np.array(s.bend, float) * outward, a, b)
                            parts.append((unit(j - root), unit(t - j), n))
                    upper, lower, front = (turned([p[i] for p in parts], weights, body_frame[:, 2]) for i in range(3))
                joint = root + upper * a
                tip = joint + lower * b
            bone = unit(tip - joint)
            upper = unit(joint - root)
            facing = across(front, upper, body_frame[:, 0])
            front = across(facing * float(upper @ bone) - upper * float(facing @ bone), bone,
                           body_frame[:, 0])  # turned with the lower bone
            toes, soles = [], []
            for s in specs:
                end = s.end or (pointed() if leg else HAND)
                if end[0] == "world":
                    toes.append(unit(np.array(end[1], float) * outward))
                    soles.append(unit(np.array(end[2], float) * outward))
                    continue
                angle, turn = math.radians(end[1]), math.radians(end[2])
                beside = np.cross(bone, front)
                beside = beside * (1 if float(beside @ body_frame[:, 2]) * side > 0 else -1)
                ahead = front * math.cos(turn) + beside * math.sin(turn)
                if leg:
                    toes.append(ahead * math.cos(angle) + bone * math.sin(angle))
                    soles.append(bone * math.cos(angle) - ahead * math.sin(angle))
                else:  # fingers carry on from the forearm; the palm faces the way the elbow folds
                    inside = -ahead
                    toes.append(bone * math.cos(angle) + inside * math.sin(angle))
                    soles.append(inside * math.cos(angle) - bone * math.sin(angle))
            toe = turned(toes, weights, body_frame[:, 2] if leg else UP)
            sole = across(turned(soles, weights, body_frame[:, 0]), toe, -UP)
            limbs[f"{kind}_{name}"] = Limb(root, joint, tip, front, toe, sole, side, miss)
            names = ("hip", "knee", "ankle") if leg else ("shoulder", "elbow", "wrist")
            for label, where in zip(names, (root, joint, tip), strict=True):
                joints[f"{label}_{name}"] = where
            joints[("thigh_" if leg else "biceps_") + name] = (root + joint) / 2
            if leg:
                joints["ham_" + name] = root + (joint - root) * 0.74  # where hands hold a thigh, short of the knee
            joints[("shin_" if leg else "forearm_") + name] = (joint + tip) / 2
    return Body(spine, chest, neck_top, head, head_frame, limbs)


def settled(p: Pose, part: str, x: float | None = None, y: float | None = None) -> Pose:
    """`p` moved so that `part` ("neck", "head" or "shoulder") is at x, or at height y, and pivots there. Limbs that
    reach follow."""
    point = landmark(p, part)
    return replace(p, pivot=part, at=(p.at[0] + (0.0 if x is None else x - point[0]), p.at[1] + (0.0 if y is None else y - point[1]),
                                      p.at[2]))
