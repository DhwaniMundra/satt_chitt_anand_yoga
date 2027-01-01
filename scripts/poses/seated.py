"""The seated and kneeling asanas."""

from dataclasses import replace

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
    Step(HARE_HALF, 1.5), Step(HARE, 1.5, 6.4, 1), Step(HARE_HALF, 1.5), Step(KNEES_WIDE, 1.5, 0.3),
), mat=(0.80, 0.36), mat_at=(0.05, 0.0), icon=2)

# ------------------------------------------------------------------------------------------------------ vakrasana
BEHIND = reach(("floor", -0.150, 0.038, 0.085), (-0.6, 0.1, 1), palm((-1, 0, 0.35), (0, -1, 0)))
KNEE_UP = reach(("floor", 0.520, SOLE, 0.032), (0.1, 1, -0.25), flat(4))
RAISED_ASIDE = reach(("floor", 0.160, 0.400, 0.300), (-0.6, -0.4, 1), palm((0.8, 0.4, -0.2), (0, -1, -0.3)))
ONE_BENT = pose(LONG, leg_r=KNEE_UP, arm_l=RAISED_ASIDE, arm_r=BEHIND)
ARM_LIFTED = pose(ONE_BENT, twist=22, look=8, arm_r=BEHIND, arm_l=reach(("floor", 0.340, 0.660, 0.000), (0.1, -0.3, 1),
                                                                        palm((0.8, 0.3, -0.5), (0, -1, -0.3))))
KNEE_LEANS = replace(KNEE_UP, bend=(0.1, 1, -0.64))
ARM_OVER = pose(ONE_BENT, pitch=-1, low=0, high=6, twist=52, look=18, shrug=-0.02, leg_r=KNEE_LEANS, arm_r=BEHIND,
                arm_l=reach(("floor", 0.400, 0.420, -0.170), (0.1, 1, -0.2), palm((0.6, -0.8, 0.0), (-0.3, -0.3, 1))))
# The arm goes down the outer side of the knee and the palm rests on the floor beside the foot.
TWIST = pose(ONE_BENT, pitch=0, low=2, high=6, twist=66, side=-2, look=24, shrug=-0.04, leg_r=KNEE_LEANS, arm_r=BEHIND,
             arm_l=reach(("floor", 0.300, 0.036, -0.104), (0.2, 1.05, -1), palm((0.95, 0, -0.1), (0, -1, 0))))
VAKRASANA = Clip("vakrasana", Camera(86, 22), LONG, (
    Step(ONE_BENT, 0.85), Step(ARM_LIFTED, 0.6), Step(ARM_OVER, 0.5), Step(TWIST, 0.5, 2.7, 1), Step(ARM_OVER, 0.4), Step(ARM_LIFTED, 0.4),
    Step(ONE_BENT, 0.5), Step(LONG, 0.85),
    Step(mirror(ONE_BENT), 0.85), Step(mirror(ARM_LIFTED), 0.6), Step(mirror(ARM_OVER), 0.5), Step(mirror(TWIST), 0.5, 2.7, 1),
    Step(mirror(ARM_OVER), 0.4), Step(mirror(ARM_LIFTED), 0.4), Step(mirror(ONE_BENT), 0.6), Step(LONG, 0.8, 0.15),
), rest=0.15, mat=(0.62, 0.42), mat_at=(0.30, 0.0), icon=4)

# ------------------------------------------------------------------------------------------- the crossed-leg seats
SEAT_VIEW = Camera(68, 16)
BOTH_JNANA = {"hand_r": JNANA, "hand_l": JNANA}
SEAT_MAT, SEAT_AT = (0.62, 0.48), (0.34, 0.0)
# The hands leave the floor and go round the outside of the thighs, never through them.
HANDS_ROUND = reach(("pelvis", 0.120, 0.190, 0.330), (-0.8, -0.3, 0.6), palm((0.8, -0.3, 0.1), (0, -1, 0)))
HANDS_BACK = reach(("floor", -0.150, 0.034, 0.230), (-1, 0.1, 0.5), palm((-0.2, 0, 1), (0, -1, 0)))
KNEES_UP = pose(LONG, arms=HANDS_BACK, legs=reach(("floor", 0.440, SOLE, 0.075), (0, 1, 0.15), flat(4)))


def seat(key: str, settled: Pose, folding: tuple, hands: dict | None = None) -> Clip:
    """Long sitting, both knees up, the legs fold, the hands go round to the knees, one slow breath, and the same way out."""
    folded = [pose(KNEES_UP, leg_r=p.leg_r, leg_l=p.leg_l) for p in folding]
    legs_in = pose(settled, arms=HANDS_BACK)
    hands_up = pose(settled, arms=HANDS_ROUND)
    steps = (Step(KNEES_UP, 1.1), *(Step(p, 0.8) for p in folded), Step(legs_in, 0.9), Step(hands_up, 0.5),
             Step(settled, 0.6, 6.0, 1), Step(hands_up, 0.5), Step(legs_in, 0.5), *(Step(p, 0.8) for p in folded[::-1]),
             Step(KNEES_UP, 0.8), Step(LONG, 1.1, 0.25))
    return Clip(key, SEAT_VIEW, LONG, steps, rest=0.25, mat=SEAT_MAT, mat_at=SEAT_AT, hands=hands or {}, icon=4 + len(folding))


ANKLES_CROSSED = pose(LONG, leg_r=reach(("floor", 0.440, 0.170, -0.060), (0, 1, 0.55), flat(-20)),
                      leg_l=reach(("floor", 0.290, 0.080, -0.070), (0, 1, 0.55), flat(-20)))
SUKHASANA = seat("sukhasana", CROSSED, (ANKLES_CROSSED,), BOTH_JNANA)

ON_HAMS = reach(("own_ham", 0.030, 0.100, 0.000), (-0.8, -0.3, 0.8), palm((0.75, -0.25, 0.5), (0.15, 1, 0.1)))
ACCOMPLISHED = pose(CROSSED, arms=ON_HAMS, leg_r=reach(("floor", 0.170, 0.066, 0.040), (0.5, 0.05, 1),
                                                       palm((0.25, -0.05, -1), (-1, -0.5, 0))),
                    leg_l=reach(("floor", 0.265, 0.110, 0.030), (0.5, 0.05, 1), palm((0.20, -0.05, -1), (-1, -0.3, 0.1))))
RIGHT_HEEL_IN = pose(LONG, leg_r=ACCOMPLISHED.leg_r, leg_l=KNEES_UP.leg_l)
SIDDHASANA = seat("siddhasana", ACCOMPLISHED, (RIGHT_HEEL_IN,), BOTH_JNANA)

SOLES_TOGETHER = reach(("floor", 0.265, 0.066, 0.056), (0.35, 0.10, 1), palm((1, -0.05, 0.02), (0, 0, -1)))
# Both hands close over the toes from above, the fingers of one over the other's.
GRACIOUS = pose(CROSSED, legs=SOLES_TOGETHER, pitch=8, low=0, high=8, arms=reach(("own_ankle", 0.110, 0.072, 0.066), (-0.5, 0.5, 1),
                                                                               palm((0.30, -0.25, -0.92), (-0.1, -0.95, 0.2))))
BHADRASANA = seat("bhadrasana", GRACIOUS, (pose(LONG, legs=reach(("floor", 0.340, SOLE, 0.060), (0.1, 1, 0.5), flat(0))),))

# ------------------------------------------------------------------------------------------------------ padmasana
# Each foot is carried by both hands and laid on the other thigh, with a pause before the second.
HOLD_FOOT = reach(("other_ankle", 0.075, 0.075, 0.055), (-0.4, -0.2, 1), palm((0.5, -0.6, -0.7), (-0.3, -0.7, -0.6)))
HOLD_SHIN = reach(("own_ankle", -0.020, 0.095, 0.080), (-0.5, -0.2, 1), palm((0.8, -0.5, -0.4), (0, -1, -0.3)))
SLID_IN = reach(("floor", 0.340, 0.074, 0.040), (0.5, 0.15, 1), palm((1, 0, 0.05), (-0.1, -0.8, -0.6)))
CARRIED = reach(("floor", 0.330, 0.285, 0.010), (0.5, 0.10, 1), palm((0.5, 0.2, -1), (-0.8, 0.3, -0.5)))
ON_THIGH_R = reach(("floor", 0.200, 0.214, -0.045), (0.5, -0.15, 1), palm((-0.12, 0.10, -1), (-0.5, 1, 0)))
ON_THIGH_L = reach(("floor", 0.255, 0.255, -0.045), (0.5, -0.15, 1), palm((-0.12, 0.05, -1), (-0.5, 1, 0)))
ABOVE = reach(("pelvis", 0.230, 0.270, 0.150), (-0.6, -0.3, 1), palm((0.9, -0.4, -0.2), (-0.2, -1, 0)))
NEARLY_STRAIGHT = reach(("floor", 0.760, 0.083, 0.080), (0.5, 0.15, 1), palm((0.25, 0.95, 0.2), (0.95, -0.25, 0)))
RIGHT_MOVING = pose(LONG, leg_r=NEARLY_STRAIGHT, arms=ABOVE)
RIGHT_IN = pose(RIGHT_MOVING, pitch=4, leg_r=SLID_IN)
RIGHT_TAKEN = pose(RIGHT_IN, pitch=8, arm_r=HOLD_SHIN, arm_l=HOLD_FOOT)
RIGHT_CARRIED = pose(RIGHT_TAKEN, pitch=0, leg_r=CARRIED)
RIGHT_LAID = pose(RIGHT_TAKEN, pitch=0, leg_r=ON_THIGH_R)
LEFT_MOVING = pose(LONG, leg_r=ON_THIGH_R, leg_l=NEARLY_STRAIGHT, arms=ABOVE)
LEFT_IN = pose(LEFT_MOVING, pitch=4, leg_l=replace(SLID_IN, at=("floor", 0.400, 0.074, 0.040)))
LEFT_TAKEN = pose(LEFT_IN, pitch=8, arm_l=HOLD_SHIN, arm_r=HOLD_FOOT)
LEFT_CARRIED = pose(LEFT_TAKEN, pitch=0, leg_l=replace(CARRIED, at=("floor", 0.380, 0.340, 0.010)))
LEFT_LAID = pose(LEFT_TAKEN, pitch=0, leg_l=ON_THIGH_L)
LOTUS = pose(CROSSED, arms=ON_HAMS, leg_r=ON_THIGH_R, leg_l=ON_THIGH_L)
PADMASANA = Clip("padmasana", SEAT_VIEW, LONG, (
    Step(RIGHT_MOVING, 0.45), Step(RIGHT_IN, 0.5), Step(RIGHT_TAKEN, 0.35, 0.1), Step(RIGHT_CARRIED, 0.85), Step(RIGHT_LAID, 0.85, 0.3),
    Step(LEFT_MOVING, 0.35), Step(LEFT_IN, 0.5), Step(LEFT_TAKEN, 0.35, 0.1), Step(LEFT_CARRIED, 0.85), Step(LEFT_LAID, 0.85, 0.2),
    Step(LOTUS, 0.45, 2.8, 1),
    Step(LEFT_LAID, 0.45), Step(LEFT_CARRIED, 0.55), Step(LEFT_TAKEN, 0.5), Step(LEFT_IN, 0.25), Step(LEFT_MOVING, 0.35),
    Step(RIGHT_LAID, 0.35), Step(RIGHT_CARRIED, 0.5), Step(RIGHT_TAKEN, 0.45), Step(RIGHT_IN, 0.25), Step(RIGHT_MOVING, 0.35),
    Step(LONG, 0.45, 0.13),
), rest=0.13, mat=SEAT_MAT, mat_at=SEAT_AT, hands=BOTH_JNANA, icon=11)

# ------------------------------------------------------------------------------------------------------- the camels
UPRIGHT = kneel(0, toes=0.085)
ON_HIPS = reach(("pelvis", -0.105, 0.120, 0.110), (-0.8, 0.0, 1), palm((0.15, -0.8, -0.7), (1, 0.15, 0)))
ROUND_HIPS = pose(UPRIGHT, arms=reach(("pelvis", -0.080, 0.100, 0.250), (-0.8, -0.1, 0.8), palm((0.1, -0.9, -0.3), (0.6, 0, -0.8))))
HANDS_ON_HIPS = pose(UPRIGHT, arms=ON_HIPS)
HALF_CAMEL = pose(HANDS_ON_HIPS, at=(0.012, UPRIGHT.at[1], 0.0), pitch=-12, low=-28, high=-18, neck=-12, nod=-14)
CAMEL = pose(HALF_CAMEL, at=(0.020, UPRIGHT.at[1], 0.0), pitch=-20, low=-53, high=-35, neck=-12, nod=-12,
             arms=reach(("own_ankle", 0.010, 0.085, 0.015), (-1, 0.3, 0.2), palm((-1, -0.35, 0), (-0.3, -1, 0))))
ONE_HEEL = pose(CAMEL, pitch=-18, low=-48, high=-32, twist=16, side=6, neck=-12, nod=-8, arm_l=ON_HIPS)
RISING = pose(kneel(48, toes=0.085), pitch=6, arms=ON_THIGHS)
HALF_UP = kneel(24, toes=0.085)
ARDHA_USHTRASANA = Clip("ardha_ushtrasana", SIDE, VAJRA, (
    Step(RISING, 0.7), Step(HALF_UP, 0.6), Step(UPRIGHT, 0.6), Step(ROUND_HIPS, 0.5), Step(HANDS_ON_HIPS, 0.5), Step(HALF_CAMEL, 1.4, 4.4,
                                                                                                                     1),
    Step(HANDS_ON_HIPS, 1.3), Step(ROUND_HIPS, 0.5), Step(UPRIGHT, 0.5),
    Step(HALF_UP, 0.6), Step(RISING, 0.6), Step(VAJRA, 0.9, 0.3),
), mat=(0.66, 0.36), mat_at=(-0.18, 0.0), icon=6)
USHTRASANA = Clip("ushtrasana", SIDE, VAJRA, (
    Step(RISING, 0.6), Step(HALF_UP, 0.5), Step(ROUND_HIPS, 0.6), Step(HANDS_ON_HIPS, 0.5), Step(HALF_CAMEL, 1.0, 0.1),
    Step(ONE_HEEL, 1.2, 0.2),
    Step(CAMEL, 1.0, 3.4, 1), Step(ONE_HEEL, 1.0, 0.2), Step(HALF_CAMEL, 1.1, 0.1), Step(HANDS_ON_HIPS, 0.9), Step(ROUND_HIPS, 0.5),
    Step(HALF_UP, 0.6),
    Step(RISING, 0.4), Step(VAJRA, 0.6, 0.15),
), rest=0.2, mat=(0.66, 0.36), mat_at=(-0.18, 0.0), icon=7)

# --------------------------------------------------------------------------------------------- ardha matsyendrasana
# With both knees up, one foot slides back under the other knee; then the other foot steps over the folded leg.
BOTH_UP = pose(LONG, legs=reach(("floor", 0.440, SOLE, 0.060), (0, 1, 0.10), flat(4)), arms=HANDS_BACK)
FOLDED_UNDER = reach(("floor", 0.105, 0.080, -0.175), (1, -0.08, 0.45), palm((-0.35, -0.1, -1), (-1, -0.5, 0.3)))
SLID_UNDER = pose(BOTH_UP, leg_l=FOLDED_UNDER)
STEPPING_OVER = pose(SLID_UNDER, leg_r=reach(("floor", 0.500, 0.290, -0.090), (-0.1, 1, 0.20), flat(0, 20)))
LEGS_SET = pose(SLID_UNDER, arm_r=BEHIND, arm_l=RAISED_ASIDE, leg_r=reach(("floor", 0.460, SOLE, -0.205), (-0.1, 1, 0.16), flat(-4)))
SWUNG_OVER = pose(LEGS_SET, twist=42, look=20, arm_r=BEHIND, arm_l=reach(("floor", 0.480, 0.540, 0.000), (0.3, 1, 0.25),
                                                                         palm((0.4, -0.9, 0), (-0.3, 0, 1))))
LORD = pose(LEGS_SET, pitch=-1, low=0, high=8, twist=58, look=32, arm_r=BEHIND,
            arm_l=reach(("other_ankle", 0.042, 0.180, -0.084), (0.25, 0.45, -1), palm((0.2, -1, 0.35), (-0.3, 0, 1))))
ONE_SIDE = ((SLID_UNDER, 0.5), (STEPPING_OVER, 0.4), (LEGS_SET, 0.35), (SWUNG_OVER, 0.5), (LORD, 0.5, 2.4, 1), (SWUNG_OVER, 0.45),
            (LEGS_SET, 0.4),
            (STEPPING_OVER, 0.35), (SLID_UNDER, 0.35), (BOTH_UP, 0.45))
ARDHA_MATSYENDRASANA = Clip("ardha_matsyendrasana", Camera(86, 22), LONG, (
    Step(BOTH_UP, 0.7), *(Step(*step) for step in ONE_SIDE), *(Step(mirror(p), *times) for p, *times in ONE_SIDE), Step(LONG, 0.7, 0.15),
), rest=0.15, mat=(0.62, 0.42), mat_at=(0.30, 0.0), icon=6)

# ----------------------------------------------------------------------------------------------- paschimottanasana
SITTING_TALL = pose(LONG, pitch=2, arms=swing(172, 3, 4))
# The hands come straight down to the shins, never past the toes.
REACHING = pose(LONG, pitch=30, low=8, high=6, neck=0, nod=-6,
                arms=reach(("own_shin", -0.060, 0.330, 0.040), (-0.3, 0.1, 1), palm((0.85, -0.5, -0.1), (-0.5, -0.85, 0))),
                legs=reach(("floor", 0.815, 0.085, 0.075), (0, 1, 0), palm((0.1, 1, 0), (1, -0.1, 0))))
POSTERIOR = pose(REACHING, pitch=46, low=8, high=2, neck=-4, nod=-4,
                 arms=reach(("own_shin", 0.015, 0.082, 0.010), (-0.5, 0.2, 1), palm((0.97, -0.15, -0.1), (-0.15, -1, 0))))
PASCHIMOTTANASANA = Clip("paschimottanasana", Camera(14, 12), LONG, (
    Step(SITTING_TALL, 1.6, 0.2), Step(REACHING, 1.2), Step(POSTERIOR, 1.3, 5.2, 1), Step(REACHING, 1.2), Step(SITTING_TALL, 1.2, 0.2),
    Step(LONG, 1.6, 0.3),
), mat=(0.72, 0.36), mat_at=(0.34, 0.0), icon=3)

# ----------------------------------------------------------------------------------------------------- gomukhasana
UNDER = reach(("floor", 0.055, 0.078, -0.225), (1, -0.1, 0.15), palm((-0.5, -0.1, -1), (-1, -0.5, 0.2)))
OVER = reach(("floor", 0.075, 0.095, -0.245), (1, 0.16, 0.05), palm((-0.4, -0.3, -1), (-1, -0.3, 0.2)))
FOLDED_ONE = pose(BOTH_UP, leg_l=UNDER)
CROSSING = pose(FOLDED_ONE, leg_r=reach(("floor", 0.400, 0.290, -0.230), (0.6, 1, 0.15), palm((0.5, -0.5, -0.7), (-0.4, -0.8, 0))))
STACKED = pose(LONG, leg_l=UNDER, leg_r=OVER, arms=HANDS_BACK)
AROUND = pose(STACKED, arm_r=reach(("chest", 0.160, 0.130, 0.240), (0, 0.15, 1), ("joint", 0, 80)),
              arm_l=reach(("pelvis", -0.080, 0.170, 0.250), (-0.2, -0.5, 1), palm((-0.75, 0.1, 0.1), (-0.3, 0, -1))))
# The elbow goes up first; then the hand drops behind the head, clear of the neck and the shoulder.
ELBOW_UP = pose(AROUND, arm_r=reach(("chest", -0.110, 0.290, 0.150), (0.35, 1, 0.45), ("joint", 0, 80)))
# Below, the forearm runs up the back on a slant and the hand goes on in its line.
COW_FACE = pose(STACKED, arm_r=reach(("chest", -0.140, -0.060, 0.030), (0.1, 1, 0.16), palm((0, -1, -0.10), (1, 0, 0))),
                arm_l=reach(("chest", -0.128, -0.175, 0.035), (0.05, -1, 0.40), palm((-0.05, 0.9, -0.45), (-1, 0, 0))))
LOWERING = pose(CROSSING, arms=reach(("floor", 0.020, 0.300, 0.300), (-0.7, -0.1, 0.7), palm((0.2, -0.6, 0.7), (-0.2, -0.7, -0.5))))
ONE_SIDE_UP = ((FOLDED_ONE, 0.45), (CROSSING, 0.4), (AROUND, 0.6), (ELBOW_UP, 0.5), (COW_FACE, 0.55, 1.85, 1), (ELBOW_UP, 0.6),
               (AROUND, 0.5), (LOWERING, 0.45), (FOLDED_ONE, 0.35), (BOTH_UP, 0.35))
GOMUKHASANA = Clip("gomukhasana", Camera(-28, 16), LONG, (
    Step(BOTH_UP, 0.7), *(Step(*step) for step in ONE_SIDE_UP), *(Step(mirror(p), *times) for p, *times in ONE_SIDE_UP),
    Step(LONG, 0.7, 0.15),
), rest=0.15, mat=(0.62, 0.42), mat_at=(0.30, 0.0), icon=6)

CLIPS = (VAJRASANA, SHASHANKASANA, VAKRASANA, SUKHASANA, SIDDHASANA, PADMASANA, BHADRASANA, ARDHA_USHTRASANA, USHTRASANA,
         ARDHA_MATSYENDRASANA,
         PASCHIMOTTANASANA, GOMUKHASANA)
