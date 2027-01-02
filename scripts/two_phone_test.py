"""Two phones, one server and no WhatsApp on either: a teacher on emulator-5554 and students on emulator-5556, through
the whole loop of v1.2. The teacher lands on Insights, and sets each batch's everyday Meet link on the Batches tab; one
that is no link is refused beside its field. Two students sign up with the group code, each naming the batch she would
like, and wait on the Today tab, whose card lets her ask for another batch and tell the teacher about herself. The
teacher sees their answers and the tag they point to, gives each a tag, and places one in the batch she asked for and
the other in another. A placed student sees her next class, the sequence of her tag pose by pose, and the week ahead;
she puts her classes in the phone's calendar and takes them out again, and the reminder she chooses sets the phone's
alarm. A class group link shows the students a button for it, and clearing it takes the button away. The owner moves a
batch's time in the Sheet, and its coming class moves with it, keeping its own link; the teacher chooses one sequence
for that class, and gives the class back to each student's tag.

Meera, who did not check in, is asked whether she was in class, says "I was there", and then how it went. The teacher
shares a class, its Meet link pasted as a browser gives it, through Android's share sheet; Asha checks in with a mood,
which opens the class, and after it says how each pose of her tag's sequence went, with a strain on one, all of it kept
when the phone turns. The teacher reads the classes on Insights and in their reviews, strain first, and writes to Asha
about that pose, which she reads in its history. She practises on her own with the stopwatch and finds it all on that
day of her month. The teacher changes a class while it runs: her answers stay with their poses. She shares a health
note, which is in her profile on his phone, and sets a photo, which he sees on his list and in her profile. In the
Library a pose's benefits stay a draft, which no student sees, until the teacher confirms them; a pose he adds can be
practised at once, and is gone once he deletes it; and a video he gives a pose takes the place of its animation on her
phone, where it is streamed, kept and played offline, until he deletes it.

The teacher moves Meera to another batch with a note, and gives her a new password, which she changes on the Me tab; in
a batch with no link yet she checks in while the server is out of reach, and it lands once it is back. A new group code
turns the old one away from a third sign-up, which goes through though its answer is lost on the way. The teacher makes
a batch, and two students move into it. One joined its class from the message: the next day she says she was there,
two days after the class how it went, with no faces asked for, and the teacher sees both; of another class she says "Not
this time", and nothing is sent. He gives the batch other days and another time, which her phone shows, then deletes it,
choosing for each student where they go. He deactivates a student, whose phone says so, and activates her again. Both
sign out and in, their data still there, through an error page and slow answers; Asha's classes are read in California,
with India's time beside; both apps are shot in Hindi. Last, the teacher gives a class a time of its own, starting now
and ten minutes long, and a practice the server refuses waits with the reason, to open again and send.

The run needs no hour of its own: before any class is made, every batch is given a class every day from two and a half
hours ahead (schedule()), and the classes the steps need are made relative to now; for what happens days after a class,
the class is moved back in the Sheet.

Each step saves a screenshot (.local/visualization/viz_v0.9/screens/<version>/), and a check that fails saves the
screen and its UI dump beside them (fail_<n>.png and .xml). The debug build's run is recorded from both screens into
one side-by-side video (viz_v0.9/tours/two_phones_<version>.mp4). With --release, the same loop runs again on a
release build (shrunk by R8) pointed at the dev backend, its screenshots named release_*; with --release-only, on that
build alone. The pass/fail list goes to docs/evals/two_phones_<version>.md.

Needs: both emulators running (scripts/run_emulator.sh, then SCA_AVD=sca_phone_2 SCA_PORT=5556 ...), the debug APK
built, ffmpeg, and nothing else on the dev backend's port: 8000, or the one PORT names when that is taken, the APK then
built with -PscaServer=http://10.0.2.2:<PORT>. Each build's run starts the dev backend on an empty Sheet
(data/two_phones_<build>.json) whose teacher signs up with `teacher_code`, and stops and starts it on the way, and brings
it a network's troubles (a lost answer, an error page, slow answers) through its /dev/trouble. The teacher's video goes to
its stand-in for Google Drive. On both phones the app is allowed notifications and the calendar, so Android's own
questions never cover a screen, and the students' phone gets a local calendar when it has none (an emulator has none
until a Google account signs in). Uses test people only (98000001xx); the photo and the video are plain colours.

Usage:
  python3 scripts/two_phone_test.py v1.2-two-phones PILOT1
  python3 scripts/two_phone_test.py v1.2-two-phones PILOT1 --release android/app/build/outputs/apk/release/app-release.apk
  python3 scripts/two_phone_test.py v1.2-two-phones PILOT1 --release-only --release <the same APK>
  PORT=8001 python3 scripts/two_phone_test.py v1.2-two-phones PILOT1    (port 8000 taken; the APK built for 10.0.2.2:8001)
The release APK for the emulator: in android/, ./gradlew assembleRelease -PscaServer=http://10.0.2.2:<PORT>
-Pabi=x86_64 -Psigning=<the properties file of any key, as scripts/build_app.sh writes one>.
"""

import argparse
import base64
import contextlib
import io
import json
import os
import re
import subprocess
import threading
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta, timezone, tzinfo
from zoneinfo import ZoneInfo
from pathlib import Path
from typing import Callable

from PIL import Image

import phone as p
import viz

ROOT = Path(__file__).resolve().parents[1]
APK = ROOT / "android" / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
TEACHER, STUDENT = "emulator-5554", "emulator-5556"
PHONES = (TEACHER, STUDENT)
SERVER = f"http://10.0.2.2:{p.PORT}"  # the dev backend, as the emulators see it: port 8000, or PORT when that is taken
IST = timezone(timedelta(hours=5, minutes=30))
CALIFORNIA = ZoneInfo("America/Los_Angeles")  # its own offset on each date, summer time or not
T = p.TEACHER_NAME
PASSWORD = "pilot123"  # every test person's, until the teacher gives one a new password
OWN_PASSWORD = "pilot456"  # the one Meera then chooses
TEACHER_PHONE, ASHA, MEERA, KAVYA = "9800000101", "9800000102", "9800000103", "9800000104"
BATCHES = {b["key"]: b for b in json.loads((ROOT / "content" / "studio.json").read_text(encoding="utf-8"))["batches"]}
CURRICULUM = json.loads((ROOT / "content" / "curriculum.json").read_text(encoding="utf-8"))
# The studio's sequences by key, each the name of a tag: Beginner, Intermediate, Advanced, Pain management.
TAGS = {c["key"]: c["name"]["en"] for c in CURRICULUM["curricula"]}
TIMES = {key: b["time"] for key, b in BATCHES.items()}  # each batch's time in the Sheet, as schedule() sets it
EVERY_DAY = "mon, tue, wed, thu, fri, sat, sun"
WEEK = EVERY_DAY.split(", ")  # the days every batch meets on, as schedule() sets them: Monday first, as Python counts them
# Who ends up where. Meera asks for Batch 2, then for Batch 3, and is placed in Batch 1; Asha asks for Batch 2 and gets
# it; Batch 3 is the one with no everyday link, where Meera is moved later. Kavya asks for Batch 1, and then for the
# batch the teacher makes on the way.
MEERA_BATCH, ASHA_BATCH, NO_LINK = "batch_1", "batch_2", "batch_3"
MEERA_TAG, ASHA_TAG = "beginner", "pain_management"  # the tag the teacher gives each: its sequence is the one she sees
LINKS = {MEERA_BATCH: "meet.google.com/bat-chno-one", ASHA_BATCH: "meet.google.com/bat-chno-two"}  # everyday links; Batch 3 gets none
LINK_BOX = "Google Meet link"
NOT_A_LINK = "ask me for the link"  # typed into Batch 3's box, and refused
PASTED_LINK = "https://meet.google.com/ABC-defg-hij?authuser=0"  # the shared class's own, as a browser gives it
CLASS_LINK = "https://meet.google.com/abc-defg-hij"  # and as it is kept
MOVED_LINK = "meet.google.com/mov-edcl-ass"  # the own link of the class whose batch's time moves
GROUP_ROW = "Class group link"
GROUP_LINK = "https://t.me/sca_yoga_test"
REFUSED_LINK = "Please paste a video call link"
FEEDBACK = "Keep the hips low today; lift only as far as the back allows."
STRAIN_NOTE = "Lower back pinched lifting the hips"
NOTE = "Right knee clicks when I kneel"
MOVE_NOTE = "Evenings suit her better from this week"
CONSENT = f"These answers go to {T}. Each one is optional"  # the first line of the answers about oneself
THANKS = f"Thank you. {T} can see your answers now."  # and what the app says once they are sent
TOLD = f"You told {T} how it went"
STRAIN = "Strain or pain"
NEW_BATCH = "Evening (test)"  # the batch the teacher makes, changes and deletes
NEW_POSE, NEW_BENEFIT = "Test Pose", "Settles the breath"  # the pose the teacher adds and deletes
DRAFT = "setu_bandhasana"  # the pose of Asha's sequence whose benefits are a draft, and which is given a video
BLUE, PURPLE = (30, 110, 220), (140, 60, 200)  # the photo and the video: colours that nothing in the app has
REMINDER = p.PACKAGE + ".CLASS_REMINDER"  # the action of the alarm the app sets for the next reminder before class
BUILDS = {"debug": "Debug build (app-debug.apk)",
          "release": f"Release build (R8-shrunk, x86_64, built with -PscaServer={SERVER} -Pabi=x86_64)"}


def on(serial: str) -> None:
    """Points every following adb call at one phone."""
    os.environ["ANDROID_SERIAL"] = serial


class Run:
    """One build's pass through the loop: its checks so far, and where its screenshots go."""

    def __init__(self, build: str, out: Path, sheet: Path) -> None:
        self.build = build
        self.out = out
        self.sheet = sheet
        self.prefix = "" if build == "debug" else build + "_"
        self.results: list[tuple[str, bool, str]] = []

    def shot(self, name: str) -> None:
        full = self.out / f"{self.prefix}{name}.png"
        p.screenshot(full)
        image = Image.open(full).convert("RGB")
        image.resize((image.width // 2, image.height // 2), Image.LANCZOS).save(full, optimize=True)

    def verdict(self, what: str, ok: bool, detail: str = "") -> bool:
        """Records a check; one that failed keeps the screen and its UI dump, and names them in `detail`."""
        if not ok:
            name = f"{self.prefix}fail_{len(self.results) + 1:02d}"
            p.screenshot(self.out / f"{name}.png")
            with contextlib.suppress(subprocess.CalledProcessError, ValueError):
                (self.out / f"{name}.xml").write_text(p.hierarchy(), encoding="utf-8")
            detail = f"{detail}; {name}.png".lstrip("; ")
        self.results.append((what, ok, detail))
        print(("PASS " if ok else "FAIL ") + what + ("" if ok else f" ({detail})"), flush=True)
        return ok

    def check(self, what: str, text: str, timeout: float = 20, exact: bool = False, scroll: bool = False) -> bool:
        """That `text` shows on screen within `timeout` seconds (with `scroll`, anywhere on the page, gone through from its
        top again until then)."""
        end = time.time() + timeout
        while True:
            try:
                if scroll:
                    p.scroll_to_top()
                    p.find_scrolling(text, exact)
                else:
                    p.find(text, timeout=timeout, exact=exact)
                return self.verdict(what, True)
            except TimeoutError:
                if time.time() > end:
                    return self.verdict(what, False, f"'{text}' never showed")

    def check_gone(self, what: str, text: str) -> bool:
        time.sleep(2)
        try:
            p.find(text, timeout=3)
            return self.verdict(what, False, f"'{text}' is on screen")
        except TimeoutError:
            return self.verdict(what, True)

    @contextlib.contextmanager
    def part(self, name: str):
        """A part of the loop. A step in it that cannot go on (a button missing, say) is a failed check; then both
        phones stand upright and both apps start again, still signed in, and the loop goes on with the next part."""
        try:
            yield
        except Exception as e:  # noqa: BLE001 (any of them stops only this part)
            self.verdict(f"{name}: carried through", False, f"{type(e).__name__}: {e}"[:300])
            for serial in PHONES:
                on(serial)
                turn(landscape=False)
                p.launch()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("version")
    parser.add_argument("teacher_code")
    parser.add_argument("--release", type=Path, help="a release APK for the emulator, to run the loop on as well")
    parser.add_argument("--release-only", action="store_true", help="run the loop on the release APK alone")
    args = parser.parse_args()
    builds = ([] if args.release_only else [("debug", APK)]) + ([("release", args.release.resolve())] if args.release else [])
    short = args.version.removesuffix("-two-phones")
    out = viz.fresh_screens(args.version)  # swapped in for screens/<version>/ at the end of a run that finishes
    started = datetime.now(IST)
    runs, video = [], None
    for build, apk in builds:
        sheet = ROOT / "data" / f"two_phones_{build}.json"
        run = Run(build, out, sheet)
        runs.append(run)
        with p.dev_backend(sheet, demo=False, teacher_code=args.teacher_code) as backend:
            schedule(sheet, backend)
            for serial in PHONES:
                on(serial)
                p.install(apk)
                p.adb("shell", "cmd", "alarm", "set-timezone", "Asia/Kolkata")
                turn(landscape=False)
                p.demo_mode()
                p.launch(fresh=True)
                # After the fresh start, not before: a release build starts fresh by clearing its data, which takes
                # back what it was allowed. Allowed here, Android's questions never come up over a screen.
                p.allow_reminders_and_calendar()
                if serial == STUDENT:
                    p.test_calendar()  # somewhere for "Add to my calendar" to write, with no class left in it
            if build == "debug":
                video = SideBySide(viz.tours(args.version))
            try:
                loop(run, backend, args.teacher_code, debug=build == "debug")
            finally:
                if video:
                    video.stop()
    report = ROOT / "docs" / "evals" / f"two_phones_{short}.md"
    report.write_text(summary(args.version, runs, started), encoding="utf-8", newline="\n")
    viz.keep_screens(args.version, carry=lambda name: "fail_" not in name)  # a failure's screen belongs to its own run
    for run in runs:
        print(f"{run.build}: {sum(ok for _, ok, _ in run.results)}/{len(run.results)} passed")
    print(report)
    if video:
        video.save(f"two_phones_{short}.mp4")


def loop(run: Run, backend: p.DevBackend, teacher_code: str, debug: bool) -> None:
    moved = None  # the class whose batch's time moves, once it has its own link
    for serial, whose in ((TEACHER, "the teacher's"), (STUDENT, "the students'")):
        on(serial)
        whatsapp = [line for line in p.adb("shell", "pm", "list", "packages").split() if "whatsapp" in line.lower()]
        run.verdict(f"no WhatsApp on {whose} phone (pm list packages)", not whatsapp, ", ".join(whatsapp))

    # 1. The teacher signs up and lands on Insights, with the day's classes, a card for each batch's class; none has a
    #    sequence of its own yet, so in each every student follows her tag's.
    with run.part("the teacher signs up"):
        on(TEACHER)
        if debug:  # a release build has no server box
            run.check("teacher phone shows the server address before sign-in", SERVER)
        run.shot("01_teacher_welcome")
        sign_up("Teacher (test)", TEACHER_PHONE, teacher_code, teacher=True)
        run.check("teacher signed up, and lands on Insights: the last two weeks", "Last two weeks")
        bar = labels()[-4:]
        run.verdict("the tabs are Insights, Batches, Students and Library", bar == ["Insights", "Batches", "Students", "Library"], str(bar))
        token = api_login(TEACHER_PHONE)
        home = teacher_home(token)
        code = home["settings"]["group_code"]
        day = [class_card(s) for s in home["sessions"]]
        cards = class_cards()
        run.verdict(f"with a card for each of the day's classes, one per batch ({len(day)} at {datetime.now(IST):%H:%M} India time: "
                    f"{', '.join(name for _, _, name in day)})", cards == day and len({name for _, _, name in day}) == len(day),
                    f"cards {cards}, the day's classes {day}")
        run.shot("02_teacher_insights")
        own = [s.get("own_curriculum") for s in home["sessions"]]
        run.verdict("no class has a sequence of its own: in each, every student follows her tag's", not any(own), str(own))
        open_class(home["sessions"][0])
        run.check("a class's page says so, 'By student's tag' first of the two ways", "By student's tag", exact=True)
        run.check_gone("and, as the batch has no students yet, no sequence", TAGS[home["sessions"][0]["curriculum"]])
        run.shot("02b_teacher_class")

    # 2. Each batch's everyday Meet link, on the batch's page: what is no link is refused beside its box.
    with run.part("the teacher sets each batch's everyday Meet link"):
        for key, link in LINKS.items():
            open_batch(batch_name(key))
            p.type_into(LINK_BOX, link)
            p.hide_keyboard()
            p.tap("Save", exact=True)
            run.check(f"{batch_name(key)}'s everyday link is saved", "Saved")
        open_batch(batch_name(NO_LINK))
        p.type_into(LINK_BOX, NOT_A_LINK)
        p.hide_keyboard()
        p.tap("Save", exact=True)
        run.check("what is no link is refused, its reason beside the box", REFUSED_LINK)
        run.shot("03_teacher_link_refused")
        p.back()
        run.check("Back asks before leaving what is not saved", "Leave without saving?")
        p.tap("Leave", exact=True)
        home = teacher_home(token)
        saved = {b["key"]: b["meet_link"] for b in home["batches"]}
        run.verdict("the two links are saved, and Batch 3 has none", saved == {**{k: "https://" + v for k, v in LINKS.items()}, NO_LINK: None},
                    str(saved))
        run.verdict("no class group link is set", home["settings"]["group_link"] is None, str(home["settings"]))
        p.tab("Insights")
        p.scroll_to_top()
        open_class(next(s for s in home["sessions"] if s["batch"]["key"] in LINKS))
        run.check("the day's classes use their batch's everyday link", "'s everyday link")

    # 3. Asha signs up with the group code and the batch she would like, and waits on the Today tab: nothing more is
    #    asked of her. From the waiting card she tells the teacher about herself, with pain in the knee.
    with run.part("Asha signs up, asking for a batch, and answers about herself"):
        on(STUDENT)
        sign_up_form()
        run.check("sign-up asks for a phone number, with a hint for one from outside India", "Outside India? Start with +")
        run.shot("04_student_signup")
        type_sign_up("Asha (test)", ASHA, code)
        form_end()
        run.check("sign-up asks which batch she would like", "PREFERRED BATCH")
        rows = labels()
        missing = [batch_name(key) for key in BATCHES if batch_name(key) not in rows or batch_times(key)[0] not in rows]
        run.verdict("each batch by its name, with the days and time it meets on this phone's clock", not missing,
                    f"not as expected: {missing}, of {rows}")
        run.check_gone("and no more on a batch's card than that", "All levels")
        run.verdict("until she chooses one, Create account is off", button("Create account").get("enabled") == "false",
                    "the button is on with no batch chosen")
        choose_batch(batch_name(ASHA_BATCH))
        run.verdict("and on once she has", button("Create account").get("enabled") == "true", "the button stays off")
        run.shot("04b_student_signup_batch")
        create_account()
        run.check("signed up, she waits on the Today tab for the teacher to place her", "Waiting for")
        run.check("the card names the batch she asked for", f"You asked for {batch_name(ASHA_BATCH)}")
        run.check("and says the teacher will confirm it or place her in another", f"{T} will confirm it, or place you in another batch.")
        run.check_gone("the answers about herself do not open by themselves: they are hers to give or not", CONSENT)
        run.shot("04c_student_waiting_card")
        asked = student(token, "Asha (test)")
        run.verdict("the server has her waiting, with the batch she asked for", (asked["status"], asked["batch"], asked["preferred_batch"])
                    == ("pending", None, ASHA_BATCH), str(asked))
        p.tap(f"Tell {T} about yourself")
        run.check("the card opens the answers about herself, which say first who sees them, and that each is optional", CONSENT)
        fill_intake("34", "160", "58", "Vegetarian", ["Knee"], "Right knee aches on the stairs",
                    [("Tadasana", "Steady"), ("Vajrasana", "With effort")])
        run.shot("05_student_intake_pain")
        p.trouble("/me/intake", delay_ms=5000)  # a slow answer
        p.tap_scrolling(f"Send to {T}", exact=True)
        run.check("while it waits, the button tapped says Saving…, in its own place", "Saving…", timeout=4)
        run.shot("05b_student_intake_saving")
        run.check("the answers are sent", THANKS)
        run.check("then she is back at the card, waiting to be placed", "Waiting for")
        run.check("and the card offers to change or add to what she told", f"Change or add to what you told {T}", scroll=True)
        p.tab("Me")
        page = labels(whole_page=True)
        run.verdict("her Me tab names the batch she asked for and, with no tag given, says nothing of one",
                    f"You asked for {batch_name(ASHA_BATCH)}" in page and not any(re.search(r"\btag\b", text) for text in page), str(page))
        log_out()

    # 4. Meera: a wrong code is refused, the batch she chose kept; with the code she waits, asks for another batch from
    #    the card, and answers about herself there too (leaving the answers once, unanswered): no pain, two easy poses.
    with run.part("Meera signs up, asks for another batch, and answers about herself"):
        sign_up("Meera (test)", "0" + MEERA, "WRONG1", batch=batch_name(ASHA_BATCH))  # the number typed with a leading 0
        run.check("a wrong group code is refused, saying it comes from the teacher", "It comes from your teacher")
        run.shot("06_student_wrong_code")
        p.scroll_to_top()
        retype("WRONG1", code, exact=True)
        create_account()  # the batch she chose is still chosen, or the button would be off
        run.check("with the code, she waits to be placed, the card naming the batch she asked for", f"You asked for {batch_name(ASHA_BATCH)}")
        p.tap("Ask for another batch", exact=True)
        p.tap_under("You asked for", batch_name(NO_LINK))
        run.check("Ask for another batch lets her choose again, and the card names the new one", f"You asked for {batch_name(NO_LINK)}")
        asked = student(token, "Meera (test)")["preferred_batch"]
        run.verdict("which the server now holds as the batch she asked for", asked == NO_LINK, str(asked))
        run.shot("06b_student_asked_for_another")
        p.tap(f"Tell {T} about yourself")
        run.check("the card opens the answers about herself", CONSENT)
        p.tap("Back", exact=True)  # the answers' back arrow: she can leave them for later
        run.check("which she can leave unanswered, back at the card", "Waiting for")
        p.tap(f"Tell {T} about yourself")
        fill_intake("29", "155", "50", "Eggetarian", [], "", [("Tadasana", "At ease"), ("Vrikshasana", "Steady")])
        p.tap_scrolling(f"Send to {T}", exact=True)
        run.check("her answers are sent from the waiting card", THANKS)

    # 5. The teacher sees both, with their answers, the tag these point to and the batch each asked for; gives each a
    #    tag, changing Meera's once; and places Meera in a batch other than the one she asked for, Asha in hers.
    with run.part("the teacher gives each student a tag and places both"):
        on(TEACHER)
        p.tab("Insights")
        come_back()
        run.verdict("back in the app, having last typed in a link's box, he finds no keyboard over the tabs", not p.keyboard_open(), "the keyboard is open")
        run.check("Insights counts the two waiting for a batch", "2 students waiting for a batch")
        p.tap("2 students waiting for a batch")
        run.check("a tap opens the Students tab, each with the batch she asked for: Meera's", f"Asked for {batch_name(NO_LINK)}")
        run.check("and Asha's", f"Asked for {batch_name(ASHA_BATCH)}")
        run.shot("07_teacher_students")
        open_student("Meera (test)")
        page = labels(whole_page=True)
        want = ["29 yrs", "155 cm", "50 kg", "Eggetarian", "No tag", f"Asked for {batch_name(NO_LINK)}", f"Give {TAGS[MEERA_TAG]}"]
        run.verdict("Meera's page has her answers, and the tag they point to: Beginner, for no pain and two easy poses",
                    not [w for w in want if w not in page], f"missing: {[w for w in want if w not in page]}, of {page}")
        p.scroll_to_top()
        p.tap(f"Give {TAGS[MEERA_TAG]}", exact=True)
        tag = wait_for(lambda: [u["tag"] for u in [student(token, "Meera (test)")] if u["tag"]])
        run.verdict("one tap gives Meera that tag", tag == [MEERA_TAG], str(tag))
        for key in ("intermediate", MEERA_TAG):
            p.tap("Change: Tag", exact=True)
            run.check("the tags to choose from are the studio's sequences", TAGS["pain_management"], exact=True)
            p.tap(TAGS[key], exact=True, last=True)
            tag = wait_for(lambda: [u["tag"] for u in [student(token, "Meera (test)")] if u["tag"] == key])
            run.verdict(f"the pencil beside it gives her another: {TAGS[key]}", tag == [key], str(student(token, "Meera (test)")["tag"]))
            run.check("which her page shows", TAGS[key], exact=True)
        p.tap("Place Meera (test)", exact=True)
        run.check("the pencil beside the batch offers each, the one she asked for chosen", f"Place in {batch_name(NO_LINK)}")
        p.tap(batch_name(MEERA_BATCH), exact=True)
        run.shot("09a_teacher_places_elsewhere")
        p.tap(f"Place in {batch_name(MEERA_BATCH)}", exact=True)
        run.check("placed elsewhere, her page offers to move her", "Move Meera (test)", exact=True)
        open_student("Asha (test)")
        run.check("Asha's page shows her pain", "Knee pain", scroll=True)
        run.check("in her words", "Right knee aches on the stairs", scroll=True)
        run.shot("08_teacher_student_pain")
        p.tap_scrolling("See all", exact=True)
        run.check("and, under See all, the poses she tried", "With effort", scroll=True)
        p.scroll_to_top()
        run.check("the tag they point to is Pain management", f"Give {TAGS[ASHA_TAG]}", exact=True)
        p.tap(f"Give {TAGS[ASHA_TAG]}", exact=True)
        wait_for(lambda: [1] if student(token, "Asha (test)")["tag"] else [])
        p.tab("Students")
        p.tap("Place Asha (test)", exact=True)
        p.tap(f"Place in {batch_name(ASHA_BATCH)}", exact=True)  # the batch she asked for, chosen already
        wait_for(lambda: [1] if student(token, "Asha (test)")["batch"] else [])
        students = p.call("GET", "/teacher/students", token)["students"]
        placed = {u["name"]: (u["status"], u["batch"], u["preferred_batch"]) for u in students}
        run.verdict("teacher places Meera in a batch other than the one she asked for, and Asha in hers; what each asked for is "
                    "answered, and kept no longer", placed == {"Meera (test)": ("approved", MEERA_BATCH, None),
                                                              "Asha (test)": ("approved", ASHA_BATCH, None)}, str(placed))
        tags = {u["name"]: u["tag"] for u in students}
        run.verdict("and each has the tag the teacher gave her", tags == {"Meera (test)": MEERA_TAG, "Asha (test)": ASHA_TAG}, str(tags))
        run.check("the list counts those active", "Active 2", exact=True)
        rows = directory()
        run.verdict("and is a directory: a name, a number, the batch and the tag", all(
            batch_name(key) in rows.get(name, []) and TAGS[tag] in rows.get(name, [])
            and any(re.sub(r"\D", "", text).endswith(number) for text in rows.get(name, []))
            for name, key, tag, number in (("Asha (test)", ASHA_BATCH, ASHA_TAG, ASHA), ("Meera (test)", MEERA_BATCH, MEERA_TAG, MEERA))), str(rows))
        run.shot("09_teacher_placed")

    # 6. Meera's Today tab: the next class and its link, the sequence of her tag pose by pose, the week ahead; with no
    #    group link, no button for one. Her batch, its days and time, and her tag are on the Me tab.
    with run.part("Meera's Today tab"):
        on(STUDENT)
        come_back()
        run.check_gone("the placed student leaves the waiting card, after returning to the app", "Waiting for")
        run.check("her next class is of the batch the teacher chose", batch_name(MEERA_BATCH), exact=True)
        today_tab(run, "Meera")
        run.shot("10_student_today")
        joins(run, "Join class opens the class's Meet link, in the browser as there is no Meet app")
        mine = p.call("GET", "/home?lang=en", api_login(MEERA))
        nxt, since = mine["sessions"][0], mine["user"]["batch_since"]
        run.verdict("her next class carries her batch's everyday link", (nxt["batch"]["key"], nxt["meet_link"]) == (
            MEERA_BATCH, "https://" + LINKS[MEERA_BATCH]), f"{nxt['batch']['key']}: {nxt['meet_link']}")
        early = [s for s in mine["recent"] if s["starts_at"] < since and not s["checked_in"]]
        run.verdict("she is not asked about a class held before she was placed", not early, f"{early}, placed at {clock(since)}")
        run.verdict("the sequence the server gives her for that class is her tag's, not one of her batch", nxt["curriculum"] == MEERA_TAG,
                    str(nxt["curriculum"]))
        steps = next(c for c in CURRICULUM["curricula"] if c["key"] == MEERA_TAG)["items"]
        open_sequence()
        run.check("the sequence opens on a page of its own, by its name", TAGS[MEERA_TAG], exact=True)
        run.check("with its number of steps", f"{len(steps)} steps · tap one to see it")
        run.shot("10a_student_sequence")
        p.tap("Tadasana", exact=True)
        run.check("a tap on a pose opens it, its animation first", "Animation: Tadasana")
        run.check("with how much of it", "5 breaths", exact=True)
        run.shot("10e_student_pose")
        p.tab("Me")
        page = labels()
        run.verdict("her Me tab has her batch, the days and time it meets, and her tag", all(
            words in page for words in (batch_name(MEERA_BATCH), batch_times(MEERA_BATCH)[0], TAGS[MEERA_TAG])), str(page))
        run.shot("10b_student_me")

    # 6b. Her classes on her own phone: one weekly entry in the phone's calendar, fixed to India's time zone, taken out
    #     again; and the reminder before class, which is the phone's own alarm, there only while a reminder is chosen.
    with run.part("Meera's classes in the phone's calendar, and the reminder before class"):
        p.tab("Today")
        p.tap_scrolling("Calendar", exact=True)
        run.check("the Calendar button shows her class times", batch_times(MEERA_BATCH)[0], exact=True)
        run.verdict("Add to my calendar puts her classes in the phone's calendar, and says so", add_to_calendar(), "it never said so")
        events = wait_for(p.calendar_events)
        entry = {key: value.strip() for key, value in events[0].items()} if events else {}
        days = set(entry.get("rrule", "").removeprefix("FREQ=WEEKLY;BYDAY=").split(","))
        run.verdict("as one entry that repeats weekly on her batch's days, fixed to India's time zone whatever the phone's",
                    len(events) == 1 and entry.get("rrule", "").startswith("FREQ=WEEKLY;BYDAY=") and days == {d[:2].upper() for d in WEEK}
                    and entry.get("eventTimezone") == "Asia/Kolkata" and entry.get("title", "").endswith(batch_name(MEERA_BATCH)), str(events))
        p.tap_scrolling("Calendar", exact=True)
        run.check("opened again, it says they are in", "In your calendar", exact=True)
        run.shot("10c_student_in_calendar")
        p.tap("Remove from calendar", exact=True)
        left = wait_for(lambda: [] if p.calendar_events() else ["gone"])
        run.verdict("Remove from calendar takes the entry out of the phone's calendar", left == ["gone"], str(p.calendar_events()))
        p.tap_scrolling("Calendar", exact=True)
        run.check("and the sheet offers to add them again", "Add to my calendar", exact=True)
        p.back()
        p.tap_scrolling("Reminder", exact=True)
        p.tap_under("Remind me before class", "Off")
        quiet = wait_for(lambda: [] if reminder_alarms() else ["none"], 10)
        run.verdict("with the reminder off, the phone holds no alarm for one", quiet == ["none"], str(reminder_alarms()))
        p.tap_under("Remind me before class", "10 min")
        with contextlib.suppress(TimeoutError):  # Android's own question, on a phone where it was not allowed beforehand
            p.tap("Allow", exact=True, timeout=2)
        alarms = wait_for(reminder_alarms, 10)
        run.verdict("set to 10 minutes before class, it holds one: the next reminder", len(alarms) == 1, str(alarms))
        run.shot("10d_student_reminder")
        p.back()  # left at 10 minutes: the classes are hours ahead, so no reminder drops over a later screen

    # 7. A class group link that is not WhatsApp's: the student gets a button for it; cleared, the button goes.
    with run.part("the class group link"):
        on(TEACHER)
        p.tab("Batches")
        p.tap_scrolling(GROUP_ROW, exact=True)
        p.tap(GROUP_ROW, exact=True, last=True)  # the sheet's box, under its title of the same words
        p.type_text(GROUP_LINK)
        p.hide_keyboard()
        p.tap("Save", exact=True)
        run.check("a Telegram group link is saved", "Saved")
        group = teacher_home(token)["settings"]["group_link"]
        run.verdict("as the class group link", group == GROUP_LINK, str(group))
        on(STUDENT)
        come_back()
        run.check("the student has a button for the class group", "Class group", exact=True, scroll=True)
        run.shot("11_student_group_link")
        p.clear_log()
        p.tap("Class group", exact=True)
        time.sleep(3)
        run.verdict("which opens the group's link", any(link.startswith("https://t.me/") for link in p.opened()), str(p.opened()))
        come_back()
        p.adb("shell", "am", "force-stop", "com.android.chrome")
        on(TEACHER)
        p.tap_scrolling(GROUP_ROW, exact=True)
        retype(GROUP_LINK, "", exact=True)
        p.hide_keyboard()
        p.tap("Save", exact=True)
        run.check("cleared, the group link is saved empty", "Saved")
        group = teacher_home(token)["settings"]["group_link"]
        run.verdict("and removed", group is None, str(group))
        on(STUDENT)
        come_back()
        run.verdict("and the student's button goes", "Class group" not in labels(whole_page=True), "the button still shows")

    # 8. The owner's hand in the Sheet, with the server stopped. The day's last class, which the teacher gives its own
    #    link, has its batch's time moved 45 minutes later: it moves with it, keeping its id and its link, and the day
    #    gets no second class (a class moves only while it is more than an hour away, so one 80 minutes away or more is
    #    taken, the steps between reading it and the move taking a few).
    #    The first sequence's first dose becomes 2.5. The teacher chooses that sequence for the whole class: opened, it
    #    shows the dose as written; then she gives the class back to each student's tag.
    with run.part("a batch's time moves in the Sheet"):
        on(TEACHER)
        last = [s for s in teacher_home(token)["sessions"] if moment(s["starts_at"]) > datetime.now(IST) + timedelta(minutes=80)][-1]
        open_class(last)
        p.tap("Change the link", exact=True)
        run.check("a class's own link is for that class only", "For this class only.")
        p.tap(LINK_BOX, exact=True, last=True)
        p.type_text(MOVED_LINK)
        p.hide_keyboard()
        p.tap("Save", exact=True)
        run.check("the teacher gives a coming class its own link", MOVED_LINK)
        batch, new_start = last["batch"]["key"], moment(last["starts_at"]) + timedelta(minutes=45)
        first = last["curriculum"]  # with no sequence of its own, a class's is what a student with no tag follows: the first
        backend.stop()
        TIMES[batch] = f"{new_start:%H:%M}"
        edit_sheet(run.sheet, "batches", {"key": batch}, {"time": TIMES[batch]})
        edit_sheet(run.sheet, "curriculum_items", {"curriculum": first, "position": 1}, {"dose": 2.5})
        # A class follows the tags of its start, and the classes of the parts after this one began before now: each
        # student's tag is made a week old.
        for name in ("Meera (test)", "Asha (test)"):
            edit_sheet(run.sheet, "users", {"name": name}, {"tag_since": ago(days=7), "tags_before": ""})
        backend.start()
        p.launch()  # the app reads the curricula once a start
        day = [(s["id"], s["starts_at"], s["meet_link"]) for s in teacher_home(token)["sessions"] if s["batch"]["key"] == batch]
        run.verdict(f"moved to {new_start:%H:%M}, the class keeps its id and its own link, and the day has no second {last['batch']['name']} "
                    "class", day == [(last["id"], iso(new_start), "https://" + MOVED_LINK)], str(day))
        moved = last["id"]
        open_class({**last, "starts_at": iso(new_start)})
        run.check("its page shows the new time", f" · {clock(iso(new_start))}")
        run.check("and its own link", MOVED_LINK)
        run.shot("12a_teacher_class_moved")

        def own_sequence() -> str | None:
            """The sequence the teacher has chosen for the moved class alone, as the server holds it: none while each
            student follows her tag's."""
            return next(s for s in teacher_home(token)["sessions"] if s["id"] == moved)["own_curriculum"]

        p.tap("One for all", exact=True)
        p.tap_under("One for all", TAGS[first])
        chosen_one = wait_for(lambda: [own_sequence()] if own_sequence() else [])
        run.verdict("the teacher chooses one sequence for the whole of a class", chosen_one == [first], str(chosen_one))
        p.tap(f"{len(next(c for c in CURRICULUM['curricula'] if c['key'] == first)['items'])} steps", exact=True)
        run.check("opened in full, a dose of 2.5 in the Sheet shows as written", "2.5 ")
        run.shot("12b_teacher_decimal_dose")
        p.back()
        p.tap("By student's tag", exact=True)
        by_tag = wait_for(lambda: [] if own_sequence() else ["each student's tag"])
        run.verdict("and gives the class back to each student's tag", by_tag == ["each student's tag"], str(own_sequence()))
        run.check_gone("its page naming no sequence, as the batch has no students yet", TAGS[first])

    # 9. Meera did not check in to a class of her batch: asked whether she was in it, she says she was, and how it went.
    with run.part("Meera says she was in class, and how it went, with no check-in"):
        on(STUDENT)
        unchecked = p.add_class(MEERA_BATCH, -50)  # began 50 minutes ago; the after-class window is open
        asked = p.call("GET", "/home?lang=en", api_login(MEERA))["after_class"]
        run.verdict("a class of her batch that she did not check in to is the one she is asked about", (asked["id"], asked["checked_in"])
                    == (unchecked, False), f"{asked['id']}, checked in {asked['checked_in']}")
        come_back()
        run.check("a student who did not check in is asked 'Were you in class?'", "Were you in class?")
        run.check("about that class", f"{batch_name(MEERA_BATCH)} · {moment_words(asked['starts_at'])}")
        run.check("with one button for 'I was there'", "I was there", exact=True)
        run.check("and one for 'Not this time'", "Not this time", exact=True)
        run.shot("12_student_were_you_in_class")
        p.tap("I was there", exact=True)
        run.check("one tap says she was; the card then asks how it went", "How did it go?")
        meera = student(token, "Meera (test)")["id"]
        came = wait_for(lambda: said_of(run, meera, unchecked, "checkins"))
        run.verdict("and her coming lands, with no mood before", [(c["phase"], c["mood"] or None) for c in came] == [("before", None)], str(came))
        p.tap(f"Tell {T}", exact=True)
        run.check("she can say how it went", "How do you feel now?")
        p.tap("Good", exact=True)
        p.tap_under("Vibhagiya Shvasana", "Steady")  # the first poses of her tag's sequence, Beginner
        p.tap_under("Omkar", "At ease")
        p.tap_scrolling("Done", exact=True)
        run.check("her answers are kept", TOLD)
        run.shot("13_student_told_no_checkin")
        log_out()
        log_in(ASHA)
        run.check("Asha, placed, sees her batch's class", batch_name(ASHA_BATCH), exact=True)
        today_tab(run, "Asha")
        nxt = p.call("GET", "/home?lang=en", api_login(ASHA))["sessions"][0]
        link = "https://" + (MOVED_LINK if nxt["id"] == moved else LINKS[ASHA_BATCH])
        run.verdict("her next class carries its link: its own, or else her batch's everyday one", (nxt["batch"]["key"], nxt["meet_link"])
                    == (ASHA_BATCH, link), f"{nxt['batch']['key']}: {nxt['meet_link']}")
        run.shot("14_student_a_today")
        run.verdict("and the sequence the server gives her for it is her own tag's", nxt["curriculum"] == ASHA_TAG, str(nxt["curriculum"]))
        open_sequence()
        run.check("which opens from the Today tab, by its name", TAGS[ASHA_TAG], exact=True)
        p.back()

    # 10. The teacher shares a class, its link pasted as a browser gives it: Save and share saves it, then opens the
    #     share sheet; and the next class's card on Insights shares it again with one tap.
    with run.part("the teacher shares a class"):
        on(TEACHER)
        evening = teacher_home(token)["sessions"][-1]
        open_class(evening)
        staged = p.add_class(ASHA_BATCH, -47)  # under way, 8 minutes left: both check-ins are open
        come_back()
        run.check("the class he had opened is still open once a sooner one has come into the day", f" · {clock(evening['starts_at'])}")
        open_class(next(s for s in teacher_home(token)["sessions"] if s["id"] == staged))
        run.check("a class under way says so", "Live now", exact=True)
        p.tap("Change the link", exact=True)
        p.tap(LINK_BOX, exact=True, last=True)
        p.type_text(PASTED_LINK)
        p.hide_keyboard()
        p.tap("Save and share", exact=True)
        time.sleep(2)
        run.verdict("Save and share opens Android's share sheet", p.resumed().startswith("com.android.intentresolver/"), p.resumed())
        run.check("the message carries the link, as the server keeps it", CLASS_LINK)
        run.check("and names the batch", batch_name(ASHA_BATCH))
        run.shot("15_teacher_share_sheet")
        p.back()  # dismissed, shared with no one
        run.verdict("the share sheet is dismissed, back in the app", p.resumed().endswith("/.MainActivity"), p.resumed())
        session = next(s for s in teacher_home(token)["sessions"] if s["id"] == staged)
        run.verdict("the pasted link is accepted and kept in its plain form, as the class's own", session["own_link"]
                    and session["meet_link"] == CLASS_LINK, str(session["meet_link"]))
        run.check("and shows on the class's page", CLASS_LINK.removeprefix("https://"), scroll=True)
        run.shot("16_teacher_link_saved")
        p.tab("Insights")
        soonest = teacher_home(token)["sessions"][0]["batch"]["name"]  # this class, or Meera's from before while it lasts
        p.tap_scrolling(f"Share {soonest} with the class", exact=True)
        time.sleep(2)
        run.verdict("the next class's card on Insights shares it with one tap", p.resumed().startswith("com.android.intentresolver/"), p.resumed())
        p.back()

    # 11. Asha checks in with a mood, which opens the class; after it, an answer for each pose, a strain and a note, kept
    #     when the phone turns.
    with run.part("Asha's class"):
        on(STUDENT)
        come_back()
        run.check("the shared class is her next, under way", "Live now")
        p.clear_log()
        p.tap("Join class")
        run.check("before-class question appears in the check-in window", "How do you feel right now?")
        p.tap("Okay", exact=True)
        time.sleep(3)
        run.verdict("the mood tap opens the class's Meet link at once", any(link.startswith("https://meet.google.com/") for link in
                                                                            p.opened()), str(p.opened()))
        mine = p.call("GET", "/home?lang=en", api_login(ASHA))["sessions"][0]
        run.verdict("the check-in reaches the server, and the link she is given is the one shared", (mine["id"], mine["meet_link"],
                    mine["checked_in"]) == (staged, CLASS_LINK, True), f"{mine['id']}: {mine['meet_link']}, checked in {mine['checked_in']}")
        come_back()  # from Meet in the browser, without restarting the app
        p.adb("shell", "am", "force-stop", "com.android.chrome")
        p.tap(f"Tell {T}", exact=True)
        run.check("after-class question appears on returning to the app", "Class done! How do you feel now?")
        p.tap("Great")
        answers = (("Vibhagiya Shvasana", "Steady"), ("Pavanamuktasana", "At ease"), ("Setu Bandhasana", "With effort"), ("Makarasana", "Steady"))
        for pose, answer in answers[:3]:
            p.tap_under(pose, answer)
        p.tap_under("Setu Bandhasana", STRAIN)
        p.tap_under("Setu Bandhasana", "Add a note")
        p.type_under("Setu Bandhasana", STRAIN_NOTE)
        p.tap_under(*answers[3])
        run.shot("17_student_after_class")
        turn(landscape=True)
        run.shot("17b_student_after_class_landscape")
        turn(landscape=False)
        p.scroll_to_top()
        lost = [] if any(n.get("text") == "Great" for n, _ in p.nodes()) else ["the mood"]
        for pose, answer in answers:  # down the list, each read while its card is in view
            lost += [] if chosen(pose, answer) else [f"{pose}: {answer}"]
            if pose == "Setu Bandhasana":
                lost += [] if chosen(pose, STRAIN) else ["the strain"]
                note = p.under(pose, lambda n: n.get("class") == "android.widget.EditText", "the note").get("text")
                lost += [] if note == STRAIN_NOTE else [f"the note ({note!r})"]
        run.verdict("turned to landscape and back, her answers are all kept: the mood, each answer, the strain, the note",
                    not lost, f"lost: {lost}")
        p.tap_scrolling("Done", exact=True)
        run.check("the answers are kept", TOLD)
        run.shot("18_student_told")
        p.tab("Ask")
        run.check("on a 2 GB phone Sadhana says she needs more memory", "Sadhana needs more memory")

    # 12. The teacher reads both classes on Insights and in their reviews, strain first; Meera counts with no mood before.
    with run.part("the teacher reads the classes"):
        on(TEACHER)
        p.tab("Insights")
        come_back()
        insights = p.call("GET", "/teacher/insights?lang=en", token)
        counted = {s["id"]: s for s in insights["sessions"]}.get(unchecked, {})
        run.verdict("the class Meera came to without a check-in counts her, with no mood before", (counted.get("joined"),
                    counted.get("mood_before")) == (1, None), str(counted))
        today = f"{datetime.now(IST):%A} {datetime.now(IST).day} {datetime.now(IST):%B}: {insights['days'][-1]['joined']}"
        run.verdict("the chart of students in class each day ends with today's two", insights["days"][-1]["joined"] == 2
                    and any(today in text for text in labels(whole_page=True)), f"'{today}' not on the chart; {insights['days'][-1]}")
        p.scroll_to_top()
        run.shot("19_teacher_insights")
        p.tap(STRAIN, exact=True)
        run.check("the strain tile lists who, and how she put it", STRAIN_NOTE)
        run.check("with the pose", "Setu Bandhasana · Today")
        run.shot("19b_teacher_strains")
        open_review(staged, token)
        run.check("the class review names the sequence followed in the class: her tag's", TAGS[ASHA_TAG], exact=True)
        run.check("with her strain, her name and her note", "Felt strain or pain: Asha (test)")
        poses = ("Vibhagiya", "Pavanamuktasana", "Setu Bandhasana", "Makarasana")
        top = next((pose for text in labels() for pose in poses if pose in text), None)
        run.verdict("strain or pain first: Setu Bandhasana leads, ahead of the class's order", top == "Setu Bandhasana",
                    f"first pose: {top}")
        run.shot("20_teacher_class_review")
        open_review(unchecked, token)
        run.check("the review of Meera's class counts her and what she said", "1 joined · 1 said how it went")
        run.check("and names the sequence she followed there, her own tag's", TAGS[MEERA_TAG], exact=True)
        run.shot("21_teacher_review_no_checkin")

    # 12b. The teacher goes from one student to the next while the studio answers slowly: the page is the one's he opened last.
    with run.part("the teacher goes quickly from one student to the next"):
        asha, meera = (student(token, name)["id"] for name in ("Asha (test)", "Meera (test)"))
        p.tab("Insights")  # leaves no student's page open
        p.trouble(f"/teacher/students/{asha}/asanas", delay_ms=9000)
        open_student("Asha (test)")
        p.back()
        p.tap("Meera (test)", exact=True)
        time.sleep(10)  # Asha's poses have come by now
        page = labels(whole_page=True)
        run.verdict("the page he opened last shows that student's poses, and not those of the one before, which came later",
                    "Meera (test)" in page and "Omkar" in page and "Setu Bandhasana" not in page and "Asha (test)" not in page, str(page))

    # 13. The teacher writes to Asha about that pose; she reads it in its history on the Practice tab.
    with run.part("the teacher's word on one pose"):
        open_student("Asha (test)")
        p.find_scrolling("How each pose went")
        p.tap("All", exact=True)
        p.tap_scrolling("Setu Bandhasana", exact=True)
        p.type_into("Write to Asha", FEEDBACK)
        p.hide_keyboard()
        p.tap("Send", exact=True)
        run.check("the teacher's word on one pose is sent", "You wrote", exact=True)
        run.shot("22_teacher_feedback")
        on(STUDENT)
        p.tab("Practice")
        p.find_scrolling("How each pose went")
        p.tap("All", exact=True)
        run.check("in the list of her poses, one says the teacher wrote", f"{T} wrote", scroll=True)
        p.scroll_to_top()
        p.tap_scrolling("Setu Bandhasana", exact=True)
        run.check("and she reads it in that pose's history", FEEDBACK[:40])
        run.shot("23_student_item_history")

    # 14. A practice on her own with the stopwatch, saved; it shows on the Practice tab, with her run of classes.
    with run.part("Asha practises on her own"):
        p.tab("Practice")
        choose_solo("Vajrasana", "vajra")
        run.verdict("one pose at a time takes the whole screen, the tabs gone", "Studio" not in labels(), str(labels()))
        p.tap("Start the stopwatch")
        time.sleep(12)
        p.tap("Pause the stopwatch")
        p.tap("Steady", exact=True)
        p.tap("Add a note", exact=True)
        p.type_under("Add a note", "Cushion under the ankles")
        run.shot("24_student_solo")
        p.tap("Leave", exact=True)
        run.check("the cross asks before leaving what is not saved", "Leave this practice?")
        p.tap("Keep practising", exact=True)
        p.tap("Finish", exact=True)
        run.check("the practice on her own is saved", "Saved to your practice")
        p.scroll_to_top()
        texts = labels()
        streak = p.call("GET", "/me", api_login(ASHA))["stats"]["streak_days"]
        tile = texts[texts.index("Classes in a row") - 1] if "Classes in a row" in texts else None
        run.verdict(f"her streak is read out as 'Classes in a row': {tile}", tile == str(streak) and streak >= 1,
                    f"tile {tile!r}, server {streak}")
        run.shot("25_student_practice")
        today = f"Today. Class. On your own. {STRAIN}"  # the day as a screen reader says it, after its date
        run.check("her month marks today: the class, the practice on her own, and the strain she felt in class", today, scroll=True)
        p.tap(today)
        turn(landscape=True)
        turn(landscape=False)
        strain = f"{STRAIN}: Setu Bandhasana"
        run.check("a tap on today opens it, and it stays open when the phone turns: which pose had strain", strain, scroll=True)
        run.check("and the practice on her own", "Solo practice · 1 min", scroll=True)
        run.shot("25b_student_month")
        p.scroll_to_top()
        p.find_scrolling(today)
        p.tap(today)
        run.verdict("and a second tap closes it", strain not in labels(whole_page=True), f"'{strain}' is on screen")
        p.find_scrolling("How each pose went")
        p.tap("All", exact=True)
        p.tap_scrolling("Vajrasana", exact=True)
        run.check("with the hold the stopwatch timed, in Vajrasana's history", "Solo · held 0:1")

    # 14b. The teacher changes a class while it runs, and again after it: Asha refreshes with half her answers given.
    with run.part("the teacher changes a class while it runs"):
        class_changed_live(run, token)
    on(STUDENT)
    away(False)

    # 15. A health note shared from the Me tab: the teacher reads it in her profile and among the notes on Insights.
    with run.part("Asha shares a health note"):
        p.tab("Me")
        p.tap_scrolling("Health notes", exact=True)
        p.type_into("For example: my left knee", NOTE)
        p.hide_keyboard()
        p.tap("Save", exact=True)
        p.tap(f"Share with {T}", exact=True)
        p.tap("Share", exact=True)  # in the dialog that asks first
        run.check("the note is shared", f"✓ Shared with {T}")
        run.shot("26_student_note_shared")
        asha = student(token, "Asha (test)")["id"]
        notes = [(n["student_id"], n["text"]) for n in p.call("GET", "/teacher/shared", token)["shared"]]
        run.verdict("and the server gives it to the teacher as hers", notes == [(asha, NOTE)], str(notes))
        on(TEACHER)
        p.tab("Insights")
        come_back()
        open_student("Asha (test)")
        run.check("the teacher finds it in her profile", "Health note shared with you", scroll=True)
        run.check("in her words", f"“{NOTE}”", scroll=True)
        run.shot("27_teacher_shared_note")
        p.tab("Insights")
        p.tap_scrolling("Health notes", exact=True)
        run.check("and among the health notes that open from Insights, with her name", "Asha (test) · Today")

    # 15b. to 15d. Her photo; a pose whose benefits are a draft, and one of the teacher's own; the teacher's video.
    with run.part("Asha's photo"):
        photo_set(run, token)
    with run.part("the library: a draft, and a pose of the teacher's own"):
        library_changes(run, token)
    with run.part("the teacher's video of a pose"):
        video_given(run, token)
    on(STUDENT)
    away(False)

    # 16. The move to another batch, with its note in the review history; a new password, shown until OK.
    with run.part("the teacher moves Meera"):
        on(TEACHER)
        open_student("Meera (test)")
        p.tap("Move Meera (test)", exact=True)
        p.tap(batch_name(NO_LINK), exact=True)
        p.type_into("Note for yourself (optional)", MOVE_NOTE)
        p.hide_keyboard()
        run.shot("29_teacher_move")
        p.tap(f"Move to {batch_name(NO_LINK)}", exact=True)
        now = (wait_for(lambda: [u for u in [student(token, "Meera (test)")] if u["batch"] == NO_LINK]) or [student(token, "Meera (test)")])[0]
        run.verdict(f"Meera is moved to {batch_name(NO_LINK)}", now["batch"] == NO_LINK, str(now["batch"]))
        run.verdict("her tag, which is not her batch's to change, stays as it was", now["tag"] == MEERA_TAG, str(now["tag"]))
        run.check("her page shows the new batch", batch_name(NO_LINK), exact=True)
        noted = [c for c in sheet_rows(run.sheet, "batch_changes") if c["student_id"] == now["id"] and c["to"] == NO_LINK]
        run.verdict("the move and its note are kept in her batch history (the Sheet's batch_changes tab; the app has no "
                    "screen for it)", [c["note"] for c in noted] == [MOVE_NOTE], str(noted))
    with run.part("the teacher gives Meera a new password"):
        p.tap_scrolling("Give a new password", exact=True)
        run.check("the teacher is asked first", "New password for Meera (test)?")
        p.tap("New password", exact=True)
        shown = p.label(p.find("New password for Meera (test):"))
        new_password = shown.rsplit(": ", 1)[1].strip()
        p.tap("Copy", exact=True)
        run.check("Copy copies it", "Copied", exact=True)
        p.tap_xy(540, 300)
        run.check("a tap outside leaves the dialog open", "New password for Meera (test):", timeout=4)
        p.back()
        run.check("so does Back", "New password for Meera (test):", timeout=4)
        run.shot("30_teacher_new_password")
        p.tap("OK", exact=True)
        run.check_gone("OK closes it", "New password for Meera (test):")

    # 17. Meera: the old password fails and the new one works; her new batch, which has no link yet, and its class,
    #     which she checks in to from the faces on its card; then her own password, from the Me tab.
    with run.part("Meera signs in again, in a batch with no link yet"):
        p.add_class(NO_LINK, -10)  # under way; Batch 3 has no everyday link
        on(STUDENT)
        log_out()
        log_in(MEERA)
        run.check("the old password fails", "Wrong number or password.")
        run.check("and, the number typed as ten digits, a hint for a number from abroad", "Signed up with a country code? Type it with +")
        run.shot("31_student_old_password")
        retype("Password", new_password)
        p.hide_keyboard()
        p.tap("Log in", exact=True, last=True)
        time.sleep(3)
        run.check("the new password works", "Namaste, Meera")
        run.check("and she sees the class of her new batch", batch_name(NO_LINK), exact=True)
        run.check("a class with no link yet says so", "The class link will appear here.")
        run.check("and offers the check-in, the faces on its card", "How do you feel right now?")
        run.shot("32_student_no_link_checkin")
        mine = p.call("GET", "/home?lang=en", api_login(MEERA, new_password))
        nxt, recent, meera = mine["sessions"][0], [s["id"] for s in mine["recent"]], mine["user"]["id"]
        run.verdict("after the move, the class of her old batch from before it is still hers to say how it went",
                    unchecked in recent, f"recent: {recent}, not {unchecked}")
        run.verdict("in her new batch her sequence is still her tag's: a batch is days and a time, not a level",
                    (nxt["batch"]["key"], nxt["curriculum"]) == (NO_LINK, MEERA_TAG), f"{nxt['batch']['key']}: {nxt['curriculum']}")
        backend.stop()  # the server out of reach as she checks in
        p.tap("Good", exact=True)
        run.check("with the server out of reach, she checks in from the faces, and the tab shows it done", "You checked in")
        time.sleep(15)  # the app's own tries, a few seconds apart, are over
        run.check("still shown done once the app has stopped trying", "You checked in")
        run.shot("33_student_checked_in_offline")
        backend.start()
        come_back()  # coming back to the app sends what waits
        landed = wait_for(lambda: said_of(run, meera, nxt["id"], "checkins", "before"))
        run.verdict("back in reach, the check-in lands in the Sheet's checkins, once, with her mood", [c["mood"] for c in landed] == [4],
                    str(landed))
        nxt = p.call("GET", "/home?lang=en", api_login(MEERA, new_password))["sessions"][0]
        run.verdict("for her next class, which has no link", (nxt["meet_link"], nxt["checked_in"]) == (None, True),
                    f"{nxt['batch']['key']}: link {nxt['meet_link']}, checked in {nxt['checked_in']}")
        run.shot("33b_student_checked_in")
    with run.part("Meera changes her own password"):
        p.tab("Me")
        p.tap_scrolling("Change password", exact=True)
        p.type_into("Current password", new_password)
        p.type_into("New password (6", OWN_PASSWORD)
        p.type_into("New password again", OWN_PASSWORD)
        p.hide_keyboard()
        run.shot("34_student_change_password")
        p.tap("Save", exact=True)
        run.check("her new password is saved", "Password changed")
        log_out()
        log_in(MEERA, new_password)
        run.check("the old one fails", "Wrong number or password.")
        retype("Password", OWN_PASSWORD)
        p.hide_keyboard()
        p.tap("Log in", exact=True, last=True)
        time.sleep(3)
        run.check("and the new one works", "Namaste, Meera")
    with run.part("Meera says how a class went while the studio is out of reach"):
        session = p.add_class(NO_LINK, -50)  # under way, five minutes left: its after-class window is open
        come_back()
        asked = p.call("GET", "/home?lang=en", api_login(MEERA, OWN_PASSWORD))["after_class"] or {}
        run.verdict("a class of her new batch is the one she is asked about", asked.get("id") == session, str(asked.get("id")))
        p.find_scrolling("Were you in class?")
        backend.stop()
        p.tap("I was there", exact=True)
        run.check("with the studio out of reach, she says she was there", "How did it go?")
        p.tap(f"Tell {T}", exact=True)
        p.tap("Good", exact=True)
        p.tap_under("Vibhagiya Shvasana", "Steady")
        p.tap_scrolling("Done", exact=True)
        run.check("and what she said shows as told at once", TOLD)
        run.check("and, a try having failed, as not sent yet", "Not sent yet: it will go when you're online.", timeout=40, scroll=True)
        run.shot("40f_student_after_class_saved_offline")
        backend.start()
        come_back()  # coming back to the app sends what waits
        poses = wait_for(lambda: said_of(run, meera, session, "practice"))
        run.verdict("back in reach, it lands, written once: one pose", [r["reaction"] for r in poses] == [3], str(poses))
        after = wait_for(lambda: said_of(run, meera, session, "checkins", "after"))
        run.verdict("one mood after", [r["mood"] for r in after] == [4], str(after))
        before = said_of(run, meera, session, "checkins", "before")
        run.verdict("and her coming to the class, once", len(before) == 1, str(before))
        run.check("and the Today tab still says she told", TOLD, scroll=True)

    # 18. A new group code asks first; the invite opens the share sheet. The old code is turned away from a third
    #     sign-up, which goes through though its answer is lost on the way. Waiting, she answers only part of what is
    #     asked about herself: the pain areas are kept when the phone turns, and what she gave is sent.
    with run.part("the teacher makes a new group code"):
        on(TEACHER)
        p.tab("Students")
        p.tap("Invite students", exact=True)
        old_code = teacher_home(token)["settings"]["group_code"]
        run.check("the invite sheet shows the group code", old_code, exact=True)
        p.tap("New code", exact=True)
        run.check("New code asks first", "Make a new group code?")
        run.shot("35_teacher_new_code_asks")
        p.tap("Cancel", exact=True)
        kept = teacher_home(token)["settings"]["group_code"]
        run.verdict("Cancel keeps the code", kept == old_code, f"{old_code} -> {kept}")
        p.tap("New code", exact=True)
        p.find("Make a new group code?")
        p.tap("New code", exact=True, last=True)
        time.sleep(2)
        new_code = teacher_home(token)["settings"]["group_code"]
        run.verdict("confirmed, a new group code is made", new_code != old_code, f"{old_code} -> {new_code}")
        run.check("and shown", new_code, exact=True)
        p.tap("Send the invite", exact=True)
        time.sleep(2)
        run.verdict("the invite opens Android's share sheet", p.resumed().startswith("com.android.intentresolver/"), p.resumed())
        run.check("the invite carries the new code", f"group code: {new_code}")
        run.shot("36_teacher_invite")
        p.back()
        run.verdict("the share sheet is dismissed, back in the app", p.resumed().endswith("/.MainActivity"), p.resumed())
    with run.part("a third student signs up, and answers only part"):
        on(STUDENT)
        log_out()
        sign_up("Kavya (test)", KAVYA, old_code, batch=batch_name(MEERA_BATCH))
        run.check("the old group code is refused", "It comes from your teacher")
        run.shot("37_student_old_code")
        p.scroll_to_top()
        retype(old_code, new_code, exact=True)
        p.trouble("/auth/signup", drop=True)  # the server makes her account, and its answer is lost on the way back
        form_end()
        p.tap("Create account", exact=True, last=True)
        seen = watch_until("Waiting for")
        run.check("the new code works for a third sign-up, its answer lost on the way: the app finds the account made, and "
                  "she waits to be placed in the batch she asked for", f"You asked for {batch_name(MEERA_BATCH)}")
        taken = [text for text in seen if "already has an account" in text or "Couldn't reach" in text]
        run.verdict("with no word of the number having an account, or of the studio out of reach", not taken, str(taken))
        kavya = [u for u in p.call("GET", "/teacher/students", token)["students"] if u["name"] == "Kavya (test)"]
        run.verdict("one account for her, waiting to be placed", [(u["status"], u["preferred_batch"]) for u in kavya]
                    == [("pending", MEERA_BATCH)], str(kavya))
        logins = len([t for t in sheet_rows(run.sheet, "tokens") if kavya and t["user_id"] == kavya[0]["id"]])
        how = {1: "the server answered the repeated sign-up as it had the first", 2: "the repeat heard the number had an account, "
               "and the app logged in with it"}.get(logins, f"{logins} logins")
        run.verdict(f"how the app got her in: {how}", logins in (1, 2), f"{logins} login tokens")
        run.shot("37b_student_lost_answer_waiting")
        # Of all that is asked she answers three things: what she eats, where it hurts, and one pose.
        p.tap(f"Tell {T} about yourself")
        fill_intake("", "", "", "Vegan", ["Neck", "Hip"], "", [("Tadasana", "Steady")])
        turn(landscape=True)
        turn(landscape=False)
        p.scroll_to_top()
        lost = [area for area in ("Neck", "Hip") if not chosen("Any pain or condition?", area)]
        run.verdict("turned to landscape and back, the pain areas chosen are kept", not lost, f"lost: {lost}")
        run.shot("38_student_intake_turned")
        p.tap_scrolling(f"Send to {T}", exact=True)
        run.check("with no age, height or weight given, her answers are sent all the same", THANKS)
        run.check("and she waits to be placed", "Waiting for")

    # 19. The teacher signs out and in again; what was done is still there.
    with run.part("the teacher signs out and in"):
        on(TEACHER)
        log_out(teacher=True)
        log_in(TEACHER_PHONE, teacher=True)
        run.check("teacher signed in again, on Insights", "Last two weeks")
        run.check("the new student waits for him", "1 student waiting for a batch")
        run.check("and the day's classes are there", batch_name(ASHA_BATCH), exact=True, scroll=True)
        open_batch(batch_name(ASHA_BATCH))
        run.check("the everyday links are still set", LINKS[ASHA_BATCH])
        p.tab("Students")
        for name in ("Kavya (test)", "Meera (test)", "Asha (test)"):
            run.check(f"{name.split()[0]} is still on the Students tab", name, scroll=True)
        # Kavya answered only part of what is asked: what she eats, where it hurts, and one pose.
        answers = student(token, "Kavya (test)")["intake"] or {}
        numbers = [answers.get(key) for key in ("age", "height_cm", "weight_kg")]
        poses = [(r["item"], r["reaction"]) for r in answers.get("ratings", []) if r["reaction"] or r["pain"]]
        run.verdict("the server holds only what Kavya answered about herself: what she eats, where it hurts, one pose",
                    not any(numbers) and (answers.get("food"), sorted(answers.get("pain", [])), poses)
                    == ("vegan", ["hip", "neck"], [("tadasana", 3)]), str(answers))
        open_student("Kavya (test)")
        page = labels(whole_page=True)
        run.verdict("her page shows just that: what she eats, where it hurts, and no age, height or weight",
                    not [w for w in ("Vegan", "Neck pain", "Hip pain") if w not in page]
                    and not any(re.fullmatch(r"\d+ (yrs|cm|kg)", text) for text in page), str(page))
        run.verdict("with the tag her answers point to, for any pain: Pain management", f"Give {TAGS[ASHA_TAG]}" in page, str(page))
        p.tap_scrolling("See all", exact=True)
        run.check("and, under See all, the one pose she said something about", "Steady", exact=True, scroll=True)
        run.shot("38b_teacher_part_answers")

    # 19b. to 19d. A batch of the teacher's own, from its making to its deleting; a class joined from the message, told of
    #      in the days after it; a student deactivated, and activated again.
    with run.part("the teacher makes a batch, and two students move into it"):
        batch_made(run, token)
    with run.part("a class joined from the message, told of in the days after it"):
        told_days_later(run, backend, token)
    with run.part("the teacher changes that batch, then deletes it"):
        batch_changed_and_deleted(run, token)
    with run.part("the teacher deactivates a student, and activates her again"):
        deactivated_and_back(run, token)

    with run.part("Asha signs out and in"):
        on(STUDENT)
        log_out()
        p.trouble("/auth/login", times=3, status=503, html=True)  # each of the app's three tries meets Google's error page
        log_in(ASHA)
        run.check("a login answered with an error page says the studio's server had a problem, not the internet",
                  "The studio's server had a problem. Please try again in a minute.")
        run.shot("40a_student_server_error")
        p.trouble("*", times=4, delay_ms=2500)  # slow answers, as Apps Script gives them, for the login and the first screen
        p.tap("Log in", exact=True, last=True)
        run.shot("40b_student_signing_in")
        seen = watch_until("Namaste, ")
        p.trouble()
        run.verdict("logging in breathes ('Breathe in…', 'Signing in…') until the Today tab, and never says 'Couldn't reach the studio'",
                    "Breathe in…" in seen and "Signing in…" in seen and not any("Couldn't reach" in text for text in seen), str(seen))
        run.check("Asha signed in again, with her batch's class", batch_name(ASHA_BATCH), exact=True)
        reopen_saved(run, backend)
        if debug:  # a release build lets no one at its files
            breathe_without_saved(run)
        p.tab("Practice")
        run.check("her practice on her own is still in her month", f"Today. Class. On your own. {STRAIN}", scroll=True)
        p.scroll_to_top()
        p.find_scrolling("How each pose went")
        p.tap("All", exact=True)
        run.check("and the teacher's word", f"{T} wrote", scroll=True)
        p.tab("Me")
        run.check("her photo is there", "Change your photo", exact=True)
        p.tap_scrolling("Health notes", exact=True)
        run.check("her health note, kept on this phone, is still there", NOTE)
        run.check("marked shared", f"✓ Shared with {T}")
        run.shot("40_student_signed_in_again")

    # 20. Asha's classes in California, 13 and a half hours behind India: each class's time there with its India time on a
    #     line of its own, her batch's days and time in both, and the day on the last moment to change what she said, when
    #     it is not today there.
    with run.part("Asha's classes in California"):
        p.adb("shell", "cmd", "alarm", "set-timezone", "America/Los_Angeles")
        try:
            p.launch()
            p.tab("Today")
            mine = p.call("GET", "/home?lang=en", api_login(ASHA))
            texts = labels(whole_page=True)
            india = f"{clock(mine['sessions'][0]['starts_at'])} IST"
            there = clock_at(moment(mine["sessions"][0]["starts_at"]).astimezone(CALIFORNIA))
            run.verdict(f"her next class shows its time there, and India's on a line of its own ({there}; {india})",
                        india in texts and any(text.endswith(f" · {there}") for text in texts), str(texts))
            told = next((s for s in mine["recent"] if s["said"]), None)
            line = next((text for text in texts if "You can change it until" in text), "")
            if told and line:  # shown for twelve hours after she has said it
                closes = moment(told["closes_at"]).astimezone(CALIFORNIA)
                want = f"You can change it until {closes:%a} {closes.day} {closes:%b} {clock_at(closes)}"
                run.verdict(f"the last moment to change what she said carries its day there ({want!r})", want in line, line)
            shoot_down(run, "40d_student_today_california")
            p.tab("Me")
            page = labels()
            want = batch_times(ASHA_BATCH, CALIFORNIA)
            run.verdict(f"on her Me tab, her batch's days and time in California, with India's under them marked IST ({want})",
                        all(each in page for each in want), str(page))
        finally:
            p.adb("shell", "cmd", "alarm", "set-timezone", "Asia/Kolkata")
            p.launch()

    # 21. Both first tabs in Hindi, shot down the page for words cut off or running over; then English again.
    with run.part("both apps in Hindi"):
        hindi = p.words("hi")
        for serial, first, name in ((STUDENT, "tab_today", "41_hindi_student_today"), (TEACHER, "tab_insights", "42_hindi_teacher_insights")):
            on(serial)
            p.set_language("hi", teacher=serial == TEACHER)
            p.tab(hindi[first])
            time.sleep(2)
            shoot_down(run, name)
            p.set_language("en", now="hi", teacher=serial == TEACHER)
            p.tab(p.words("en")[first])
        run.check("the teacher's app is back in English", "Last two weeks")
        on(STUDENT)
        run.check("and the student's", "Namaste, Asha")

    # 22. The teacher gives the day's class of Asha's batch a time of its own from the app, starting now and ten
    #     minutes long, as he would to try check-in and after class without waiting for a class: a class still to come
    #     today, or one over for the day. Asha sees the new time at once, checks in with the studio out of reach (her
    #     card says it is not sent yet, until it goes), and says how it went at once, a ten-minute class opening after
    #     class as it starts.
    with run.part("the teacher moves a class to now, ten minutes long"):
        class_moved_to_now(run, backend, token, debug)

    # 23. A practice on her own that the server refuses (a pose gone from the library, say) waits on the Practice tab
    #     with the reason, to open again; sent again, it is saved.
    with run.part("a practice the server refuses waits on the Practice tab"):
        practice_refused(run, debug)
    with run.part("a student opened again after new pain"):
        opened_again(run, "Asha (test)")


# ---- steps ----

def photo_set(run: Run, token: str) -> None:
    """Part 15b: Asha sets her photo from the Me tab; the server holds it small; the teacher sees it on his list and in her
    profile."""
    picture = ROOT / "data" / "two_phones_photo.jpg"
    Image.new("RGB", (900, 1200), BLUE).save(picture)
    on(STUDENT)
    p.give_media(picture)
    p.tab("Me")
    p.tap("Add a photo", exact=True)
    p.pick_media("Photo")
    run.check("the photo she picks opens to be placed in its circle", "Use this photo", exact=True)
    run.shot("26b_student_photo_placed")
    p.tap("Use this photo", exact=True)
    run.check("it is hers on the Me tab", "Change your photo", exact=True)
    run.verdict("where it shows", shows(BLUE), "its colour is not on the screen")
    asha = wait_for(lambda: [u for u in [student(token, "Asha (test)")] if u["photo_at"]])
    run.verdict("the server has it, and since when", bool(asha), str(student(token, "Asha (test)")["photo_at"]))
    hers = p.call("GET", "/me/photo", api_login(ASHA))["jpeg"]
    image = Image.open(io.BytesIO(base64.b64decode(hers))).convert("RGB")
    run.verdict("a square of 256 pixels, small enough for a cell of the Sheet, and the photo she picked",
                image.size == (256, 256) and len(hers) <= 48000 and close(image.getpixel((128, 128)), BLUE), f"{image.size}, {len(hers)} letters")
    given = p.call("GET", f"/teacher/photos?ids={asha[0]['id']}", token)["photos"]
    run.verdict("the teacher is given the same", [g["jpeg"] for g in given] == [hers], f"{len(given)} photos")
    on(TEACHER)
    p.tab("Insights")
    come_back()
    p.tab("Students")
    run.verdict("the teacher sees it on his list", bool(wait_for(lambda: [1] if shows(BLUE) else [])), "its colour is not on the screen")
    run.shot("27b_teacher_photo_list")
    open_student("Asha (test)")
    run.verdict("and in her profile", bool(wait_for(lambda: [1] if shows(BLUE) else [])), "its colour is not on the screen")
    run.shot("27c_teacher_photo_profile")


def library_changes(run: Run, token: str) -> None:
    """Part 15c: the benefits and cautions of a pose are a draft until the teacher confirms them, and no student is given
    them, by the server or on the phone; then they are on the pose's page. A pose the teacher adds can be practised at
    once, its own benefits a draft too, and is gone once it is deleted."""
    asha = api_login(ASHA)

    def given(name: str) -> dict:
        """A pose as Asha's phone is given it."""
        return next((i for i in p.call("GET", "/curricula?lang=en", asha)["library"] if i["name"] == name), {})

    def page_of(name: str) -> list[str]:
        """What a pose's page says to her, opened from the sequence of her next class, the library read again."""
        on(STUDENT)
        p.launch()
        open_sequence()
        p.tap_scrolling(name, exact=True)
        return labels(whole_page=True)

    draft = next(i for i in p.call("GET", "/teacher/library?lang=en", token)["items"] if i["key"] == DRAFT)
    run.verdict("the library has a first draft of a pose's benefits, for the teacher to read", bool(draft["benefits"]) and not draft["confirmed"],
                str(draft))
    run.verdict("which the server gives no student", not given(draft["name"]).get("benefits"), str(given(draft["name"])))
    page = page_of(draft["name"])
    run.verdict("nor does the pose's page show them", "Benefits" not in page and "Cautions" not in page, str(page))
    on(TEACHER)
    open_pose(draft["name"], "bridge")
    run.check("the teacher reads that it is a draft", "Draft: students do not see it yet", scroll=True)
    run.check("and what it says", draft["benefits"][0], scroll=True)
    run.shot("27d_teacher_draft")
    p.scroll_to_top()
    p.tap_scrolling("Confirm", exact=True)
    run.check("one tap confirms it", "Students see this", scroll=True)
    run.verdict("then the server gives it to students", given(draft["name"]).get("benefits") == draft["benefits"], str(given(draft["name"])))
    page = page_of(draft["name"])
    run.verdict("and the pose's page shows it", "Benefits" in page and draft["benefits"][0] in page, str(page))
    run.shot("27e_student_benefits")

    on(TEACHER)
    p.tab("Library")
    p.tap("New pose", exact=True)
    p.type_into("Name", NEW_POSE)
    p.hide_keyboard()
    p.tap("Add to the library", exact=True)
    run.check("the teacher adds a pose, which opens", "Change: Benefits", scroll=True)
    p.tap("Change: Benefits", exact=True)
    run.check("what he writes of it is a draft as well", "Students see it once you confirm the pose.")
    p.type_into("One on each line", NEW_BENEFIT)
    p.hide_keyboard()
    p.tap("Save", exact=True)
    run.check("and is saved", NEW_BENEFIT, exact=True, scroll=True)
    run.shot("27f_teacher_new_pose")
    added = given(NEW_POSE)
    run.verdict("students are given the pose, and not yet what it is good for", bool(added) and not added.get("benefits"), str(added))
    on(STUDENT)
    p.launch()
    p.tab("Practice")
    p.tap("Practise on your own")
    p.type_into("Search by name", "test")
    p.hide_keyboard()
    run.check("she can choose it to practise", NEW_POSE, exact=True)
    on(TEACHER)
    p.scroll_to_top()
    p.tap("Delete this pose", exact=True)
    run.check("deleting asks first", f"Delete {NEW_POSE}?")
    p.tap("Delete", exact=True)
    run.check("and it is gone from the library", "Pose deleted")
    left = given(NEW_POSE)
    run.verdict("for students too", not left or left.get("hidden") is True, str(left))
    on(STUDENT)
    p.launch()
    p.tab("Practice")
    p.tap("Practise on your own")
    p.type_into("Search by name", "test")
    p.hide_keyboard()
    run.check("she finds it no more", "No other pose by that name.")
    p.back()


def video_given(run: Run, token: str) -> None:
    """Part 15d: the teacher gives a pose a video from his phone's gallery. It goes to the studio's Drive (the dev
    backend's stand-in) and takes the place of the animation on Asha's phone: streamed, then kept, and played with the
    phone offline. He deletes it, and the animation is back."""
    name = next(i["name"] for i in CURRICULUM["library"] if i["key"] == DRAFT)
    video = ROOT / "data" / "two_phones_video.mp4"
    colour = "0x" + "".join(f"{part:02x}" for part in PURPLE)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", f"color=c={colour}:s=720x1280:r=30:d=8", "-f", "lavfi",
                    "-i", "sine=frequency=440:duration=8", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac", str(video)], check=True)
    asha = api_login(ASHA)

    def clips() -> list[dict]:
        return p.call("GET", "/clips", asha)["clips"]

    def open_hers() -> None:
        on(STUDENT)
        p.launch()  # the videos are read each time the app comes to the front
        open_sequence()
        p.tap_scrolling(name, exact=True)

    on(TEACHER)
    p.give_media(video)
    open_pose(name, "bridge")
    p.tap("Replace with your video", exact=True)
    p.pick_media("Video")
    run.check("the video he picks can be seen before it goes", "The video you chose")
    run.check("with how long it is", "8 seconds")
    run.shot("27g_teacher_video_picked")
    p.drive()
    p.tap("Upload", exact=True)
    sent = run.check("it is made smaller and uploaded while he can go on", "Delete your video", timeout=240, scroll=True)
    run.shot("27h_teacher_video_given")
    live = clips()
    run.verdict("the server has it, live, for that pose", [c["item"] for c in live] == [DRAFT], str(live))
    uploads = p.drive()["uploads"]
    run.verdict("and the studio's Drive was sent one file", sent and len(uploads) >= 1, str(uploads))
    p.tab("Library")
    p.type_into("Search ", "bridge")
    p.hide_keyboard()
    marks = labels().count("Your video")  # the one that says what the mark means, and the pose's own
    run.verdict("in the library the pose is marked as having his video", marks == 2, f"'Your video' {marks} times")

    open_hers()
    run.check("on her phone the video takes the place of the animation", f"Video: {name}", exact=True)
    run.check("marked as the teacher's", T, exact=True)
    if not wait_for(lambda: [1] if shows(PURPLE) else [], 3):
        p.tap(f"Video: {name}", exact=True)
    run.verdict("and plays, streamed", bool(wait_for(lambda: [1] if shows(PURPLE) else [], 30)), "its colour is not on the screen")
    served = p.drive()["downloads"]
    run.verdict("from the studio's Drive", bool(served), "nothing was downloaded")
    run.shot("27i_student_video")
    p.tap("Keep on this phone", exact=True)
    run.check("she can keep it", "On this phone: plays without internet", timeout=60, exact=True)
    away(True)
    p.back()
    p.tap_scrolling(name, exact=True)
    run.verdict("and it plays with the phone offline", bool(wait_for(lambda: [1] if shows(PURPLE) else [], 15)), "its colour is not on the screen")
    run.shot("27j_student_video_offline")
    away(False)

    on(TEACHER)
    open_pose(name, "bridge")
    p.tap_scrolling("Delete your video", exact=True)
    run.check("deleting it asks first", "Delete this video?")
    p.tap("Delete", exact=True)
    run.check("and his page offers to give one again", "Replace with your video", exact=True, scroll=True)
    run.verdict("the server has none", clips() == [], str(clips()))
    rows = [c["state"] for c in sheet_rows(run.sheet, "clips")]
    run.verdict("its row in the Sheet says it is removed", rows == ["removed"], str(rows))
    open_hers()
    run.check("and on her phone the animation is back", f"Animation: {name}", exact=True)


def batch_made(run: Run, token: str) -> None:
    """Part 19b: the teacher makes a batch on the Batches tab. Kavya, who waits, can ask for it, and is placed in it; Meera
    is moved there. Both see its days and time."""
    first = first_days()
    on(TEACHER)
    p.tab("Batches")
    p.tap("New batch", exact=True)
    run.verdict("a new batch cannot be saved empty", button("Save").get("enabled") == "false", "Save is on")
    p.type_into("Name", NEW_BATCH)
    p.hide_keyboard()
    for day in first:
        p.tap(f"{day:%A}", exact=True)
    p.tap("Starts, India time", exact=True)
    p.choose_time(datetime(2027, 1, 1, 18, 30))
    p.tap("Length", exact=True)
    p.tap("45 min", exact=True)
    run.shot("40i_teacher_new_batch")
    p.tap("Save", exact=True)
    run.check("the teacher makes a batch", "Batch added")
    made = new_batch(token)
    run.verdict("the server has it, with its days, time and length", (made.get("days"), made.get("time"), made.get("duration_min"))
                == (keys(first), "18:30", 45), str(made))
    run.check("and the tab shows it, with no students yet", "0 students", scroll=True)
    run.check("and its days in words", ", ".join(f"{day:%A}" for day in first), exact=True, scroll=True)

    on(STUDENT)
    p.tab("Today")
    come_back()
    p.tap_scrolling("Ask for another batch", exact=True)
    p.tap_under("You asked for", NEW_BATCH)
    run.check("Kavya, who waits, can ask for it", f"You asked for {NEW_BATCH}")
    on(TEACHER)
    p.tab("Students")
    run.check("the teacher reads that she has", f"Asked for {NEW_BATCH}")
    p.tap("Place Kavya (test)", exact=True)
    p.tap(f"Place in {NEW_BATCH}", exact=True)
    wait_for(lambda: [1] if student(token, "Kavya (test)")["batch"] == made["key"] else [])
    open_student("Meera (test)")
    p.tap("Move Meera (test)", exact=True)
    p.tap_scrolling(NEW_BATCH, exact=True)
    p.tap(f"Move to {NEW_BATCH}", exact=True)
    wait_for(lambda: [1] if student(token, "Meera (test)")["batch"] == made["key"] else [])
    there = {name: student(token, name)["batch"] for name in ("Kavya (test)", "Meera (test)")}
    run.verdict("Kavya is placed in it, and Meera moved there", set(there.values()) == {made["key"]}, str(there))
    p.tab("Insights")
    come_back()
    p.tab("Batches")
    run.check("its card counts the two", "2 students", exact=True, scroll=True)
    run.shot("40j_teacher_batches")
    on(STUDENT)
    come_back()
    p.tab("Me")
    run.check("Kavya's Me tab has the batch", NEW_BATCH, exact=True)
    run.check("with its days and time", days_and_time(first, "6:30 PM"), exact=True)
    run.shot("40k_student_new_batch")


def told_days_later(run: Run, backend: p.DevBackend, token: str) -> None:
    """Part 19c: Kavya joined a class from its message, and opens the app the next day: the Today tab asks whether she was
    there, and she says so and leaves the rest for later. Two days after the class she says how it went, from Earlier
    classes, and is not asked for the faces. The teacher sees both. Of another class she says "Not this time": nothing is
    sent, and nobody is marked absent. The days pass in the Sheet, where the class is moved back."""
    kavya, key = student(token, "Kavya (test)")["id"], new_batch(token)["key"]
    backend.stop()
    edit_sheet(run.sheet, "batch_changes", {"student_id": kavya}, {"created_at": ago(days=7)})  # the class was hers when it was held
    backend.start()
    joined = p.add_class(key, -26 * 60)  # over for a day
    on(STUDENT)
    p.tab("Today")
    come_back()
    starts = next(s["starts_at"] for s in p.call("GET", "/home?lang=en", api_login(KAVYA))["recent"] if s["id"] == joined)
    run.check("the day after a class she joined from the message, the Today tab asks whether she was there", "Were you in class?")
    run.check("naming it", f"{NEW_BATCH} · {moment_words(starts)}")
    run.shot("40l_student_next_day")
    p.tap("I was there", exact=True)
    run.check("she says she was, and it asks how it went, now or later", "How did it go?")
    came = wait_for(lambda: said_of(run, kavya, joined, "checkins"))
    run.verdict("her coming lands, once, with no mood", [(c["phase"], c["mood"] or None) for c in came] == [("before", None)], str(came))
    p.tap("Later", exact=True)
    run.check_gone("Later, and the card is quiet", "How did it go?")
    run.check("the class waits under Earlier classes, in words that do not press", "1 to tell about", scroll=True)
    review = p.call("GET", f"/teacher/sessions/{joined}/practice?lang=en", token)
    run.verdict("the teacher is told that one came, and said so after class", (review["joined"], review["came_later"], review["answered"]) == (1, 1, 0),
                str({k: review[k] for k in ("joined", "came_later", "answered")}))

    backend.stop()
    edit_sheet(run.sheet, "class_sessions", {"id": joined}, {"starts_at": ago(days=2, hours=2)})
    backend.start()
    come_back()
    p.tap_scrolling("Earlier classes", exact=True)
    run.check("two days after the class, it is there, with what she said", "You were there ✓")
    run.shot("40m_student_earlier_classes")
    p.tap(f"Tell {T}", exact=True)
    run.check("its form opens", "How did it go?")
    page = labels(whole_page=True)
    run.verdict("and does not ask how she feels: that is for the twelve hours after class", not any("How do you feel now?" in text for text in page), str(page))
    p.tap_under("Omkar", "Steady")
    run.shot("40n_student_two_days_later")
    p.tap_scrolling("Done", exact=True)
    run.check("she says how it went", TOLD)
    said = wait_for(lambda: said_of(run, kavya, joined, "practice"))
    run.verdict("which lands, once", [(r["item"], r["reaction"]) for r in said] == [("omkar", 3)], str(said))
    after = said_of(run, kavya, joined, "checkins", "after")
    run.verdict("with no mood after class", not after, str(after))
    p.back()
    run.check_gone("and nothing is left to tell about", "to tell about")
    on(TEACHER)
    p.tab("Insights")
    come_back()
    open_review(joined, token)
    run.check("the teacher sees that she came, that she checked in after class, and that she said how it went",
              "1 joined · 1 said how it went · 1 checked in after class")
    run.check("pose by pose", "Omkar", exact=True)
    run.shot("40o_teacher_review_days_later")

    other = p.add_class(key, -3 * 60)
    on(STUDENT)
    come_back()
    run.check("of the next class, which she missed, she is asked the same", "Were you in class?")
    p.tap("Not this time", exact=True)
    run.check_gone("Not this time, and the card goes", "Were you in class?")
    come_back()
    run.check_gone("and stays gone", "Were you in class?")
    time.sleep(3)
    run.verdict("nothing was sent of it", not said_of(run, kavya, other, "checkins"), str(said_of(run, kavya, other, "checkins")))
    run.check_gone("nor is it counted among those to tell about", "to tell about")
    days = p.call("GET", "/me/practice?days=90&lang=en", api_login(KAVYA))["classes"]
    run.verdict("and her practice has the one class she came to, and no word of an absence", len(days) == 1, str(days))


def batch_changed_and_deleted(run: Run, token: str) -> None:
    """Part 19b, its end: the batch gets other days and another time, which Kavya's phone shows; then it is deleted, the
    teacher choosing for each of its students where they go. Its classes to come go with it, and what was said stays."""
    made, later = new_batch(token), in_order([day + timedelta(days=1) for day in first_days()])
    kavya = student(token, "Kavya (test)")["id"]
    said = len([r for r in sheet_rows(run.sheet, "practice") if r["user_id"] == kavya])
    on(TEACHER)
    open_batch(NEW_BATCH)
    for day in {*first_days(), *later} - ({*first_days()} & {*later}):
        p.tap(f"{day:%A}", exact=True)  # the days it had go, and the next day of each comes
    p.tap("Starts, India time", exact=True)
    p.choose_time(datetime(2027, 1, 1, 19, 15))
    run.check("changing its days or time says what follows it", "Classes to come and the students' calendars follow a new day or time.")
    p.tap("Save", exact=True)
    run.check("the batch is changed", "Saved")
    now = new_batch(token)
    run.verdict("the server has the new days and time, and the length as it was", (now.get("days"), now.get("time"), now.get("duration_min"))
                == (keys(later), "19:15", 45), str(now))
    on(STUDENT)
    come_back()
    p.tab("Me")
    run.check("Kavya's phone shows them", days_and_time(later, "7:15 PM"), exact=True)

    on(TEACHER)
    open_batch(NEW_BATCH)
    p.tap("Delete batch", exact=True)
    run.check("deleting asks where its students go", "First, where do its 2 students go?")
    p.tap("Choose for each student", exact=True)
    run.verdict("and waits until each has a place", button("Move 2 students and delete").get("enabled") == "false", "the button is on")
    for name, to in (("Kavya (test)", MEERA_BATCH), ("Meera (test)", NO_LINK)):
        p.tap_under(name, "Choose a batch")
        p.tap(batch_name(to), exact=True, last=True)
    run.shot("40p_teacher_delete_batch")
    p.tap_scrolling("Move 2 students and delete", exact=True)
    run.check("the batch is deleted", "Batch deleted")
    there = {name: student(token, name)["batch"] for name in ("Kavya (test)", "Meera (test)")}
    run.verdict("each of its students is where the teacher chose", there == {"Kavya (test)": MEERA_BATCH, "Meera (test)": NO_LINK}, str(there))
    run.verdict("the batch is no longer among the studio's", not new_batch(token), str(new_batch(token)))
    coming = [s for s in sheet_rows(run.sheet, "class_sessions") if s["batch"] == made["key"] and s["starts_at"]["$date"] > time.time() * 1000]
    run.verdict("its classes to come are gone", not coming, str(coming))
    kept = len([r for r in sheet_rows(run.sheet, "practice") if r["user_id"] == kavya])
    run.verdict("and what Kavya said of its class is kept", kept == said > 0, f"{said} rows, then {kept}")
    run.verdict("the tab has the other three", NEW_BATCH not in labels(whole_page=True), "its card still shows")
    on(STUDENT)
    come_back()
    p.tab("Me")
    run.check("Kavya's phone shows the batch she was moved to", batch_name(MEERA_BATCH), exact=True)


def deactivated_and_back(run: Run, token: str) -> None:
    """Part 19d: Deactivate asks first. Then the student is on the other list, her phone says the account is closed, and
    what she practised is kept; activated, she is back in her batch."""
    def status() -> str:
        return student(token, "Kavya (test)")["status"]

    on(TEACHER)
    open_student("Kavya (test)")
    p.tap_scrolling("Deactivate student", exact=True)
    run.check("Deactivate asks first", "Deactivate Kavya (test)?")
    run.shot("28_teacher_deactivate_asks")
    p.tap("Cancel", exact=True)
    run.verdict("Cancel, and she stays", status() == "approved", status())
    p.tap_scrolling("Deactivate student", exact=True)
    p.tap("Deactivate", exact=True)
    run.check("deactivated, her page says since when", "Deactivated since", scroll=True)
    run.verdict("and the server has her so", status() == "rejected", status())
    p.tab("Students")
    run.check("the list of those active counts one fewer", "Active 2", exact=True)
    run.verdict("and she is not in it", "Kavya (test)" not in labels(whole_page=True), "she is on the list")
    p.tap("Deactivated 1", exact=True)
    run.check("she is on the other list", "Kavya (test)", exact=True)
    run.shot("28b_teacher_deactivated")
    on(STUDENT)
    p.launch()
    run.check("her phone says the account is closed", f"{T} has closed this account.")
    run.shot("28c_student_closed")
    on(TEACHER)
    p.tap("Kavya (test)", exact=True)
    p.tap_scrolling("Activate", exact=True)
    back = wait_for(lambda: [u for u in [student(token, "Kavya (test)")] if u["status"] == "approved"])
    run.verdict("activated, she is back in her batch", bool(back) and back[0]["batch"] == MEERA_BATCH, str(student(token, "Kavya (test)")))
    p.tab("Students")
    run.check("and on the list of those active", "Active 3", exact=True)
    on(STUDENT)
    p.launch()
    run.check("her phone opens on her day again", "Namaste, Kavya")
    days = p.call("GET", "/me/practice?days=90&lang=en", api_login(KAVYA))["classes"]
    run.verdict("with what she practised before", len(days) == 1, str(days))


def class_changed_live(run: Run, token: str) -> None:
    """Part 14b: a class of Asha's batch in its last minutes. She has said how two poses went, one with strain, when the
    teacher takes that one out and adds another. She refreshes: her answers stay, the new pose is blank, and the one
    taken out is kept at the end. Sent, its strain reaches his review. He adds two more, which her card says. He takes out
    another while her strain on it waits on her phone, which is offline: back online it reaches him. Then the class goes
    back to each student's tag."""
    kept, strained, added = "Vibhagiya Shvasana", "Pavanamuktasana", "Vajrasana"  # her tag's first two, and one it does not have
    note = "Right knee caught as I drew it in"
    gone = "NO LONGER IN THIS CLASS"

    def class_now() -> dict:
        home = teacher_home(token)
        return next(s for s in home["sessions"] + home["earlier"] if s["id"] == live)

    def poses() -> list[str]:
        return [i["item"] for i in class_now()["sequence"] or []]

    def on_its_page(button: str) -> None:
        """Taps a button on the class's page, which opens from Insights while the class runs and once it is over."""
        open_class(class_now())
        p.tap_scrolling(button, exact=True)

    def add(pose: str, search: str) -> None:
        p.type_into("Search by name", search)
        p.hide_keyboard()
        p.tap(pose, exact=True)

    on(STUDENT)
    live = p.add_class(ASHA_BATCH, -49)  # began 49 minutes ago; the after-class questions are open
    asha = student(token, "Asha (test)")["id"]
    p.tab("Today")
    come_back()
    p.tap("I was there", exact=True)
    came = wait_for(lambda: said_of(run, asha, live, "checkins"))
    p.tap_scrolling("Earlier classes", exact=True)
    p.tap("Undo", exact=True)
    undone = wait_for(lambda: [] if said_of(run, asha, live, "checkins") else ["undone"])
    run.verdict("\"I was there\", tapped in the class's last ten minutes, can be undone, on her phone and in the Sheet",
                len(came) == 1 and undone == ["undone"], f"{came}, then {said_of(run, asha, live, 'checkins')}")
    p.tab("Today")
    run.check("and the Today tab asks again", "Were you in class?")
    p.tap("I was there", exact=True)
    p.tap(f"Tell {T}", exact=True)
    p.tap("Good", exact=True)
    p.tap_under(kept, "Steady")
    p.tap_under(strained, "With effort")
    p.tap_under(strained, STRAIN)
    p.tap_under(strained, "Add a note")
    p.type_under(strained, note)
    run.shot("25c_student_half_answered")

    on(TEACHER)
    on_its_page("Change")
    run.check("each student on her own tag, he is asked which format to start from", "Which format to start from?")
    p.tap(TAGS[ASHA_TAG], exact=True, last=True)
    run.check("the class's list opens", "Everyone in this class sees this list")
    p.tap_scrolling(strained, exact=True)
    p.tap("Take this pose out", exact=True)
    p.tap_scrolling(kept, exact=True)
    p.tap("Add a pose after this", exact=True)
    add(added, "vajra")
    p.tap("More", exact=True)
    run.check("the pose added is open, with how much, one more than usual", "2 min")
    run.shot("25d_teacher_changes_class")
    p.tap("Save", exact=True, last=True)
    run.check("the class's own list is saved", "Saved")
    run.verdict("in his order, the pose taken out gone", poses()[:3] == ["sectional_breathing", "vajrasana", "setu_bandhasana"]
                and "pavanamuktasana" not in poses(), str(poses()))
    run.check("the class's page shows its own list, and the format it came from", f"From {TAGS[ASHA_TAG]}, changed for this class", scroll=True)
    run.shot("25e_teacher_class_list")

    on(STUDENT)
    p.scroll_to_top()
    p.tap("Refresh", exact=True)
    run.check("she refreshes, and the new pose is in her list", added)
    said = [r for r in ("Still learning", "With effort", "Steady", "At ease") if chosen(added, r)]
    run.verdict("blank, for her to say", not said, str(said))
    p.scroll_to_top()
    lost = [] if any(n.get("text") == "Good" for n, _ in p.nodes()) else ["the mood"]
    lost += [] if chosen(kept, "Steady") else [f"{kept}: Steady"]
    run.shot("25f_student_refreshed")
    p.find_scrolling(gone)
    lost += [f"{strained}: {what}" for what in ("With effort", STRAIN) if not chosen(strained, what)]
    text = p.under(strained, lambda n: n.get("class") == "android.widget.EditText", "the note").get("text")
    lost += [] if text == note else [f"the note ({text!r})"]
    run.verdict("what she had said is all kept: the mood, the pose still there, and at the end, under 'No longer in this class', the one "
                "taken out, with its strain and its note", not lost, f"lost: {lost}")
    run.shot("25g_student_no_longer")
    p.scroll_to_top()
    p.tap_under(added, "At ease")
    p.tap_scrolling("Done", exact=True)
    run.check("she sends it", TOLD)

    def hers() -> list[tuple]:
        return sorted((r["item"], r["reaction"], r["pain"]) for r in sheet_rows(run.sheet, "practice") if r["session_id"] == live)

    want = [("pavanamuktasana", 2, 1), ("sectional_breathing", 3, 0), ("vajrasana", 4, 0)]
    wait_for(lambda: [1] if hers() == want else [])
    run.verdict("and all three answers land, the strain on the pose taken out among them", hers() == want, str(hers()))

    on(TEACHER)
    on_its_page("Change")
    for pose, search in (("Vrikshasana", "vriksha"), ("Trikonasana", "triko")):  # each at the end
        p.tap_scrolling("Add a pose", exact=True)
        add(pose, search)
        p.tap_scrolling(pose, exact=True)  # the pose added is open: closed, "Add a pose" is there again
    p.tap("Save", exact=True, last=True)
    run.check("he adds two poses after she has answered", "Saved")
    on(STUDENT)
    come_back()
    run.check("her card says so", f"{T} added 2 poses. Say how they went.", scroll=True)
    run.shot("25h_student_poses_added")
    p.tap(f"Tell {T}", exact=True)
    run.verdict("opened again, her earlier answers are filled in", chosen(added, "At ease"), f"{added} is not at ease")
    p.tap_under("Vrikshasana", "Steady")
    p.tap_scrolling("Done", exact=True)
    want = sorted([*want, ("vrikshasana", 3, 0)])
    wait_for(lambda: [1] if hers() == want else [])
    run.verdict("she says how one of them went, and nothing said before is lost", hers() == want, str(hers()))
    run.check_gone("and her card no longer asks", "added 2 poses")

    on(TEACHER)
    p.tab("Insights")
    come_back()
    open_review(live, token)
    run.check("his review follows the class's own list", "This class's sequence", exact=True)
    top = next((text for text in labels() if any(name in text for name in ("Vibhagiya", strained, added, "Vrikshasana"))), None)
    run.verdict("led by the strain on the pose he had taken out", strained in str(top), f"first item: {top}")
    run.check("with her name and her note", f"Felt strain or pain: Asha (test) · “{note}”")
    run.shot("25i_teacher_review_changed_class")

    on(STUDENT)
    away(True)  # she adds a strain with her phone offline, and he takes that pose out before it is sent
    p.tap("Change", exact=True)
    p.tap_under(added, STRAIN)
    p.tap_scrolling("Done", exact=True)
    run.check("offline, what she changes is kept on her phone", "Not sent yet: it will go when you're online.", timeout=60, scroll=True)
    on(TEACHER)
    on_its_page("Change")
    p.tap_scrolling(added, exact=True)
    p.tap("Take this pose out", exact=True)
    p.tap("Save", exact=True, last=True)
    run.check("he takes that pose out meanwhile", "Saved")
    on(STUDENT)
    waiting = hers()
    away(False)
    come_back()
    before, want = want, sorted([*(w for w in want if w[0] != "vajrasana"), ("vajrasana", 4, 1)])
    wait_for(lambda: [1] if hers() == want else [])
    run.verdict("online again, it lands, the strain on the pose since taken out with it", (waiting, hers()) == (before, want), f"{waiting}, then {hers()}")
    run.check_gone("and the line goes", "Not sent yet")
    p.tap("Change", exact=True)
    p.find_scrolling(gone)
    lost = [f"{pose}: strain" for pose in (strained, added) if not chosen(pose, STRAIN)]
    run.verdict("both poses he took out are at the end of her list, each with its strain", not lost, f"lost: {lost}")
    run.shot("25j_student_unsent_then_changed")
    p.back()

    on(TEACHER)
    on_its_page("Back to the set format")
    run.check("Back to the set format asks first, naming what the class followed before", "Back to each student's tag?")
    p.tap("Back to the set format", exact=True, last=True)
    back = wait_for(lambda: ["back"] if class_now()["sequence"] is None else [])
    run.verdict("and puts the class back on it", back == ["back"] and class_now()["own_curriculum"] is None, str(class_now()["own_curriculum"]))
    run.verdict("her answers as they were", hers() == want, str(hers()))


def away(gone: bool) -> None:
    """Takes this phone offline (airplane mode) or back online, and waits until it is."""
    p.adb("shell", "cmd", "connectivity", "airplane-mode", "enable" if gone else "disable")
    for _ in range(30):
        reached = subprocess.run(["adb", "shell", "ping", "-c", "1", "-W", "1", "10.0.2.2"], capture_output=True).returncode == 0
        if reached != gone:
            return
        time.sleep(1)
    raise RuntimeError(f"the phone did not go {'offline' if gone else 'online'}")


def class_moved_to_now(run: Run, backend: p.DevBackend, token: str, debug: bool) -> None:
    """Part 22: the teacher gives the day's class of Asha's batch a time of its own, starting now and ten minutes long;
    Asha sees it, checks in with the server out of reach (her card saying it is not sent yet), and says how it went."""
    on(TEACHER)
    home = teacher_home(token)
    today = datetime.now(IST).date()
    target = next(s for s in home["sessions"] + home["earlier"]
                  if s["batch"]["key"] == ASHA_BATCH and moment(s["starts_at"]).date() == today)
    open_class(target)
    p.tap("Change time", exact=True)
    run.check("Change time asks for the start in India and the length", "Starts, India time", exact=True)
    p.tap("Length", exact=True)
    p.tap("10 min", exact=True)
    p.tap("Starts, India time", exact=True)
    start = datetime.now(IST).replace(second=0, microsecond=0)
    p.choose_time(start)
    run.check("the time typed is the one it shows", clock_at(start), exact=True)
    run.shot("43_teacher_change_time")
    p.tap("Save", exact=True)
    run.check("it is saved", "Class time changed")
    moved_class = next(s for s in teacher_home(token)["sessions"] if s["id"] == target["id"])
    run.verdict("the class starts now, ten minutes long, its time the teacher's own", (moment(moved_class["starts_at"]),
                moved_class["duration_min"], moved_class["time_set"]) == (start, 10, True), str(moved_class))
    if debug:  # the sheet in Hindi and Marathi
        for now, lang in (("en", "hi"), ("hi", "mr")):
            p.set_language(lang, now=now, teacher=True)
            open_class(moved_class, lang)
            p.tap(p.words(lang)["change_time"], exact=True)
            time.sleep(1)
            run.shot(f"43_teacher_change_time_{lang}")
            p.back()
        p.set_language("en", now="mr", teacher=True)
    on(STUDENT)
    p.tab("Today")
    come_back()
    run.check("Asha's Today tab shows the class at its new time", f"Today · {clock_at(start)}", exact=True)
    run.check("under way", "Live now", exact=True)
    run.shot("44_student_class_moved")
    backend.stop()  # the studio out of reach as she checks in
    p.clear_log()
    p.tap("Join class")
    p.tap("Okay", exact=True)
    time.sleep(2)
    come_back()
    p.adb("shell", "am", "force-stop", "com.android.chrome")
    run.check("she is checked in at once", "You checked in", scroll=True)
    run.check("and, a try having failed, her card says it is not sent yet", "Not sent yet: it will go when you're online.", timeout=40,
              scroll=True)
    run.shot("45_student_not_sent")
    if debug:  # the moved class and the line in Hindi and Marathi
        for now, lang in (("en", "hi"), ("hi", "mr")):
            p.set_language(lang, now=now)
            p.tab(p.words(lang)["tab_today"])
            time.sleep(2)
            run.shot(f"44_45_student_moved_not_sent_{lang}")
        p.set_language("en", now="mr")
        p.tab("Today")
    backend.start()
    come_back()
    landed = wait_for(lambda: [c for c in sheet_rows(run.sheet, "checkins") if c["session_id"] == target["id"] and c["phase"] == "before"])
    run.verdict("back in reach, the check-in lands, once, with her mood", [c["mood"] for c in landed] == [3], str(landed))
    run.check_gone("and the line goes", "Not sent yet")
    asked = p.call("GET", "/home?lang=en", api_login(ASHA))["after_class"] or {}
    run.verdict("a ten-minute class opens after class as it starts", asked.get("id") == target["id"], str(asked.get("id")))
    p.tap(f"Tell {T}", exact=True)
    run.check("and she can say how it went", "How do you feel now?")
    p.tap("Good", exact=True)
    p.tap_scrolling("Done", exact=True)
    run.check("which is kept", TOLD)
    told = wait_for(lambda: [c for c in sheet_rows(run.sheet, "checkins") if c["session_id"] == target["id"] and c["phase"] == "after"])
    run.verdict("and lands, once", [c["mood"] for c in told] == [4], str(told))


def practice_refused(run: Run, debug: bool) -> None:
    """Part 23: a practice on Asha's own that the server refuses waits on the Practice tab with the reason; opened again
    and sent, it is saved."""
    p.tab("Practice")
    choose_solo("Vajrasana", "vajra")
    p.tap_scrolling("Steady", exact=True)
    p.trouble("/me/solo", refuse="unknown_item")
    p.tap("Finish", exact=True)
    run.check("refused, the Practice tab says it was not saved", "was not saved", scroll=True)
    run.check("and why", "Something in it is no longer in the studio's library.", scroll=True)
    run.check("and offers to open it again", "Open it again", scroll=True)
    run.shot("46_student_practice_refused")
    if debug:  # in Hindi and Marathi
        for now, lang in (("en", "hi"), ("hi", "mr")):
            p.set_language(lang, now=now)
            p.tab(p.words(lang)["tab_practice"])
            time.sleep(2)
            run.shot(f"46_student_practice_refused_{lang}")
        p.set_language("en", now="mr")
        p.tab("Practice")
    solos = len([r for r in sheet_rows(run.sheet, "solo_sessions")])
    p.tap_scrolling("Open it again", exact=True)
    run.check("opened again, the practice is as she left it, to send", "Finish", exact=True)
    p.tap("Finish", exact=True)
    run.check("sent again, it is saved", "Saved to your practice")
    landed = wait_for(lambda: sheet_rows(run.sheet, "solo_sessions")[solos:])
    run.verdict("and lands, once", len(landed) == 1, str(landed))
    run.check_gone("the refusal goes from the Practice tab", "was not saved")


def schedule(sheet: Path, backend: p.DevBackend) -> None:
    """Has every batch meet every day, from two and a half hours ahead, a quarter of an hour apart, before any class is
    made: whatever the hour the run starts, the teacher's day has classes far enough ahead for a batch's time to move
    (part 8), and today has a class of each batch, coming or over, for the teacher to give a time of its own (part 22).
    The times stay on one date with the move of part 8: past 22:15, they start at 00:30."""
    now = datetime.now(IST)
    base = (now + timedelta(minutes=154)).replace(second=0, microsecond=0)
    base -= timedelta(minutes=base.minute % 5)
    if base.date() == now.date() and base.hour * 60 + base.minute > 22 * 60 + 15:
        base = datetime.combine(now.date() + timedelta(days=1), datetime.min.time(), IST) + timedelta(minutes=30)
    backend.stop()
    for i, key in enumerate(BATCHES):
        at = base + timedelta(minutes=15 * i)
        TIMES[key] = f"{at:%H:%M}"
        edit_sheet(sheet, "batches", {"key": key}, {"time": TIMES[key], "days": EVERY_DAY})
    backend.start()


def come_back() -> None:
    """Home, then back to the running app, as a person returning from Meet or the share sheet would, and the page pulled
    down to be read again (the student's Today tab, the teacher's Insights): coming back reads it only if the last read is
    half a minute old."""
    p.adb("shell", "input", "keyevent", "KEYCODE_HOME")
    time.sleep(1)
    p.adb("shell", "am", "start", "-n", f"{p.PACKAGE}/.MainActivity")
    time.sleep(2)
    p.scroll_to_top()
    p.adb("shell", "input", "swipe", "540", "600", "540", "1600", "400")
    time.sleep(3)


def sign_up_form(teacher: bool = False) -> None:
    p.tap("I'm the teacher" if teacher else "I'm a student")
    p.tap("Create account", exact=True)  # the switch above the form; the teacher's form opens on "Log in"


def type_sign_up(name: str, number: str, code: str, teacher: bool = False) -> None:
    """Types what the sign-up form asks for in its boxes."""
    p.type_into("Your name", name)
    p.type_into("Phone number", number)
    p.type_into("Password", PASSWORD)
    p.type_into("Teacher code" if teacher else "Group code", code)
    p.hide_keyboard()


def form_end() -> None:
    """Brings the end of the sign-up form into view, its button with it: with the batches to choose from, a student's
    form is longer than the screen."""
    p.hide_keyboard()
    for _ in range(2):
        p.scroll_down()


def choose_batch(batch: str) -> None:
    """Taps a batch's row under "Preferred batch" on a student's sign-up form, by the batch's name: the row is one
    button, holding the name, and the days and time."""
    p.find_scrolling("PREFERRED BATCH")
    p.tap_under("PREFERRED BATCH", batch)


def button(words: str) -> ET.Element:
    """The button saying `words`, to read whether it is on: the lowest thing on screen that says so ("Create account" is
    also on the switch above the sign-up form)."""
    root = ET.fromstring(p.hierarchy())
    parents = {child: node for node in root.iter() for child in node}
    node = [n for n in root.iter() if p.label(n) == words][-1]
    while node.get("clickable") != "true" and node in parents:
        node = parents[node]
    return node


def create_account() -> None:
    """Sends the sign-up form: the button under it, not the switch above it with the same words."""
    form_end()
    p.tap("Create account", exact=True, last=True)
    time.sleep(3)


def sign_up(name: str, number: str, code: str, teacher: bool = False, batch: str = "") -> None:
    """Signs up from the first screen. A student names the batch they would like (`batch`, its name on screen): the
    form cannot be sent without one."""
    sign_up_form(teacher)
    type_sign_up(name, number, code, teacher)
    if batch:
        choose_batch(batch)
    create_account()


def log_in(number: str, password: str = PASSWORD, teacher: bool = False) -> None:
    p.tap("I'm the teacher" if teacher else "I'm a student")
    p.tap("Log in", exact=True)
    p.type_into("Phone number", number)
    p.type_into("Password", password)
    p.hide_keyboard()
    p.tap("Log in", exact=True, last=True)  # the button under the form, not the switch above it
    time.sleep(3)


def reopen_saved(run: Run, backend: p.DevBackend) -> None:
    """The app opened again on what it showed last: at once, while slow answers read it again behind a thin line; and
    with the server out of reach, with a calm line saying since when, which Try again clears once it is back."""
    p.adb("shell", "am", "force-stop", p.PACKAGE)
    p.trouble("*", times=3, delay_ms=6000)
    first_frame = re.search(r"TotalTime: (\d+)", p.adb("shell", "am", "start", "-W", "-n", f"{p.PACKAGE}/.MainActivity"))
    texts = labels()
    run.verdict(f"reopened while the studio answers slowly, the saved Today tab shows at once (first frame "
                f"{int(first_frame[1]) / 1000 if first_frame else '?'} s, in the first look at the screen)",
                "Namaste, Asha" in texts, str(texts))
    run.check("with a thin line while it is read again", "Updating…", timeout=3)
    run.shot("40c_student_reopen_saved")
    run.verdict("and the line goes once the new one is in", wait_for(lambda: [] if "Updating…" in labels() else ["gone"], 40) == ["gone"],
                "the line stays")
    p.trouble()  # any slow answer still waiting
    backend.stop()
    p.adb("shell", "am", "force-stop", p.PACKAGE)
    p.adb("shell", "am", "start", "-n", f"{p.PACKAGE}/.MainActivity")
    run.check("reopened with the studio out of reach, the saved Today tab shows", "Namaste, Asha")
    run.check("with a calm line saying since when", "Couldn't reach the studio. Showing what you saw at")
    run.verdict("and not the screen that only says it could not reach the studio", not any("You stay signed in." in text for text in labels()),
                "the Unreachable screen")
    run.shot("40e_student_offline_saved")
    backend.start()
    p.tap("Try again", exact=True)
    run.verdict("back in reach, Try again reads it afresh and the line goes",
                wait_for(lambda: [] if any("Couldn't reach the studio" in text for text in labels()) else ["gone"], 30) == ["gone"],
                "the line stays")


def breathe_without_saved(run: Run) -> None:
    """Opened with nothing kept on the phone and the studio answering very slowly: the wait breathes, says it is
    connecting, and after fifteen seconds that the server is slow, then the Today tab."""
    p.adb("shell", "run-as", p.PACKAGE, "rm", "-f", "files/saved_screens.json")
    p.adb("shell", "am", "force-stop", p.PACKAGE)
    p.trouble("*", times=3, delay_ms=20000)
    p.adb("shell", "am", "start", "-n", f"{p.PACKAGE}/.MainActivity")
    run.check("opened with nothing kept, the wait breathes", "Breathe", timeout=5)
    run.check("and says it is connecting", "Connecting to the studio…", timeout=3)
    run.shot("40g_student_connecting_breath")
    run.check("after fifteen seconds, that the server is slow and the app still at it", "The studio's server is slow right now", timeout=20)
    run.shot("40h_student_connecting_slow")
    run.check("then the Today tab", "Namaste, Asha", timeout=30)
    p.trouble()


def watch_until(done: str, seconds: float = 60) -> list[str]:
    """Every line of words the screen shows, read again and again until one holds `done` or `seconds` pass: what a
    person sees on the way."""
    seen: list[str] = []
    end = time.time() + seconds
    while time.time() < end:
        texts = labels()
        seen += [text for text in texts if text not in seen]
        if any(done in text for text in texts):
            break
    return seen


def log_out(teacher: bool = False) -> None:
    """Log out: on the student's Me tab, and on the teacher's Settings, which open from Insights."""
    p.tab("Insights" if teacher else "Me")
    if teacher:
        p.scroll_to_top()
        p.tap("Settings", exact=True)
    p.tap_scrolling("Log out", exact=True)
    time.sleep(1.5)


def open_batch(name: str) -> None:
    """Opens a batch's page from the Batches tab."""
    p.tab("Batches")
    p.tap_scrolling(name, exact=True)
    p.find("Delete batch", exact=True)


def open_student(name: str) -> None:
    """Opens a student's page from the Students tab."""
    p.tab("Students")
    p.tap_scrolling(name, exact=True)
    p.find(f"Call {name}", exact=True)


def open_pose(name: str, search: str) -> None:
    """Opens a pose's page from the teacher's Library, searched for."""
    p.tab("Library")
    p.type_into("Search ", search)
    p.hide_keyboard()
    p.tap(name, exact=True)
    p.find("Change: Name", exact=True)


def class_card(session: dict, lang: str = "en") -> tuple[str, str, str]:
    """A class as its card on Insights says it: ("7:00", "AM", "Batch 1"), its time in Marathi in that language's digits."""
    time_of_day, half = clock(session["starts_at"]).split()
    if lang == "mr":
        time_of_day = time_of_day.translate(p.DEVANAGARI_DIGITS)
    key = session["batch"]["key"]
    return time_of_day, half, BATCHES[key]["name"][lang] if key in BATCHES else session["batch"]["name"]


def class_cards() -> list[tuple[str, str, str]]:
    """The cards of the day's classes on Insights, top to bottom, as class_card() gives one."""
    p.scroll_to_top()
    cards: list[tuple[str, str, str]] = []
    for _ in range(6):
        said = labels()
        cards += [three for three in zip(said, said[1:], said[2:])
                  if re.fullmatch(r"\d{1,2}:\d\d", three[0]) and three[1] in ("AM", "PM") and three not in cards]
        if "What students wrote" in said:
            break
        p.scroll_down()
    p.scroll_to_top()
    return cards


def open_class(session: dict, lang: str = "en") -> None:
    """Opens a class's page from its card on Insights, known by its time and its batch."""
    said = p.words(lang)
    p.tab(said["tab_insights"])
    p.scroll_to_top()
    time_of_day, half, name = class_card(session, lang)
    for _ in range(8):
        p.settle()
        shown = [n for n, _ in p.nodes() if p.label(n)]
        for at, half_, batch in zip(shown, shown[1:], shown[2:]):
            if p.label(at) == time_of_day and p.label(batch) == name and (lang != "en" or p.label(half_) == half):
                p.tap_xy(*p.center(batch))
                p.find(said["class_follows"], exact=True)
                return
        p.scroll_down()
    raise TimeoutError(f"no card of {name} at {time_of_day} {half} on Insights")


def open_review(session: int, token: str) -> None:
    """Opens how a class went, from the list that opens from Insights."""
    starts = next(s["starts_at"] for s in p.call("GET", "/teacher/insights?lang=en", token)["sessions"] if s["id"] == session)
    p.tab("Insights")
    p.tap_scrolling("How classes went", exact=True)
    p.tap_scrolling(f"{day_word(starts)} · {clock(starts)}", exact=True)
    p.find("said how it went")


def open_sequence() -> None:
    """Opens the sequence of the next class from the student's Today tab."""
    p.tab("Today")
    p.tap_scrolling(" sequence")  # "Today's sequence", "Next class's sequence"
    p.find("tap one to see it")


def choose_solo(pose: str, search: str) -> None:
    """From the Practice tab, a practice on one's own of one pose, searched for, up to its page."""
    p.scroll_to_top()
    p.tap("Practise on your own")
    p.type_into("Search by name", search)
    p.hide_keyboard()
    p.tap(pose, exact=True)
    p.tap("Start (1)", exact=True)


def retype(box: str, value: str, exact: bool = False) -> None:
    """Empties the filled text box showing `box` (its words, or its label) and types `value` into it. The tap leaves the
    cursor where it landed, so the words are deleted on both sides of it."""
    p.tap(box, exact=exact)
    time.sleep(0.5)
    p.adb("shell", "input", "keyevent", *["KEYCODE_DEL"] * 64, *["KEYCODE_FORWARD_DEL"] * 64)
    if value:
        p.type_text(value)


def turn(landscape: bool) -> None:
    """Turns the phone, auto-rotate off: to landscape, or upright again. The app's screen is made anew each way."""
    p.adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    p.adb("shell", "settings", "put", "system", "user_rotation", "1" if landscape else "0")
    time.sleep(3)


def fill_intake(age: str, height: str, weight: str, food: str, pain: list[str], pain_note: str,
                poses: list[tuple[str, str]]) -> None:
    """The answers about oneself, down to the button that sends them: the pain areas, and how each pose in `poses` went.
    Each is the student's to give or not: one given here as empty is left unanswered."""
    for box, answer in (("Age", age), ("Height (cm)", height), ("Weight (kg)", weight)):
        if answer:
            p.type_into(box, answer)
    p.hide_keyboard()
    if food:
        p.tap_scrolling(food, exact=True)
    for area in pain:
        p.tap_scrolling(area, exact=True)
    if pain_note:
        p.find_scrolling("What hurts, and when")
        p.type_into("What hurts, and when", pain_note)
        p.hide_keyboard()
    for pose, reaction in poses:
        p.tap_under(pose, reaction)
    p.find_scrolling(f"Send to {T}", exact=True)


def today_tab(run: Run, who: str) -> None:
    """A placed student's Today tab, all of it: the next class with a link to join, its sequence, the week ahead, nothing
    missing or failed, and with no group link set, no button for a class group."""
    page = labels(whole_page=True)
    run.check("her next class, with its Meet link to join", "Join class")
    run.verdict(f"with no group link set, {who}'s Today tab has no button for a class group, nor any word of WhatsApp",
                "Class group" not in page and not any("WhatsApp" in text for text in page), "a button or WhatsApp shows")
    wanted = ["Next class", "Join class", "Your next 7 days", "Calendar", "Reminder"]
    wrong = ["Something went wrong.", "This could not be loaded.", "The class link will appear here.", "Loading…"]
    missing = [w for w in wanted if w not in page] + [w for w in wrong if any(w in text for text in page)]
    run.verdict("and nothing on it is broken or empty: the next class to join, the week ahead, the calendar and the reminder, no error",
                not missing, f"missing or wrong: {missing}")
    sequence = [text for text in page if re.fullmatch(r"(Today's|Next class's) sequence", text)]
    run.verdict("with the class's sequence one tap away", len(sequence) == 1, str(page))


def joins(run: Run, what: str) -> None:
    """Taps Join class (skipping the mood, if the check-in is open), checks that a Meet link opened, and comes back."""
    p.scroll_to_top()
    p.clear_log()
    p.tap("Join class")
    with contextlib.suppress(TimeoutError):
        p.tap("Skip", exact=True, timeout=4)
    time.sleep(3)
    run.verdict(what, any(link.startswith("https://meet.google.com/") for link in p.opened()), str(p.opened()))
    come_back()
    p.adb("shell", "am", "force-stop", "com.android.chrome")


def shoot_down(run: Run, name: str) -> None:
    """Screenshots of the page from its top, a screenful at a time, until its end: name_1, name_2…"""
    p.scroll_to_top()
    seen: list[str] = []
    for n in range(1, 7):
        run.shot(f"{name}_{n}")
        texts = labels()
        if all(text in seen for text in texts):
            break
        seen += texts
        p.scroll_down()
    p.scroll_to_top()


# ---- reading the screen and the server ----

def labels(whole_page: bool = False) -> list[str]:
    """The words on screen, top to bottom; with `whole_page`, all of the page's, scrolling through it once from its top."""
    if not whole_page:
        return [p.label(n) for n, _ in p.nodes() if p.label(n)]
    p.scroll_to_top()
    seen: list[str] = []
    for _ in range(12):
        new = [text for text in labels() if text not in seen]
        if not new:
            break
        seen += new
        p.scroll_down()
    p.scroll_to_top()
    return seen


def teacher_home(token: str) -> dict:
    """The day, the batches and the settings, as the server gives them to the teacher."""
    return p.call("GET", "/teacher/home?lang=en", token)


def new_batch(token: str) -> dict:
    """The batch the teacher made, as the server has it; empty once it is deleted."""
    return next((b for b in teacher_home(token)["batches"] if b["name"] == NEW_BATCH), {})


def said_of(run: Run, student_id: int, session: int, tab_name: str, phase: str | None = None) -> list[dict]:
    """What the Sheet has of a student and a class: the rows of `checkins` (of one `phase`, if given) or `practice`."""
    return [r for r in sheet_rows(run.sheet, tab_name)
            if (r["user_id"], r["session_id"]) == (student_id, session) and phase in (None, r.get("phase"))]


def directory() -> dict[str, list[str]]:
    """The list of the Students tab as it reads: each student's name, and what their row says."""
    rows: dict[str, list[str]] = {}
    for text in labels():
        if text.endswith("(test)"):
            rows[text] = []
        elif rows:
            rows[list(rows)[-1]].append(text)
    return rows


def chosen(anchor: str, words: str) -> bool:
    """Whether the choice `words` (an answer, a toggle), the first below `anchor`, is on."""
    there = p.bounds(p.under(anchor, lambda n: p.label(n) == words, words))
    root = ET.fromstring(p.hierarchy())
    return p.is_on(next(n for n in root.iter() if p.label(n) == words and p.bounds(n) == there), root)


def close(one: tuple[int, int, int], other: tuple[int, int, int]) -> bool:
    """Whether two colours are the same but for what a JPEG or a video changes."""
    return all(abs(a - b) <= 30 for a, b in zip(one, other))


def shows(colour: tuple[int, int, int]) -> bool:
    """Whether a colour that nothing in the app has is on the screen, over an area at least as large as a small photo."""
    taken = subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, capture_output=True).stdout
    small = Image.open(io.BytesIO(taken)).convert("RGB").resize((270, 600))
    return sum(close(pixel, colour) for pixel in small.getdata()) > 300


def wait_for(found: Callable[[], list], seconds: float = 20) -> list:
    """What `found` gives, once it gives something, trying again for up to `seconds`; else what it gave last."""
    end = time.time() + seconds
    while True:
        got = found()
        if got or time.time() > end:
            return got
        time.sleep(1)


def edit_sheet(sheet: Path, tab_name: str, where: dict, values: dict) -> None:
    """Changes the rows of a tab of the dev backend's Sheet that hold `where`, as its owner would by hand. Only while
    the backend is stopped: it keeps the Sheet in memory, and saves all of it after each change."""
    saved = json.loads(sheet.read_text(encoding="utf-8"))
    data = next(s for s in saved["sheets"] if s["name"] == tab_name)["data"]
    head = data[0]
    for row in data[1:]:
        if all(row[head.index(key)] == value for key, value in where.items()):
            row.extend([""] * (len(head) - len(row)))
            for key, value in values.items():
                row[head.index(key)] = value
    sheet.write_text(json.dumps(saved), encoding="utf-8")


def sheet_rows(sheet: Path, tab_name: str) -> list[dict]:
    """A tab of the dev backend's Sheet, as it is saved: one dict per row, by the header."""
    data = next(s for s in json.loads(sheet.read_text(encoding="utf-8"))["sheets"] if s["name"] == tab_name)["data"]
    return [dict(zip(data[0], row)) for row in data[1:] if any(cell != "" for cell in row)]


def batch_name(batch: str) -> str:
    """A batch's name on screen, in English: "Batch 1"."""
    return BATCHES[batch]["name"]["en"]


def batch_times(batch: str, zone: tzinfo = IST) -> list[str]:
    """When a batch meets, in the app's words on a phone in `zone`, as batchTimeParts in the app's Components.kt puts
    them: the day and time there of the next class of each of its days, from now on, the days that share a time named
    together ("Mon, Tue, Wed, Thu, Fri, Sat, Sun 7:00 AM"; "Mon 5:30 PM; Wed, Fri 6:30 PM" in a week the clocks change
    there); and, on a phone outside India, a second line, the same in India with "IST" after it. The days and the time
    are those schedule() gave the batch in the Sheet: every day, at TIMES[batch]."""
    hour, minute = map(int, TIMES[batch].split(":"))
    now = datetime.now(IST)
    starts = []
    for day in WEEK:  # in the batch's own order of days
        ahead = (WEEK.index(day) - now.weekday()) % 7
        at = datetime.combine(now.date() + timedelta(days=ahead), datetime.min.time(), IST) + timedelta(hours=hour, minutes=minute)
        starts.append(at if at > now else at + timedelta(days=7))

    def words(where: tzinfo) -> str:
        days_at: dict[str, list[str]] = {}
        for at in starts:
            there = at.astimezone(where)
            days_at.setdefault(clock_at(there), []).append(f"{there:%a}")
        return "; ".join(f"{', '.join(days)} {o_clock}" for o_clock, days in days_at.items())

    abroad = any(at.astimezone(zone).utcoffset() != at.utcoffset() for at in starts)
    return [words(zone)] + ([f"{words(IST)} IST"] if abroad else [])


def student(token: str, name: str) -> dict:
    """A student as the server gives them to the teacher's Students tab: their status, batch, the batch they asked for,
    tag, and their answers about themselves."""
    return next(u for u in p.call("GET", "/teacher/students", token)["students"] if u["name"] == name)


def days_and_time(days: list[datetime], at: str) -> str:
    """A batch's days and time as the app puts them in India: "Mon, Wed 6:30 PM"."""
    return f"{', '.join(f'{day:%a}' for day in days)} {at}"


def first_days() -> list[datetime]:
    """The days the teacher gives the batch they make: tomorrow's and the one two days after it, so that no class of it is
    near; in the week's order, as the app has them."""
    now = datetime.now(IST)
    return in_order([now + timedelta(days=1), now + timedelta(days=3)])


def in_order(days: list[datetime]) -> list[datetime]:
    return sorted(days, key=lambda day: day.weekday())


def keys(days: list[datetime]) -> list[str]:
    """Days as the server has them: ["mon", "wed"]."""
    return [WEEK[day.weekday()] for day in days]


def add_to_calendar() -> bool:
    """Taps "Add to my calendar" on its sheet, and answers what may come before the classes are in: Android's question,
    on a phone where the app was not allowed its calendar beforehand, and which calendar, on a phone with several. Gives
    whether the app then says that they are in, which it does for a few seconds."""
    p.tap("Add to my calendar", exact=True)
    end = time.time() + 20
    while time.time() < end:
        here = labels()
        if "Your classes are in your calendar" in here:
            return True
        if "Allow" in here:
            p.tap("Allow", exact=True)
        elif "Which calendar?" in here:
            p.tap_xy(*p.center(p.under("Which calendar?", lambda n: n.get("clickable") == "true", "a calendar to choose")))
    return False


def reminder_alarms() -> list[str]:
    """The alarms the phone holds for the app's reminder before class, as `dumpsys alarm` lists one still to come, on a
    line of its own: "tag=*walarm*:com.sattchittanand.yoga.CLASS_REMINDER". Android's source lists one taken away as
    well, in its history of removals, but inside a line ("[tag=… reason=…"), which is why the whole line is matched."""
    return re.findall(rf"^\s*tag=\*w?alarm\*:{re.escape(REMINDER)}\s*$", p.adb("shell", "dumpsys", "alarm"), re.MULTILINE)


def ago(**back: float) -> dict:
    """A moment so long ago (days=7), as a cell of the dev backend's Sheet holds it."""
    return {"$date": round((time.time() - timedelta(**back).total_seconds()) * 1000)}


def moment_words(stamp: str) -> str:
    """A moment as the app shows it in India: "6:13 AM" today, or with its day, "Fri 21 Nov 6:13 AM"."""
    return clock(stamp) if day_word(stamp) == "Today" else f"{day_word(stamp)} {clock(stamp)}"


def day_word(stamp: str) -> str:
    """A moment's day as a card shows it, in India: "Today", "Tomorrow" or "Fri 21 Nov"."""
    days = (moment(stamp).date() - datetime.now(IST).date()).days
    return {0: "Today", 1: "Tomorrow"}.get(days, f"{moment(stamp):%a} {moment(stamp).day} {moment(stamp):%b}")


def moment(stamp: str) -> datetime:
    """A moment as the server gives it ("2026-11-20T12:00:00Z"), in India time."""
    return datetime.fromisoformat(stamp.replace("Z", "+00:00")).astimezone(IST)


def iso(at: datetime) -> str:
    """A moment as the server gives it: "2026-11-20T12:00:00Z"."""
    return at.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def clock(stamp: str) -> str:
    """A moment as the app shows the time of day, in India: "6:13 AM"."""
    return clock_at(moment(stamp))


def clock_at(at: datetime) -> str:
    """A time of day as the app shows it: "6:13 AM"."""
    return f"{at.hour % 12 or 12}:{at.minute:02d} {'AM' if at.hour < 12 else 'PM'}"


def api_login(number: str, password: str = PASSWORD) -> str:
    """A token of the test person with this number, from the dev backend: to read what the server gives them."""
    return p.call("POST", "/auth/login", body={"phone": number, "password": password})["token"]


def opened_again(run: Run, name: str) -> None:
    """Part 24: the teacher has a student's page open and goes back to the list; the student marks pain in a pose of her own
    practice; the teacher opens her page again and finds it there, with nothing read anew by hand. `name` is the student
    signed in on the students' phone."""
    pose = "Vrikshasana"

    def row() -> list[str]:
        """What the teacher's list of her poses says of this one, up to the next pose."""
        open_student(name)
        p.find_scrolling("How each pose went", exact=True)
        p.tap("All", exact=True)
        time.sleep(3)
        try:
            p.find_scrolling(pose, exact=True)
        except TimeoutError:
            return []
        texts = labels()
        return texts[texts.index(pose) + 1:][:3]

    def hurts(said: list[str]) -> bool:
        return any(text.startswith(f"{STRAIN}:") for text in said)

    on(TEACHER)
    before = row()
    run.verdict("the teacher opens her page: no pain marked in that pose", bool(before) and not hurts(before), str(before))
    p.tab("Students")
    on(STUDENT)
    p.tab("Practice")
    choose_solo(pose, "tree")
    p.tap(STRAIN, exact=True)
    p.tap("Finish", exact=True)
    run.check("she marks pain in it, practising on her own", "Saved to your practice")
    on(TEACHER)
    after = row()
    run.verdict("the teacher opens her page again, and the pain is there", hurts(after), f"{before}, then {after}")
    run.shot("47_teacher_opened_again")
    p.tab("Students")


# ---- the recording and the report ----

class SideBySide:
    """Both screens recorded at once in parts that start together (screenrecord stops by itself after 3 minutes), each
    pulled into `out` as it ends, until stop(); save() sets them side by side, the teacher on the left, into one video."""

    PART_S = 170

    def __init__(self, out: Path) -> None:
        self.out = out
        out.mkdir(parents=True, exist_ok=True)
        self.parts = 0
        self.stopping = threading.Event()
        self.thread = threading.Thread(target=self.record, daemon=True)
        self.thread.start()

    def start(self, part: int) -> list[subprocess.Popen]:
        return [subprocess.Popen(["adb", "-s", serial, "shell", "screenrecord", "--bit-rate", "4000000", "--time-limit",
                                  str(self.PART_S), f"/sdcard/part{part}.mp4"]) for serial in PHONES]

    def record(self) -> None:
        recording = self.start(0)
        while True:
            while any(r.poll() is None for r in recording) and not self.stopping.wait(0.5):
                pass
            stopped = self.stopping.is_set()
            if stopped:
                for serial in PHONES:
                    subprocess.run(["adb", "-s", serial, "shell", "pkill", "-INT", "screenrecord"], capture_output=True)
                for r in recording:
                    r.wait(timeout=20)
                time.sleep(1.5)
            else:
                following = self.start(self.parts + 1)  # first, so the next part follows on with no gap
            for serial, who in zip(PHONES, ("teacher", "student")):
                remote = f"/sdcard/part{self.parts}.mp4"
                subprocess.run(["adb", "-s", serial, "pull", remote, str(self.out / f"part{self.parts}_{who}.mp4")], capture_output=True)
                subprocess.run(["adb", "-s", serial, "shell", "rm", remote], capture_output=True)
            self.parts += 1
            if stopped:
                return
            recording = following

    def stop(self) -> None:
        self.stopping.set()
        self.thread.join()

    def save(self, name: str) -> None:
        joined = []
        fit = "scale=540:1200:force_original_aspect_ratio=decrease,pad=540:1200:(ow-iw)/2:(oh-ih)/2:color=black"
        for part in range(self.parts):
            teacher, student = (self.out / f"part{part}_{who}.mp4" for who in ("teacher", "student"))
            if not (teacher.exists() and student.exists()):
                continue
            joined.append(self.out / f"part{part}.mp4")
            # A part begun with the phone turned is landscape: each is fitted into the same frame. A recording ends with
            # the last change on its screen, which then stays beside the other's.
            subprocess.run(
                ["ffmpeg", "-y", "-loglevel", "error", "-i", str(teacher), "-i", str(student), "-filter_complex",
                 f"[0:v]{fit}[a];[1:v]{fit}[b];[a][b]hstack=inputs=2,fps=24[v]",
                 "-map", "[v]", "-c:v", "libx264", "-crf", "30", "-preset", "slow", "-an", str(joined[-1])],
                check=True,
            )
        listing = self.out / "parts.txt"
        listing.write_text("".join(f"file '{part.name}'\n" for part in joined))
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", str(listing), "-c", "copy",
                        "-movflags", "+faststart", str(self.out / name)], check=True)
        for leftover in [listing, *joined, *self.out.glob("part*_*.mp4")]:
            leftover.unlink()


def summary(version: str, runs: list[Run], started: datetime) -> str:
    lines = [
        f"# Two-phone test: {version}", "",
        f"- **Server:** the dev backend at {SERVER} (the laptop as the emulators see it), on an empty Sheet for each build",
        f"- **Phones:** {TEACHER} (teacher), {STUDENT} (students), Android 16 emulators with 2 GB and no WhatsApp, so each "
        "share button opens Android's share sheet. On both the app is allowed notifications and the calendar beforehand "
        "(pm grant), and the students' phone has a local calendar for \"Add to my calendar\" to write to",
        f"- **Started:** {started:%Y-%m-%d %H:%M} India time. Any hour will do: each batch (Batch 1, 2, 3) meets every day "
        "from two and a half hours after the start, and the classes the steps need are made relative to now",
        f"- **Who is where:** Meera asks for {batch_name(ASHA_BATCH)}, then for {batch_name(NO_LINK)}, and is placed in "
        f"{batch_name(MEERA_BATCH)}, with the tag {TAGS[MEERA_TAG]}; Asha asks for {batch_name(ASHA_BATCH)} and gets it, with "
        f"the tag {TAGS[ASHA_TAG]}; {batch_name(NO_LINK)} has no everyday link, and Meera is moved there later; Kavya asks for "
        f"{batch_name(MEERA_BATCH)}, then for {NEW_BATCH}, the batch the teacher makes, and both are in it until it is deleted",
        "- **Days after a class:** the class is moved back in the Sheet, as the run does not wait for them",
        "- **Not tested:** Sadhana's answers, as Gemma needs a phone with 6 GB (scripts/eval_phone.py). The Hindi pass is "
        "screenshots only (41_hindi_*, 42_hindi_*, and some screens' *_hi and *_mr), read by eye", "",
    ]
    for run in runs:
        passed = sum(ok for _, ok, _ in run.results)
        lines += [f"## {BUILDS[run.build]}: {passed}/{len(run.results)} passed", ""]
        lines += [f"- {'✅' if ok else '❌'} {what}" + ("" if ok else f" ({detail})") for what, ok, detail in run.results]
        lines.append("")
    lines.append(f"Test people only (98000001xx). The screenshots, with the screen and UI dump of each failed check "
                 f"(fail_<n>.png and .xml), and the recording are kept locally in .local/visualization/"
                 f"{viz.folder(version).name}/ (screens/{version}/ and tours/).")
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    main()
