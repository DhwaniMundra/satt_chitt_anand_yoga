"""The asanas lying on the front and on the back."""

from poses.body import PALM_DOWN, SOLE, Pose, Reach, Swing, flat, mirror, palm, pointed, pose, reach, settled, swing, toes_down
from poses.clip import Box, Clip, Step
from poses.figure import LIGHT, Camera
from poses.seats import PRONE, STAND, SUPINE, kneel, tiptoe

SIDE = Camera(14, 12)

# ----------------------------------------------------------------------------------------------------- makarasana
ON_HANDS = pose(PRONE, low=-4, high=-10, neck=2, nod=2, legs=swing(3.4, 13, 0, 0, toes_down(50)),
                arm_r=reach(("floor", 0.70, 0.085, 0.035), (0.1, -0.1, 1), palm((0.15, 0, -1), (0, -1, 0))),
                arm_l=reach(("floor", 0.70, 0.036, 0.035), (0.1, -0.1, 1), palm((0.15, 0, -1), (0, -1, 0))))
# The arms slide along the floor, out to the sides and then forward; only then do the hands go under the forehead.
SWEEP = pose(PRONE, high=-4, legs=swing(3.4, 7, 0, 0, toes_down(25)), arms=reach(("floor", 0.240, 0.036, 0.590), (-0.3, 0, 1),
                                                                                 palm((-0.2, 0, 1), (0, -1, 0))))
AHEAD = pose(ON_HANDS, high=-12, neck=-8, nod=10, arms=reach(("floor", 0.640, 0.036, 0.520), (-0.4, 0, 1), palm((0.9, 0, 0.3), (0, -1, 0))))
ELBOWS = pose(ON_HANDS, high=-20, neck=-8, nod=0)
MAKARASANA = Clip("makarasana", Camera(24, 26), PRONE, (
    Step(SWEEP, 1.0), Step(AHEAD, 0.9), Step(ELBOWS, 0.9), Step(ON_HANDS, 0.6, 6.4, 1), Step(ELBOWS, 0.6), Step(AHEAD, 0.9),
    Step(SWEEP, 0.9), Step(PRONE, 1.0, 0.3),
), mat=(0.98, 0.46), mat_at=(-0.05, 0.0), behind=True, icon=4)

# ---------------------------------------------------------------------------------------------------- bhujangasana
PALMS_BY_CHEST = reach(("floor", 0.33, 0.034, 0.185), (-1, 0.7, 0.12), PALM_DOWN)
HANDS_TURNING = reach(("floor", 0.130, 0.036, 0.330), (-0.5, 0.4, 1), palm((0.1, 0, 1), (0, -1, 0)))
TUCKED = pose(PRONE, high=-4, neck=-12, nod=22, arms=PALMS_BY_CHEST)
COBRA = pose(TUCKED, low=-30, high=-24, neck=-8, nod=-4)
BHUJANGASANA = Clip("bhujangasana", SIDE, PRONE, (
    Step(pose(PRONE, arms=HANDS_TURNING), 0.8), Step(TUCKED, 0.8, 0.2), Step(COBRA, 2.0, 5.0, 1), Step(TUCKED, 2.0, 0.2),
    Step(pose(PRONE, arms=HANDS_TURNING), 0.8), Step(PRONE, 0.8, 0.3),
), mat=(0.98, 0.36), mat_at=(-0.05, 0.0), icon=3)

# --------------------------------------------------------------------------------------------------- shalabhasana
PALMS_UP = pose(PRONE, arms=reach(("floor", -0.06, 0.036, 0.20), (0, 0.3, 1), palm((-1, 0, 0), (0, 1, 0))))
LOCUST = pose(PALMS_UP, leg_r=swing(-19, 2, 0, 0, pointed(70)))
SHALABHASANA = Clip("shalabhasana", SIDE, PALMS_UP, (
    Step(LOCUST, 1.6, 3.8, 1), Step(PALMS_UP, 1.5, 0.3), Step(mirror(LOCUST), 1.6, 3.8, 1), Step(PALMS_UP, 1.5, 0.2),
), rest=0.4, mat=(0.98, 0.36), mat_at=(-0.05, 0.0), behind=True, icon=1)

# ------------------------------------------------------------------------------------------------- setu bandhasana
FEET = reach(("floor", 0.36, SOLE, 0.10), (0.3, 1, 0), flat(0))
BENT = pose(SUPINE, legs=FEET)
SHOULDERS = -0.47


def bridge(lift: float) -> Pose:
    """The hips raised until the trunk slopes by `lift` degrees, shoulders, neck and head staying down."""
    p = pose(BENT, pitch=-90 - lift, low=0, high=3 + lift * 0.62, neck=2 + lift * 0.34, nod=4)
    return settled(settled(p, "shoulder", x=SHOULDERS), "neck", y=0.098)


SETU_BANDHASANA = Clip("setu_bandhasana", SIDE, SUPINE, (
    Step(BENT, 1.5, 0.2), Step(bridge(15), 1.0), Step(bridge(30), 1.0, 4.8, 1), Step(bridge(15), 1.0), Step(BENT, 1.0, 0.2),
    Step(SUPINE, 1.5, 0.3),
), mat=(0.98, 0.36), mat_at=(0.0, 0.0), icon=3)

# ------------------------------------------------------------------------------------------------- pavanamuktasana
# Each wrist passes beside the thigh it holds, and the fingers meet behind it.
CLASP = palm((0.15, 0.1, -1), (-1, 0.2, 0))
HUG = reach(("own_ham", 0.058, -0.062, 0.085), (0.2, -0.2, 1), CLASP)
HUG_ACROSS = reach(("other_ham", 0.058, -0.062, 0.085), (0.2, -0.2, 1), CLASP)
OPEN = reach(("own_ham", 0.000, -0.020, 0.190), (0.1, 0.0, 1), palm((0.5, 0.85, -0.1), (-0.3, 0, -1)))
OPEN_ACROSS = reach(("other_ham", 0.000, -0.020, 0.190), (0.1, 0.0, 1), palm((0.5, 0.85, -0.1), (-0.3, 0, -1)))
HUGGED = swing(118, 4, 112, 0, pointed(20))
RISING_KNEE = swing(84, 4, 104, 0, pointed(20))
LIFTING_ONE = pose(SUPINE, leg_r=RISING_KNEE, arm_r=OPEN, arm_l=OPEN_ACROSS)
ONE_KNEE = pose(SUPINE, leg_r=HUGGED, arm_r=HUG, arm_l=HUG_ACROSS)
BENT_LIFTING = pose(LIFTING_ONE, leg_l=FEET)
BENT_KNEE = pose(ONE_KNEE, leg_l=FEET)
SECOND_LIFTING = pose(BENT_KNEE, leg_l=RISING_KNEE, arm_l=OPEN)
BOTH_KNEES = pose(SUPINE, legs=HUGGED, arms=HUG)
HEELS_SLIDING = pose(SUPINE, legs=reach(("floor", 0.735, 0.090, 0.110), (0.1, 1, 0.05), palm((0.7, 0.7, 0.1), (0.7, -0.7, 0))))
PAVANAMUKTASANA = Clip("pavanamuktasana", SIDE, SUPINE, (
    Step(LIFTING_ONE, 0.75), Step(ONE_KNEE, 0.45, 1.8, 1), Step(LIFTING_ONE, 0.45), Step(SUPINE, 0.65),
    Step(mirror(LIFTING_ONE), 0.75), Step(mirror(ONE_KNEE), 0.45, 1.8, 1), Step(mirror(LIFTING_ONE), 0.45), Step(SUPINE, 0.65),
    Step(HEELS_SLIDING, 0.4), Step(BENT, 0.45), Step(BENT_LIFTING, 0.45), Step(BENT_KNEE, 0.35), Step(SECOND_LIFTING, 0.45),
    Step(BOTH_KNEES, 0.35, 1.7, 1),
    Step(mirror(SECOND_LIFTING), 0.35), Step(mirror(BENT_KNEE), 0.4), Step(mirror(BENT_LIFTING), 0.35), Step(BENT, 0.4),
    Step(HEELS_SLIDING, 0.4), Step(SUPINE, 0.4, 0.13),
), rest=0.13, mat=(0.98, 0.36), lifts={"hand_r": -0.4, "hand_l": -0.4}, icon=2)

# ------------------------------------------------------------------------------------------------------- shavasana
CLOSED = pose(SUPINE, legs=swing(-0.6, 1, 0, 0, pointed(18, 4)), arms=reach(("floor", 0.045, 0.040, 0.235), (0, 0.1, 1),
                                                                            palm((1, 0, 0), (0, 0, -1))))
AT_REST = pose(SUPINE, legs=swing(-1.2, 13, 2, 30, pointed(30, 24)), arms=reach(("floor", 0.000, 0.032, 0.385), (-0.3, 0, 1),
                                                                                palm((0.93, 0, 0.36), (0, 1, 0))))
SHAVASANA = Clip("shavasana", Camera(28, 42), CLOSED, (
    Step(AT_REST, 2.0, 9.6, 2), Step(CLOSED, 2.0, 0.3),
), mat=(0.98, 0.50), icon=1)

# ---------------------------------------------------------------------------------------------------- dhanurasana
HOLD_ANKLES = reach(("own_ankle", 0.040, 0.0, 0.055), (0.1, -0.3, 1), palm((-0.9, 0.2, -0.5), (-0.3, 0, -1)))
ANKLES_HELD = pose(PRONE, pitch=88, low=-6, high=-20, neck=-6, nod=6,
                   legs=reach(("floor", -0.035, 0.290, 0.105), (-1, -0.4, 0.25), pointed(35)), arms=HOLD_ANKLES)
BOW = pose(ANKLES_HELD, at=(0.0, 0.094, 0.0), pitch=86, low=-40, high=-32, neck=-6, nod=-6,
           legs=reach(("floor", -0.160, 0.590, 0.110), (-1, -0.3, 0.18), pointed(35)))
SHINS_UP = pose(PRONE, pitch=89, low=-3, high=-8, neck=-10, nod=14, legs=swing(3, 9, 100, 0, pointed(40)))
DHANURASANA = Clip("dhanurasana", SIDE, PRONE, (
    Step(SHINS_UP, 1.2), Step(ANKLES_HELD, 1.1, 0.3), Step(BOW, 1.8, 4.4, 1), Step(ANKLES_HELD, 1.8, 0.3), Step(SHINS_UP, 1.0),
    Step(PRONE, 1.2, 0.3),
), mat=(0.98, 0.36), mat_at=(-0.05, 0.0), icon=3)

# ---------------------------------------------------------------------------- uttanapadasana and ardha halasana
# One leg at a time: both together pull on the lower back.
RAISED = pose(SUPINE, leg_r=swing(30, 2, 1, 0, pointed(25)))
UPRIGHT = pose(SUPINE, leg_r=swing(88, 2, 1, 0, pointed(15)))
UTTANAPADASANA = Clip("uttanapadasana", SIDE, SUPINE, (
    Step(RAISED, 1.6, 3.8, 1), Step(SUPINE, 1.6, 0.2), Step(mirror(RAISED), 1.6, 3.8, 1), Step(SUPINE, 1.6, 0.2)), rest=0.3,
    mat=(0.98, 0.36), icon=1)
ARDHA_HALASANA = Clip("ardha_halasana", SIDE, SUPINE, (
    Step(UPRIGHT, 2.1, 3.0, 1), Step(SUPINE, 2.1, 0.1), Step(mirror(UPRIGHT), 2.1, 3.0, 1), Step(SUPINE, 2.1, 0.15)), rest=0.2,
    mat=(0.98, 0.36), icon=1)

# ------------------------------------------------------------------------------------- sarvangasana and halasana
# The shoulders lie on a folded blanket, the head on the mat; neck and head do not move.
FOLD_HIGH = 0.065
BLANKET = Box((-0.575, 0.0, -0.31), (-0.16, FOLD_HIGH, 0.31), (206, 178, 150), LIGHT)
NECK_X, NECK_Y = -0.520, 0.160
ON_BLANKET = settled(pose(SUPINE, pitch=-85, low=0, high=2, neck=-8, nod=-2), "neck", x=NECK_X, y=NECK_Y)
READY = reach(("floor", 0.00, 0.045, 0.24), (0, 0.2, 1), PALM_DOWN)
LEGS_UP = pose(ON_BLANKET, arms=READY, legs=swing(92, 2, 1, 0, pointed(15)))
SUPPORT = reach(("floor", -0.395, 0.300, 0.105), (1, -0.6, 0.3), palm((-0.15, 1, -0.2), (-1, 0, 0)))


def rolled(trunk: float, legs: Reach | Swing, arms: Reach | Swing) -> Pose:
    """The pelvis turned over to `trunk` degrees (-90 lies, -180 is upside down), the neck in its place on the blanket."""
    round_back = 0.10 * (-90 - trunk)
    chest = trunk + round_back
    bend = -93 - chest  # what the neck must fold for the head to stay flat on the mat
    return settled(pose(ON_BLANKET, pitch=trunk, low=round_back * 0.3, high=round_back * 0.7, neck=bend * 0.55, nod=bend * 0.45,
                        shrug=0.0006 * (-90 - trunk), legs=legs, arms=arms),
                   "neck", x=NECK_X, y=NECK_Y - 0.003)


HIPS_LIFT = rolled(-126, swing(112, 2, 1, 0, pointed(20)), SUPPORT)
HANDS_COMING = rolled(-104, swing(102, 2, 1, 0, pointed(18)), reach(("floor", -0.210, 0.200, 0.220), (0.5, 0.3, 1),
                                                                    palm((0.8, 0.6, -0.1), (-0.6, 0.8, 0))))
SHOULDER_STAND = rolled(-178, swing(0, 1, 0, 0, pointed(35)), SUPPORT)
SARVANGASANA = Clip("sarvangasana", SIDE, ON_BLANKET, (
    Step(LEGS_UP, 2.0), Step(HANDS_COMING, 0.8), Step(HIPS_LIFT, 0.8), Step(SHOULDER_STAND, 1.7, 3.6, 1), Step(HIPS_LIFT, 1.7),
    Step(HANDS_COMING, 0.8), Step(LEGS_UP, 0.8), Step(ON_BLANKET, 2.0, 0.3),
), mat=(0.98, 0.40), props=(BLANKET,), icon=4)
TOES_BEHIND = reach(("floor", -1.045, 0.157, 0.085), (-0.5, -1, 0), palm((0.35, -0.94, 0), (-0.94, -0.35, 0)))
ARMS_BACK = reach(("floor", -0.045, 0.048, 0.23), (0, 0.1, 1), PALM_DOWN)
PLOUGH = rolled(-168, TOES_BEHIND, ARMS_BACK)
OVER_HEAD = rolled(-146, swing(132, 2, 1, 0, pointed(10)), ARMS_BACK)
HIPS_LIFT_FREE = rolled(-118, swing(112, 2, 1, 0, pointed(20)), ON_BLANKET.arm_r)
HALASANA = Clip("halasana", SIDE, ON_BLANKET, (
    Step(LEGS_UP, 1.9), Step(HIPS_LIFT_FREE, 1.2), Step(OVER_HEAD, 1.1), Step(PLOUGH, 1.1, 3.6, 1), Step(OVER_HEAD, 1.2),
    Step(HIPS_LIFT_FREE, 1.2),
    Step(LEGS_UP, 1.2), Step(ON_BLANKET, 1.9, 0.3),
), rest=0.3, mat=(1.10, 0.40), mat_at=(-0.12, 0.0), props=(BLANKET,), icon=4)

# ------------------------------------------------------------------------------------------------------ matsyasana
ELBOWS_DOWN = reach(("floor", -0.130, 0.036, 0.205), (-0.5, -1, 0.35), PALM_DOWN)
PROPPED = pose(SUPINE, pitch=-62, low=8, high=-4, neck=8, nod=6, arms=ELBOWS_DOWN)
FISH = pose(PROPPED, pitch=-56.5, low=-6, high=-46, neck=-22, nod=-26, arms=reach(("floor", -0.130, 0.036, 0.205), (-0.6, -0.5, 0.75),
                                                                                  PALM_DOWN))
MATSYASANA = Clip("matsyasana", SIDE, SUPINE, (
    Step(PROPPED, 1.6, 0.2), Step(FISH, 1.6, 4.8, 1), Step(PROPPED, 1.6, 0.2), Step(SUPINE, 1.6, 0.3),
), mat=(0.98, 0.36), icon=2)

# ----------------------------------------------------------------------------------------------------- shirshasana
HEAD_X, CROWN = 0.50, 0.108
WALL = Box((0.86, 0.0, -0.40), (0.90, 1.72, 0.40), (232, 224, 208), (222, 212, 194))
CUPPED = reach(("floor", HEAD_X + 0.045, 0.045, 0.075), (-1, -0.45, 0.55), palm((0.55, 0.15, -1), (-0.6, 0, -0.6)))


def upturned(trunk: float, legs: Reach | Swing, low: float = 0.0, high: float = 0.0) -> Pose:
    """Crown of the head on the mat between the hands, the pelvis turned to `trunk` degrees (180 is upside down)."""
    fold = 180 - trunk - low - high
    return settled(pose(STAND, pitch=trunk, low=low, high=high, neck=fold * 0.5, nod=fold * 0.5, legs=legs, arms=CUPPED), "head", x=HEAD_X,
                   y=CROWN)


KNEELING = pose(kneel(30), at=(-0.160, 0.420, 0.0), pitch=68, low=14, high=16, neck=10, nod=6, legs=tiptoe(-0.36, 0.08, 68,
                                                                                                           (1, -0.35, 0.05)), arms=CUPPED)
HEAD_DOWN = upturned(112, tiptoe(-0.36, 0.08, 68, (1, -0.35, 0.05)), 14, 18)
KNEES_UP = upturned(146, tiptoe(-0.28, 0.08, 46, (1, -0.2, 0.05)), 8, 12)
WALKED_IN = upturned(170, tiptoe(0.03, 0.08, 50, (1, -0.2, 0.05)), 4, 6)
TUCKED_UP = upturned(180, swing(112, 3, 138, 0, pointed(30)))
BENT_UP = upturned(180, swing(32, 2, 118, 0, pointed(40)))
HEADSTAND = upturned(180, swing(0, 1, 0, 0, pointed(40)))
LIFTED_OFF = upturned(178, swing(128, 3, 66, 0, pointed(35)))
SHIRSHASANA = Clip("shirshasana", Camera(-16, 10), KNEELING, (
    Step(HEAD_DOWN, 0.9), Step(KNEES_UP, 0.8), Step(WALKED_IN, 0.8, 0.1), Step(LIFTED_OFF, 0.8), Step(TUCKED_UP, 0.8, 0.1),
    Step(BENT_UP, 1.0),
    Step(HEADSTAND, 1.0, 2.9, 1), Step(BENT_UP, 1.0), Step(TUCKED_UP, 0.9, 0.1), Step(LIFTED_OFF, 0.7), Step(WALKED_IN, 0.7, 0.1),
    Step(KNEES_UP, 0.6), Step(HEAD_DOWN, 0.6), Step(KNEELING, 0.8, 0.15),
), rest=0.15, mat=(0.74, 0.40), mat_at=(0.14, 0.0), props=(WALL,), icon=7)

CLIPS = (MAKARASANA, BHUJANGASANA, SHALABHASANA, SETU_BANDHASANA, PAVANAMUKTASANA, SHAVASANA, DHANURASANA, UTTANAPADASANA, ARDHA_HALASANA,
         SARVANGASANA,
         HALASANA, MATSYASANA, SHIRSHASANA)
