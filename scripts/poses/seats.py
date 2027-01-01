"""Starting positions that several practices share."""

import math
from dataclasses import replace

from poses.body import PALM_DOWN, SOLE, Pose, Reach, flat, palm, pointed, pose, reach, solve, swing, toes_down

ARMS_DOWN = swing(5, 7, 10)

STAND = pose(at=(0.0, 0.902, 0.0), legs=reach(("floor", 0.0, SOLE, 0.07), (1, 0, 0.05), flat(4)), arms=ARMS_DOWN)

KNEE = 0.054  # the knee's height when kneeling


def on_knees(p: Pose) -> Pose:
    """`p` at the height that puts its knees on the floor."""
    low, high = p.at[1] - 0.05, p.at[1] + 0.09
    for _ in range(18):
        y = (low + high) / 2
        q = replace(p, at=(p.at[0], y, p.at[2]))
        if float(solve([(q, 1.0)]).limbs["leg_r"].joint[1]) < KNEE:
            low = y
        else:
            high = y
    return q


def kneel(back: float, out: float = 0.07, toes: float = 0.05) -> Pose:
    """On the knees, the thighs leaning back by `back` degrees: 0 upright, 68 sitting on the heels."""
    b = math.radians(back)
    return on_knees(pose(at=(-0.42 * math.sin(b), KNEE + 0.42 * math.cos(b), 0.0), pitch=2,
                         legs=reach(("floor", -0.408, 0.048, toes), (1, -0.35, out * 4), toes_down(-4)), arms=ARMS_DOWN))


ON_THIGHS = reach(("own_thigh", 0.045, 0.072, 0.0), (-1, 0.0, 0.7), palm((0.93, -0.3, -0.1), (-0.3, -1, 0)))
VAJRA = pose(kneel(68), pitch=0, arms=ON_THIGHS)

SUPINE = pose(at=(0.0, 0.112, 0.0), pitch=-90, low=0, high=3, neck=2, nod=4,
              legs=reach(("floor", 0.826, 0.082, 0.115), (0, 1, 0.1), palm((0.42, 0.90, 0.16), (0.90, -0.42, 0))),
              arms=reach(("floor", 0.040, 0.036, 0.25), (0, 0.1, 1), PALM_DOWN))
PRONE = pose(at=(0.0, 0.098, 0.0), pitch=90, low=0, high=-2, neck=-14, nod=22, legs=swing(3.4, 2, 0, 0, toes_down()),
             arms=reach(("floor", -0.06, 0.036, 0.25), (0, 0.3, 1), palm((-1, 0, 0.3), (0, -1, 0))))

LONG = pose(at=(0.0, 0.112, 0.0), pitch=-3, low=-2, high=8, legs=reach(("floor", 0.828, 0.085, 0.075), (0, 1, 0), pointed(12)),
            arms=reach(("floor", 0.0, 0.03, 0.24), (-1, 0.1, 0.5), PALM_DOWN))

# Cross-legged: the right shin in front of the left, each foot under the other knee.
ON_KNEES = reach(("own_knee", -0.075, 0.090, -0.050), (-0.7, -0.5, 0.8), palm((0.66, -0.25, 0.65), (0.15, 1, 0.1)))
CROSSED = pose(at=(0.0, 0.105, 0.0), pitch=-2, low=-4, high=8, arms=ON_KNEES,
               leg_r=reach(("floor", 0.345, 0.074, -0.125), (0.45, 0.30, 1), palm((0.25, -0.04, -1), (-1, -0.7, 0))),
               leg_l=reach(("floor", 0.215, 0.074, -0.125), (0.45, 0.30, 1), palm((0.25, -0.04, -1), (-1, -0.7, 0))))


def tiptoe(ball: float, out: float, heel: float, bend: tuple = (1, 0, 0.05)) -> Reach:
    """A foot standing on its ball at x = `ball`, the heel lifted by `heel` degrees."""
    h = math.radians(heel)
    ankle = (ball - 0.125 * math.cos(h) + 0.054 * math.sin(h), 0.020 + 0.125 * math.sin(h) + 0.054 * math.cos(h))
    return reach(("floor", *ankle, out), bend, flat(0, heel))
