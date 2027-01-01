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
# The knee lifts to the side, the hand takes the ankle and lays the foot high on the thigh; it comes down the same way.
# The foot stays clear of the knee of the standing leg.
ON_ONE_LEG = pose(STAND, at=(0.0, 0.902, -0.045), leg_l=reach(("floor", 0.0, SOLE, 0.035), (1, 0, 0.05), flat(4)))
FOOT_ON_THIGH = reach(("floor", 0.015, 0.765, 0.045), (0.25, 0, 1), palm((0.12, -1, -0.10), (0, 0, -1)))
ON_ANKLE = reach(("own_ankle", 0.095, 0.085, 0.010), (0.6, 0.1, 1), palm((-0.35, -0.9, -0.25), (-1, 0.3, -0.2)))
ON_FOOT = reach(("own_ankle", 0.140, 0.070, 0.060), (0.6, 0.1, 1), palm((-0.35, -0.9, -0.35), (-1, 0.3, -0.2)))
BALANCING = swing(8, 66, 12, 0, ("joint", 0, 20))
FOOT_TAKEN = pose(ON_ONE_LEG, pitch=12, side=10, low=2, neck=10, leg_r=reach(("floor", 0.170, 0.700, 0.170), (0.35, -0.15, 1),
                                                                             palm((0.55, -0.8, -0.2), (-0.4, -0.3, -1))),
                  arm_r=ON_ANKLE, arm_l=BALANCING)
# The arm comes forward before the knee opens to the side, so neither passes through the other.
FOOT_RISING = pose(ON_ONE_LEG, pitch=6, side=4, leg_r=reach(("floor", 0.150, 0.430, 0.130), (1, 0.0, 0.30), flat(10, 50)),
                   arm_r=reach(("floor", 0.330, 0.960, 0.010), (-0.2, -0.3, 1), palm((0.1, -1, -0.2), (-1, 0, 0))),
                   arm_l=swing(6, 36, 12, 0, ("joint", 0, 40)))
FOOT_LAID = pose(FOOT_TAKEN, pitch=6, side=8, low=-2, leg_r=FOOT_ON_THIGH, arm_r=ON_FOOT)
PRAYER_UP = reach(("chest", 0.02, 0.455, 0.034), (-0.1, 0, 1), palm((0, 1, -0.10), (0, 0, -1)))
PRAYER = reach(("chest", 0.17, -0.17, 0.034), (-0.3, -0.5, 1), palm((0.25, 1, -0.10), (0, 0, -1)))
TREE = pose(ON_ONE_LEG, leg_r=FOOT_ON_THIGH, arms=PRAYER_UP)
TREE_LOW = pose(TREE, arms=PRAYER)
TREE_RISING = pose(TREE, arms=reach(("chest", 0.27, 0.16, 0.034), (-0.3, -0.5, 1), palm((0.1, 1, -0.10), (0, 0, -1))))
COMING_DOWN = pose(FOOT_LAID, pitch=2, side=2, arm_r=reach(("chest", 0.400, -0.060, 0.120), (0.0, -0.3, 1),
                                                           palm((0.5, 0.2, -0.8), (-0.4, -0.9, 0))), arm_l=swing(20, 118, 20, 0,
                                                                                                                 ("joint", 0, 20)))
ONE_TREE = ((FOOT_RISING, 0.6), (FOOT_TAKEN, 0.5), (FOOT_LAID, 0.55), (TREE_LOW, 0.65), (TREE_RISING, 0.35), (TREE, 0.4, 1.95, 1),
            (COMING_DOWN, 0.6), (FOOT_LAID, 0.5),
            (FOOT_TAKEN, 0.35), (FOOT_RISING, 0.35), (STAND, 0.55))
VRIKSHASANA = Clip("vrikshasana", FRONT, STAND, (
    *(Step(*step) for step in ONE_TREE), *(Step(mirror(p), *times) for p, *times in ONE_TREE[:-1]), Step(STAND, 0.55, 0.15),
), rest=0.15, mat=(0.40, 0.55), icon=6)

# -------------------------------------------------------------------------------------------------- padahastasana
REACH_UP = pose(STAND, arms=ARMS_UP, low=-8, high=8)
HALF_FOLD = pose(STAND, at=(-0.10, 0.888, 0.0), pitch=56, low=6, high=8, neck=0, nod=-4, arms=swing(150, 3, 4))
FOLDING = pose(HALF_FOLD, at=(-0.17, 0.830, 0.0), pitch=84, low=16, high=12, neck=10, nod=4, arms=reach(("floor", 0.330, 0.400, 0.120),
                                                                                                        (-0.5, 0.2, 1),
                                                                                                        palm((-0.1, -1, 0), (-1, 0.1, 0))))
# The knees bend enough for the trunk to rest on the thighs; the hands lie on the shins and the head hangs.
HANGING = pose(STAND, at=(-0.195, 0.765, 0.0), pitch=112, low=30, high=20, neck=20, nod=10, legs=reach(("floor", 0.0, SOLE, 0.07),
                                                                                                       (1, 0.1, 0.05), flat(4)),
               arms=reach(("own_shin", 0.064, -0.030, 0.050), (-0.2, 0.2, 1), palm((-0.45, -0.75, -0.5), (-0.5, 0.1, -0.8))))
PADAHASTASANA = Clip("padahastasana", SIDE, STAND, (
    Step(REACH_UP, 1.7, 0.2), Step(HALF_FOLD, 1.1), Step(FOLDING, 1.0), Step(HANGING, 0.9, 4.1, 1), Step(FOLDING, 1.0),
    Step(HALF_FOLD, 0.9), Step(REACH_UP, 1.2, 0.2),
    Step(STAND, 1.6, 0.3),
), rest=0.4, mat=(0.62, 0.34), icon=4)

# ----------------------------------------------------------------------------------------------- ardha chakrasana
HANDS_ON_BACK = reach(("pelvis", -0.108, 0.165, 0.105), (-0.8, -0.1, 1), palm((0.2, -0.8, -0.7), (1, 0.2, 0)))
# Round the hips, not through them.
HANDS_GOING = pose(STAND, arms=reach(("pelvis", -0.080, 0.110, 0.250), (-0.8, -0.1, 0.8), palm((0.1, -0.9, -0.3), (0.6, 0, -0.8))))
SUPPORTED = pose(STAND, arms=HANDS_ON_BACK)
HALF_WHEEL = pose(SUPPORTED, at=(0.055, 0.898, 0.0), pitch=-9, low=-26, high=-16, neck=-10, nod=-14)
ARDHA_CHAKRASANA = Clip("ardha_chakrasana", SIDE, STAND, (
    Step(HANDS_GOING, 0.8), Step(SUPPORTED, 0.7, 0.3), Step(HALF_WHEEL, 1.9, 4.6, 1), Step(SUPPORTED, 1.9, 0.3), Step(HANDS_GOING, 0.7),
    Step(STAND, 0.8, 0.3),
), mat=(0.62, 0.34), icon=3)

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
# The twelve positions as the Bihar School gives them: the right foot steps back first, and the left foot comes forward in
# the second lunge. Hands and feet keep their places on the mat from the first forward bend to the last.
BALL = -0.80  # where a foot that has stepped back stands
PLANTED = reach(("floor", 0.13, 0.036, 0.185), (-1, 0.1, 0.3), PALM_DOWN)
PRAYING = pose(STAND, arms=PRAYER)
ARCHED = pose(STAND, at=(0.04, 0.899, 0.0), pitch=-6, low=-16, high=-6, neck=-4, nod=-8, arms=swing(182, 2, 4))
BOWING = pose(HALF_FOLD, arms=swing(112, 3, 4))
BOWED = pose(STAND, at=(-0.110, 0.855, 0.0), pitch=110, low=34, high=22, neck=14, nod=4, legs=reach(("floor", 0.0, SOLE, 0.07),
                                                                                                    (1, 0.1, 0.05), flat(4)), arms=PLANTED)
STEPPING = reach(("floor", -0.37, 0.285, 0.07), (1, -0.5, 0.05), flat(0, 52))
LUNGE = pose(STAND, at=(-0.255, 0.445, 0.0), pitch=89, low=-16, high=-18, neck=-16, nod=-18, leg_r=tiptoe(BALL, 0.07, 66, (0.4, -1, 0.05)),
             leg_l=reach(("floor", 0.0, SOLE, 0.07), (1, 0.3, 0.05), flat(4)), arms=PLANTED)
STEP_BACK = pose(LUNGE, at=(-0.18, 0.62, 0.0), pitch=94, low=10, high=8, neck=-2, nod=0, leg_r=STEPPING)
STEP_TO_MOUNTAIN = pose(LUNGE, at=(-0.37, 0.65, 0.0), pitch=106, low=4, high=4, neck=0, nod=0, leg_r=tiptoe(BALL, 0.07, 42,
                                                                                                            (1, -0.3, 0.05)),
                                                                                                            leg_l=STEPPING)
MOUNTAIN = pose(STAND, at=(-0.510, 0.826, 0.0), pitch=139, low=0, high=2, neck=2, nod=2, legs=tiptoe(BALL, 0.07, 18, (1, -0.2, 0.05)),
                arms=PLANTED)
# Toes, knees, chest, hands and chin on the floor, the hips high and the elbows close.
EIGHT_POINTS = pose(STAND, at=(-0.090, 0.338, 0.0), pitch=146, low=-22, high=-37, neck=-4, nod=-16, legs=tiptoe(BALL, 0.07, 66,
                                                                                                                (0.4, -1, 0.05)),
                    arms=reach(("floor", 0.13, 0.036, 0.185), (-0.6, 1, 0.02), PALM_DOWN))
SLIDING = pose(EIGHT_POINTS, at=(-0.045, 0.255, 0.0), pitch=112, low=-20, high=-26, neck=-8, nod=-12)
SERPENT = pose(STAND, at=(0.018, 0.120, 0.0), pitch=76, low=-38, high=-20, neck=-6, nod=-10, legs=tiptoe(BALL, 0.07, 66, (0.2, -1, 0.05)),
               arms=PLANTED)
PUSHING = pose(MOUNTAIN, at=(-0.265, 0.605, 0.0), pitch=116, legs=tiptoe(BALL, 0.07, 44, (0.6, -0.8, 0.05)))
PAUSE = 0.42
SURYA_NAMASKAR = Clip("surya_namaskar", SIDE, PRAYING, (
    Step(ARCHED, 1.3, PAUSE), Step(BOWING, 1.35), Step(BOWED, 0.9, PAUSE), Step(STEP_BACK, 0.55), Step(LUNGE, 0.55, PAUSE),
    Step(STEP_TO_MOUNTAIN, 0.55),
    Step(MOUNTAIN, 0.55, PAUSE), Step(EIGHT_POINTS, 1.1, PAUSE), Step(SLIDING, 0.5), Step(SERPENT, 0.6, PAUSE), Step(PUSHING, 0.55),
    Step(MOUNTAIN, 0.55, PAUSE),
    Step(STEP_TO_MOUNTAIN, 0.55), Step(LUNGE, 0.55, PAUSE), Step(STEP_BACK, 0.55), Step(BOWED, 0.55, PAUSE), Step(BOWING, 1.0),
    Step(ARCHED, 1.4, PAUSE),
    Step(PRAYING, 1.3, 0.3),
), rest=0.3, mat=(0.88, 0.36), mat_at=(-0.36, 0.0), icon=5)

CLIPS = (TADASANA, VRIKSHASANA, PADAHASTASANA, ARDHA_CHAKRASANA, TRIKONASANA, VIRABHADRASANA, UTKATASANA, ADHO_MUKHA_SVANASANA,
         SURYA_NAMASKAR)
