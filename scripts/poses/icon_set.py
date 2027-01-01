"""Which moment of each item its icon shows, from which side, and the few marks that tell the breathing practices apart."""

import math

from poses.body import Pose, palm, pose, reach, swing
from poses.figure import Camera
from poses.icons import Dot, Icon, Stroke, arc
from poses.library import CLIPS
from poses.seats import CROSSED, PRONE, STAND, SUPINE

SIDE, FRONT = Camera(0, 0), Camera(90, 0)
FROM_FRONT_ABOVE = Camera(90, 24)
ABOVE = Camera(0, 88)


def shown(key: str) -> Pose:
    clip = CLIPS[key]
    return (clip.start, *(step.pose for step in clip.steps))[clip.icon]


def beside(at: dict, out: float, width: float = 1.1) -> list:
    """Sound on both sides of the head."""
    return [arc(at["head"], r, side - 32, side + 32, width, alpha) for side in (0, 180) for r, alpha in ((3.7 + out, 1.0), (5.6 + out, 1.0))]


def over_body(at: dict) -> list:
    """The breath rising over the trunk."""
    x, y = at["spine"][3]
    return [arc((x, y + 0.4), r, 90 - w, 90 + w) for r, w in ((3.1, 50), (5.2, 42))]


def breath_out(at: dict) -> list:
    x, y = at["head"]
    return [Stroke(((x + 2.9, y + 0.9), (x + 5.0, y + 1.8)), 1.1), Stroke(((x + 2.3, y + 2.5), (x + 3.9, y + 4.0)), 1.1)]


HANDS_ON_KNEES = pose(CROSSED, arms=reach(("own_knee", -0.02, 0.05, -0.02), (-0.5, -0.3, 1)))
SPREAD = pose(SUPINE, legs=swing(0, 17, 0, 0, palm((0.9, 0, 0.5), (0, -1, 0))), arms=swing(0, 34, 6))
HANDS_TO_FEET = pose(shown("padahastasana"), at=(-0.17, 0.86, 0.0), pitch=100, low=14, high=10, neck=10, nod=10, arms=reach(("floor", 0.33, 0.04, 0.1), (-1, 0, 0)))

ICONS = {
    "pose": Icon(pose(CROSSED, arms=swing(0, 132, 4)), FRONT, even=True, feet=False),
    "sectional_breathing": Icon(pose(shown("sectional_breathing"), arms=swing(-8, 8, 4)), SIDE, over_body),
    "omkar": Icon(HANDS_ON_KNEES, FRONT, lambda at: beside(at, 0.0), even=True, feet=False, biggest=14.5),
    "tadasana": Icon(pose(STAND, legs=reach(("floor", 0.0, 0.075, 0.11), (1, 0, 0)), arms=reach(("chest", 0.0, 0.45, 0.03), (0, 0, 1))), FRONT, even=True),
    "vrikshasana": Icon(pose(shown("vrikshasana"), arms=reach(("chest", 0.0, 0.45, 0.02), (0, 0, 1))), FRONT, even=True),
    "padahastasana": Icon(HANDS_TO_FEET, SIDE),
    "ardha_chakrasana": Icon(shown("ardha_chakrasana"), SIDE),
    "trikonasana": Icon(shown("trikonasana"), FRONT, even=True),
    "vajrasana": Icon(shown("vajrasana"), SIDE),
    "shashankasana": Icon(shown("shashankasana"), SIDE),
    "vakrasana": Icon(shown("vakrasana"), Camera(40, 6)),
    "makarasana": Icon(pose(PRONE, legs=swing(0, 15), arms=reach(("head", 0.0, 0.16, 0.02), (1, 0, 1.5))), ABOVE, even=True),
    "bhujangasana": Icon(shown("bhujangasana"), SIDE),
    "shalabhasana": Icon(shown("shalabhasana"), SIDE),
    "setu_bandhasana": Icon(shown("setu_bandhasana"), SIDE),
    "pavanamuktasana": Icon(shown("pavanamuktasana"), SIDE),
    "nadi_shodhana": Icon(shown("nadi_shodhana"), FRONT, even=True, feet=False),
    "bhramari": Icon(shown("bhramari"), FRONT, lambda at: [arc(at["head"], r, 90 - w, 90 + w) for r, w in ((3.9, 42), (5.8, 36))],
                     spare=(0, 4.2, 0, 0), even=True, feet=False),
    "shavasana": Icon(SPREAD, ABOVE, even=True),
    "dhyana": Icon(pose(CROSSED, arms=reach(("pelvis", 0.17, 0.05, 0.03), (-0.2, -0.3, 1))), FRONT,
                   lambda at: [arc(at["head"], 4.1, -20, 200, 1.0)], spare=(0, 2.4, 0, 0), even=True, feet=False),
}
