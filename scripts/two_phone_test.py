"""Two phones, one server and no WhatsApp on either: a teacher on emulator-5554 and students on emulator-5556, through
the whole loop of v1.1, where a batch is its days and time (Batch 1, 2, 3) and a student's sequence follows the tag the
teacher gives her. The teacher signs up and sets each batch's everyday Meet link; one that is no link is refused beside
its field while the others save. Two students sign up with the group code, each naming the batch she would like (Create
account stays off until she does), and wait on the Today tab, whose card names the batch asked for and lets her ask for
another; from that card each tells the teacher about herself, one with pain. The teacher sees their answers, the tag
they point to and the batch each asked for, gives each a tag (changing one), and places one in the batch she asked for
and the other in another. A placed student sees her batch with its days and time, the sequence of her tag, and the tag
on her Me tab; she puts her classes in the phone's calendar (one weekly entry, fixed to India's time zone) and takes
them out again, and the reminder she chooses sets the phone's alarm. A class group link (not WhatsApp's) shows the
students a button for it, and clearing it takes the button away. The owner moves a batch's time in the Sheet, and its
coming class moves with it, keeping its own link; the teacher chooses one sequence for that class, in which a dose typed
as 2.5 shows as written, and gives the class back to each student's tag. Meera, who did not check in, is asked whether
she was in class (and never about one held before she was placed) and says how it went. The teacher shares a class, its
Meet link pasted as a browser gives it, through Android's share sheet; Asha checks in with a mood, which opens the
class, and after it says how each item of her tag's sequence went, with a strain on one, all of it kept when the phone
turns. The teacher reads the classes on Insights and in their reviews, each naming the sequence followed, strain first,
and writes to Asha about that asana, which she reads in its history. She practises on her own with the stopwatch, finds
the class, the practice and the strain on that day of her month, and shares a health note. The teacher changes a class
while it runs, taking out a pose she has flagged for strain and adding others: she refreshes, her answers stay with
their poses, and the strain leads his review. Remove and a new group code ask first; the teacher moves Meera to another
batch with a note, kept in the review history, her sequence staying her tag's, and gives her a new password, which she
changes on the Me tab; in a batch with no link yet she checks in from the faces on the card while the server is out of
reach, and it lands once it is back. A new group code turns the old one away from a third sign-up, which goes through
though its answer is lost on the way; she answers only part of what is asked, kept when the phone turns, and the
teacher sees just that. Both sign out and in again, their data still there, Asha after a login the server answers with
an error page, then through slow answers that show "Signing in…" and never "Couldn't reach the studio"; her Today tab
is read in California, her batch's days and time there with India's beside them; and both Today tabs are shot in Hindi.
Last, the teacher gives a class of the day a time of its own from the app, starting now and ten minutes long: Asha sees
it at once, checks in while the server is out of reach (her card saying it is not sent yet until it lands) and says how
it went as it starts; and a practice of hers the server refuses waits on the Practice tab with the reason, to open
again and send.

The run needs no hour of its own: before any class is made, every batch is given a class every day from two and a half
hours ahead (schedule()), and the classes the steps need are made relative to now.

Each step saves a screenshot (.local/visualization/viz_v0.9/screens/<version>/), and a check that fails saves the
screen and its UI dump beside them (fail_<n>.png and .xml). The debug build's run is recorded from both screens into
one side-by-side video (viz_v0.9/tours/two_phones_<version>.mp4). With --release, the same loop runs again on a
release build (shrunk by R8) pointed at the dev backend, its screenshots named release_*; with --release-only, on that
build alone. The pass/fail list goes to docs/evals/two_phones_<version>.md.

Needs: both emulators running (scripts/run_emulator.sh, then SCA_AVD=sca_phone_2 SCA_PORT=5556 ...), the debug APK
built, and nothing else on the dev backend's port: 8000, or the one PORT names when that is taken, the APK then built
with -PscaServer=http://10.0.2.2:<PORT>. Each build's run starts the dev backend on an empty Sheet
(data/two_phones_<build>.json) whose teacher signs up with `teacher_code`, and stops and starts it on the way, and brings
it a network's troubles (a lost answer, an error page, slow answers) through its /dev/trouble. On both phones the app is
allowed notifications and the calendar, so Android's own questions never cover a screen, and the students' phone gets a
local calendar when it has none (an emulator has none until a Google account signs in). Uses test people only
(98000001xx).

Usage:
  python3 scripts/two_phone_test.py v1.1-two-phones PILOT1
  python3 scripts/two_phone_test.py v1.1-two-phones PILOT1 --release android/app/build/outputs/apk/release/app-release.apk
  python3 scripts/two_phone_test.py v1.1-two-phones PILOT1 --release-only --release <the same APK>
  PORT=8001 python3 scripts/two_phone_test.py v1.1-two-phones PILOT1    (port 8000 taken; the APK built for 10.0.2.2:8001)
The release APK for the emulator: in android/, ./gradlew assembleRelease -PscaServer=http://10.0.2.2:<PORT>
-Pabi=x86_64 -Psigning=<the properties file of any key, as scripts/build_app.sh writes one>.
"""

import argparse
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
# The studio's sequences by key, each the name of a tag: Beginner, Intermediate, Advanced, Pain management.
TAGS = {c["key"]: c["name"]["en"] for c in json.loads((ROOT / "content" / "curriculum.json").read_text(encoding="utf-8"))["curricula"]}
TIMES = {key: b["time"] for key, b in BATCHES.items()}  # each batch's time in the Sheet, as schedule() sets it
EVERY_DAY = "mon, tue, wed, thu, fri, sat, sun"
WEEK = EVERY_DAY.split(", ")  # the days every batch meets on, as schedule() sets them: Monday first, as Python counts them
# Who ends up where. Meera asks for Batch 2, then for Batch 3, and is placed in Batch 1; Asha asks for Batch 2 and gets
# it; Batch 3 is the one with no everyday link, where Meera is moved later. Kavya asks for Batch 1 and is left waiting.
MEERA_BATCH, ASHA_BATCH, NO_LINK = "batch_1", "batch_2", "batch_3"
MEERA_TAG, ASHA_TAG = "beginner", "pain_management"  # the tag the teacher gives each: its sequence is the one she sees
LINKS = {MEERA_BATCH: "meet.google.com/bat-chno-one", ASHA_BATCH: "meet.google.com/bat-chno-two"}  # everyday links; Batch 3 gets none
NOT_A_LINK = "ask me for the link"  # typed into Batch 3's box, and refused
PASTED_LINK = "https://meet.google.com/ABC-defg-hij?authuser=0"  # the shared class's own, as a browser gives it
CLASS_LINK = "https://meet.google.com/abc-defg-hij"  # and as it is kept
MOVED_LINK = "meet.google.com/mov-edcl-ass"  # the own link of the class whose batch's time moves
GROUP_BOX = "Class group link (optional)"
GROUP_LINK = "https://t.me/sca_yoga_test"
REFUSED_LINK = "Please paste a video call link"
FEEDBACK = "Keep the hips low today; lift only as far as the back allows."
STRAIN_NOTE = "Lower back pinched lifting the hips"
NOTE = "Right knee clicks when I kneel"
MOVE_NOTE = "Evenings suit her better from this week"
CONSENT = f"These answers go to {T}. Each one is optional"  # the first line of the answers about oneself
THANKS = f"Thank you. {T} can see your answers now."  # and what the app says once they are sent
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
    runs = []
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
            video = SideBySide(viz.tours(args.version)) if build == "debug" else None
            try:
                loop(run, backend, args.teacher_code, debug=build == "debug")
            finally:
                if video:
                    video.save(f"two_phones_{short}.mp4")
    report = ROOT / "docs" / "evals" / f"two_phones_{short}.md"
    report.write_text(summary(args.version, runs, started), encoding="utf-8", newline="\n")
    viz.keep_screens(args.version, carry=lambda name: "fail_" not in name)  # a failure's screen belongs to its own run
    for run in runs:
        print(f"{run.build}: {sum(ok for _, ok, _ in run.results)}/{len(run.results)} passed")
    print(report)


def loop(run: Run, backend: p.DevBackend, teacher_code: str, debug: bool) -> None:
    moved = None  # the class whose batch's time moves, once it has its own link
    for serial, whose in ((TEACHER, "the teacher's"), (STUDENT, "the students'")):
        on(serial)
        whatsapp = [line for line in p.adb("shell", "pm", "list", "packages").split() if "whatsapp" in line.lower()]
        run.verdict(f"no WhatsApp on {whose} phone (pm list packages)", not whatsapp, ", ".join(whatsapp))

    # 1. The teacher signs up and sees the day's classes, a card for each batch's class; none has a sequence of its
    #    own yet, so in each every student follows her tag's.
    with run.part("the teacher signs up"):
        on(TEACHER)
        if debug:  # a release build has no server box
            run.check("teacher phone shows the server address before sign-in", SERVER)
        run.shot("01_teacher_welcome")
        sign_up("Teacher (test)", TEACHER_PHONE, teacher_code, teacher=True)
        run.check("teacher signed up", "Your classes")
        token = api_login(TEACHER_PHONE)
        home = p.call("GET", "/teacher/home?lang=en", token)
        code = home["settings"]["group_code"]
        day = [s["batch"]["name"] for s in home["sessions"]]
        cards = class_cards()
        run.verdict(f"the Today tab has a card for each of the day's classes, one per batch ({len(day)} at "
                    f"{datetime.now(IST):%H:%M} India time: {', '.join(day)})", cards == day and len(set(day)) == len(day),
                    f"cards {cards}, the day's classes {day}")
        run.shot("02_teacher_today")
        own = [s.get("own_curriculum") for s in home["sessions"]]
        run.verdict("no class has a sequence of its own: in each, every student follows her tag's", not any(own), str(own))
        run.check("the open class's card says so, 'Each student's tag' first among the sequences to choose", "Each student's tag",
                  scroll=True)
        run.check("and names what a student with no tag sees, the first sequence",
                  f"A student with no tag sees {TAGS[home['sessions'][0]['curriculum']]}.", scroll=True)

    # 2. Each batch's everyday Meet link: one box holds no link and is refused beside it, and the others save.
    with run.part("the teacher sets each batch's everyday Meet link"):
        p.scroll_to_top()
        for key, link in (*LINKS.items(), (NO_LINK, NOT_A_LINK)):
            p.find_scrolling(link_box(key))  # v1.1: unverified until run (the box's label, as link_box() builds it)
            p.type_into(link_box(key), link)
        p.hide_keyboard()
        p.tap_under(GROUP_BOX, "Save")
        time.sleep(2)
        p.scroll_to_top()
        p.find_scrolling(GROUP_BOX)  # the box below Batch 3's: both in view, and what is between
        run.verdict("what is no link is refused, its reason beside its own box",
                    between(link_box(NO_LINK), REFUSED_LINK, GROUP_BOX), f"'{REFUSED_LINK}' not under {batch_name(NO_LINK)}")
        run.shot("03_teacher_links")
        home = p.call("GET", "/teacher/home?lang=en", token)
        saved = {b["key"]: b["meet_link"] for b in home["batches"]}
        run.verdict("and the other batches' links are saved", saved == {**{k: "https://" + v for k, v in LINKS.items()}, NO_LINK: None},
                    str(saved))
        run.verdict("no class group link is set", home["settings"]["group_link"] is None, str(home["settings"]))
        retype(NOT_A_LINK, "")  # Batch 3 stays without a link
        p.hide_keyboard()
        run.check("the day's classes use their batch's everyday link", "Using the batch's everyday link", scroll=True)

    # 3. Asha signs up with the group code and the batch she would like, and waits on the Today tab: nothing more is
    #    asked of her. From the waiting card she tells the teacher about herself, with pain in the knee.
    with run.part("Asha signs up, asking for a batch, and answers about herself"):
        on(STUDENT)
        sign_up_form()
        run.check("sign-up asks for a phone number, with a hint for one from outside India", "Outside India? Start with +")
        run.shot("04_student_signup")
        type_sign_up("Asha (test)", ASHA, code)
        form_end()  # v1.1: unverified until run (that the end of the form shows the heading, all three batches and the button at once)
        run.check("sign-up asks which batch she would like", "PREFERRED BATCH")
        rows = labels()
        missing = [batch_name(key) for key in BATCHES if batch_name(key) not in rows or batch_times(key)[0] not in rows]
        run.verdict("each batch by its name, with the days and time it meets on this phone's clock", not missing,  # v1.1: unverified until run
                    f"not as expected: {missing}, of {rows}")
        run.verdict("until she chooses one, Create account is off", create_account_button().get("enabled") == "false",  # v1.1: unverified until run
                    "the button is on with no batch chosen")
        choose_batch(batch_name(ASHA_BATCH))
        run.verdict("and on once she has", create_account_button().get("enabled") == "true", "the button stays off")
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
        tab("Me")
        run.check("her Me tab says the teacher has not given her a tag yet", f"{T} has not given you a tag yet.", scroll=True)
        log_out("Me")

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
        come_back()
        run.verdict("back in the app, having last typed in a link's box, he finds no keyboard over the tabs", not p.keyboard_open(), "the keyboard is open")
        run.check("the teacher's Today tab counts the two waiting to be placed", "2 students waiting to be placed in a batch")
        tab("Students")
        time.sleep(2)
        run.check("teacher sees Meera's answers", "29 yrs · 155 cm · 50 kg · Eggetarian", scroll=True)
        run.check("and the tag they point to: Beginner, for no pain and two easy poses", "Suggested tag: Beginner", scroll=True)
        run.check("and the batch she asked for last", f"Asked for: {batch_name(NO_LINK)}", scroll=True)
        run.shot("07_teacher_students")
        run.check("teacher sees Asha's answers, with her pain", "Pain: Knee", scroll=True)
        run.check("the tag they point to: Pain management", "Suggested tag: Pain management", scroll=True)
        run.check("and the batch she asked for", f"Asked for: {batch_name(ASHA_BATCH)}", scroll=True)
        run.shot("08_teacher_students_pain")
        page = labels(whole_page=True)
        level = [text for text in page if text.startswith("Suggested: ")]
        run.verdict("both wait with no tag, and the answers point to a tag, no longer to a batch", "Waiting" in page and "No tag" in page
                    and not level, f"{level}, of {page}")
        p.tap_under("Meera (test)", "Give a tag")
        run.check("Give a tag offers the studio's sequences by name", TAGS[ASHA_TAG], exact=True)
        run.shot("08b_teacher_gives_tag")
        p.tap_under("Meera (test)", TAGS["intermediate"])  # v1.1: unverified until run (a chip, and below a batch's row, tapped by its words under her name)
        tag = wait_for(lambda: [u["tag"] for u in [student(token, "Meera (test)")] if u["tag"]])
        run.verdict("one tap gives Meera a tag", tag == ["intermediate"], str(tag))
        run.check("her card shows it, with since when", "since today", exact=True)
        p.tap_under("Meera (test)", "Change tag")
        p.tap_under("Meera (test)", TAGS[MEERA_TAG])
        tag = wait_for(lambda: [u["tag"] for u in [student(token, "Meera (test)")] if u["tag"] != "intermediate"])
        run.verdict("and Change tag gives her another: Beginner, the one her answers point to", tag == [MEERA_TAG], str(tag))
        p.find("Change tag")  # saved, and the card as it was
        p.scroll_to_top()
        p.tap_under("Meera (test)", batch_name(MEERA_BATCH))  # the batch she asked for is chosen already: another instead
        run.shot("09a_teacher_places_elsewhere")
        p.tap_under("Meera (test)", f"Approve into {batch_name(MEERA_BATCH)}")
        time.sleep(2)
        p.scroll_to_top()
        p.tap_under("Asha (test)", f"Approve into {batch_name(ASHA_BATCH)}")  # the batch she asked for, chosen already
        time.sleep(2)
        p.scroll_to_top()
        p.tap_under("Asha (test)", "Give a tag")  # a tag is the teacher's to give at any time, placed or not
        p.tap_under("Asha (test)", TAGS[ASHA_TAG])
        time.sleep(2)
        placed = {u["name"]: (u["status"], u["batch"], u["preferred_batch"]) for u in p.call("GET", "/teacher/students", token)["students"]}
        run.verdict("teacher places Meera in a batch other than the one she asked for, and Asha in hers; what each asked for is "
                    "answered, and kept no longer", placed == {"Meera (test)": ("approved", MEERA_BATCH, None),
                                                              "Asha (test)": ("approved", ASHA_BATCH, None)}, str(placed))
        tags = {u["name"]: u["tag"] for u in p.call("GET", "/teacher/students", token)["students"]}
        run.verdict("and each has the tag the teacher gave her", tags == {"Meera (test)": MEERA_TAG, "Asha (test)": ASHA_TAG}, str(tags))
        run.check("a placed student's card shows her batch", f"{batch_name(MEERA_BATCH)} · since", scroll=True)
        p.scroll_to_top()
        run.shot("09_teacher_placed")

    # 6. Meera's Today tab: the batch with its days and time, the next class and its link, the sequence of her tag;
    #    with no group link, no button for one. Her tag is on the Me tab.
    with run.part("Meera's Today tab"):
        on(STUDENT)
        come_back()
        run.check_gone("the placed student leaves the waiting card, after returning to the app", "Waiting for")
        run.check("the placed student sees her batch, the one the teacher chose", f"Your batch: {batch_name(MEERA_BATCH)}")
        run.check("with the days and time it meets, on this phone's clock", batch_times(MEERA_BATCH)[0], exact=True)  # v1.1: unverified until run
        today_tab(run, "Meera")
        run.shot("10_student_today")
        joins(run, "Join class opens the class's Meet link, in the browser as there is no Meet app")
        mine = p.call("GET", "/home?lang=en", api_login(MEERA))
        nxt, after, since = mine["sessions"][0], mine["after_class"], mine["user"]["batch_since"]
        run.verdict("her next class carries her batch's everyday link", (nxt["batch"]["key"], nxt["meet_link"]) == (
            MEERA_BATCH, "https://" + LINKS[MEERA_BATCH]), f"{nxt['batch']['key']}: {nxt['meet_link']}")
        early = after and not after["checked_in"] and after["starts_at"] < since
        run.verdict("she is not asked whether she was in a class held before she was placed", not early,
                    f"asked about {after['batch']['name']} at {clock(after['starts_at'])}, placed at {clock(since)}" if early else "")
        run.verdict("the sequence the server gives her for that class is her tag's, not one of her batch", nxt["curriculum"] == MEERA_TAG,
                    str(nxt["curriculum"]))
        run.check("and the Today tab shows it under the class, by its name", f"SEQUENCE · {TAGS[MEERA_TAG].upper()}", scroll=True)
        tab("Me")
        run.check("her Me tab names the tag as the teacher's", f"Your tag from {T}".upper(), scroll=True)
        run.check("shows it", TAGS[MEERA_TAG], exact=True)  # v1.1: unverified until run (that the Me tab has the tag once Today is read again, with no restart)
        run.check("and says what it is for", "It sets the sequence you see for class.")
        run.shot("10b_student_me_tag")
        tab("Today")

    # 6b. Her classes on her own phone: one weekly entry in the phone's calendar, fixed to India's time zone, taken out
    #     again; and the reminder before class, which is the phone's own alarm, there only while a reminder is chosen.
    with run.part("Meera's classes in the phone's calendar, and the reminder before class"):
        p.scroll_to_top()
        run.check("the Today tab has her class times, to keep on this phone", "YOUR CLASS TIMES", scroll=True)
        add_to_calendar()
        run.check("Add to my calendar puts her classes in the phone's calendar", "✓ In your calendar")
        events = wait_for(p.calendar_events)  # v1.1: unverified until run (how the phone's calendar lists the entry)
        entry = {key: value.strip() for key, value in events[0].items()} if events else {}
        days = set(entry.get("rrule", "").removeprefix("FREQ=WEEKLY;BYDAY=").split(","))
        run.verdict("as one entry that repeats weekly on her batch's days, fixed to India's time zone whatever the phone's",
                    len(events) == 1 and entry.get("rrule", "").startswith("FREQ=WEEKLY;BYDAY=") and days == {d[:2].upper() for d in WEEK}
                    and entry.get("eventTimezone") == "Asia/Kolkata" and entry.get("title", "").endswith(batch_name(MEERA_BATCH)), str(events))
        run.shot("10c_student_in_calendar")
        p.tap("Remove from calendar", exact=True)
        run.check("Remove from calendar takes them out, and the card offers to add them again", "Add to my calendar")
        left = wait_for(lambda: [] if p.calendar_events() else ["gone"])
        run.verdict("and the phone's calendar holds the entry no longer", left == ["gone"], str(p.calendar_events()))
        p.tap_under("REMIND ME BEFORE CLASS", "Off")
        quiet = wait_for(lambda: [] if reminder_alarms() else ["none"], 10)  # v1.1: unverified until run (dumpsys alarm, read by reminder_alarms())
        run.verdict("with the reminder off, the phone holds no alarm for one", quiet == ["none"], str(reminder_alarms()))
        p.tap_under("REMIND ME BEFORE CLASS", "10 min")
        with contextlib.suppress(TimeoutError):  # Android's own question, on a phone where it was not allowed beforehand
            p.tap("Allow", exact=True, timeout=2)
        alarms = wait_for(reminder_alarms, 10)
        run.verdict("set to 10 minutes before class, it holds one: the next reminder", len(alarms) == 1, str(alarms))
        run.shot("10d_student_reminder")
        p.scroll_to_top()  # left at 10 minutes: the classes are hours ahead, so no reminder drops over a later screen

    # 7. A class group link that is not WhatsApp's: the student gets a button for it; cleared, the button goes.
    with run.part("the class group link"):
        on(TEACHER)
        tab("Today")
        p.find_scrolling(GROUP_BOX)
        p.type_into(GROUP_BOX, GROUP_LINK)
        p.hide_keyboard()
        p.tap_under(GROUP_BOX, "Save")
        run.check("a Telegram group link is saved", "Saved")
        group = p.call("GET", "/teacher/home?lang=en", token)["settings"]["group_link"]
        run.verdict("as the class group link", group == GROUP_LINK, str(group))
        on(STUDENT)
        come_back()
        run.check("the student sees 'Open the class group'", "Open the class group", scroll=True)
        run.shot("11_student_group_link")
        p.clear_log()
        p.tap("Open the class group")
        time.sleep(3)
        run.verdict("which opens the group's link", any(link.startswith("https://t.me/") for link in p.opened()), str(p.opened()))
        come_back()
        p.adb("shell", "am", "force-stop", "com.android.chrome")
        on(TEACHER)
        p.scroll_to_top()
        p.find_scrolling(GROUP_LINK, exact=True)
        retype(GROUP_LINK, "", exact=True)
        p.hide_keyboard()
        p.tap_under(GROUP_BOX, "Save")
        run.check("cleared, the group link is saved empty", "Saved")
        group = p.call("GET", "/teacher/home?lang=en", token)["settings"]["group_link"]
        run.verdict("and removed", group is None, str(group))
        on(STUDENT)
        come_back()
        run.verdict("and the student's button goes", "Open the class group" not in labels(whole_page=True), "the button still shows")

    # 8. The owner's hand in the Sheet, with the server stopped. The day's last class, which the teacher gives its own
    #    link, has its batch's time moved 45 minutes later: it moves with it, keeping its id and its link, and the day
    #    gets no second class (a class moves only while it is more than an hour away, so one 80 minutes away or more is
    #    taken, the steps between reading it and the move taking a few).
    #    The first sequence's first dose becomes 2.5. A class's card shows no sequence while each student follows her
    #    tag's, so the teacher chooses that sequence for the whole class: its card shows it, the dose as written; then
    #    she gives the class back to each student's tag.
    with run.part("a batch's time moves in the Sheet"):
        on(TEACHER)
        sessions = p.call("GET", "/teacher/home?lang=en", token)["sessions"]
        last = [s for s in sessions if moment(s["starts_at"]) > datetime.now(IST) + timedelta(minutes=80)][-1]
        p.scroll_to_top()
        shown = open_card(last["starts_at"])
        run.verdict("a card tapped open shows from its day and time, though the one open above it closes", shown, "its top is out of view")
        p.find_scrolling("Google Meet link")
        p.type_into("Google Meet link", MOVED_LINK)
        p.hide_keyboard()
        p.tap_under("Google Meet link", "Save")
        run.check("the teacher gives a coming class its own link", "Saved")
        batch, new_start = last["batch"]["key"], moment(last["starts_at"]) + timedelta(minutes=45)
        first = last["curriculum"]  # with no sequence of its own, a class's is what a student with no tag follows: the first
        backend.stop()
        TIMES[batch] = f"{new_start:%H:%M}"
        edit_sheet(run.sheet, "batches", {"key": batch}, {"time": TIMES[batch]})
        edit_sheet(run.sheet, "curriculum_items", {"curriculum": first, "position": 1}, {"dose": 2.5})
        # A class follows the tags of its start, and the classes of the parts after this one began before now: each
        # student's tag is made a week old.
        for name in ("Meera (test)", "Asha (test)"):
            edit_sheet(run.sheet, "users", {"name": name}, {"tag_since": {"$date": round((time.time() - 7 * 86400) * 1000)}, "tags_before": ""})
        backend.start()
        come_back()
        day = [(s["id"], s["starts_at"], s["meet_link"]) for s in p.call("GET", "/teacher/home?lang=en", token)["sessions"]
               if s["batch"]["key"] == batch]
        run.verdict(f"moved to {new_start:%H:%M}, the class keeps its id and its own link, and the day has no second {last['batch']['name']} "
                    "class", day == [(last["id"], iso(new_start), "https://" + MOVED_LINK)], str(day))
        run.check("its card shows the new time", f" · {clock(iso(new_start))}", scroll=True)
        run.check("and its own link", "https://" + MOVED_LINK, scroll=True)
        run.shot("12a_teacher_class_moved")
        moved = last["id"]
        p.launch()  # the app reads the curricula once a start
        open_card(iso(new_start))

        def own_sequence() -> str | None:
            """The sequence the teacher has chosen for the moved class alone, as the server holds it: none while each
            student follows her tag's."""
            return next(s for s in p.call("GET", "/teacher/home?lang=en", token)["sessions"] if s["id"] == moved)["own_curriculum"]

        p.find_scrolling("CURRICULUM")
        p.tap_under("CURRICULUM", TAGS[first])  # v1.1: unverified until run (the chips under the open card's CURRICULUM)
        chosen_one = wait_for(lambda: [own_sequence()] if own_sequence() else [])
        run.verdict("the teacher chooses one sequence for the whole of a class", chosen_one == [first], str(chosen_one))
        run.verdict("a dose of 2.5 in the Sheet shows as written in the class's sequence", any(text.startswith("2.5 ") for text in
                    labels(whole_page=True)), "no '2.5 …' in the sequence")
        p.scroll_to_top()
        p.find_scrolling("2.5 ")
        run.shot("12b_teacher_decimal_dose")
        p.scroll_to_top()
        p.find_scrolling("CURRICULUM")
        p.tap_under("CURRICULUM", "Each student's tag")
        by_tag = wait_for(lambda: [] if own_sequence() else ["each student's tag"])
        run.verdict("and gives the class back to each student's tag", by_tag == ["each student's tag"], str(own_sequence()))
        run.check("its card saying so, in place of a sequence", "Each student sees the sequence of their own tag.", scroll=True)

    # 9. Meera did not check in to a class of her batch: asked whether she was in it, she says how it went.
    with run.part("Meera says how a class went, with no check-in"):
        on(STUDENT)
        unchecked = p.add_class(MEERA_BATCH, -50)  # began 50 minutes ago; the after-class window is open
        asked = p.call("GET", "/home?lang=en", api_login(MEERA))["after_class"]
        run.verdict("a class of her batch that she did not check in to is the one she is asked about", (asked["id"], asked["checked_in"])
                    == (unchecked, False), f"{asked['id']}, checked in {asked['checked_in']}")
        come_back()
        run.check("a student who did not check in is asked 'Were you in class?'", "Were you in class?")
        run.check("about that class, once the tab has read it again",
                  f"{batch_name(MEERA_BATCH)} · {day_word(asked['starts_at'])} · {clock(asked['starts_at'])}")
        run.shot("12_student_were_you_in_class")
        p.tap(f"Tell {T}")
        run.check("and can say how it went", "How do you feel now?")
        p.tap("Good", exact=True)
        p.tap_under("Sectional", "Steady")  # the first items of her tag's sequence, Beginner
        p.tap_under("Omkar", "At ease")
        p.tap_scrolling("Done", exact=True)
        run.check("her answers are kept", f"You told {T} how it went")
        run.shot("13_student_told_no_checkin")
        log_out("Me")
        log_in(ASHA)
        run.check("Asha, placed, sees her batch", f"Your batch: {batch_name(ASHA_BATCH)}")
        today_tab(run, "Asha")
        nxt = p.call("GET", "/home?lang=en", api_login(ASHA))["sessions"][0]
        link = "https://" + (MOVED_LINK if nxt["id"] == moved else LINKS[ASHA_BATCH])
        run.verdict("her next class carries its link: its own, or else her batch's everyday one", (nxt["batch"]["key"], nxt["meet_link"])
                    == (ASHA_BATCH, link), f"{nxt['batch']['key']}: {nxt['meet_link']}")
        run.shot("14_student_a_today")
        run.verdict("and the sequence the server gives her for it is her own tag's", nxt["curriculum"] == ASHA_TAG, str(nxt["curriculum"]))
        run.check("which the Today tab shows under the class, by its name", f"SEQUENCE · {TAGS[ASHA_TAG].upper()}", scroll=True)
        p.scroll_to_top()

    # 10. The teacher shares a class, its link pasted as a browser gives it: Share saves it, then opens the share sheet.
    with run.part("the teacher shares a class"):
        on(TEACHER)
        evening = p.call("GET", "/teacher/home?lang=en", token)["sessions"][-1]["starts_at"]
        open_card(evening)
        staged = p.add_class(ASHA_BATCH, -47)  # under way, 8 minutes left: both check-ins are open
        come_back()
        run.verdict("the card he had opened is still open once a sooner class has come into the day", card_open(evening), str(labels()))
        open_card(next(s for s in p.call("GET", "/teacher/home?lang=en", token)["sessions"] if s["id"] == staged)["starts_at"])
        p.find_scrolling("Google Meet link")
        p.type_into("Google Meet link", PASTED_LINK)
        p.hide_keyboard()
        p.tap_under("Google Meet link", "Share")
        time.sleep(2)
        run.verdict("Share opens Android's share sheet", p.resumed().startswith("com.android.intentresolver/"), p.resumed())
        run.check("the message carries the link, as the server keeps it", CLASS_LINK)
        run.check("and names the batch", batch_name(ASHA_BATCH))
        run.shot("15_teacher_share_sheet")
        p.back()  # dismissed, shared with no one
        run.verdict("the share sheet is dismissed, back in the app", p.resumed().endswith("/.MainActivity"), p.resumed())
        session = next(s for s in p.call("GET", "/teacher/home?lang=en", token)["sessions"] if s["id"] == staged)
        run.verdict("the pasted link is accepted and kept in its plain form, as the class's own", session["own_link"]
                    and session["meet_link"] == CLASS_LINK, str(session["meet_link"]))
        run.check("and shows on the class's card", CLASS_LINK, scroll=True)
        p.find_scrolling("Google Meet link")
        save = tappable_around("Google Meet link", "Save")
        run.verdict("saved, the card's Save is off until the link changes again", save.get("enabled") == "false",
                    "Save stays on: the box keeps the link as typed, not as saved")
        run.shot("16_teacher_link_saved")

    # 11. Asha checks in with a mood, which opens the class; after it, a reaction per item, a strain and a note, kept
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
        p.tap(f"Tell {T}")
        run.check("after-class question appears on returning to the app", "Class done! How do you feel now?")
        p.tap("Great")
        reactions = (("Sectional", "Steady"), ("Pavanamuktasana", "At ease"), ("Setu Bandhasana", "With effort"), ("Makarasana", "Steady"))
        for item, reaction in reactions[:3]:
            p.tap_under(item, reaction)
        p.tap_under("Setu Bandhasana", "Felt strain or pain")
        p.tap_under("Setu Bandhasana", "Add a note")
        p.type_under("Setu Bandhasana", STRAIN_NOTE)
        p.tap_under(*reactions[3])
        run.shot("17_student_after_class")
        turn(landscape=True)
        run.shot("17b_student_after_class_landscape")
        turn(landscape=False)
        p.scroll_to_top()
        lost = [] if any(n.get("text") == "Great" for n, _ in p.nodes()) else ["the mood"]
        for item, reaction in reactions:  # down the list, each read while its card is in view
            lost += [] if chosen(item, reaction) else [f"{item}: {reaction}"]
            if item == "Setu Bandhasana":
                lost += [] if chosen(item, "Felt strain or pain") else ["the strain"]
                note = p.under(item, lambda n: n.get("class") == "android.widget.EditText", "the note").get("text")
                lost += [] if note == STRAIN_NOTE else [f"the note ({note!r})"]
        run.verdict("turned to landscape and back, her answers are all kept: the mood, each reaction, the strain, the note",
                    not lost, f"lost: {lost}")
        p.tap_scrolling("Done", exact=True)
        run.check("the answers are kept", f"You told {T} how it went")
        run.shot("18_student_told")
        tab("Ask")
        run.check("a 2 GB phone says chat needs more memory", "Cloud model support coming soon")

    # 12. The teacher reads both classes on Insights and in their reviews, strain first; Meera counts with no mood before.
    with run.part("the teacher reads the classes"):
        on(TEACHER)
        tab("Insights")
        time.sleep(2)
        run.check("teacher sees the student's before and after", "1 joined")
        run.shot("19_teacher_insights")
        counted = {s["id"]: s for s in p.call("GET", "/teacher/insights?lang=en", token)["sessions"]}.get(unchecked, {})
        run.verdict("the class Meera came to without a check-in counts her, with no mood before", (counted.get("joined"),
                    counted.get("mood_before")) == (1, None), str(counted))
        p.tap_scrolling("How each item went")
        run.check("the class review opens", "How the class went")
        run.check("naming the sequence followed in the class: her tag's", TAGS[ASHA_TAG].upper(), exact=True)
        run.check("with her strain, her name and her note", "Felt strain or pain: Asha (test)")
        items = ("Vibhagiya", "Pavanamuktasana", "Setu Bandhasana", "Makarasana")
        top = next((item for text in labels() for item in items if item in text), None)
        run.verdict("strain or pain first: Setu Bandhasana leads, ahead of the class's order", top == "Setu Bandhasana",
                    f"first item: {top}")
        run.shot("20_teacher_class_review")
        p.back()
        p.scroll_to_top()
        p.find_scrolling(batch_name(MEERA_BATCH), exact=True)  # a class is named by its batch
        p.tap_under(batch_name(MEERA_BATCH), "How each item went")
        run.check("the review of Meera's class counts her and what she said", "1 joined · 1 said how it went")
        run.check("and names the sequence she followed there, her own tag's", TAGS[MEERA_TAG].upper(), exact=True)
        run.shot("21_teacher_review_no_checkin")
        p.back()

    # 13. The teacher writes to Asha about that asana; she reads it in its history on the Practice tab.
    with run.part("the teacher's word on one asana"):
        tab("Students")
        time.sleep(2)
        p.tap_under("Asha (test)", "How each item has gone ›")
        time.sleep(2)
        p.tap_scrolling("Setu Bandhasana")
        time.sleep(2)
        p.type_into("Write to Asha", FEEDBACK)
        p.hide_keyboard()
        p.tap("Send", exact=True)
        run.check("the teacher's word on one asana is sent", "YOU WROTE")
        run.shot("22_teacher_feedback")
        p.back()
        p.back()
        on(STUDENT)
        tab("Practice")
        time.sleep(2)
        run.check("her Practice tab shows the teacher wrote", f"{T} wrote", scroll=True)
        p.scroll_to_top()
        p.tap_scrolling("Setu Bandhasana")
        run.check("and she reads it in that asana's history", FEEDBACK[:40])
        run.shot("23_student_item_history")
        p.back()

    # 14. A practice on her own with the stopwatch, saved; it shows on the Practice tab, with her run of classes.
    with run.part("Asha practises on her own"):
        p.scroll_to_top()
        p.tap("Practise on your own")
        p.type_into("Search by name", "vajra")
        p.tap("+ Vajrasana")
        p.hide_keyboard()
        p.tap_scrolling("Start (1)", exact=True)
        p.tap("Start the stopwatch")
        time.sleep(12)
        p.tap("Stop", exact=True)
        p.tap("Steady", exact=True)
        p.type_into("Add a note", "Cushion under the ankles")
        p.hide_keyboard()
        run.shot("24_student_solo")
        p.tap_scrolling("Finish", exact=True)
        run.check("the practice on her own is saved", "Saved to your practice")
        run.check("and shows on the Practice tab", "Solo practice · 1 min", scroll=True)
        p.scroll_to_top()
        texts = labels()
        streak = p.call("GET", "/me", api_login(ASHA))["stats"]["streak_days"]
        tile = texts[texts.index("Classes in a row") - 1] if "Classes in a row" in texts else None
        run.verdict(f"her streak reads 'Classes in a row': {tile}", tile == str(streak) and streak >= 1,
                    f"tile {tile!r}, server {streak}")
        run.shot("25_student_practice")
        today = "Today. Class. On your own. Strain or pain"  # the day as a screen reader says it, after its date
        run.check("her month marks today: the class, the practice on her own, and the strain she felt in class", today, scroll=True)
        done = p.call("GET", "/me/practice?days=90&lang=en", api_login(ASHA))["classes"]  # all today: her Sheet began empty
        counts = (f"{len(done)} class{'' if len(done) == 1 else 'es'}", "1 on your own", "strain or pain on 1 day")
        run.check("and adds the month up", "\u00a0· ".join(counts))
        p.tap(today)
        turn(landscape=True)
        turn(landscape=False)
        strain = "Strain or pain: Setu Bandhasana"
        run.check("a tap on today opens it, and it stays open when the phone turns: which asana had strain", strain, scroll=True)
        run.shot("25b_student_month")
        p.scroll_to_top()
        p.find_scrolling(today)
        p.tap(today)
        p.scroll_to_top()
        run.verdict("and a second tap closes it", strain not in labels(whole_page=True), f"'{strain}' is on screen")
        p.scroll_to_top()
        p.tap_scrolling("Vajrasana")
        run.check("with the hold the stopwatch timed, in Vajrasana's history", "Solo · held 0:1")
        p.back()

    # 14b. The teacher changes a class while it runs, and again after it: Asha refreshes with half her answers given.
    with run.part("the teacher changes a class while it runs"):
        class_changed_live(run, token)
    on(STUDENT)
    away(False)

    # 15. A health note shared from the Me tab; the teacher sees it.
    with run.part("Asha shares a health note"):
        tab("Me")
        p.find_scrolling("For example: my left knee")  # below her batch, her tag and her class times
        p.type_into("For example: my left knee", NOTE)
        p.hide_keyboard()
        p.tap("Save", exact=True)
        p.tap(f"Share with {T}")
        p.tap("Share", exact=True)  # in the dialog that asks first
        run.check("the note is shared", f"Shared with {T}")
        run.shot("26_student_note_shared")
        on(TEACHER)
        tab("Students")
        time.sleep(2)
        run.check("the teacher sees the shared health note", NOTE)
        run.shot("27_teacher_shared_note")

    # 16. Remove asks first; the move to another batch, with its note in the review history; a new password, shown
    #     until OK.
    with run.part("the teacher asked before removing Meera"):
        p.scroll_to_top()
        p.tap_under("Meera (test)", "Remove")
        run.check("Remove asks first", "Remove Meera (test)?")
        run.shot("28_teacher_remove_asks")
        p.tap("Cancel", exact=True)
        status = next(u for u in p.call("GET", "/teacher/students", token)["students"] if u["name"] == "Meera (test)")["status"]
        run.verdict("Cancel, and she stays", status == "approved", status)
    with run.part("the teacher moves Meera"):
        p.scroll_to_top()
        p.tap_under("Meera (test)", "Move to batch")
        p.tap_under("Meera (test)", batch_name(NO_LINK))
        p.type_under("Meera (test)", MOVE_NOTE)
        run.shot("29_teacher_move")
        p.tap_under("Meera (test)", f"Move to {batch_name(NO_LINK)}")
        time.sleep(2)
        moved = next(u for u in p.call("GET", "/teacher/students", token)["students"] if u["name"] == "Meera (test)")
        run.verdict(f"Meera is moved to {batch_name(NO_LINK)}", moved["batch"] == NO_LINK, str(moved["batch"]))
        run.verdict("her tag, which is not her batch's to change, stays as it was", moved["tag"] == MEERA_TAG, str(moved["tag"]))
        run.check("her card shows the new batch", f"{batch_name(NO_LINK)} · since", scroll=True)
        noted = [c for c in sheet_rows(run.sheet, "batch_changes") if c["student_id"] == moved["id"] and c["to"] == NO_LINK]
        run.verdict("the move and its note are kept in her batch history (the Sheet's batch_changes tab; the app has no "
                    "screen for it)", [c["note"] for c in noted] == [MOVE_NOTE], str(noted))
    with run.part("the teacher gives Meera a new password"):
        p.scroll_to_top()
        p.tap_under("Meera (test)", "New password")
        run.check("the teacher is asked first", "New password for Meera (test)?")
        p.tap_under("New password for Meera (test)?", "New password")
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
        log_out("Me")
        log_in(MEERA)
        run.check("the old password fails", "Wrong number or password.")
        run.check("and, the number typed as ten digits, a hint for a number from abroad", "Signed up with a country code? Type it with +")
        run.shot("31_student_old_password")
        retype("Password", new_password)
        p.hide_keyboard()
        p.tap("Log in", exact=True, last=True)
        time.sleep(3)
        run.check("the new password works", "Namaste, Meera")
        run.check("she sees her new batch", f"Your batch: {batch_name(NO_LINK)}")
        run.check("and its class", batch_name(NO_LINK), exact=True)
        run.check("a class with no link yet says so", "The class link will appear here before class.")
        run.check("and offers the check-in, the faces on its card", "How do you feel right now?")
        run.shot("32_student_no_link_checkin")
        mine = p.call("GET", "/home?lang=en", api_login(MEERA, new_password))
        nxt, after, meera = mine["sessions"][0], mine["after_class"] or {}, mine["user"]["id"]
        run.verdict("after the move, the class of her old batch from before it is still hers to say how it went",
                    after.get("id") == unchecked, f"after_class: {after.get('id')} {after.get('batch', {}).get('key')}")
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
        landed = wait_for(lambda: [c for c in sheet_rows(run.sheet, "checkins")
                                   if (c["user_id"], c["session_id"], c["phase"]) == (meera, nxt["id"], "before")])
        run.verdict("back in reach, the check-in lands in the Sheet's checkins, once, with her mood", [c["mood"] for c in landed] == [4],
                    str(landed))
        nxt = p.call("GET", "/home?lang=en", api_login(MEERA, new_password))["sessions"][0]
        run.verdict("for her next class, which has no link", (nxt["meet_link"], nxt["checked_in"]) == (None, True),
                    f"{nxt['batch']['key']}: link {nxt['meet_link']}, checked in {nxt['checked_in']}")
        run.shot("33b_student_checked_in")
    with run.part("Meera changes her own password"):
        tab("Me")
        p.tap_scrolling("Change password")
        p.type_into("Current password", new_password)
        p.type_into("Password (6", OWN_PASSWORD)
        p.type_into("New password again", OWN_PASSWORD)
        p.hide_keyboard()
        run.shot("34_student_change_password")
        p.tap_under("New password again", "Save")
        run.check("her new password is saved", "Password changed")
        log_out("Me")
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
        p.tap(f"Tell {T}")
        p.tap("Good", exact=True)
        p.tap_scrolling("Steady", exact=True)  # the first item's
        p.tap_scrolling("Done", exact=True)
        run.check("with the studio out of reach, what she said shows as told at once", f"You told {T} how it went")
        run.shot("40f_student_after_class_saved_offline")
        backend.start()
        come_back()  # coming back to the app sends what waits
        def hers(tab_name: str, phase: str | None = None) -> list[dict]:
            return [r for r in sheet_rows(run.sheet, tab_name)
                    if (r["user_id"], r["session_id"]) == (meera, session) and phase in (None, r.get("phase"))]

        items = wait_for(lambda: hers("practice"))
        run.verdict("back in reach, it lands, written once: one item", [r["reaction"] for r in items] == [3], str(items))
        run.verdict("one mood after", [r["mood"] for r in hers("checkins", "after")] == [4], str(hers("checkins", "after")))
        run.verdict("and her coming to the class, once", len(hers("checkins", "before")) == 1, str(hers("checkins", "before")))
        run.check("and the Today tab still says she told", f"You told {T} how it went", scroll=True)

    # 18. A new group code asks first; the invite opens the share sheet. The old code is turned away from a third
    #     sign-up, which goes through though its answer is lost on the way. Waiting, she answers only part of what is
    #     asked about herself: the pain areas are kept when the phone turns, and what she gave is sent.
    with run.part("the teacher makes a new group code"):
        on(TEACHER)
        tab("Today")
        old_code = p.call("GET", "/teacher/home?lang=en", token)["settings"]["group_code"]
        p.tap_scrolling("New code", exact=True)
        run.check("New code asks first", "Make a new group code?")
        run.shot("35_teacher_new_code_asks")
        p.tap("Cancel", exact=True)
        kept = p.call("GET", "/teacher/home?lang=en", token)["settings"]["group_code"]
        run.verdict("Cancel keeps the code", kept == old_code, f"{old_code} -> {kept}")
        p.tap_scrolling("New code", exact=True)
        p.tap_under("Make a new group code?", "New code")
        time.sleep(2)
        new_code = p.call("GET", "/teacher/home?lang=en", token)["settings"]["group_code"]
        run.verdict("confirmed, a new group code is made", new_code != old_code, f"{old_code} -> {new_code}")
        run.check("and shown", new_code, exact=True, scroll=True)  # a class may have ended meanwhile, and the next one's card be open above
        p.tap_scrolling("Invite students", exact=True)
        time.sleep(2)
        run.verdict("the invite opens Android's share sheet", p.resumed().startswith("com.android.intentresolver/"), p.resumed())
        run.check("the invite carries the new code", f"group code: {new_code}")
        run.shot("36_teacher_invite")
        p.back()
        run.verdict("the share sheet is dismissed, back in the app", p.resumed().endswith("/.MainActivity"), p.resumed())
    with run.part("a third student signs up, and answers only part"):
        on(STUDENT)
        log_out("Me")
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
        lost = [area for area in ("Neck", "Hip") if not chosen("ANY PAIN OR CONDITION?", area)]
        run.verdict("turned to landscape and back, the pain areas chosen are kept", not lost, f"lost: {lost}")
        run.shot("38_student_intake_turned")
        p.tap_scrolling(f"Send to {T}", exact=True)
        run.check("with no age, height or weight given, her answers are sent all the same", THANKS)
        run.check("and she waits to be placed", "Waiting for")

    # 19. Both sign out and in again; what they did is still there.
    with run.part("the teacher signs out and in"):
        on(TEACHER)
        log_out("Today")
        log_in(TEACHER_PHONE, teacher=True)
        run.check("teacher signed in again", "Your classes")
        run.check("the new student waits for her", "1 student waiting to be placed in a batch")
        run.check("the everyday links are still set", "https://" + LINKS[ASHA_BATCH], scroll=True)
        tab("Students")
        time.sleep(2)
        for name in ("Kavya (test)", "Meera (test)", "Asha (test)"):
            run.check(f"{name.split()[0]} is still on the Students tab", name, scroll=True)
        run.check("and the note Asha shared", NOTE, scroll=True)
        # Kavya answered only part of what is asked: what she eats, where it hurts, and one pose.
        answers = student(token, "Kavya (test)")["intake"] or {}
        numbers = [answers.get(key) for key in ("age", "height_cm", "weight_kg")]
        poses = [(r["item"], r["reaction"]) for r in answers.get("ratings", []) if r["reaction"] or r["pain"]]
        run.verdict("the server holds only what Kavya answered about herself: what she eats, where it hurts, one pose",
                    not any(numbers) and (answers.get("food"), sorted(answers.get("pain", [])), poses)
                    == ("vegan", ["hip", "neck"], [("tadasana", 3)]), str(answers))
        run.check("on her card the teacher sees just that: what she eats, on a line with no age, height or weight", "Vegan",
                  exact=True, scroll=True)
        run.check("where it hurts", "Pain: Neck, Hip", scroll=True)
        run.check("the tag her answers point to, for any pain: Pain management", f"Suggested tag: {TAGS[ASHA_TAG]}", scroll=True)
        p.scroll_to_top()
        p.tap_under("Kavya (test)", "See all")
        said = wait_for(lambda: [text for text in labels() if text.startswith("Tadasana") and text.endswith(": Steady")], 6)
        run.verdict("and, under See all, the one pose she said something about", len(said) == 1, str(labels()))  # v1.1: unverified until run
        run.shot("38b_teacher_part_answers")
        tab("Insights")
        time.sleep(2)
        run.check("and the classes on the Insights tab", "1 joined")
        run.shot("39_teacher_signed_in_again")
    with run.part("Asha signs out and in"):
        on(STUDENT)
        log_out("Me")
        p.trouble("/auth/login", times=3, status=503, html=True)  # each of the app's three tries meets Google's error page
        log_in(ASHA)
        run.check("a login answered with an error page says the studio's server had a problem, not the internet",
                  "The studio's server had a problem. Please try again in a minute.")
        run.shot("40a_student_server_error")
        p.trouble("*", times=4, delay_ms=2500)  # slow answers, as Apps Script gives them, for the login and the first screen
        p.tap("Log in", exact=True, last=True)
        run.shot("40b_student_signing_in")
        seen = watch_until("Your batch")
        p.trouble()
        run.verdict("logging in breathes ('Breathe in…', 'Signing in…') until the Today tab, and never says 'Couldn't reach the studio'",
                    "Breathe in…" in seen and "Signing in…" in seen and not any("Couldn't reach" in text for text in seen), str(seen))
        run.check("Asha signed in again, in her batch", f"Your batch: {batch_name(ASHA_BATCH)}")
        reopen_saved(run, backend)
        if debug:  # a release build lets no one at its files
            breathe_without_saved(run)
        tab("Practice")
        time.sleep(2)
        run.check("her practice on her own is still there", "Solo practice · 1 min", scroll=True)
        run.check("and the teacher's word", f"{T} wrote", scroll=True)
        tab("Me")
        run.check("her health note, kept on this phone, is still there", NOTE, scroll=True)
        run.check("marked shared", f"✓ Shared with {T}", scroll=True)
        run.shot("40_student_signed_in_again")

    # 20. Asha's Today tab in California, 13 and a half hours behind India: her batch's days and time there, with those
    #     in India beside them; each class's time there with its India time on a line of its own; and the day on the
    #     last moment to change what she said, when it is not today there.
    with run.part("Asha's Today tab in California"):
        p.adb("shell", "cmd", "alarm", "set-timezone", "America/Los_Angeles")
        try:
            p.launch()
            tab("Today")
            after = p.call("GET", "/home?lang=en", api_login(ASHA))["after_class"]
            texts = labels(whole_page=True)
            want = " · ".join(batch_times(ASHA_BATCH, CALIFORNIA))  # v1.1: unverified until run (the line as batch_times() words it)
            line = next((below for text, below in zip(texts, texts[1:]) if text.startswith("Your batch: ")), "")
            run.verdict(f"under her batch, its days and time in California, with India's beside them marked IST ({want!r})",
                        line == want, line)
            ist = [text for text in texts if re.fullmatch(r"\d{1,2}:\d\d [AP]M IST", text)]
            run.verdict("the week ahead gives each class's India time on a line of its own", bool(ist), str(texts))
            if after and after.get("said"):  # what she said can be changed
                closes = moment(after["starts_at"]) + timedelta(minutes=after["duration_min"], hours=12)
                here = closes.astimezone(CALIFORNIA)
                days = (here.date() - datetime.now(CALIFORNIA).date()).days
                want = "you can change it until " + {0: clock_at(here), 1: "tomorrow "}.get(days, f"{here:%a} {here.day} {here:%b} ")
                line = next((text for text in texts if "you can change it until" in text), "")
                run.verdict(f"the last moment to change what she said carries its day there, when it is not today ({want!r})", want in line,
                            line)
            shoot_down(run, "40d_student_today_california")
        finally:
            p.adb("shell", "cmd", "alarm", "set-timezone", "Asia/Kolkata")
            p.launch()

    # 21. Both Today tabs in Hindi, shot down the page for words cut off or running over; then English again.
    with run.part("both Today tabs in Hindi"):
        tab("Me")
        p.tap_scrolling("हिन्दी", exact=True)
        time.sleep(4)
        tab("आज")
        time.sleep(2)
        shoot_down(run, "41_hindi_student_today")
        on(TEACHER)
        tab("Today")
        p.tap_scrolling("हिन्दी", exact=True)
        time.sleep(4)
        shoot_down(run, "42_hindi_teacher_today")
        p.tap_scrolling("English", exact=True)
        time.sleep(4)
        run.check("the teacher's app is back in English", "Students", exact=True)
        on(STUDENT)
        tab("मैं")
        p.tap_scrolling("English", exact=True)
        time.sleep(4)
        run.check("and the student's", "Practice", exact=True)

    # 22. The teacher gives the day's class of Asha's batch a time of its own from the app, starting now and ten
    #     minutes long, as she would to try check-in and after class without waiting for a class: a class still to come
    #     today, or one over for the day. Asha sees the new time at once, checks in with the studio out of reach (her
    #     card says it is not sent yet, until it goes), and says how it went at once, a ten-minute class opening after
    #     class as it starts.
    with run.part("the teacher moves a class to now, ten minutes long"):
        class_moved_to_now(run, backend, token, debug)

    # 23. A practice on her own that the server refuses (an item gone from the library, say) waits on the Practice tab
    #     with the reason, to open again; sent again, it is saved.
    with run.part("a practice the server refuses waits on the Practice tab"):
        practice_refused(run, debug)


# ---- steps ----

def class_changed_live(run: Run, token: str) -> None:
    """Part 14b: a class of Asha's batch in its last minutes. She has said how two poses went, one with strain, when the
    teacher takes that one out and adds another. She refreshes: her answers stay, the new pose is blank, and the one
    taken out is kept at the end. Sent, its strain reaches his review. He adds two more, which her card says. He takes out
    another while her strain on it waits on her phone, which is offline: back online it reaches him. Then the class goes
    back to each student's tag."""
    kept, strained, added = "Sectional", "Pavanamuktasana", "Vajrasana"  # her tag's first two, and one it does not have
    note = "Right knee caught as I drew it in"
    gone = "NO LONGER IN THIS CLASS"

    def class_now() -> dict:
        home = p.call("GET", "/teacher/home?lang=en", token)
        return next(s for s in home["sessions"] + home["earlier"] if s["id"] == live)

    def poses() -> list[str]:
        return [i["item"] for i in class_now()["sequence"] or []]

    def on_the_card(button: str) -> None:
        """Taps a button of the class: on its card or, once it is over, under today's classes already over."""
        come_back()
        p.scroll_to_top()
        home = p.call("GET", "/teacher/home?lang=en", token)
        this = class_now()
        if this in home["earlier"]:
            p.tap_under(f"{batch_name(ASHA_BATCH)} · {clock(this['starts_at'])}", button)
            return
        open_card(this["starts_at"])
        p.tap_scrolling(button, exact=True)

    def add(pose: str, search: str) -> None:
        p.type_into("Search by name", search)
        p.hide_keyboard()
        p.tap(f"+ {pose}")

    on(STUDENT)
    live = p.add_class(ASHA_BATCH, -49)  # began 49 minutes ago; the after-class questions are open
    tab("Today")
    come_back()
    p.tap(f"Tell {T}")
    p.tap("Good", exact=True)
    p.tap_under(kept, "Steady")
    p.tap_under(strained, "With effort")
    p.tap_under(strained, "Felt strain or pain")
    p.tap_under(strained, "Add a note")
    p.type_under(strained, note)
    run.shot("25c_student_half_answered")

    on(TEACHER)
    tab("Today")
    on_the_card("Change this class's sequence")
    run.check("each student on her own tag, he is asked which format to start from", "Which format to start from?")
    p.tap(TAGS[ASHA_TAG], exact=True, last=True)
    run.check("the class's list opens", "Everyone in this class sees this list")
    p.tap_scrolling(strained)
    p.tap("Take this pose out", exact=True)
    p.tap_scrolling(kept)
    p.tap("Add a pose after this", exact=True)
    add(added, "vajra")
    p.tap("More", exact=True)
    run.check("the pose added is open, with how much, one more than usual", "2 min")
    run.shot("25d_teacher_changes_class")
    p.tap("Save", exact=True, last=True)
    run.check("the class's own list is saved", "Saved")
    run.verdict("in his order, the pose taken out gone", poses()[:3] == ["sectional_breathing", "vajrasana", "setu_bandhasana"]
                and "pavanamuktasana" not in poses(), str(poses()))
    run.check("the class shows its own list, and the format it came from", f"From {TAGS[ASHA_TAG]}, changed for this class", scroll=True)
    run.shot("25e_teacher_class_list")

    on(STUDENT)
    p.scroll_to_top()
    p.tap("Refresh", exact=True)
    run.check("she refreshes, and the new pose is in her list", added)
    said = [r for r in ("Not yet", "With effort", "Steady", "At ease") if chosen(added, r)]
    run.verdict("blank, for her to say", not said, str(said))
    p.scroll_to_top()
    lost = [] if any(n.get("text") == "Good" for n, _ in p.nodes()) else ["the mood"]
    lost += [] if chosen(kept, "Steady") else [f"{kept}: Steady"]
    run.shot("25f_student_refreshed")
    p.find_scrolling(gone)
    lost += [f"{strained}: {what}" for what in ("With effort", "Felt strain or pain") if not chosen(strained, what)]
    text = p.under(strained, lambda n: n.get("class") == "android.widget.EditText", "the note").get("text")
    lost += [] if text == note else [f"the note ({text!r})"]
    run.verdict("what she had said is all kept: the mood, the pose still there, and at the end, under 'No longer in this class', the one "
                "taken out, with its strain and its note", not lost, f"lost: {lost}")
    run.shot("25g_student_no_longer")
    p.scroll_to_top()
    p.tap_under(added, "At ease")
    p.tap_scrolling("Done", exact=True)
    run.check("she sends it", f"You told {T} how it went")

    def hers() -> list[tuple]:
        return sorted((r["item"], r["reaction"], r["pain"]) for r in sheet_rows(run.sheet, "practice") if r["session_id"] == live)

    want = [("pavanamuktasana", 2, 1), ("sectional_breathing", 3, 0), ("vajrasana", 4, 0)]
    wait_for(lambda: [1] if hers() == want else [])
    run.verdict("and all three answers land, the strain on the pose taken out among them", hers() == want, str(hers()))

    on(TEACHER)
    on_the_card("Change this class's sequence")
    for pose, search in (("Vrikshasana", "vriksha"), ("Trikonasana", "triko")):  # each at the end
        p.tap_scrolling("Add a pose", exact=True)
        add(pose, search)
        p.tap_scrolling(pose)  # the pose added is open: closed, "Add a pose" is there again
    p.tap("Save", exact=True, last=True)
    run.check("he adds two poses after she has answered", "Saved")
    on(STUDENT)
    come_back()
    run.check("her card says so", f"{T} added 2 poses. Say how they went.", scroll=True)
    run.shot("25h_student_poses_added")
    p.tap(f"Tell {T}")
    run.verdict("opened again, her earlier answers are filled in", chosen(added, "At ease"), f"{added} is not at ease")
    p.tap_under("Vrikshasana", "Steady")
    p.tap_scrolling("Done", exact=True)
    want = sorted([*want, ("vrikshasana", 3, 0)])
    wait_for(lambda: [1] if hers() == want else [])
    run.verdict("she says how one of them went, and nothing said before is lost", hers() == want, str(hers()))
    run.check_gone("and her card no longer asks", "added 2 poses")

    on(TEACHER)
    tab("Insights")
    time.sleep(2)
    p.tap_scrolling("How each item went")
    run.check("his review follows the class's own list", "THIS CLASS'S SEQUENCE", exact=True)
    top = next((text for text in labels() if any(name in text for name in ("Vibhagiya", strained, added, "Vrikshasana"))), None)
    run.verdict("led by the strain on the pose he had taken out", strained in str(top), f"first item: {top}")
    run.check("with her name and her note", f"Felt strain or pain: Asha (test) · “{note}”")
    run.shot("25i_teacher_review_changed_class")
    p.back()
    tab("Today")

    on(STUDENT)
    away(True)  # she adds a strain with her phone offline, and he takes that pose out before it is sent
    p.tap("Change", exact=True)
    p.tap_under(added, "Felt strain or pain")
    p.tap_scrolling("Done", exact=True)
    run.check("offline, what she changes is kept on her phone", "Not sent yet: it will go when you're online.", timeout=60, scroll=True)
    on(TEACHER)
    on_the_card("Change this class's sequence")
    p.tap_scrolling(added)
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
    lost = [f"{pose}: strain" for pose in (strained, added) if not chosen(pose, "Felt strain or pain")]
    run.verdict("both poses he took out are at the end of her list, each with its strain", not lost, f"lost: {lost}")
    run.shot("25j_student_unsent_then_changed")
    p.back()

    on(TEACHER)
    on_the_card("Back to the set format")
    run.check("Back to the set format asks first, naming what the class followed before", "Back to Each student's tag?")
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
    tab("Today")
    home = p.call("GET", "/teacher/home?lang=en", token)
    today = datetime.now(IST).date()
    target = next(s for s in home["sessions"] + home["earlier"]
                  if s["batch"]["key"] == ASHA_BATCH and moment(s["starts_at"]).date() == today)
    was = f"{moment(target['starts_at']):%H:%M}"
    if target in home["earlier"]:
        run.check("a class over for the day is under 'Earlier today', to give a later time", "EARLIER TODAY", scroll=True)
        p.tap_under(f"{batch_name(ASHA_BATCH)} · {clock(target['starts_at'])}", "Change time")
    else:
        open_card(target["starts_at"])
        p.tap_under(card_header(target["starts_at"]), "Change time")
    run.check("Change time asks for the start in India and the length", "Starts at (India time, 24-hour)")
    start = datetime.now(IST).replace(second=0, microsecond=0)
    retype(was, f"{start:%H:%M}", exact=True)
    retype(str(target["duration_min"]), "10", exact=True)
    p.hide_keyboard()
    run.shot("43_teacher_change_time")
    p.tap("Save", exact=True, last=True)
    run.check("it is saved", "Class time changed")
    moved_class = next(s for s in p.call("GET", "/teacher/home?lang=en", token)["sessions"] if s["id"] == target["id"])
    run.verdict("the class starts now, ten minutes long, its time the teacher's own", (moment(moved_class["starts_at"]),
                moved_class["duration_min"], moved_class["time_set"]) == (start, 10, True), str(moved_class))
    if debug:  # the sheet in Hindi and Marathi
        for lang, change in (("हिन्दी", "समय बदलें"), ("मराठी", "वेळ बदला")):
            p.tap_scrolling(lang, exact=True)
            time.sleep(4)
            p.scroll_to_top()
            p.tap_scrolling(change, exact=True)
            time.sleep(1)
            run.shot(f"43_teacher_change_time_{'hi' if lang == 'हिन्दी' else 'mr'}")
            p.back()
        p.tap_scrolling("English", exact=True)
        time.sleep(4)
    on(STUDENT)
    come_back()
    tab("Today")
    run.check("Asha's Today tab shows the class at its new time, under way", f"Today · {clock_at(start)} · 10 min")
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
        for me, lang, today_tab_name, short in (("Me", "हिन्दी", "आज", "hi"), ("मैं", "मराठी", "आज", "mr")):
            tab(me)
            p.tap_scrolling(lang, exact=True)
            time.sleep(4)
            tab(today_tab_name)
            time.sleep(2)
            p.scroll_to_top()
            run.shot(f"44_45_student_moved_not_sent_{short}")
        tab("मी")
        p.tap_scrolling("English", exact=True)
        time.sleep(4)
        tab("Today")
    backend.start()
    come_back()
    landed = wait_for(lambda: [c for c in sheet_rows(run.sheet, "checkins") if c["session_id"] == target["id"] and c["phase"] == "before"])
    run.verdict("back in reach, the check-in lands, once, with her mood", [c["mood"] for c in landed] == [3], str(landed))
    run.check_gone("and the line goes", "Not sent yet")
    asked = p.call("GET", "/home?lang=en", api_login(ASHA))["after_class"] or {}
    run.verdict("a ten-minute class opens after class as it starts", asked.get("id") == target["id"], str(asked.get("id")))
    p.tap(f"Tell {T}")
    run.check("and she can say how it went", "How do you feel now?")
    p.tap("Good", exact=True)
    p.tap_scrolling("Done", exact=True)
    run.check("which is kept", f"You told {T} how it went")
    told = wait_for(lambda: [c for c in sheet_rows(run.sheet, "checkins") if c["session_id"] == target["id"] and c["phase"] == "after"])
    run.verdict("and lands, once", [c["mood"] for c in told] == [4], str(told))


def practice_refused(run: Run, debug: bool) -> None:
    """Part 23: a practice on Asha's own that the server refuses waits on the Practice tab with the reason; opened again
    and sent, it is saved."""
    tab("Practice")
    time.sleep(2)
    p.scroll_to_top()
    p.tap("Practise on your own")
    p.type_into("Search by name", "vajra")
    p.tap("+ Vajrasana")
    p.hide_keyboard()
    p.tap_scrolling("Start (1)", exact=True)
    p.tap("Steady", exact=True)
    p.trouble("/me/solo", refuse="unknown_item")
    p.tap_scrolling("Finish", exact=True)
    run.check("refused, the Practice tab says it was not saved", "was not saved", scroll=True)
    run.check("and why", "Something in it is no longer in the studio's library.", scroll=True)
    run.check("and offers to open it again", "Open it again", scroll=True)
    run.shot("46_student_practice_refused")
    if debug:  # in Hindi and Marathi
        for me, lang, practice, short in (("Me", "हिन्दी", "अभ्यास", "hi"), ("मैं", "मराठी", "सराव", "mr")):
            tab(me)
            p.tap_scrolling(lang, exact=True)
            time.sleep(4)
            tab(practice)
            time.sleep(2)
            p.scroll_to_top()
            run.shot(f"46_student_practice_refused_{short}")
        tab("मी")
        p.tap_scrolling("English", exact=True)
        time.sleep(4)
        tab("Practice")
        time.sleep(2)
    solos = len([r for r in sheet_rows(run.sheet, "solo_sessions")])
    p.tap_scrolling("Open it again", exact=True)
    run.check("opened again, the practice is as she left it, to send", "Finish", scroll=True)
    p.tap_scrolling("Finish", exact=True)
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
    down to be read again: coming back reads it only if the last read is half a minute old."""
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
    button, holding the name, the days and time, and a line about the batch."""
    p.find_scrolling("PREFERRED BATCH")
    p.tap_under("PREFERRED BATCH", batch)  # v1.1: unverified until run (the name as the row's own words, tapped inside the row)


def create_account_button() -> ET.Element:
    """The button under the sign-up form, to read whether it is on: the lowest thing on screen that says "Create
    account", which the switch above the form says too."""
    root = ET.fromstring(p.hierarchy())
    parents = {child: node for node in root.iter() for child in node}
    node = [n for n in root.iter() if p.label(n) == "Create account"][-1]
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
                any("Your batch" in text for text in texts), str(texts))
    run.check("with a thin line while it is read again", "Updating…", timeout=3)
    run.shot("40c_student_reopen_saved")
    run.verdict("and the line goes once the new one is in", wait_for(lambda: [] if "Updating…" in labels() else ["gone"], 40) == ["gone"],
                "the line stays")
    p.trouble()  # any slow answer still waiting
    backend.stop()
    p.adb("shell", "am", "force-stop", p.PACKAGE)
    p.adb("shell", "am", "start", "-n", f"{p.PACKAGE}/.MainActivity")
    run.check("reopened with the studio out of reach, the saved Today tab shows", f"Your batch: {batch_name(ASHA_BATCH)}")
    run.check("with a calm line saying since when", "Couldn't reach the studio. Showing what you saw at")
    run.verdict("and not the screen that only says it could not reach the studio", "Check the internet, then try again." not in labels(),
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
    run.check("then the Today tab", f"Your batch: {batch_name(ASHA_BATCH)}", timeout=30)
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


def tab(name: str) -> None:
    """Taps a tab, the lowest of the words on screen: a screen's heading may have them too (Students)."""
    p.tap(name, exact=True, last=True)


def log_out(screen: str) -> None:
    tab(screen)
    p.tap_scrolling("Log out")
    time.sleep(1.5)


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
    """A placed student's Today tab, all of it: the next class with a link to join, nothing missing or failed, and with
    no group link set, no button for a class group."""
    page = labels(whole_page=True)
    run.check("her next class, with its Meet link to join", "Join class")
    run.verdict(f"with no group link set, {who}'s Today tab has no button for a class group, nor any word of WhatsApp",
                not any("Open the class group" in text or "WhatsApp" in text for text in page), "a button or WhatsApp shows")
    wanted = ["NEXT CLASS", "Join class", "Your first class is free."]
    wrong = ["Something went wrong.", "This could not be loaded.", "The class link will appear here before class.", "Loading…"]
    missing = [w for w in wanted if w not in page] + [w for w in wrong if any(w in text for text in page)]
    run.verdict("and nothing on it is broken or empty: the next class to join, its sequence, the studio, no error",
                not missing, f"missing or wrong: {missing}")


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


def between(upper: str, text: str, lower: str) -> bool:
    """Whether the words `text` show below those holding `upper` and above those holding `lower`, on screen now."""
    at: dict[str, int] = {}
    for node, _ in p.nodes():
        for key in (upper, text, lower):
            if key in p.label(node):
                at.setdefault(key, p.center(node)[1])
    return len(at) == 3 and at[upper] < at[text] < at[lower]


def tappable_around(anchor: str, label: str) -> ET.Element:
    """The tappable element (a button, a chip) holding the words `label`, the first below `anchor`."""
    words = p.bounds(p.under(anchor, lambda n: p.label(n) == label, label))
    root = ET.fromstring(p.hierarchy())
    parents = {child: node for node in root.iter() for child in node}
    node = next(n for n in root.iter() if p.label(n) == label and p.bounds(n) == words)
    while node.get("clickable") != "true" and node in parents:
        node = parents[node]
    return node


def chosen(anchor: str, label: str) -> bool:
    """Whether the chip `label`, the first below `anchor`, is chosen. A chip tells it only by its colour, filled (green,
    or red for strain or pain) where one not chosen is outlined, so it is read off the screen: where its words are, a
    chosen chip is mostly its dark fill, one not chosen mostly the light page."""
    x1, y1, x2, y2 = p.bounds(p.under(anchor, lambda n: p.label(n) == label, label))
    screen = Image.open(io.BytesIO(subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, capture_output=True).stdout))
    box = list(screen.convert("L").crop((x1, y1, x2, y2)).getdata())
    return sum(v < 160 for v in box) > len(box) / 2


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


def card_header(starts_at: str) -> str:
    """The first line of a class's card on the teacher's Today tab: "Today · 7:00 AM"."""
    return f"{day_word(starts_at)} · {clock(starts_at)}"


def card_open(starts_at: str) -> bool:
    """Whether the card of the class that begins then is open: its length and Change time under its day and time, before
    the next card's. The page is moved so that they show."""
    header = card_header(starts_at)
    if header not in labels():
        p.scroll_to_top()
    y = p.center(p.find_scrolling(header, exact=True))[1]
    if y > 900:
        p.adb("shell", "input", "swipe", "540", str(y), "540", "600", "900")  # slowly, so that the page stops with the finger
        time.sleep(1)
    texts = labels()
    under = texts[texts.index(header) + 1:]
    following = next((i for i, text in enumerate(under) if re.search(r" · \d{1,2}:\d\d [AP]M$", text)), len(under))
    return "Change time" in under[:following]


def open_card(starts_at: str) -> bool:
    """Opens the card of the class that begins then with one tap, unless it is the open one. Whether it then showed from
    its day and time."""
    if card_open(starts_at):
        return True
    p.settle()  # a page still moving from a swipe spends the tap on stopping
    p.tap(card_header(starts_at), exact=True)
    time.sleep(1.5)
    shown = card_header(starts_at) in labels()
    if not card_open(starts_at):
        raise TimeoutError(f"a tap did not open the card of {card_header(starts_at)}")
    return shown


def class_cards() -> list[str]:
    """The batch of each class card on the teacher's Today tab, top to bottom: a card shows its day and time
    ("Today · 7:00 AM"), then its batch."""
    names = {b["name"]["en"] for b in BATCHES.values()}
    p.scroll_to_top()
    cards: list[tuple[str, str]] = []
    for _ in range(12):
        texts = labels()
        cards += [(when, name) for when, name in zip(texts, texts[1:])
                  if re.search(r" · \d{1,2}:\d\d [AP]M$", when) and name in names and (when, name) not in cards]
        if "CLASS LINKS AND GROUP" in texts:
            break
        p.scroll_down()
    p.scroll_to_top()
    return [name for _, name in cards]


def link_box(batch: str) -> str:
    """The label of a batch's everyday-link box on the teacher's Today tab, named with when the batch meets on the
    phone's clock: "Batch 1 · Tue, Thu, Sat 7:00 AM"."""
    return f"{batch_name(batch)} · {batch_times(batch)[0]}"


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


def add_to_calendar() -> None:
    """Taps "Add to my calendar" on the page, and answers what may come before the classes are in: Android's question,
    on a phone where the app was not allowed its calendar beforehand, and which calendar, on a phone with several."""
    y = p.center(p.find_scrolling("Add to my calendar", exact=True))[1]
    if y > 1300:  # low on the screen, where the app's own message lies over the card for a few seconds: brought higher
        p.adb("shell", "input", "swipe", "540", "1600", "540", str(1600 - (y - 1100)), "600")
        time.sleep(0.8)
    p.tap("Add to my calendar", exact=True)
    with contextlib.suppress(TimeoutError):
        p.tap("Allow", exact=True, timeout=2)
    with contextlib.suppress(TimeoutError):
        p.find("Which calendar?", timeout=2)
        p.tap_xy(*p.center(p.under("Which calendar?", lambda n: n.get("clickable") == "true", "a calendar to choose")))


def reminder_alarms() -> list[str]:
    """The alarms the phone holds for the app's reminder before class, as `dumpsys alarm` lists one still to come, on a
    line of its own: "tag=*walarm*:com.sattchittanand.yoga.CLASS_REMINDER". Android's source lists one taken away as
    well, in its history of removals, but inside a line ("[tag=… reason=…"), which is why the whole line is matched."""
    # v1.1: unverified until run (the line was seen for an alarm that is set; not what is left once one is taken away)
    return re.findall(rf"^\s*tag=\*w?alarm\*:{re.escape(REMINDER)}\s*$", p.adb("shell", "dumpsys", "alarm"), re.MULTILINE)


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


# ---- the recording and the report ----

class SideBySide:
    """Both screens recorded at once in parts that start together (screenrecord stops by itself after 3 minutes), each
    pulled into `out` as it ends; save() sets them side by side, the teacher on the left, into one video."""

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

    def save(self, name: str) -> None:
        self.stopping.set()
        self.thread.join()
        joined = []
        fit = "scale=540:1200:force_original_aspect_ratio=decrease,pad=540:1200:(ow-iw)/2:(oh-ih)/2:color=black,fps=24"
        for part in range(self.parts):
            teacher, student = (self.out / f"part{part}_{who}.mp4" for who in ("teacher", "student"))
            if not (teacher.exists() and student.exists()):
                continue
            joined.append(self.out / f"part{part}.mp4")
            subprocess.run(  # a part begun with the phone turned is landscape: each is fitted into the same frame
                ["ffmpeg", "-y", "-loglevel", "error", "-i", str(teacher), "-i", str(student), "-filter_complex",
                 f"[0:v]{fit}[a];[1:v]{fit}[b];[a][b]hstack=inputs=2:shortest=1[v]",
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
        f"the tag {TAGS[ASHA_TAG]}; {batch_name(NO_LINK)} has no everyday link, and Meera is moved there later; Kavya is "
        "left waiting",
        "- **Not tested:** the Ask tab, as Gemma needs a phone with 6 GB. The Hindi pass is screenshots only "
        "(41_hindi_*, 42_hindi_*, and the new screens' *_hi and *_mr), read by eye", "",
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
