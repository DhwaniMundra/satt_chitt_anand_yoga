"""The standing asanas."""

from poses.body import PALM_DOWN, SOLE, flat, mirror, palm, pose, reach, swing
from poses.clip import Clip, Step
from poses.figure import Camera
from poses.seats import STAND, tiptoe

SIDE, THREE_QUARTER, FRONT = Camera(14, 8), Camera(58, 8), Camera(90, 7)

FEET = reach(("floor", 0.0, SOLE, 0.07), (1, 0, 0.05), flat(4))
ARMS_UP = swing(174, 2, 4)

# ------------------------------------------------------------------------------------------------------- tadasana
CLASPED_AHEAD = reach(("chest", 0.46, -0.06, 0.075), (-0.2, -0.3, 1), palm((0.25, 0, -1), (1, 0, 0)))
CLASPED_UP = reach(("chest", 0.01, 0.475, 0.075), (-0.1, 0, 1), palm((0, 0.25, -1), (0, 1, 0)))
TADASANA = Clip("tadasana", THREE_QUARTER, STAND, (
    Step(pose(STAND, arms=CLASPED_AHEAD), 1.3),
    Step(pose(STAND, arms=CLASPED_UP, low=-5, high=7), 1.3, 7.6, 2),
    Step(pose(STAND, arms=CLASPED_AHEAD), 1.2),
    Step(STAND, 1.2, 0.3),
), mat=(0.55, 0.34), icon=2)

# ---------------------------------------------------------------------------------------------------- vrikshasana
STANDING_LEG = reach(("floor", 0.0, SOLE, 0.035), (1, 0, 0.05), flat(4))
FOOT_ON_THIGH = reach(("floor", 0.015, 0.765, 0.045), (0.25, 0, 1), palm((0.12, -1, -0.10), (0, 0, -1)))
PRAYER_UP = reach(("chest", 0.02, 0.455, 0.034), (-0.1, 0, 1), palm((0, 1, -0.10), (0, 0, -1)))
PRAYER = reach(("chest", 0.17, -0.17, 0.034), (-0.3, -0.5, 1), palm((0.25, 1, -0.10), (0, 0, -1)))
TREE = pose(STAND, at=(0.0, 0.902, -0.045), leg_r=FOOT_ON_THIGH, leg_l=STANDING_LEG, arms=PRAYER_UP)
TREE_LOW = pose(TREE, arms=PRAYER)
TREE_RISING = pose(TREE, arms=reach(("chest", 0.27, 0.16, 0.034), (-0.3, -0.5, 1), palm((0.1, 1, -0.10), (0, 0, -1))))
# On its way the foot swings out past the knee of the standing leg, never touching it.
FOOT_PASSING = reach(("floor", 0.07, 0.48, 0.17), (0.7, 0, 1), palm((0.35, -1, -0.10), (-0.2, -0.3, -1)))
LIFTING = pose(TREE_LOW, leg_r=FOOT_PASSING, arms=swing(20, 48, 22, 0, ("joint", 0, 60)))
VRIKSHASANA = Clip("vrikshasana", FRONT, STAND, (
    Step(LIFTING, 0.75), Step(TREE_LOW, 0.8), Step(TREE_RISING, 0.5), Step(TREE, 0.5, 2.9, 1), Step(LIFTING, 1.1), Step(STAND, 0.7, 0.1),
    Step(mirror(LIFTING), 0.75), Step(mirror(TREE_LOW), 0.8), Step(mirror(TREE_RISING), 0.5), Step(mirror(TREE), 0.5, 2.9, 1),
    Step(mirror(LIFTING), 1.1), Step(STAND, 0.7, 0.15),
), rest=0.15, mat=(0.40, 0.55), icon=4)

# -------------------------------------------------------------------------------------------------- padahastasana
REACH_UP = pose(STAND, arms=ARMS_UP, low=-8, high=8)
HALF_FOLD = pose(STAND, at=(-0.10, 0.888, 0.0), pitch=56, low=6, high=8, neck=0, nod=-4, arms=swing(150, 3, 4))
FOLD = pose(STAND, at=(-0.10, 0.868, 0.0), pitch=110, low=34, high=22, neck=14, nod=4,
            legs=reach(("floor", 0.0, SOLE, 0.07), (1, 0.1, 0.05), flat(4)),
            arms=reach(("floor", 0.13, 0.036, 0.145), (-1, 0.2, 0.5), PALM_DOWN))
PADAHASTASANA = Clip("padahastasana", SIDE, STAND, (
    Step(REACH_UP, 1.8, 0.2), Step(HALF_FOLD, 1.5), Step(FOLD, 1.5, 4.2, 1), Step(HALF_FOLD, 1.6), Step(REACH_UP, 1.2, 0.2),
    Step(STAND, 1.7, 0.3),
), mat=(0.62, 0.34), icon=3)

# ----------------------------------------------------------------------------------------------- ardha chakrasana
HANDS_ON_BACK = reach(("pelvis", -0.108, 0.165, 0.105), (-1, -0.15, 0.55), palm((0.25, -1, -0.25), (1, 0.2, -0.1)))
SUPPORTED = pose(STAND, arms=HANDS_ON_BACK)
HALF_WHEEL = pose(SUPPORTED, at=(0.055, 0.898, 0.0), pitch=-9, low=-26, high=-16, neck=-10, nod=-14)
ARDHA_CHAKRASANA = Clip("ardha_chakrasana", SIDE, STAND, (
    Step(SUPPORTED, 1.5, 0.3), Step(HALF_WHEEL, 1.9, 4.6, 1), Step(SUPPORTED, 1.9, 0.3), Step(STAND, 1.4, 0.3),
), mat=(0.62, 0.34), icon=2)

# ---------------------------------------------------------------------------------------------------- trikonasana
WIDE = pose(STAND, at=(0.0, 0.828, 0.0), legs=reach(("floor", 0.0, SOLE, 0.44), (1, 0, 0.1), flat(8)))
ARMS_WIDE = swing(0, 90, 2, 0, ("joint", 0, 0))
WIDE_READY = pose(WIDE, arms=ARMS_WIDE, leg_r=reach(("floor", 0.0, SOLE, 0.44), (0.5, 0, 1), flat(80)),
                  leg_l=reach(("floor", 0.0, SOLE, 0.44), (1, 0, -0.1), flat(-12)))
TRIANGLE = pose(WIDE_READY, at=(0.0, 0.782, -0.142), roll=54, side=20, low=-3, high=5, look=-45, tilt=-6,
                arm_r=reach(("own_shin", 0.075, 0.085, -0.02), (-0.6, 0.1, 1), palm((-0.1, -1, 0.35), (-1, 0, 0))),
                arm_l=swing(0, 106, 2, 0, ("joint", 0, 0)))
TRIKONASANA = Clip("trikonasana", FRONT, WIDE, (
    Step(WIDE_READY, 1.1), Step(TRIANGLE, 1.5, 3.3, 1), Step(WIDE_READY, 1.3),
    Step(mirror(WIDE_READY), 0.6), Step(mirror(TRIANGLE), 1.4, 3.3, 1), Step(mirror(WIDE_READY), 1.2), Step(WIDE, 0.9, 0.15),
), rest=0.2, mat=(0.36, 0.80), icon=2)

# ------------------------------------------------------------------------------------------------- virabhadrasana
LONG_STANCE = pose(STAND, at=(0.0, 0.7185, 0.0), legs=reach(("floor", 0.0, SOLE, 0.61), (1, 0, 0.1), flat(8)))
WARRIOR_READY = pose(LONG_STANCE, arms=ARMS_WIDE, leg_r=reach(("floor", 0.0, SOLE, 0.61), (0.06, 0.1, 1), flat(84)),
                     leg_l=reach(("floor", 0.0, SOLE, 0.61), (1, 0, -0.1), flat(-14)))
WARRIOR = pose(WARRIOR_READY, at=(0.0, 0.596, 0.118), look=56)
VIRABHADRASANA = Clip("virabhadrasana", FRONT, LONG_STANCE, (
    Step(WARRIOR_READY, 1.2), Step(WARRIOR, 1.3, 3.5, 1), Step(WARRIOR_READY, 1.2),
    Step(mirror(WARRIOR_READY), 0.7), Step(mirror(WARRIOR), 1.3, 3.5, 1), Step(mirror(WARRIOR_READY), 1.0), Step(LONG_STANCE, 0.9, 0.15),
), rest=0.2, mat=(0.36, 0.92), icon=2)

# ----------------------------------------------------------------------------------------------------- utkatasana
APART = pose(STAND, legs=reach(("floor", 0.0, SOLE, 0.10), (1, 0, 0.05), flat(2)))
APART_UP = pose(APART, arms=swing(172, 2, 4), low=-6, high=8)
CHAIR = pose(APART, at=(-0.270, 0.690, 0.0), pitch=40, low=-4, high=2, neck=-4, nod=-8, arms=swing(160, 3, 4))
UTKATASANA = Clip("utkatasana", SIDE, APART, (
    Step(APART_UP, 1.7, 0.2), Step(CHAIR, 1.7, 5.0, 1), Step(APART_UP, 1.7, 0.2), Step(APART, 1.7, 0.3),
), mat=(0.62, 0.34), icon=2)

# ------------------------------------------------------------------------------------------- adho mukha svanasana
HANDS_AHEAD = reach(("floor", 0.66, 0.036, 0.19), (-0.6, -0.1, 1), PALM_DOWN)
ON_FOURS = pose(STAND, at=(0.165, 0.475, 0.0), pitch=84, low=-4, high=4, neck=-6, nod=-2, legs=tiptoe(-0.335, 0.09, 68), arms=HANDS_AHEAD)
DOG = pose(ON_FOURS, at=(-0.008, 0.804, 0.0), pitch=134, low=0, high=2, neck=2, nod=2, legs=tiptoe(-0.335, 0.09, 16, (1, -0.2, 0.05)))
DOG_BENT = pose(DOG, at=(0.10, 0.690, 0.0), pitch=124, legs=tiptoe(-0.335, 0.09, 40, (1, -0.3, 0.05)))
ADHO_MUKHA_SVANASANA = Clip("adho_mukha_svanasana", SIDE, ON_FOURS, (
    Step(DOG_BENT, 1.5), Step(DOG, 1.0, 7.0, 2), Step(DOG_BENT, 1.0), Step(ON_FOURS, 1.4, 0.3),
), mat=(0.80, 0.36), mat_at=(0.14, 0.0), icon=2)

# ------------------------------------------------------------------------------------------------- surya namaskar
# Hands and feet keep their places on the mat from the first forward bend to the last.
BALL = -0.92  # where the foot that steps back stands
PLANTED = reach(("floor", 0.13, 0.036, 0.185), (-1, 0.1, 0.3), PALM_DOWN)
PRAYING = pose(STAND, arms=PRAYER)
ARCHED = pose(STAND, at=(0.04, 0.899, 0.0), pitch=-6, low=-16, high=-6, neck=-4, nod=-8, arms=swing(182, 2, 4))
BOWED = pose(FOLD, arms=PLANTED)
BOWING = pose(HALF_FOLD, arms=swing(112, 3, 4))
BACK_LEG = tiptoe(BALL, 0.07, 66, (0.4, -1, 0.05))
LUNGE = pose(STAND, at=(-0.335, 0.428, 0.0), pitch=70, low=-14, high=-10, neck=-12, nod=-16, leg_r=BACK_LEG,
             leg_l=reach(("floor", 0.0, SOLE, 0.07), (1, 0.3, 0.05), flat(4)),
             arms=reach(("floor", 0.13, 0.150, 0.185), (-1, 0.1, 0.3), palm((0.55, -1, 0), (-1, -0.55, 0))))
STEPPING = reach(("floor", -0.40, 0.285, 0.07), (1, -0.5, 0.05), flat(0, 52))
STEP_BACK = pose(LUNGE, at=(-0.20, 0.62, 0.0), pitch=94, low=10, high=8, neck=-2, nod=0, leg_r=STEPPING)
MOUNTAIN = pose(STAND, at=(-0.540, 0.770, 0.0), pitch=136, low=0, high=2, neck=2, nod=2, legs=tiptoe(BALL, 0.07, 18, (1, -0.2, 0.05)),
                arms=PLANTED)
STEP_TO_MOUNTAIN = pose(LUNGE, at=(-0.44, 0.63, 0.0), pitch=104, low=4, high=4, neck=0, nod=0, leg_r=tiptoe(BALL, 0.07, 42,
                                                                                                            (1, -0.3, 0.05)),
                                                                                                            leg_l=STEPPING)
EIGHT_POINTS = pose(STAND, at=(-0.300, 0.405, 0.0), pitch=129, low=-4, high=-16, neck=-12, nod=-14, legs=tiptoe(BALL, 0.07, 66,
                                                                                                                (0.4, -1, 0.05)),
                    arms=reach(("floor", 0.13, 0.036, 0.185), (-0.6, 1, 0.3), PALM_DOWN))
SLIDING = pose(EIGHT_POINTS, at=(-0.170, 0.300, 0.0), pitch=108, low=-18, high=-20, neck=-10, nod=-10)
SERPENT = pose(STAND, at=(-0.102, 0.120, 0.0), pitch=76, low=-38, high=-20, neck=-6, nod=-10, legs=tiptoe(BALL, 0.07, 66, (0.2, -1, 0.05)),
               arms=PLANTED)
PUSHING = pose(MOUNTAIN, at=(-0.330, 0.510, 0.0), pitch=116, legs=tiptoe(BALL, 0.07, 44, (0.6, -0.8, 0.05)))
SURYA_NAMASKAR = Clip("surya_namaskar", SIDE, PRAYING, (
    Step(ARCHED, 1.4, 0.1), Step(BOWING, 1.5), Step(BOWED, 1.0, 0.1), Step(STEP_BACK, 0.7), Step(LUNGE, 0.8, 0.2),
    Step(STEP_TO_MOUNTAIN, 0.7), Step(MOUNTAIN, 0.8, 0.2), Step(EIGHT_POINTS, 1.4, 0.2), Step(SLIDING, 0.5), Step(SERPENT, 0.7, 0.3),
    Step(PUSHING, 0.7),
    Step(MOUNTAIN, 0.7, 0.2), Step(mirror(STEP_TO_MOUNTAIN), 0.7), Step(mirror(LUNGE), 0.8, 0.2), Step(mirror(STEP_BACK), 0.7),
    Step(BOWED, 0.8, 0.1), Step(BOWING, 1.0),
    Step(ARCHED, 1.5, 0.1), Step(PRAYING, 1.3, 0.15),
), rest=0.15, mat=(0.94, 0.36), mat_at=(-0.42, 0.0), icon=5)

CLIPS = (TADASANA, VRIKSHASANA, PADAHASTASANA, ARDHA_CHAKRASANA, TRIKONASANA, VIRABHADRASANA, UTKATASANA, ADHO_MUKHA_SVANASANA,
         SURYA_NAMASKAR)
