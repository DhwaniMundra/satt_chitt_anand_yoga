"""Gentler versions of items for the pain_management sequence, where the standard clip would mislead someone in pain."""

import math
from dataclasses import replace

from poses.body import PALM_DOWN, SOLE, Pose, flat, mirror, palm, pointed, pose, reach, solve, swing
from poses.breathing import BOTH_JNANA, NOSE, PHASE, RAISE, hum_sound, nadi_air, nadi_breath, nasagra, wave, whole
from poses.clip import Box, Clip, Step
from poses.figure import JNANA, LIGHT, Camera, Grip
from poses.lying import AT_REST, BENT, BENT_LIFTING, CLOSED, HUG, HUG_ACROSS, PALMS_UP, SIDE, SWEEP, bridge
from poses.seats import ARMS_DOWN, PRONE, STAND, SUPINE

SEQUENCE = "pain_management"
WOOD, WOOD_TOP, CLOTH, CLOTH_TOP = (176, 146, 116), (206, 178, 150), (206, 178, 150), LIGHT


def name(key: str) -> str:
    return f"{key}__{SEQUENCE}"


# ------------------------------------------------------------------------------------------------------- the chair
SEAT, BACK = 0.445, 0.88  # the heights of its seat and of its back


def chair(x: float, z: float, aside: bool = False) -> tuple:
    """A plain chair with the middle of its seat at (x, z): it faces the way the figure does or, `aside`, away to the left."""

    def block(front: tuple, across: tuple, height: tuple) -> Box:
        along, over = (across, (-front[1], -front[0])) if aside else (front, across)
        return Box((x + along[0], height[0], z + over[0]), (x + along[1], height[1], z + over[1]), WOOD, WOOD_TOP)

    legs = [block((f, f + 0.034), (w, w + 0.034), (0.0, top)) for f, top in ((-0.200, BACK), (0.166, SEAT - 0.03)) for w in (-0.205, 0.171)]
    return (*legs, block((-0.20, 0.20), (-0.215, 0.215), (SEAT - 0.035, SEAT)), block((-0.200, -0.172), (-0.200, 0.200), (0.62, BACK)))


ON_LAP = reach(("own_ham", 0.000, 0.078, 0.0), (-0.6, -0.5, 0.8), palm((0.95, -0.2, -0.1), (-0.2, -1, 0)))
ON_CHAIR = pose(at=(0.0, SEAT + 0.097, 0.0), pitch=-1, low=-4, high=8,
                legs=reach(("floor", 0.412, SOLE, 0.105), (1, 0.4, 0.05), flat(4)), arms=ON_LAP)
CHAIR = chair(0.03, 0.0)
SEATED_MAT, SEATED_AT = (0.46, 0.46), (0.16, 0.0)

# ------------------------------------------------------------------------------------------------- tadasana, a chair beside
SOFT = pose(STAND, at=(0.0, 0.893, 0.0), legs=reach(("floor", 0.0, SOLE, 0.085), (1, 0, 0.05), flat(4)))
HELD = pose(SOFT, arm_l=reach(("floor", 0.045, BACK + 0.034, 0.262), (-0.6, -0.2, 1), palm((0.86, -0.06, 0.50), (0, -1, -0.08))))
ON_RAIL = Grip(index=(48, 46, 0), middle=(50, 48, 0), ring=(52, 48, 0), little=(54, 48, 0), thumb=(0.070, 0.040, 0.030))  # fingers closed over the rail
OVER_BACK = pose(SOFT, arm_l=reach(("floor", 0.110, BACK + 0.120, 0.225), (-0.6, -0.2, 1), palm((1, 0.1, 0.05), (0.1, -1, 0))))
TADASANA = Clip(name("tadasana"), Camera(58, 10), SOFT, (
    Step(OVER_BACK, 1.1), Step(HELD, 0.7, 8.4, 2), Step(OVER_BACK, 0.7), Step(SOFT, 1.1, 0.3),
), mat=(0.50, 0.58), mat_at=(0.0, -0.18), props=chair(0.0, -0.500, aside=True), hands={"hand_l": ON_RAIL}, icon=2)

# ------------------------------------------------------------------------------------ vakrasana, seated on the chair
AT_SEAT = reach(("floor", -0.080, SEAT + 0.045, 0.240), (-1, 0.1, 0.5), palm((0.12, -1, 0.05), (0, -0.05, -1)))
ACROSS = reach(("other_knee", -0.125, 0.082, 0.045), (0.2, -0.4, 1), palm((0.92, -0.15, -0.35), (-0.15, -1, 0)))  # the hand on the other knee
REACHING = pose(ON_CHAIR, twist=12,
                arm_r=reach(("floor", 0.050, SEAT + 0.190, 0.300), (-1, 0.1, 0.5), palm((0.5, -0.8, 0.1), (-0.3, -0.3, -1))),
                arm_l=reach(("own_ham", 0.0, 0.130, -0.100), (-0.3, -0.4, 1), palm((0.8, -0.2, -0.5), (-0.1, -1, 0))))
TURNED = pose(ON_CHAIR, twist=26, arm_r=AT_SEAT, arm_l=ACROSS)
TURNED_MORE = pose(TURNED, twist=34, look=-6)  # the head goes with the chest, never past it
VAKRASANA = Clip(name("vakrasana"), Camera(80, 12), ON_CHAIR, (
    Step(REACHING, 0.7), Step(TURNED, 0.9), Step(TURNED_MORE, 0.9, 3.2, 1), Step(REACHING, 0.9), Step(ON_CHAIR, 0.7, 0.1),
    Step(mirror(REACHING), 0.7), Step(mirror(TURNED), 0.9), Step(mirror(TURNED_MORE), 0.9, 3.2, 1), Step(mirror(REACHING), 0.9),
    Step(ON_CHAIR, 0.7, 0.15),
), rest=0.15, mat=SEATED_MAT, mat_at=SEATED_AT, props=CHAIR, icon=3)

# -------------------------------------------------------------------------------------------- bhujangasana, the sphinx
def on_forearms(lift: float) -> Pose:
    """Face down on the forearms, the elbows ahead of the shoulders, the spine bent back by `lift` degrees."""
    p = pose(PRONE, high=-4 - 0.44 * lift, low=-0.56 * lift, neck=-12 + 0.18 * lift, nod=20 - 0.24 * lift)
    out, down = 0.0, math.pi / 2
    for _ in range(20):
        turn = (out + down) / 2
        q = pose(p, arms=reach(("floor", 0.835, 0.034, 0.185), (0, -math.sin(turn), math.cos(turn)), PALM_DOWN))
        if float(solve([(q, 1.0)]).limbs["arm_r"].joint[1]) < 0.037:
            down = turn
        else:
            out = turn
    return q


ARMS_OUT = pose(PRONE, arms=SWEEP.arm_r)
FOREARMS_DOWN, SPHINX = on_forearms(0), on_forearms(22)
BHUJANGASANA = Clip(name("bhujangasana"), SIDE, PRONE, (
    Step(ARMS_OUT, 1.0), Step(FOREARMS_DOWN, 1.0, 0.2), Step(on_forearms(11), 0.9), Step(SPHINX, 0.9, 4.8, 1),
    Step(on_forearms(11), 0.9), Step(FOREARMS_DOWN, 0.9, 0.2), Step(ARMS_OUT, 1.0), Step(PRONE, 1.0, 0.3),
), mat=(0.98, 0.36), mat_at=(-0.05, 0.0), behind=True, icon=4)

# ------------------------------------------------------------------------------------------- shalabhasana, a small lift
SMALL_LIFT = pose(PALMS_UP, leg_r=swing(-5.5, 2, 0, 0, pointed(70)))
SHALABHASANA = Clip(name("shalabhasana"), SIDE, PALMS_UP, (
    Step(SMALL_LIFT, 1.5, 4.0, 1), Step(PALMS_UP, 1.4, 0.3), Step(mirror(SMALL_LIFT), 1.5, 4.0, 1), Step(PALMS_UP, 1.4, 0.2),
), rest=0.4, mat=(0.98, 0.36), mat_at=(-0.05, 0.0), behind=True, icon=1)

# -------------------------------------------------------------------------------- setu bandhasana, a hand's width high
SETU_BANDHASANA = Clip(name("setu_bandhasana"), SIDE, BENT, (
    Step(bridge(14), 2.0, 5.0, 1), Step(BENT, 2.2, 0.5),
), mat=(0.84, 0.36), mat_at=(-0.14, 0.0), icon=1)

# ---------------------------------------------------------------------------------- pavanamuktasana, one knee at a time
# Both knees stay bent, and the other foot stays flat on the floor throughout.
EASY_KNEE = pose(BENT, leg_r=swing(114, 4, 112, 0, pointed(20)), arm_r=HUG, arm_l=HUG_ACROSS)
PAVANAMUKTASANA = Clip(name("pavanamuktasana"), SIDE, BENT, (
    Step(BENT_LIFTING, 1.0), Step(EASY_KNEE, 0.7, 3.8, 1), Step(BENT_LIFTING, 0.7), Step(BENT, 0.9, 0.2),
    Step(mirror(BENT_LIFTING), 1.0), Step(mirror(EASY_KNEE), 0.7, 3.8, 1), Step(mirror(BENT_LIFTING), 0.7), Step(BENT, 0.9, 0.2),
), rest=0.3, mat=(0.84, 0.36), mat_at=(-0.14, 0.0), lifts={"hand_r": -0.4, "hand_l": -0.4}, icon=2)

# ---------------------------------------------------------------- shavasana, a cushion under the knees, a cloth under the head
CUSHION = Box((0.325, 0.0, -0.33), (0.500, 0.120, 0.33), CLOTH, CLOTH_TOP, 0.030)
FOLDED_CLOTH = Box((-0.83, 0.0, -0.16), (-0.57, 0.030, 0.16), CLOTH, CLOTH_TOP)


def over_cushion(p: Pose, out: float) -> Pose:
    return pose(p, legs=reach(("floor", 0.795, 0.082, out), (0, 1, 0.10), pointed(28, 16)))


SHAVASANA = Clip(name("shavasana"), Camera(28, 40), over_cushion(CLOSED, 0.11), (
    Step(over_cushion(AT_REST, 0.20), 2.0, 9.6, 2), Step(over_cushion(CLOSED, 0.11), 2.0, 0.3),
), mat=(0.98, 0.50), props=(CUSHION, FOLDED_CLOTH), icon=1)

# --------------------------------------------------------------------------- nadi shodhana and bhramari, seated on the chair
JNANA_ON_LAP = replace(ON_LAP, end=palm((0.90, -0.15, 0.35), (0.1, 1, 0.1)))
QUIET = pose(ON_CHAIR, arms=JNANA_ON_LAP)
NADI_SHODHANA = Clip(name("nadi_shodhana"), Camera(90, 14), QUIET, (
    Step(pose(QUIET, arm_r=NOSE), RAISE, 4 * PHASE), Step(QUIET, RAISE, 0.2)),
                     rest=0.2, mat=SEATED_MAT, mat_at=SEATED_AT, breathing=nadi_breath, glow=0.6, props=CHAIR, close=(1.16, 0.0, 0.93),
                     hands={"hand_r": nasagra, "hand_l": JNANA}, marks=nadi_air, lifts={"hand_r": 0.5, "forearm_r": 0.4}, icon=1)

HUM = 6.0
BHRAMARI = Clip(name("bhramari"), Camera(64, 12), QUIET, (Step(QUIET, 0.5, 2 * HUM - 0.5),), rest=0.0, mat=SEATED_MAT, mat_at=SEATED_AT,
                breathing=lambda t: whole(wave(t % HUM, 0.1, 2.0, 0.2, 3.5)), glow=0.7, props=CHAIR, hands=BOTH_JNANA,
                marks=lambda painter, body, breath, t: hum_sound(painter, body, t % HUM, t, 2.3, HUM), room=(0.17, 0.0))

CLIPS = (TADASANA, VAKRASANA, BHUJANGASANA, SHALABHASANA, SETU_BANDHASANA, PAVANAMUKTASANA, SHAVASANA, NADI_SHODHANA, BHRAMARI)
