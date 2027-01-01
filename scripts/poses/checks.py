"""What can be checked without an eye: the body of every frame, and the finished file."""

import json
import math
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
STRIDE = 0.09  # the most any joint moves between two frames
MISS = 0.006  # the most a hand or foot may stay short of its place while a pose is held
LARGEST_FILE = 400_000
NECK_BACK, NECK_TURN = 52, 60  # degrees between the chest and the head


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


def gap_to_knee(raised: Limb, standing: Limb) -> float:
    """The space between the raised foot and the knee of the standing leg."""
    bare = [np.linalg.norm(p - standing.joint) - r for chain in foot(raised) for p, r, _ in chain]
    return float(min(bare)) - 0.055


def check_body(clip: Clip, renderer: Renderer) -> Report:
    report = Report(clip.key)
    poses, low, bones, miss, back, turned = [], (9.0, "", 0.0), 0.0, (0.0, "", 0.0), 0.0, 0.0
    highest_low, knee = 0.0, 9.0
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


def check_file(clip: Clip, path: Path, report: Report) -> None:
    out = subprocess.run(["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", str(path)], capture_output=True,
                         text=True, check=True)
    probe = json.loads(out.stdout)
    video, size, seconds = probe["streams"][0], path.stat().st_size, float(probe["format"]["duration"])
    report.facts.update(seconds=round(seconds, 2), kb=round(size / 1000))
    report.need(len(probe["streams"]) == 1, "has more than one stream")
    report.need((video["codec_name"], video["pix_fmt"]) == ("h264", "yuv420p"), f"is {video['codec_name']} {video['pix_fmt']}")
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
