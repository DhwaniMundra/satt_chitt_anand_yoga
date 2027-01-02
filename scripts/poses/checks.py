"""What can be checked without an eye: the body of every frame, and the finished file."""

import json
import math
import re
import subprocess
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

from poses.body import FOREARM, NECK, SHIN, SPINE, THIGH, UPPER_ARM, VERTEBRAE, Body, Limb
from poses.clip import FPS, Clip, breath_at, ground
from poses.figure import every_ball, foot, head, parts
from poses.render import SIZE, Renderer

SINK = 0.015  # metres a soft part may press into the mat
FLOAT = 0.03  # metres the lowest part may be off it
STRIDE = 0.115  # the most any joint moves between two frames
MISS = 0.006  # the most a hand or foot may stay short of its place while a pose is held
LARGEST_FILE = 400_000
REFERENCES, LEVEL = 4, 31  # what the decoders of weak phones and of the emulator can hold
NECK_BACK, NECK_TURN = 52, 60  # degrees between the chest and the head
DEEP = 0.05  # metres two limbs may press into each other; more, and one passes through the other
FOLDED = 0.035  # the same for a limb against the trunk, the neck or the head
TRUNK_PARTS = ("belly", "chest", "neck", "head", "shoulder r", "shoulder l")
WRIST, SHOULDER = 65, 85  # degrees: the hand bent sideways in a hold, the upper arm taken behind the trunk


@dataclass
class Report:
    key: str
    faults: list = field(default_factory=list)
    facts: dict = field(default_factory=dict)

    def need(self, holds: bool, fault: str) -> None:
        if not holds:
            self.faults.append(fault)


NAMES = [f"spine {k}" for k in range(0, VERTEBRAE + 1, 2)] + ["neck", "head"]
NAMES += [f"{limb} {joint}" for limb in ("leg_r", "leg_l", "arm_r", "arm_l") for joint in ("root", "joint", "tip", "toes")]


def joints(body: Body) -> np.ndarray:
    points = [p for p, _ in body.spine[::2]] + [body.neck_top, body.head]
    for limb in body.limbs.values():
        points += [limb.root, limb.joint, limb.tip, limb.tip + limb.toes * 0.15]
    return np.array(points)


def bone_error(body: Body) -> float:
    spans = [(body.spine[k][0], body.spine[k + 1][0], SPINE / VERTEBRAE) for k in range(VERTEBRAE)]
    spans.append((body.spine[-1][0], body.neck_top, NECK))
    for name, limb in body.limbs.items():
        upper, lower = (THIGH, SHIN) if name.startswith("leg") else (UPPER_ARM, FOREARM)
        spans += [(limb.root, limb.joint, upper), (limb.joint, limb.tip, lower)]
    return max(abs(float(np.linalg.norm(a - b)) - size) for a, b, size in spans)


def lowest(body: Body, clip: Clip, t: float) -> tuple:
    """The smallest space between the body and the mat, or what lies on it, and the part it is at."""
    chains = [(part.name, part.chains) for part in parts(body, breath_at(clip, t))] + [("head", head(body)[0])]
    return min((float(p[1]) - r - ground(clip.props, float(p[0]), float(p[2])), name) for name, some in chains for chain in some for p, r,
               _ in chain)


def neck_angles(body: Body) -> tuple:
    """How far the head is bent back from the chest, and how far it is turned, in degrees."""
    chest, skull = body.chest, body.head_frame
    face = chest.T @ skull[:, 0]
    back = math.degrees(math.atan2(float(face[1]), math.hypot(float(face[0]), float(face[2]))))
    return back, abs(math.degrees(math.atan2(float(face[2]), float(face[0]))))


def apart(a: np.ndarray, b: np.ndarray, c: np.ndarray, d: np.ndarray) -> float:
    """The shortest distance between the segments a-b and c-d."""
    u, v, w = b - a, d - c, a - c
    uu, uv, vv, uw, vw = u @ u, u @ v, v @ v, u @ w, v @ w
    area = uu * vv - uv * uv
    s = min(1.0, max(0.0, (uv * vw - vv * uw) / area)) if area > 1e-12 else 0.0
    t = (uv * s + vw) / vv if vv > 1e-12 else 0.0
    if not 0 <= t <= 1:
        t = min(1.0, max(0.0, t))
        s = min(1.0, max(0.0, (uv * t - uw) / uu)) if uu > 1e-12 else 0.0
    return float(np.linalg.norm(w + u * s - v * t))


def rods(body: Body) -> dict:
    """The body as rods with a radius, a little thinner than they are drawn: touching is allowed, passing through is not."""
    at = [point for point, _ in body.spine]
    found = {"belly": (at[3], at[8], 0.072), "chest": (at[8], at[12], 0.080), "neck": (at[14], body.neck_top, 0.040),
             "head": (body.head, body.head - body.head_frame[:, 1] * 0.03, 0.080)}
    for side in "rl":
        arm, leg = body.limbs["arm_" + side], body.limbs["leg_" + side]
        found["shoulder " + side] = (at[13], arm.root, 0.040)
        found["upper arm " + side] = (arm.root + (arm.joint - arm.root) * 0.35, arm.joint, 0.032)
        found["forearm " + side] = (arm.joint, arm.tip, 0.026)
        found["hand " + side] = (arm.tip, arm.tip + arm.toes * 0.11, 0.014)
        found["thigh " + side] = (leg.root + (leg.joint - leg.root) * 0.25, leg.joint, 0.052)
        found["shin " + side] = (leg.joint, leg.tip, 0.038)
        found["foot " + side] = (leg.tip, leg.tip + leg.toes * 0.13 + leg.sole * 0.03, 0.024)
    return found


PAIRS = [(a + " " + p, b + " " + q) for a in ("upper arm", "forearm", "hand") for p in "rl" for b in ("thigh", "shin",
                                                                                                      "foot") for q in "rl"]
PAIRS += [(a + " " + p, b) for a in ("forearm", "hand", "thigh", "shin", "foot") for p in "rl" for b in ("belly", "chest")]
PAIRS += [(a + " " + p, b) for a in ("forearm", "hand", "thigh", "shin") for p in "rl" for b in ("neck", "head")]
PAIRS += [(a + " " + p, "shoulder " + q) for a in ("hand", "thigh", "shin") for p in "rl" for q in "rl"]
PAIRS += [("forearm r", "shoulder l"), ("forearm l", "shoulder r"), ("upper arm r", "head"), ("upper arm l", "head")]
PAIRS += [("foot r", "thigh l"), ("foot l", "thigh r"), ("foot r", "shin l"), ("foot l", "shin r"), ("shin r", "shin l"),
          ("foot r", "foot l"),
          ("shin r", "thigh l"), ("shin l", "thigh r"), ("forearm r", "forearm l")]


def overlap(body: Body) -> list:
    """(how deep, one part, the other) of every pair of parts that run into each other, in metres."""
    rod = rods(body)
    return [(rod[a][2] + rod[b][2] - apart(rod[a][0], rod[a][1], rod[b][0], rod[b][1]), a, b) for a, b in PAIRS]


def shoulder_back(body: Body) -> float:
    """How far an upper arm is taken behind the plane of the shoulders, in degrees."""
    frame = body.spine[12][1]
    return max(math.degrees(math.asin(min(1.0, max(0.0, -float(frame[:, 0] @ (arm.joint - arm.root)) / UPPER_ARM))))
               for arm in (body.limbs["arm_r"], body.limbs["arm_l"]))


def wrist_aside(body: Body) -> float:
    """How far a hand is bent towards the thumb or the little finger, in degrees."""
    most = 0.0
    for side in "rl":
        arm = body.limbs["arm_" + side]
        bone = (arm.tip - arm.joint) / FOREARM
        flat = bone - arm.sole * float(bone @ arm.sole)
        size = float(np.linalg.norm(flat))
        if size > 0.5:
            most = max(most, math.degrees(math.acos(min(1.0, max(-1.0, float(flat @ arm.toes) / size)))))
    return most


def gap_to_knee(raised: Limb, standing: Limb) -> float:
    """The space between the raised foot and the knee of the standing leg."""
    bare = [np.linalg.norm(p - standing.joint) - r for chain in foot(raised) for p, r, _ in chain]
    return float(min(bare)) - 0.055


def check_body(clip: Clip, renderer: Renderer) -> Report:
    report = Report(clip.key)
    poses, low, bones, miss, back, turned = [], (9.0, "", 0.0), 0.0, (0.0, "", 0.0), 0.0, 0.0
    highest_low, knee, deep, folded, wrist, shoulder = 0.0, 9.0, (0.0, "", "", 0.0), (0.0, "", "", 0.0), 0.0, 0.0
    edge = float("inf")
    view = renderer.view
    size = SIZE * 2
    holds, at = [], clip.rest
    for step in clip.steps:
        at += step.move
        holds.append((at + 0.15, at + step.hold - 0.15))
        at += step.hold
    for k in range(clip.frames + 1):
        t = k / FPS
        body = renderer.body(t)
        poses.append(joints(body))
        bones = max(bones, bone_error(body))
        y, part = lowest(body, clip, t)
        low = min(low, (y, part, t))
        highest_low = max(highest_low, y)
        bent, turn = neck_angles(body)
        back, turned = max(back, bent), max(turned, turn)
        if any(a <= t <= b for a, b in holds):
            miss = max(miss, *((limb.miss, name, t) for name, limb in body.limbs.items()))
            wrist = max(wrist, wrist_aside(body))
        shoulder = max(shoulder, shoulder_back(body))
        if k % 2 == 0:
            found = [(*pair, t) for pair in overlap(body)]
            deep = max(deep, *(pair for pair in found if pair[2] not in TRUNK_PARTS))
            folded = max(folded, *(pair for pair in found if pair[2] in TRUNK_PARTS))
        if clip.key == "vrikshasana":
            legs = body.limbs["leg_r"], body.limbs["leg_l"]
            raised, standing = sorted(legs, key=lambda leg: -float(leg.tip[1]))
            if float(raised.tip[1]) > 0.2:
                knee = min(knee, gap_to_knee(raised, standing))
        if k % 3 == 0 and not clip.close:
            for p, r in every_ball(body, breath_at(clip, t)):
                x, y = view.xy(p)
                q = r * view.scale
                edge = min(edge, x - q, y - q, size - x - q, size - y - q)
    steps = np.array([np.linalg.norm(a - b, axis=1) for a, b in zip(poses, poses[1:])])
    strides, fastest = list(steps.max(axis=1)), NAMES[int(steps.max(axis=0).argmax())]
    report.facts = {"bones_mm": round(bones * 1000, 3), "lowest": (round(low[0], 3), low[1], round(low[2], 1)),
                    "stride_mm": (round(float(max(strides)) * 1000), fastest),
                    "loop_mm": round(float(np.linalg.norm(poses[0] - poses[-1], axis=1).max()) * 1000, 2),
                    "miss_mm": (round(miss[0] * 1000, 1), miss[1], round(miss[2], 1)), "neck_back": round(back), "neck_turn": round(turned)}
    report.facts.update(deep_mm=(round(deep[0] * 1000), *deep[1:3], round(deep[3], 1)),
                        folded_mm=(round(folded[0] * 1000), *folded[1:3], round(folded[3], 1)),
                        wrist=round(wrist), shoulder=round(shoulder))
    for (depth, limb, other, t), limit in ((deep, DEEP), (folded, FOLDED)):
        report.need(depth <= limit, f"{limb} passes {depth * 1000:.0f} mm into {other} at {t:.1f} s")
    report.need(wrist <= WRIST, f"a wrist is bent {wrist:.0f} degrees sideways")
    report.need(shoulder <= SHOULDER, f"an upper arm is {shoulder:.0f} degrees behind the trunk")
    filling = [breath_at(clip, k / FPS) for k in range(clip.frames + 1)]
    gulp = max(abs(a.belly - b.belly) for a, b in zip(filling, [*filling[1:], filling[0]], strict=True))
    report.need(gulp <= 0.4, f"the breath changes by {gulp:.0%} in one frame")
    if not clip.close:
        report.facts["edge_px"] = round(edge / 2)
        report.need(edge / 2 >= 16, f"comes within {edge / 2:.0f} px of the edge")
    longest = 20.0 if clip.key == "surya_namaskar" else 15.0
    report.need(8.0 <= clip.seconds <= longest + 0.01, f"lasts {clip.seconds:.1f} s")
    report.need(bones < 1e-6, f"a bone changes length by {bones * 1000:.2f} mm")
    report.need(low[0] >= -SINK, f"{low[1]} is {-low[0] * 1000:.0f} mm under the floor at {low[2]:.1f} s")
    report.need(highest_low <= FLOAT, f"the whole figure floats {highest_low * 1000:.0f} mm over the floor")
    report.need(max(strides) <= STRIDE, f"{fastest} jumps {max(strides) * 1000:.0f} mm at {strides.index(max(strides)) / FPS:.1f} s")
    report.need(report.facts["loop_mm"] < 0.01, f"first and last frames differ by {report.facts['loop_mm']} mm")
    report.need(miss[0] <= MISS, f"{miss[1]} stays {miss[0] * 1000:.0f} mm short of its place at {miss[2]:.1f} s")
    report.need(back <= NECK_BACK, f"the head is bent back {back:.0f} degrees")
    report.need(turned <= NECK_TURN, f"the head is turned {turned:.0f} degrees from the chest")
    if clip.key == "vrikshasana":
        report.facts["foot_to_knee_mm"] = round(knee * 1000)
        report.need(knee >= 0.02, f"the raised foot comes within {knee * 1000:.0f} mm of the knee")
    return report


def still(path: Path, picked: str) -> np.ndarray:
    """One frame of a file, by ffmpeg's `select` expression."""
    command = ["ffmpeg", "-v", "error", "-i", str(path), "-vf", f"select='{picked}'", "-vsync", "0", "-frames:v", "1",
               "-f", "rawvideo", "-pix_fmt", "rgb24", "-"]
    return np.frombuffer(subprocess.run(command, capture_output=True, check=True).stdout, np.uint8).astype(float)


def demands(path: Path) -> dict:
    """The profile, the level and the reference frames that the stream asks a decoder for, read from its own headers."""
    command = ["ffmpeg", "-v", "verbose", "-i", str(path), "-c", "copy", "-bsf:v", "trace_headers", "-frames:v", "1", "-f", "null", "-"]
    headers = subprocess.run(command, capture_output=True, text=True, check=True).stderr
    return {name: int(re.search(name + r"\s+\d+ = (\d+)", headers)[1]) for name in ("profile_idc", "level_idc", "max_num_ref_frames")}


def check_file(clip: Clip, path: Path, report: Report) -> None:
    out = subprocess.run(["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", str(path)], capture_output=True,
                         text=True, check=True)
    probe = json.loads(out.stdout)
    video, size, seconds = probe["streams"][0], path.stat().st_size, float(probe["format"]["duration"])
    report.facts.update(seconds=round(seconds, 2), kb=round(size / 1000))
    report.need(len(probe["streams"]) == 1, "has more than one stream")
    report.need((video["codec_name"], video["pix_fmt"]) == ("h264", "yuv420p"), f"is {video['codec_name']} {video['pix_fmt']}")
    asked = demands(path)
    report.facts.update(profile=video["profile"], level=asked["level_idc"], references=asked["max_num_ref_frames"])
    report.need(asked["profile_idc"] in (66, 77), f"has profile {video['profile']}")
    report.need(asked["level_idc"] <= LEVEL, f"has level {asked['level_idc']}")
    report.need(asked["max_num_ref_frames"] <= REFERENCES, f"asks for {asked['max_num_ref_frames']} reference frames")
    report.need((video["width"], video["height"]) == (SIZE, SIZE), f"is {video['width']}x{video['height']}")
    report.need(video["r_frame_rate"] == f"{FPS}/1", f"runs at {video['r_frame_rate']}")
    report.need(abs(seconds - clip.seconds) < 0.05, f"the file lasts {seconds:.1f} s, the clip {clip.seconds:.1f} s")
    report.need(size <= LARGEST_FILE, f"is {size / 1000:.0f} KB")
    first, second, last = (still(path, f"eq(n,{k})") for k in (0, 1, clip.frames - 1))
    seam, step = float(np.abs(first - last).mean()), float(np.abs(first - second).mean())
    report.facts["seam"] = round(seam, 2)
    report.need(seam <= step + 0.6, f"the last frame differs from the first by {seam:.1f} of 255 on average")
    start = path.read_bytes()
    report.need(0 < start.find(b"moov") < start.find(b"mdat"), "cannot start before it is loaded whole")
