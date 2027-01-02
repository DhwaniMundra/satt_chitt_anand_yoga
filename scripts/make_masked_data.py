"""Makes MASKED data for the studio's first ten days with the app in class, Saturday 21 to Monday 30 November 2026,
and draws it for docs/masked_data/README.md. Nothing in it is real: the 19 students are invented first names, and every
mood, reaction, note and practice is drawn at random around a few small stories. It is modelled on how the class uses the
app, to show that use, since the real class's data stays with the studio. The same seed gives the same files on every
run.

20 people: the teacher and 19 students in the four batches by level that the class had in those days
(appsscript/test/level_batches.json), at their days and times (no class on a day a batch does not meet). The items of each class are the batch's sequence in content/curriculum.json. The
scales are the app's: mood 1 Very low, 2 Low, 3 Okay, 4 Good, 5 Great; how an item went 1 Not yet, 2 With effort,
3 Steady, 4 At ease; and the "Felt strain or pain" switch on an item.

Writes docs/masked_data/*.csv and docs/media/figures/masked_data.png.
Usage: tools/media-venv/bin/python scripts/make_masked_data.py
"""

import csv
import json
import random
from collections import Counter, defaultdict
from datetime import date, datetime, timedelta
from pathlib import Path
from zoneinfo import ZoneInfo

import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_diagrams import BOLD, CREAM, INK, LINE, MOSS, MUTED, REGULAR, SAFFRON, SEMI, plt

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "docs" / "masked_data"
CHART = ROOT / "docs" / "media" / "figures" / "masked_data.png"
SEED = 2111
SPAN = [date(2026, 11, 21) + timedelta(days=i) for i in range(10)]  # Saturday 21 to Monday 30 November
DAYS = ["mon", "tue", "wed", "thu", "fri", "sat", "sun"]
IST = ZoneInfo("Asia/Kolkata")
REACTIONS = {1: "Not yet", 2: "With effort", 3: "Steady", 4: "At ease"}

# id, first name, batch, where they live, time zone, app language, pain named when joining, how often they come (0-1),
# their usual mood against the class's, how easy the batch's items are for them (1-4)
STUDENTS = [
    ("S01", "Rohan", "beginner", "Mumbai", "Asia/Kolkata", "en", "", 0.85, 0, 2.6),
    ("S02", "Farah", "beginner", "Hyderabad", "Asia/Kolkata", "hi", "", 0.65, 0, 2.4),
    ("S03", "Sunita", "beginner", "Nashik", "Asia/Kolkata", "mr", "knee", 0.8, 0, 2.2),
    ("S04", "Arjun", "beginner", "Ahmedabad", "Asia/Kolkata", "en", "back", 0.8, -1, 2.3),
    ("S05", "Neha", "beginner", "Indore", "Asia/Kolkata", "hi", "", 0.75, 1, 2.7),
    ("S06", "Kiran", "beginner", "Nagpur", "Asia/Kolkata", "mr", "", 0.7, 0, 2.5),
    ("S07", "Asha", "intermediate", "Pune", "Asia/Kolkata", "en", "knee", 0.95, 0, 2.9),
    ("S08", "Meera", "intermediate", "Chennai", "Asia/Kolkata", "en", "back", 0.85, 1, 3.0),
    ("S09", "Priya", "intermediate", "San Jose, California", "America/Los_Angeles", "en", "", 0.7, 0, 2.9),
    ("S10", "Deepa", "intermediate", "Bengaluru", "Asia/Kolkata", "en", "neck", 0.8, -1, 2.7),
    ("S11", "Tanvi", "intermediate", "Pune", "Asia/Kolkata", "mr", "", 0.75, 0, 3.1),
    ("S12", "Sameer", "intermediate", "Mumbai", "Asia/Kolkata", "en", "", 0.7, 0, 2.8),
    ("S13", "Sunil", "advanced", "Pune", "Asia/Kolkata", "mr", "", 0.9, 1, 3.3),
    ("S14", "Ritu", "advanced", "Jaipur", "Asia/Kolkata", "hi", "", 0.85, 1, 3.2),
    ("S15", "Vikram", "advanced", "Delhi", "Asia/Kolkata", "hi", "", 0.8, 0, 3.0),
    ("S16", "Kavita", "pain_management", "Pune", "Asia/Kolkata", "en", "knee, back", 0.95, -1, 2.4),
    ("S17", "Lakshmi", "pain_management", "London", "Europe/London", "en", "neck", 0.8, 0, 2.6),
    ("S18", "Anil", "pain_management", "Thane", "Asia/Kolkata", "mr", "back", 0.9, -1, 2.3),
    ("S19", "Usha", "pain_management", "Kolhapur", "Asia/Kolkata", "mr", "knee", 0.8, 0, 2.5),
]
# Strain or pain in class, with the student's own note: (student, item, date).
STRAIN = {
    ("S07", "ushtrasana", "2026-11-23"): "Left knee pinched when kneeling; came out early",
    ("S16", "pavanamuktasana", "2026-11-23"): "Left knee hurt when hugging it in",
    ("S15", "shirshasana", "2026-11-24"): "Neck felt compressed at the top",
    ("S18", "shalabhasana", "2026-11-25"): "Lower back pinched on the lift",
    ("S03", "vajrasana", "2026-11-26"): "Knees ached after a minute",
    ("S18", "shalabhasana", "2026-11-27"): "Back again on the lift; skipped the second round",
    ("S17", "bhujangasana", "2026-11-27"): "Neck strained looking up",
    ("S10", "matsyasana", "2026-11-28"): "Neck uncomfortable; came out early",
    ("S04", "padahastasana", "2026-11-30"): "Lower back pulled bending down",
}
# A student's note without strain: (student, item, date).
NOTES = {
    ("S05", "tadasana", "2026-11-21"): "Stood still for the whole count",
    ("S09", "dhyana", "2026-11-24"): "Evening class here; the meditation settles the day",
    ("S07", "ushtrasana", "2026-11-25"): "A folded blanket under the knees; no pinch",
    ("S16", "pavanamuktasana", "2026-11-25"): "Hands under the thigh, no knee pain",
    ("S01", "vrikshasana", "2026-11-26"): "Balanced on both sides for the first time",
    ("S13", "shirshasana", "2026-11-27"): "Away from the wall for five breaths",
    ("S18", "shalabhasana", "2026-11-30"): "One leg at a time; no pinch",
    ("S10", "matsyasana", "2026-11-30"): "With the bolster, no neck strain",
}
# The teacher's notes on a student's item: (student, item, date, text). Each answers that student's latest note on
# the item, if there is one by then. Arjun's back on the last day waits for a reply.
TEACHER_NOTES = [
    ("S07", "ushtrasana", "2026-11-23", "Keep the knees under the hips and a blanket under them; come out at the first pinch."),
    ("S16", "pavanamuktasana", "2026-11-24", "Hands under the thigh, not over the knee. One leg at a time."),
    ("S15", "shirshasana", "2026-11-24", "Lift through the forearms so the weight comes off the head. Against the wall till then."),
    ("S03", "vajrasana", "2026-11-27", "Sit on a folded blanket between the heels, and come up after five breaths."),
    ("S01", "vrikshasana", "2026-11-27", "Good. Next week, try the foot a little higher on the leg."),
    ("S18", "shalabhasana", "2026-11-28", "Lift one leg at a time, only as high as the back allows."),
    ("S17", "bhujangasana", "2026-11-28", "Keep the gaze down and lift only as far as the back lifts you."),
    ("S10", "matsyasana", "2026-11-28", "Use a bolster under the back so the head rests; skip the full arch for now."),
]
# Practice on one's own: student -> [(their local date, local start, minutes, items)].
ALONE = {
    "S07": [("2026-11-22", "07:00", 20, ["surya_namaskar", "virabhadrasana", "nadi_shodhana"]),
            ("2026-11-26", "06:30", 22, ["trikonasana", "setu_bandhasana", "dhyana"]),
            ("2026-11-29", "07:00", 18, ["surya_namaskar", "bhujangasana", "dhyana"])],
    "S13": [("2026-11-22", "19:00", 35, ["surya_namaskar", "shirshasana", "bhastrika", "dhyana"]),
            ("2026-11-28", "18:30", 30, ["sarvangasana", "halasana", "dhyana"])],
    "S05": [("2026-11-25", "20:00", 15, ["tadasana", "vrikshasana", "bhujangasana"])],
    "S16": [("2026-11-26", "18:00", 12, ["pavanamuktasana", "makarasana", "bhramari"]),
            ("2026-11-29", "17:30", 12, ["pavanamuktasana", "setu_bandhasana", "shavasana"])],
    "S14": [("2026-11-26", "06:00", 25, ["padmasana", "nadi_shodhana", "trataka"])],
    "S09": [("2026-11-22", "08:00", 20, ["trikonasana", "nadi_shodhana", "dhyana"]),
            ("2026-11-29", "08:30", 15, ["virabhadrasana", "ujjayi", "shavasana"])],
    "S17": [("2026-11-29", "10:00", 15, ["makarasana", "nadi_shodhana", "shavasana"])],
}
BREATH = {"sectional_breathing", "nadi_shodhana", "bhramari", "bhastrika", "kapalabhati", "ujjayi", "dhyana", "trataka", "omkar",
          "shavasana"}


def clamp(v: float, lo: int, hi: int) -> int:
    return max(lo, min(hi, round(v)))


def write(name: str, rows: list[dict]) -> None:
    with open(DATA / name, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0]))
        w.writeheader()
        w.writerows(rows)


def read(name: str) -> list[dict]:
    with open(DATA / name, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def make() -> None:
    rng = random.Random(SEED)
    by_level = json.loads((ROOT / "appsscript" / "test" / "level_batches.json").read_text(encoding="utf-8"))
    curriculum = json.loads((ROOT / "content" / "curriculum.json").read_text(encoding="utf-8"))
    batches = {b["key"]: {**b, "days": b["days"].split(", ")} for b in by_level}
    plans = {c["key"]: [i["item"] for i in c["items"]] for c in curriculum["curricula"]}
    names = {i["key"]: i["name"] for i in curriculum["library"]}
    student = {s[0]: s for s in STUDENTS}
    DATA.mkdir(parents=True, exist_ok=True)

    def starts(batch: str, day: date) -> datetime:
        h, m = map(int, batches[batch]["time"].split(":"))
        return datetime(day.year, day.month, day.day, h, m, tzinfo=IST)

    people = [{"person_id": "T", "name": "The teacher", "role": "teacher", "batch": "all four", "lives_in": "",
               "time_zone": "Asia/Kolkata", "class_time_india": "", "class_time_local": "", "app_language": "en",
               "pain_named_when_joining": ""}]
    for sid, name, batch, city, tz, lang, pain, *_ in STUDENTS:
        start = starts(batch, SPAN[0])
        local = start.astimezone(ZoneInfo(tz))
        when = "" if local.date() == start.date() else ", the evening before" if local.date() < start.date() else ", the next day"
        people.append({"person_id": sid, "name": name, "role": "student", "batch": batch, "lives_in": city, "time_zone": tz,
                       "class_time_india": batches[batch]["time"], "class_time_local": local.strftime("%H:%M") + when,
                       "app_language": lang, "pain_named_when_joining": pain})
    write("people.csv", people)

    classes = []
    for day in SPAN:
        for key, b in batches.items():
            if DAYS[day.weekday()] in b["days"]:
                classes.append({"class_id": f"C{len(classes) + 1:02d}", "batch": key, "date": day.isoformat(),
                                "day": day.strftime("%a"), "starts_india": b["time"], "duration_min": b["duration_min"],
                                "curriculum": b["curriculum"]})
    write("classes.csv", classes)

    checkins, practice, levels = [], [], {}

    def level(sid: str, item: str) -> float:
        if (sid, item) not in levels:
            levels[(sid, item)] = student[sid][9] + rng.choice([-1, -0.5, 0, 0, 0.5, 1])
        return levels[(sid, item)]

    def entry(sid: str, day: str, item: str, reaction: int, **where) -> dict:
        return {"entry_id": f"E{len(practice) + 1:04d}", "person_id": sid, "name": student[sid][1], "date": day,
                "where": where.get("where", "class"), "class_id": where.get("class_id", ""), "practice_id": where.get("practice_id", ""),
                "item": item, "item_name": names[item], "reaction": reaction, "reaction_label": REACTIONS[reaction],
                "strain_or_pain": where.get("pain", 0), "hold_s": where.get("hold_s", ""), "note": where.get("note", "")}

    for c in classes:
        t = SPAN.index(date.fromisoformat(c["date"])) / (len(SPAN) - 1)  # 0 on the first day, 1 on the last
        base = rng.choice([2, 3, 3, 3, 4])  # how the day began for most
        for sid, name, batch, *_, comes, offset, _ in STUDENTS:
            if batch != c["batch"]:
                continue
            story = any(k[0] == sid and k[2] == c["date"] for k in list(STRAIN) + list(NOTES))
            if not story and rng.random() > comes:
                continue
            before = clamp(base + offset + rng.choice([-1, 0, 0, 1]), 1, 5)
            answered = story or rng.random() < 0.9
            lift = -1 if rng.random() < 0.05 else rng.choice([0, 1, 1, 1, 2])
            after = clamp(before + lift, 1, 5) if answered else ""
            checkins.append({"class_id": c["class_id"], "date": c["date"], "batch": c["batch"], "person_id": sid, "name": name,
                             "mood_before": before, "mood_after": after, "said_how_items_went": "yes" if answered else "no"})
            if not answered:
                continue
            for item in plans[c["curriculum"]]:
                key = (sid, item, c["date"])
                if key not in STRAIN and key not in NOTES and rng.random() < 0.12:
                    continue  # an item left without a tap
                reaction = clamp(level(sid, item) + 0.4 * t + (rng.random() - 0.5) * 0.8, 1, 4)
                pain = key in STRAIN
                practice.append(entry(sid, c["date"], item, min(reaction, 2) if pain else reaction, class_id=c["class_id"],
                                      pain=int(pain), note=STRAIN.get(key) or NOTES.get(key, "")))
    write("checkins.csv", checkins)

    alone = []
    for sid, sessions in ALONE.items():
        for day, start, minutes, items in sessions:
            pid = f"P{len(alone) + 1:02d}"
            alone.append({"practice_id": pid, "person_id": sid, "name": student[sid][1], "date": day, "started_local": start,
                          "time_zone": student[sid][4], "minutes": minutes, "items": len(items)})
            for item in items:
                reaction = clamp(level(sid, item) + (rng.random() - 0.5) * 0.6, 1, 4)
                hold = rng.choice([180, 300, 420, 600]) if item in BREATH else rng.choice([30, 45, 60, 90, 120])
                practice.append(entry(sid, day, item, reaction, where="on their own", practice_id=pid, hold_s=hold))
    write("practice_alone.csv", alone)
    write("how_items_went.csv", practice)

    notes = []
    for sid, item, day, text in TEACHER_NOTES:
        about = [p for p in practice if p["person_id"] == sid and p["item"] == item and p["date"] <= day and p["note"]]
        notes.append({"note_id": f"N{len(notes) + 1}", "from": "the teacher", "to_person_id": sid, "to_name": student[sid][1],
                      "item": item, "item_name": names[item], "date": day,
                      "in_reply_to_entry": about[-1]["entry_id"] if about else "", "text": text})
    write("teacher_notes.csv", notes)
    print(f"{len(people)} people, {len(classes)} classes, {len(checkins)} check-ins, {len(practice)} items "
          f"({sum(p['strain_or_pain'] for p in practice)} with strain or pain), {len(alone)} practices on one's own, "
          f"{len(notes)} notes from the teacher; in {DATA.relative_to(ROOT)}")


def legend(fig, x: float, y: float, entries: list[tuple], gap: float = 0.025) -> None:
    """A row of legend entries from (x, y) in figure fractions: each a marker drawn by `mark(x, y)`, then its word,
    spaced by the word's measured width."""
    renderer = fig.canvas.get_renderer()
    for mark, word in entries:
        mark(x, y)
        text = fig.text(x + 0.012, y, word, fontproperties=REGULAR, fontsize=10, color=MUTED, va="center")
        x += 0.012 + text.get_window_extent(renderer).width / fig.bbox.width + gap


def draw() -> None:
    """The ten days from the CSVs: each class's average mood before and after, by batch and day, and how the items of
    the classes went, with the strain or pain flags."""
    people, classes, checkins = read("people.csv"), read("classes.csv"), read("checkins.csv")
    items, alone, notes = read("how_items_went.csv"), read("practice_alone.csv"), read("teacher_notes.csv")
    order = [("beginner", "Beginner"), ("intermediate", "Intermediate"), ("advanced", "Advanced"), ("pain_management", "Pain management")]
    when = {"beginner": "7:00 AM, Mon to Sat", "intermediate": "8:00 AM, Mon to Sat", "advanced": "9:00 AM, Mon to Sat",
            "pain_management": "5:30 PM, Mon, Wed, Fri"}
    size = Counter(p["batch"] for p in people if p["role"] == "student")
    days = [d.isoformat() for d in SPAN]
    before_ink, line_ink = "#7E9C7C", "#C9D6C5"
    ramp = ["#9AB396", "#6E8F6E", "#4A6B50", "#2A4030"]  # Not yet to At ease, light to dark

    def dot(fill, edge, shape="o", size=7):
        return lambda x, y: fig.lines.append(plt.Line2D([x], [y], transform=fig.transFigure, marker=shape, ms=size, mfc=fill, mec=edge,
                                                         mew=2 if fill == CREAM else 1))

    def swatch(color):
        return lambda x, y: fig.patches.append(plt.Rectangle((x - 0.006, y - 0.008), 0.013, 0.016, transform=fig.transFigure,
                                                             fc=color, ec="none"))

    fig = plt.figure(figsize=(11, 9.4), dpi=170, facecolor=CREAM)
    fig.text(0.04, 0.962, "Masked data: the first ten days in class, 21 to 30 November 2026", fontproperties=BOLD, fontsize=16,
             color=INK, va="center")
    fig.text(0.04, 0.932, "Not the class. No row is a real student. Modelled on how the class uses the app. "
             f"{len(people)} people: the teacher and {len(people) - 1} students in four batches.",
             fontproperties=SEMI, fontsize=10.5, color=SAFFRON, va="center")

    fig.text(0.04, 0.885, "Mood before and after class: each class's average", fontproperties=SEMI, fontsize=12, color=INK,
             va="center")
    legend(fig, 0.66, 0.885, [(dot(CREAM, before_ink), "before class"), (dot(MOSS, MOSS), "after class")])

    came, moods = Counter(c["class_id"] for c in checkins), defaultdict(lambda: ([], []))
    for c in checkins:
        if c["mood_after"]:  # the students who gave both moods, so before and after are the same people
            moods[c["class_id"]][0].append(int(c["mood_before"]))
            moods[c["class_id"]][1].append(int(c["mood_after"]))
    for i, (key, label) in enumerate(order):
        ax = fig.add_axes((0.115 + (i % 2) * 0.485, 0.655 - (i // 2) * 0.275, 0.37, 0.145), facecolor=CREAM)
        for c in (c for c in classes if c["batch"] == key):
            x = days.index(c["date"])
            before, after = moods[c["class_id"]]
            b, a = sum(before) / len(before), sum(after) / len(after)
            ax.plot([x, x], [b, a], color=line_ink, lw=2, zorder=2, solid_capstyle="round")
            ax.plot([x], [b], "o", ms=7, mfc=CREAM, mec=before_ink, mew=2, zorder=3)
            ax.plot([x], [a], "o", ms=7, mfc=MOSS, mec=MOSS, zorder=4)
            ax.text(x, 0.1, str(came[c["class_id"]]), ha="center", va="center", fontproperties=REGULAR, fontsize=9, color=MUTED)
        ax.set_xlim(-0.6, len(SPAN) - 0.4)
        ax.set_ylim(-0.35, 5.4)
        ax.set_xticks(range(len(SPAN)), [f"{d:%a}\n{d.day}" for d in SPAN], fontproperties=REGULAR, fontsize=9, color=MUTED)
        ax.set_yticks([0.1, 1, 2, 3, 4, 5], ["check-ins", "Very low", "Low", "Okay", "Good", "Great"], fontproperties=REGULAR,
                      fontsize=9, color=MUTED)
        for y in range(1, 6):
            ax.axhline(y, color=LINE, lw=0.8, zorder=1)
        ax.tick_params(length=0, pad=4)
        for side in ax.spines.values():
            side.set_visible(False)
        ax.text(0, 1.25, label, transform=ax.transAxes, fontproperties=BOLD, fontsize=11, color=MOSS, va="bottom")
        ax.text(0, 1.08, f"{when[key]} · {size[key]} students", transform=ax.transAxes, fontproperties=REGULAR, fontsize=9,
                color=MUTED, va="bottom")

    fig.text(0.04, 0.29, "How each item went in class, all ten days", fontproperties=SEMI, fontsize=12, color=INK, va="center")
    legend(fig, 0.47, 0.29, [(swatch(ramp[level - 1]), word) for level, word in REACTIONS.items()]
           + [(dot(SAFFRON, SAFFRON, "^", 8), "strain or pain")])

    batch_of = {c["class_id"]: c["batch"] for c in classes}
    ax = fig.add_axes((0.17, 0.075, 0.64, 0.18), facecolor=CREAM)
    for row, (key, label) in enumerate(order):
        mine = [p for p in items if p["where"] == "class" and batch_of[p["class_id"]] == key]
        counts = Counter(int(p["reaction"]) for p in mine)
        y, start = 3 - row, 0.0
        for level in range(1, 5):
            share = counts[level] / len(mine)
            ax.barh(y, share, left=start, height=0.62, color=ramp[level - 1], edgecolor=CREAM, linewidth=1.5)
            if share >= 0.07:
                ax.text(start + share / 2, y, f"{share:.0%}", ha="center", va="center", fontproperties=SEMI, fontsize=9,
                        color=INK if level == 1 else "white")
            start += share
        flags = sum(int(p["strain_or_pain"]) for p in mine)
        ax.plot([1.035], [y], "^", ms=8, mfc=SAFFRON, mec=SAFFRON, clip_on=False)
        ax.text(1.06, y, f"{flags} of {len(mine)} items", va="center", fontproperties=REGULAR, fontsize=9.5, color=INK)
    ax.set_xlim(0, 1)
    ax.set_ylim(-0.5, 3.5)
    ax.set_yticks([3, 2, 1, 0], [label for _, label in order], fontproperties=REGULAR, fontsize=10, color=INK)
    ax.set_xticks([])
    ax.tick_params(length=0, pad=6)
    for side in ax.spines.values():
        side.set_visible(False)

    fig.text(0.04, 0.025, f"Also in the ten days: {len(alone)} practices on one's own and {len(notes)} notes from the teacher on a "
             "student's item. The data and how it was made: docs/masked_data/.", fontproperties=REGULAR, fontsize=9.5,
             color=MUTED, va="center")
    CHART.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(CHART, facecolor=CREAM)
    print(f"Drew {CHART.relative_to(ROOT)}")


if __name__ == "__main__":
    make()
    draw()
