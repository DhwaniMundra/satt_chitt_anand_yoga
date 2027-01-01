"""Which moment of each item its icon shows, from which side, and the few marks that tell the breathing practices apart."""

import math

from poses.body import Pose, palm, pose, reach, swing
from poses.figure import Camera
from poses.icons import Dot, Drawn, Icon, Stroke, arc
from poses.library import CLIPS
from poses.seats import CROSSED, PRONE, STAND, SUPINE

SIDE, FRONT = Camera(0, 0), Camera(90, 0)
FROM_FRONT_ABOVE = Camera(90, 24)
ABOVE, ABOVE_TURNED = Camera(0, 88), Camera(90, 88)


def shown(key: str) -> Pose:
    clip = CLIPS[key]
    return (clip.start, *(step.pose for step in clip.steps))[clip.icon]


def beside(at: dict, out: float, width: float = 1.1) -> list:
    """Sound on both sides of the head."""
    return [arc(at["head"], r, side - 32, side + 32, width, alpha) for side in (0, 180) for r, alpha in ((3.7 + out, 1.0),
                                                                                                         (5.6 + out, 1.0))]


def over_body(at: dict) -> list:
    """The breath rising over the trunk."""
    x, y = at["spine"][3]
    return [arc((x, y + 0.4), r, 90 - w, 90 + w) for r, w in ((3.1, 50), (5.2, 42))]


def line(*points: tuple, width: float = 1.1) -> Stroke:
    return Stroke(tuple(points), width)


def sunrise(at: dict) -> list:
    """The sun in the sky."""
    x, y = 6.2, 6.0
    rays = (math.radians(d) for d in range(0, 360, 45))
    return [Dot((x, y), 1.8), *(line((x + 3.1 * math.cos(a), y - 3.1 * math.sin(a)), (x + 4.0 * math.cos(a), y - 4.0 * math.sin(a)),
                                     width=0.95) for a in rays)]


def heels(at: dict) -> list:
    """One heel over the other at the middle."""
    (x, y), (_, z) = at["leg_l"][2], at["leg_r"][2]
    return [Dot((x, max(y, z) + 1.1), 1.0)]


def flower(at: dict) -> list:
    """A lotus under the seat."""
    x, y = 12.0, 22.3
    petals = [((x, y), (x - 1.9, y - 2.6), (x, y - 5.0), (x + 1.9, y - 2.6), (x, y)),
              ((x, y), (x - 3.9, y - 1.4), (x - 4.9, y - 4.3)), ((x, y), (x + 3.9, y - 1.4), (x + 4.9, y - 4.3)),
              ((x, y), (x - 5.4, y - 0.1), (x - 8.2, y - 2.4)), ((x, y), (x + 5.4, y - 0.1), (x + 8.2, y - 2.4))]
    return [line(*petal, width=1.0) for petal in petals]


def halo(at: dict) -> list:
    """Stillness: two rings, open below, round the head."""
    return [arc(at["head"], 3.9, -28, 208, 1.0), arc(at["head"], 5.8, 20, 160, 1.0)]


def angle(at: dict) -> list:
    """The angle between the raised leg and the other."""
    return [arc(at["leg_l"][0], 7.6, 3, 24, 1.0)]


def mat(at: dict) -> list:
    """The edge of the mat round someone who lies on it."""
    (l, t, r, b), c = (4.2, 0.9, 19.8, 23.1), 1.6
    return [line((l + c, t), (r - c, t), (r, t + c), (r, b - c), (r - c, b), (l + c, b), (l, b - c), (l, t + c), (l + c, t), width=0.9)]


def quick_breath(at: dict) -> list:
    """Short sharp strokes out of the nose."""
    x, y = at["head"]
    return [line((x + 3.1, y + 1.0), (x + 5.3, y + 2.5)), line((x + 2.5, y + 2.5), (x + 3.9, y + 4.5)),
            line((x + 3.5, y - 0.6), (x + 6.2, y))]


# The breaths that differ only at the nose, mouth or throat: a head in profile, large, and the air.
BUST = (Dot((7.8, 7.4), 4.4), line((11.5, 6.0), (13.0, 8.6), (11.3, 9.2), width=1.3), line((7.2, 11.0), (7.2, 17.0), width=3.4),
        line((4.6, 18.9), (10.0, 18.9), width=5.8))
THROAT = tuple(arc((8.6, 14.4), r, -38, 30, 1.5) for r in (5.4, 8.6, 11.8))
COOL = (line((12.0, 11.0), (15.0, 11.8), width=1.9), line((17.4, 10.6), (22.0, 9.0), width=1.3), line((17.6, 12.6), (22.4, 13.0),
                                                                                                      width=1.3),
        line((17.0, 14.6), (21.2, 17.0), width=1.3))
BELLOWS = (line((15.2, 8.2), (22.2, 8.2), width=1.5), line((20.0, 6.0), (22.2, 8.2), (20.0, 10.4), width=1.5),
           line((15.2, 15.4), (22.2, 15.4), width=1.5), line((17.4, 13.2), (15.2, 15.4), (17.4, 17.6), width=1.5))


def one_side(at: dict) -> list:
    """Air at the nostril that is open."""
    x, y = at["head"]
    return [line((x + 3.2, y + 0.9), (x + 5.0, y + 1.9)), line((x + 6.6, y + 2.5), (x + 8.4, y + 3.0))]


def moon(at: dict) -> list:
    """A crescent over the sleeper."""
    x, y, r = 12.0, 6.2, 3.3
    outer = [(x + r * math.cos(a), y - r * math.sin(a)) for a in (math.radians(d) for d in range(60, 301, 12))]
    inner = [(x + 1.55 + 2.5 * math.cos(a), y - 2.5 * math.sin(a)) for a in (math.radians(d) for d in range(288, 71, -12))]
    return [Stroke((*outer, *inner, outer[0]), 0.9)]


def flame(at: dict) -> list:
    """A candle before the eyes."""
    x, y = 20.6, at["head"][1]
    return [line((x, y + 3.6), (x, y + 9.0), width=1.9), line((x, y + 0.9), (x - 0.5, y + 0.1), (x, y - 1.5), (x + 0.5, y + 0.1),
                                                              (x, y + 0.9), width=1.1)]


SEATED = pose(CROSSED, arms=reach(("own_knee", -0.03, 0.05, -0.02), (-0.5, -0.3, 1)))
HANDS_ON_KNEES = pose(CROSSED, arms=reach(("own_knee", -0.02, 0.05, -0.02), (-0.5, -0.3, 1)))
SPREAD = pose(SUPINE, legs=swing(0, 17, 0, 0, palm((0.9, 0, 0.5), (0, -1, 0))), arms=swing(0, 34, 6))
HANDS_TO_FEET = pose(shown("padahastasana"), at=(-0.17, 0.86, 0.0), pitch=100, low=14, high=10, neck=10, nod=10,
                     arms=reach(("floor", 0.33, 0.04, 0.1), (-1, 0, 0)))

# The chest high, the crown of the head and the forearms down.
FISH = (line((13.4, 16.4), (21.4, 16.4), (22.2, 14.4), width=2.0), line((13.4, 16.2), (11.4, 12.9), (9.2, 11.0), (7.2, 11.0), (5.9, 12.4),
                                                                        width=2.7),
        Dot((3.5, 15.3), 1.85), line((7.4, 12.2), (7.8, 17.2), (11.2, 17.4), width=1.4))
# Seated from the side: one elbow up behind the head, the other down, and the two thighs one over the other.
COW_FACE = (Dot((9.6, 4.6), 1.95), line((9.4, 9.0), (9.2, 17.0), width=2.8), line((8.8, 9.2), (5.6, 5.0), (5.2, 11.2), width=1.6),
            line((8.8, 9.4), (4.4, 16.0), (5.6, 12.6), width=1.6), line((9.4, 16.8), (20.2, 14.4), width=2.1),
            line((9.4, 20.6), (20.6, 19.0), width=2.1))

ICONS = {
    "generic": Icon(pose(CROSSED, arms=swing(0, 132, 4)), FRONT, even=True, feet=False),
    "sectional_breathing": Icon(pose(shown("sectional_breathing"), arms=swing(-8, 8, 4)), SIDE, over_body),
    "omkar": Icon(HANDS_ON_KNEES, FRONT, lambda at: beside(at, 0.0), even=True, feet=False, biggest=14.5),
    "tadasana": Icon(pose(STAND, legs=reach(("floor", 0.0, 0.075, 0.11), (1, 0, 0)), arms=reach(("chest", 0.0, 0.45, 0.03), (0, 0, 1))),
                     FRONT, even=True),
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
    "nadi_shodhana": Icon(pose(shown("nadi_shodhana"), arm_r=reach(("head", 0.14, -0.13, 0.03), (0.2, -0.1, 1)),
                               arm_l=HANDS_ON_KNEES.arm_l), FRONT, one_side, even=True, feet=False),
    "bhramari": Icon(shown("bhramari"), FRONT, lambda at: [arc(at["head"], r, 90 - w, 90 + w) for r, w in ((3.9, 42), (5.8, 36))],
                     spare=(0, 4.2, 0, 0), even=True, feet=False),
    "shavasana": Icon(SPREAD, ABOVE_TURNED, mat, spare=(2.6, 1.6, 2.6, 1.6), even=True),
    "dhyana": Icon(pose(CROSSED, arms=reach(("pelvis", 0.17, 0.05, 0.03), (-0.2, -0.3, 1))), FRONT, halo, spare=(0, 3.6, 0, 0), even=True,
                   feet=False),
    "virabhadrasana": Icon(shown("virabhadrasana"), FRONT, even=True),
    "utkatasana": Icon(shown("utkatasana"), SIDE),
    "adho_mukha_svanasana": Icon(shown("adho_mukha_svanasana"), SIDE),
    "surya_namaskar": Icon(shown("surya_namaskar"), SIDE, sunrise, spare=(0, 1.0, 0, 0)),
    "sukhasana": Icon(HANDS_ON_KNEES, FRONT, even=True, feet=False),
    "siddhasana": Icon(pose(CLIPS["siddhasana"].steps[2].pose, arms=reach(("own_ham", 0.0, 0.05, 0.0), (-0.5, 0.1, 1))), FROM_FRONT_ABOVE,
                       heels, even=True, feet=False),
    "padmasana": Icon(pose(CROSSED, arms=reach(("own_knee", -0.02, 0.05, -0.02), (-0.5, -0.3, 1))), FRONT, flower, spare=(0, 0, 0, 6.0),
                      even=True, feet=False),
    "bhadrasana": Icon(pose(shown("bhadrasana"), arms=reach(("own_ankle", 0.0, 0.05, 0.02), (-0.2, -0.3, 1))), FROM_FRONT_ABOVE, even=True,
                       feet=False),
    "ardha_ushtrasana": Icon(shown("ardha_ushtrasana"), SIDE),
    "ushtrasana": Icon(shown("ushtrasana"), SIDE),
    "ardha_matsyendrasana": Icon(shown("ardha_matsyendrasana"), Camera(34, 9), even=True),
    "paschimottanasana": Icon(shown("paschimottanasana"), SIDE),
    "gomukhasana": Drawn(COW_FACE),
    "dhanurasana": Icon(shown("dhanurasana"), SIDE),
    "uttanapadasana": Icon(shown("uttanapadasana"), SIDE, angle),
    "ardha_halasana": Icon(shown("ardha_halasana"), SIDE),
    "sarvangasana": Icon(shown("sarvangasana"), SIDE),
    "matsyasana": Drawn(FISH),
    "halasana": Icon(shown("halasana"), SIDE),
    "shirshasana": Icon(pose(shown("shirshasana"), legs=swing(0, 5), arms=reach(("head", -0.04, 0.10, 0.03), (0, 0.1, 1))), Camera(-90, 0),
                        even=True),
    "kapalabhati": Icon(SEATED, SIDE, quick_breath, spare=(0, 0, 3.0, 0)),
    "ujjayi": Drawn((*BUST, *THROAT)),
    "shitali": Drawn((*BUST, *COOL)),
    "bhastrika": Drawn((*BUST, *BELLOWS)),
    "yoga_nidra": Icon(SUPINE, SIDE, moon, spare=(0, 8.5, 0, 0)),
    "trataka": Icon(SEATED, SIDE, flame, spare=(0, 0, 6.0, 0)),
}
