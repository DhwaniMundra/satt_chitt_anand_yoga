"""The seated and kneeling asanas."""

from poses.body import PALM_DOWN, SOLE, Pose, flat, mirror, palm, pose, reach, swing, toes_down
from poses.clip import Clip, Step
from poses.figure import JNANA, Camera
from poses.seats import CROSSED, LONG, ON_THIGHS, VAJRA, kneel, on_knees

SIDE = Camera(22, 12)

# ------------------------------------------------------------------------------------------------------ vajrasana
SINKING = pose(kneel(48), pitch=6, arms=ON_THIGHS)
VAJRASANA = Clip("vajrasana", SIDE, kneel(0), (
    Step(kneel(24), 0.9), Step(SINKING, 0.9), Step(VAJRA, 0.9, 7.4, 2),
    Step(SINKING, 0.9), Step(kneel(24), 0.8), Step(kneel(0), 0.9, 0.3),
), mat=(0.62, 0.36), mat_at=(-0.15, 0.0), icon=3)

# -------------------------------------------------------------------------------------------------- shashankasana
KNEES_WIDE = on_knees(pose(VAJRA, legs=reach(("floor", -0.40, 0.048, 0.045), (1, -0.2, 0.75), toes_down(8))))
HARE_HALF = pose(KNEES_WIDE, pitch=42, low=12, high=12, neck=6, nod=0,
                 arms=reach(("floor", 0.34, 0.036, 0.15), (-0.3, 0.3, 1), PALM_DOWN))
HARE = pose(KNEES_WIDE, pitch=60, low=40, high=14, neck=10, nod=8,
            arms=reach(("floor", 0.575, 0.036, 0.16), (-0.2, 0.3, 1), PALM_DOWN))
SHASHANKASANA = Clip("shashankasana", SIDE, KNEES_WIDE, (
    Step(HARE_HALF, 1.5), Step(HARE, 1.5, 6.4, 1.5), Step(HARE_HALF, 1.5), Step(KNEES_WIDE, 1.5, 0.3),
), mat=(0.80, 0.36), mat_at=(0.05, 0.0), icon=2)

# ------------------------------------------------------------------------------------------------------ vakrasana
KNEE_UP = reach(("floor", 0.44, SOLE, 0.035), (0.2, 1, 0.12), flat(4))
ONE_BENT = pose(LONG, leg_r=KNEE_UP)
TWIST = pose(ONE_BENT, pitch=-2, low=-4, high=6, twist=52, look=34,
             arm_l=reach(("own_hip", 0.345, 0.11, -0.235), (0.4, 0.6, -1), palm((0.35, -1, 0.0), (-0.2, 0, 1))),
             arm_r=reach(("floor", -0.24, 0.034, 0.12), (-0.6, 0.1, 1), palm((-1, 0, 0.35), (0, -1, 0))))
VAKRASANA = Clip("vakrasana", Camera(86, 22), LONG, (
    Step(ONE_BENT, 0.9), Step(TWIST, 1.3, 3.2, 1), Step(ONE_BENT, 1.1), Step(LONG, 0.8, 0.1),
    Step(mirror(ONE_BENT), 0.9), Step(mirror(TWIST), 1.3, 3.2, 1), Step(mirror(ONE_BENT), 1.1), Step(LONG, 0.8, 0.15),
), rest=0.15, mat=(0.62, 0.42), mat_at=(0.30, 0.0), icon=2)

# ------------------------------------------------------------------------------------------- the crossed-leg seats
SEAT_VIEW = Camera(68, 16)
BOTH_JNANA = {"hand_r": JNANA, "hand_l": JNANA}


def seat(key: str, settled: Pose, first: str, hands: dict | None = None) -> Clip:
    """Long sitting, one leg folded in, then the other, the seat held, and the same way out."""
    halfway = pose(LONG, **{first: getattr(settled, first)})
    legs_in = pose(settled, arms=LONG.arm_r)
    return Clip(key, SEAT_VIEW, LONG, (Step(halfway, 1.3), Step(legs_in, 1.3), Step(settled, 0.8, 6.6, 1.5), Step(legs_in, 0.7),
                                       Step(halfway, 1.2), Step(LONG, 1.2, 0.3)),
                mat=(0.62, 0.48), mat_at=(0.34, 0.0), hands=hands or {}, icon=3)


SUKHASANA = seat("sukhasana", CROSSED, "leg_r", BOTH_JNANA)

ON_KNEES = reach(("own_ham", 0.030, 0.090, -0.010), (-0.8, -0.3, 0.8), palm((0.75, -0.25, 0.5), (0.15, 1, 0.1)))
ACCOMPLISHED = pose(CROSSED, arms=ON_KNEES, leg_r=reach(("floor", 0.175, 0.060, 0.030), (0.5, -0.1, 1),
                                                        palm((0.25, -0.05, -1), (-1, -0.5, 0))),
                    leg_l=reach(("floor", 0.225, 0.120, 0.035), (0.5, -0.1, 1), palm((0.25, -0.05, -1), (-1, -0.3, 0.1))))
SIDDHASANA = seat("siddhasana", ACCOMPLISHED, "leg_r", BOTH_JNANA)

LOTUS = pose(CROSSED, at=(0.0, 0.094, 0.0), arms=ON_KNEES, leg_r=reach(("floor", 0.190, 0.180, -0.045), (0.5, -0.25, 1),
                                                                       palm((-0.12, 0.16, -1), (-0.5, 1, 0))),
             leg_l=reach(("floor", 0.235, 0.205, -0.045), (0.5, -0.25, 1), palm((-0.12, 0.16, -1), (-0.5, 1, 0))))
PADMASANA = seat("padmasana", LOTUS, "leg_r", BOTH_JNANA)

SOLES_TOGETHER = reach(("floor", 0.265, 0.062, 0.050), (0.35, 0.06, 1), palm((1, -0.05, 0.02), (0, 0, -1)))
GRACIOUS = pose(CROSSED, legs=SOLES_TOGETHER, pitch=0, arms=reach(("own_ankle", 0.050, 0.085, 0.030), (-0.6, -0.1, 1),
                                                                  palm((1, -0.5, -0.45), (0, -0.6, -1))))
BHADRASANA = seat("bhadrasana", GRACIOUS, "leg_r")

# ------------------------------------------------------------------------------------------------------- the camels
UPRIGHT = kneel(0, toes=0.085)
ON_HIPS = reach(("pelvis", -0.105, 0.120, 0.110), (-1, 0.05, 0.5), palm((0.1, -1, -0.15), (1, 0.15, -0.1)))
HANDS_ON_HIPS = pose(UPRIGHT, arms=ON_HIPS)
HALF_CAMEL = pose(HANDS_ON_HIPS, at=(0.012, UPRIGHT.at[1], 0.0), pitch=-12, low=-28, high=-18, neck=-12, nod=-14)
CAMEL = pose(HALF_CAMEL, at=(0.020, UPRIGHT.at[1], 0.0), pitch=-20, low=-53, high=-35, neck=-12, nod=-12,
             arms=reach(("own_ankle", 0.010, 0.085, 0.015), (-1, 0.3, 0.2), palm((-1, -0.35, 0), (-0.3, -1, 0))))
RISING = pose(kneel(48, toes=0.085), pitch=6, arms=ON_THIGHS)
HALF_UP = kneel(24, toes=0.085)
ARDHA_USHTRASANA = Clip("ardha_ushtrasana", SIDE, VAJRA, (
    Step(RISING, 0.7), Step(HALF_UP, 0.6), Step(UPRIGHT, 0.6), Step(HANDS_ON_HIPS, 0.9), Step(HALF_CAMEL, 1.4, 4.4, 1),
    Step(HANDS_ON_HIPS, 1.3), Step(UPRIGHT, 0.8),
    Step(HALF_UP, 0.6), Step(RISING, 0.6), Step(VAJRA, 0.9, 0.3),
), mat=(0.66, 0.36), mat_at=(-0.18, 0.0), icon=5)
USHTRASANA = Clip("ushtrasana", SIDE, VAJRA, (
    Step(RISING, 0.6), Step(HALF_UP, 0.5), Step(UPRIGHT, 0.5), Step(HANDS_ON_HIPS, 0.8), Step(HALF_CAMEL, 1.1, 0.2),
    Step(CAMEL, 1.2, 4.0, 1), Step(HALF_CAMEL, 1.2, 0.2),
    Step(HANDS_ON_HIPS, 1.1), Step(UPRIGHT, 0.7), Step(HALF_UP, 0.5), Step(RISING, 0.5), Step(VAJRA, 0.7, 0.3),
), mat=(0.66, 0.36), mat_at=(-0.18, 0.0), icon=6)

# --------------------------------------------------------------------------------------------- ardha matsyendrasana
FOLDED_UNDER = reach(("floor", 0.105, 0.080, -0.165), (1, -0.08, 0.45), palm((-0.35, -0.1, -1), (-1, -0.5, 0.3)))
STEPPED_OVER = reach(("floor", 0.315, SOLE, -0.225), (0.0, 1, -0.12), flat(-4))
LEGS_SET = pose(LONG, leg_l=FOLDED_UNDER, leg_r=STEPPED_OVER)
LORD = pose(LEGS_SET, pitch=4, low=0, high=8, twist=58, look=34,
            arm_l=reach(("other_ankle", 0.045, 0.110, -0.075), (0.25, 0.45, -1), palm((0.2, -1, 0.35), (-0.3, 0, 1))),
            arm_r=reach(("floor", -0.15, 0.050, 0.05), (-0.6, 0.1, 1), palm((-1, 0, 0.35), (0, -1, 0))))
ONE_FOLDED = pose(LONG, leg_l=FOLDED_UNDER)
ARDHA_MATSYENDRASANA = Clip("ardha_matsyendrasana", Camera(86, 22), LONG, (
    Step(ONE_FOLDED, 0.7), Step(LEGS_SET, 0.7), Step(LORD, 1.1, 2.6, 1), Step(LEGS_SET, 0.8), Step(ONE_FOLDED, 0.65), Step(LONG, 0.65),
    Step(mirror(ONE_FOLDED), 0.7), Step(mirror(LEGS_SET), 0.7), Step(mirror(LORD), 1.1, 2.6, 1), Step(mirror(LEGS_SET), 0.8),
    Step(mirror(ONE_FOLDED), 0.65),
    Step(LONG, 0.7, 0.15),
), rest=0.15, mat=(0.62, 0.42), mat_at=(0.30, 0.0), icon=3)

# ----------------------------------------------------------------------------------------------- paschimottanasana
SITTING_TALL = pose(LONG, pitch=2, arms=swing(172, 3, 4))
REACHING = pose(LONG, pitch=34, low=8, high=6, neck=0, nod=-6, arms=swing(118, 3, 4),
                legs=reach(("floor", 0.815, 0.085, 0.075), (0, 1, 0), palm((0.1, 1, 0), (1, -0.1, 0))))
POSTERIOR = pose(REACHING, pitch=36, low=24, high=14, neck=8, nod=4,
                 arms=reach(("own_ankle", -0.015, 0.095, 0.045), (-0.1, 0.2, 1), palm((1, 0.25, -0.25), (-0.1, -1, 0))))
PASCHIMOTTANASANA = Clip("paschimottanasana", Camera(14, 12), LONG, (
    Step(SITTING_TALL, 1.6, 0.2), Step(REACHING, 1.2), Step(POSTERIOR, 1.3, 5.2, 1), Step(REACHING, 1.2), Step(SITTING_TALL, 1.2, 0.2),
    Step(LONG, 1.6, 0.3),
), mat=(0.72, 0.36), mat_at=(0.34, 0.0), icon=3)

# ----------------------------------------------------------------------------------------------------- gomukhasana
UNDER = reach(("floor", 0.055, 0.060, -0.215), (1, -0.1, 0.15), palm((-0.5, -0.1, -1), (-1, -0.5, 0.2)))
OVER = reach(("floor", 0.075, 0.090, -0.235), (1, 0.14, 0.05), palm((-0.4, -0.3, -1), (-1, -0.3, 0.2)))
STACKED = pose(LONG, at=(0.0, 0.112, 0.0), leg_l=UNDER, leg_r=OVER, arms=reach(("own_thigh", 0.030, 0.085, 0.010), (-0.3, -0.6, 1),
                                                                               palm((0.93, -0.3, -0.1), (-0.3, -1, 0))))
COW_FACE = pose(STACKED, arm_r=reach(("chest", -0.125, -0.085, 0.020), (0.1, 1, 0.12), palm((0, -1, -0.05), (1, 0, 0))),
                arm_l=reach(("chest", -0.140, -0.300, 0.015), (0.45, -1, 0.6), palm((0, 1, -0.05), (-1, 0, 0))))
AROUND = pose(STACKED, arm_r=reach(("chest", 0.160, 0.130, 0.240), (0, 0.15, 1), palm((-0.3, 1, -0.3), (-1, -0.2, 0))),
              arm_l=reach(("pelvis", -0.060, 0.130, 0.270), (-0.5, -0.3, 1), palm((-0.4, -1, 0), (-1, 0.3, 0))))
ONE_UNDER = pose(LONG, leg_l=UNDER)
GOMUKHASANA = Clip("gomukhasana", Camera(-28, 16), LONG, (
    Step(ONE_UNDER, 0.7), Step(STACKED, 0.65), Step(AROUND, 0.55), Step(COW_FACE, 0.65, 2.3, 1), Step(AROUND, 0.55), Step(STACKED, 0.45),
    Step(ONE_UNDER, 0.75),
    Step(LONG, 0.72),
    Step(mirror(ONE_UNDER), 0.7), Step(mirror(STACKED), 0.65), Step(mirror(AROUND), 0.55), Step(mirror(COW_FACE), 0.65, 2.3, 1),
    Step(mirror(AROUND), 0.55),
    Step(mirror(STACKED), 0.45), Step(mirror(ONE_UNDER), 0.75), Step(LONG, 0.72, 0.15),
), rest=0.15, mat=(0.62, 0.42), mat_at=(0.30, 0.0), icon=4)

CLIPS = (VAJRASANA, SHASHANKASANA, VAKRASANA, SUKHASANA, SIDDHASANA, PADMASANA, BHADRASANA, ARDHA_USHTRASANA, USHTRASANA,
         ARDHA_MATSYENDRASANA,
         PASCHIMOTTANASANA, GOMUKHASANA)
