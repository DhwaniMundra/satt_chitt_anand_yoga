"""Walks through the app on the emulator and saves the same screenshots and two screen recordings every time,
so each iteration can be compared with the last: screenshots in .local/visualization/viz_v0.9/screens/<version>/,
each with the screen's UI dump beside it (<name>.xml, every element's bounds), and recordings and their small copies in
viz_v0.9/tours/ (gitignored; scripts/make_figures.py turns the best of it into the committed GIFs and contact sheets
in docs/media/). It prints what the edges of a scrolling list cut through in any shot.

Needs: `source scripts/env.sh`, the 6 GB emulator running (SCA_AVD=sca_phone_big scripts/run_emulator.sh) with
Gemma downloaded in Ask, and nothing else on the dev backend's port (8000, or PORT: the debug APK must be built for the
same one, -PscaServer=http://10.0.2.2:<PORT>). The tour starts the dev backend on a fresh copy of the synthetic demo
(data/tour.json), where Meera and Priya joined today's class of Batch 1 and said how it went. Asha joins it in the
tour and says how it went, which she can from the end of a class until 12 hours after: from 8:00 to 19:55 in India
that class is the batch's own, at 7:00; at another hour the demo gives it a time of its own, two hours or so before now
(class_time()), so the tour runs at any hour from 1:00 in India. It adds
a class of Batch 1 under way, for the before-class check-in, and starts the app signed out with no chat or notes, so a
second run shows the same screens. The app is given its notifications and the calendar beforehand, so no system
question covers a screen, and a local calendar is made on the emulator if it has none.

The story, in the order it is shot, each screen holding what came before it: the batches a new student chooses from
(02b); Asha's day, the sequence of her next class and a pose of it, her class and how it went, her calendar, her
reminder and the classes of the last seven days (03-06f); the studio's page (17b); Neha, waiting to be placed in the
batch she asked for, adds to what she told the teacher about herself (21-23b); the teacher lands on Insights (24), shares
a class and changes the sequence of the one under way (25-26c), opens the batches and a new one (26d-26f), finds Neha
in the list, gives her the tag her answers point to and confirms her batch (27-29), changes Rohan's tag and moves him to
another batch (30, 30b), sees who is deactivated (30c), reads the class's review and the strains of two weeks and writes
to Asha about the strain she felt (31-34), and opens the library, a pose whose benefits are a draft, and confirms it
(35-35c); Neha placed (27b); then Asha: the class the teacher changed (06c), her practice with the teacher's word, a
practice on her own with the stopwatch, her practice after it and her month, with today opened and the month before
(07-12e), Sadhana on her own asana (what her answer misreads of the data is printed), asked to remember her
wrists and about her week (13-15b), Me, and that note shared (16-17), and Hindi and Marathi (18-20b), the teacher's
Insights and Library too (36, 36b).

With a video, the teacher also gives it to a pose, and Asha sees it there (35d-35g): one the teacher has made and wants
shown, as nothing else may stand in for it.

Usage: python3 scripts/capture_tour.py v1.2 [--release <a release APK for the emulator>] [--video <a video of a pose, an mp4>]
With a release APK, signed with the debug build's key, that build is shown: the debug one is started afresh first, as only
there can the app be cleared and Gemma's download kept, and the release goes over it.
"""

import argparse
import os
import re
import subprocess
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path

import phone as p
import viz

ROOT = Path(__file__).resolve().parents[1]
APK = ROOT / "android" / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
FIRST = "Vibhagiya Shvasana"  # the first pose of the Intermediate sequence, Asha's
FILMED = "Trikonasana"  # the pose given the teacher's video, in that sequence
STUDENT = ("9800000002", "demo123")
WAITING = ("9800000007", "demo123")  # Neha, who has told the teacher about herself and waits to be placed
TEACHER = ("9800000001", "demo123")


INDIA = timezone(timedelta(hours=5, minutes=30))


def main(version: str, release: Path | None, video: Path | None) -> None:
    os.environ["SCA_DEMO_CLASS_AT"] = class_time()  # scripts/seed_demo.mjs reads it
    with p.dev_backend(ROOT / "data" / "tour.json", demo=True):
        # Under way 5 minutes (the schedule drops a made-up class still to come): the check-in is open, the after-class
        # question not yet. Asha skips the mood, so it stays out of Insights.
        p.add_class("batch_1", -5)
        tour(version, release, video)


def tour(version: str, release: Path | None, given: Path | None) -> None:
    out = viz.fresh_screens(version)  # swapped in for screens/<version>/ at the end of a run that succeeds

    def shot(name: str) -> None:
        p.screenshot(out / f"{name}.png")  # at the phone's own size, for the film's close-ups
        xml = p.hierarchy()  # and beside it every element's bounds, for the film's checks of where rings and crops go
        (out / f"{name}.xml").write_text(xml, encoding="utf-8")
        for cut in p.cut_at_edges(xml):
            print(f"{name}: {cut}")

    def log_in(number: str, password: str) -> None:
        p.tap("Log in", exact=True)
        p.type_into("Phone number", number)
        p.type_into("Password", password)
        p.hide_keyboard()
        p.tap("Log in", exact=True, last=True)  # the button under the form, not the switch above it
        time.sleep(3)

    def log_out(teacher: bool = False) -> None:
        p.tab("Insights" if teacher else "Me")
        if teacher:
            p.scroll_to_top()
            p.tap("Settings", exact=True)
        p.tap_scrolling("Log out", exact=True)
        time.sleep(1.5)

    def month(name: str, lang: str = "en") -> None:
        before = p.words(lang)["previous_month"]
        p.find_scrolling(before)
        for _ in range(2):  # most of the way, then the rest
            bring(before, 250)
        shot(name)

    def sequence() -> None:
        p.tab("Today")
        p.tap_scrolling(" sequence")  # "Today's sequence", "Next class's sequence"
        p.find("tap one to see it")

    def student(name: str) -> None:
        p.tab("Students")
        p.tap_scrolling(name, exact=True)
        p.find(f"Call {name}", exact=True)
        time.sleep(2)  # the photo, and how each pose went

    p.install(APK)
    p.launch(fresh=True)
    if release:
        p.install(release)
    p.allow_reminders_and_calendar()
    p.test_calendar()
    p.adb("shell", "cmd", "alarm", "set-timezone", "Asia/Kolkata")
    p.adb("shell", "cmd", "statusbar", "collapse")  # a notification shade left open would cover the app
    p.demo_mode()
    p.launch()

    # ---- Asha: her day and today's class ----
    video = p.Recording(viz.tours(version) / f"student_tour_{version}.mp4")
    shot("01_welcome")
    p.tap("I'm a student")
    shot("02_signup")
    p.find_scrolling("Batch 3")
    shot("02b_signup_batches")  # a new student chooses a batch by its days and time; the teacher confirms it
    p.scroll_to_top()
    log_in(*STUDENT)
    shot("03_today")  # a class she has not checked in to: "Were you in class?"; then the one under way
    sequence()
    shot("03b_sequence")
    p.tap(FILMED, exact=True)
    time.sleep(3)
    shot("03c_pose")  # its animation, how much, and how to do it
    p.tab("Today")
    p.scroll_to_top()
    p.tap("Join class")
    shot("04_checkin_before")
    p.tap("Skip", exact=True)
    time.sleep(3)
    p.join_class(STUDENT[0], todays_class(), 2)  # she joined today's earlier class; the film tells it as this one
    p.launch()  # back from the Meet link in the browser, the class over
    shot("04b_how_did_it_go")
    p.tap(f"Tell {p.TEACHER_NAME}", exact=True)
    time.sleep(1.5)
    p.tap("Good", exact=True)  # the after-class mood, by its spoken label
    shot("05_after_class")
    p.tap_under(FIRST, "Steady")
    p.tap_under("Surya Namaskar", "With effort")
    p.tap_under("Surya Namaskar", "Strain or pain")
    p.tap_under("Surya Namaskar", "Add a note")
    p.type_under("Surya Namaskar", "Wrists ached in the plank; rested after round three")
    p.tap_under("Virabhadrasana", "At ease")
    p.frame(FIRST, "Virabhadrasana")  # the first pose's card starts the screen, the mood card above it out of sight
    shot("05a_after_class_items")
    p.tap_scrolling("Done", exact=True)
    time.sleep(2)
    shot("06_after_sent")
    p.find_scrolling("Reminder", exact=True)
    shot("06d_today_below")  # the sequence, the next seven days, and what the tab offers
    p.tap("Calendar", exact=True)  # her batch's classes as one repeating entry, fixed to India's time
    p.tap("Add to my calendar", exact=True)
    time.sleep(6)  # "Your classes are in your calendar" shows at the foot of the screen and goes
    p.tap_scrolling("Calendar", exact=True)
    time.sleep(1)
    shot("06b_class_times")  # "In your calendar"
    print(f"06b_class_times: the phone's calendar holds {p.calendar_events()}")
    p.back()
    p.tap_scrolling("Reminder", exact=True)
    time.sleep(1)
    shot("06e_reminder")
    p.back()
    p.tap_scrolling("Earlier classes", exact=True)
    time.sleep(1)
    shot("06f_earlier_classes")
    p.tab("Studio")
    time.sleep(1)
    shot("17b_studio")
    video.stop()
    log_out()

    # ---- Neha, waiting to be placed in the batch she asked for, adds to what she told the teacher about herself ----
    p.tap("I'm a student")
    log_in(*WAITING)
    shot("21_waiting")  # the batch she asked for, with when it meets
    try:
        p.tap(f"what you told {p.TEACHER_NAME}", timeout=6)  # "Change or add to …": the demo has her answers already
    except TimeoutError:
        p.tap(f"Tell {p.TEACHER_NAME} about yourself")
    time.sleep(2)
    shot("22_intake")  # her answers, as she gave them
    p.find_scrolling("Try a few poses", exact=True)
    bring("Try a few poses", 250)
    shot("23_intake_poses")
    p.tap_scrolling(f"Send to {p.TEACHER_NAME}", exact=True)
    time.sleep(1.3)
    shot("23b_intake_thanks")  # "Thank you. The teacher can see your answers now."
    time.sleep(3)
    log_out()

    # ---- the teacher: Insights and the day's classes, the batches, the students, the library ----
    video = p.Recording(viz.tours(version) / f"teacher_tour_{version}.mp4")
    p.tap("I'm the teacher")
    log_in(*TEACHER)
    p.find("Students in class each day", timeout=30)
    shot("24_insights")
    p.find_scrolling("What students wrote", exact=True)
    shot("24b_insights_classes")  # the day's classes, and what opens from here
    p.scroll_to_top()
    p.tap_scrolling("with the class")  # the next class's button, by its spoken name: "Share Batch 1 with the class"
    time.sleep(2.5)
    shot("25_teacher_share")  # the message names the batch
    p.back()
    time.sleep(1)
    p.tap_scrolling("Live now", exact=True)  # the class under way
    p.find("Sequence", exact=True)
    time.sleep(2)
    shot("25b_class")
    p.tap("Change", exact=True)
    p.tap("Intermediate", exact=True, last=True)  # each student follows their own tag: the format to start from
    p.tap_scrolling(FIRST, exact=True)
    p.tap("Add a pose after this", exact=True)
    p.type_into("Search by name", "vajra")
    p.hide_keyboard()
    p.tap("Vajrasana", exact=True)
    shot("26b_change_sequence")  # the pose just added, open: how much, up, down, another after it, out
    p.tap("Save", exact=True)
    time.sleep(6)  # "Saved" shows at the foot of the screen and goes
    shot("26c_class_sequence")  # the class's own list on its page, and the format it came from
    p.tab("Batches")
    time.sleep(2)
    shot("26_teacher_batches")
    p.tap("Batch 1", exact=True)
    time.sleep(1)
    shot("26d_batch")
    p.tap("Delete batch", exact=True)
    time.sleep(1)
    shot("26e_delete_batch")  # asks where its students go; left as it is
    p.back()
    p.tab("Batches")
    p.tap("New batch", exact=True)
    time.sleep(1)
    shot("26f_new_batch")
    p.tab("Students")
    time.sleep(2)
    shot("27_students")  # a directory; Neha waits above it
    student("Neha Rao")
    shot("27a_student_waiting")  # the batch she asked for, and the tag her answers point to
    p.tap_scrolling("See all", exact=True)
    time.sleep(1)
    shot("28_students_intake")
    p.scroll_to_top()
    p.tap("Give Pain management", exact=True)  # she will see its sequence
    time.sleep(2.5)
    p.tap("Place Neha Rao", exact=True)
    p.type_into("Note for yourself (optional)", "Knee pain on stairs; start with the gentle sequence")
    p.hide_keyboard()
    shot("28b_place_student")  # the batch she asked for chosen already
    p.tap("Place in Batch 2", exact=True)
    time.sleep(2.5)
    shot("29_student_placed")
    student("Rohan Desai")
    p.tap("Change: Tag", exact=True)
    time.sleep(1)
    shot("29b_tags")
    p.tap("Intermediate", exact=True, last=True)  # he has moved up: from now he sees the Intermediate sequence
    time.sleep(2.5)
    p.tap("Move Rohan Desai", exact=True)
    p.tap("Batch 2", exact=True)
    p.type_into("Note for yourself (optional)", "Mid-mornings from this week; his shifts changed")
    p.hide_keyboard()
    shot("30_move_batch")
    p.tap("Move to Batch 2", exact=True)
    time.sleep(2.5)
    shot("30b_rohan_moved")
    p.tab("Students")
    p.tap("Deactivated ")
    time.sleep(1)
    shot("30c_deactivated")
    p.tab("Insights")
    p.scroll_to_top()
    p.tap("Strain or pain", exact=True)
    time.sleep(1)
    shot("33_strains")
    p.tab("Insights")
    p.tap_scrolling("How classes went", exact=True)
    time.sleep(1)
    shot("33b_classes_went")
    p.tap(" joined")  # the latest class held: today's
    p.find("said how it went")
    time.sleep(1)
    shot("34_class_review")  # strain or pain first: Asha's wrists in Surya Namaskar
    student("Asha Kulkarni")
    shot("31_asha")
    p.find_scrolling("How each pose went")
    p.tap("All", exact=True)
    time.sleep(1)
    shot("31b_asha_items")
    p.tap_scrolling("Surya Namaskar", exact=True)
    time.sleep(2)
    p.type_into("Write to Asha", "Use a hot or cold compress and rest in a relaxed pose. Skip what strains your wrists for a few days.")
    p.hide_keyboard()
    p.tap("Send", exact=True)
    time.sleep(2)
    p.scroll_to_top()
    shot("32_feedback_sent")  # "You wrote", an answer to her strain
    p.tab("Library")
    time.sleep(2)
    shot("35_library")
    p.type_into("Search ", "triangle")
    p.hide_keyboard()
    p.tap(FILMED, exact=True)
    time.sleep(3)
    shot("35b_pose_draft")  # its animation, and benefits no student sees yet
    p.tap_scrolling("Confirm", exact=True)
    p.find("Students see this")
    p.find_scrolling("Change: Cautions")
    time.sleep(5)  # "Students see it now" shows at the foot of the screen and goes
    shot("35c_pose_confirmed")
    if given:
        p.give_media(given)
        p.scroll_to_top()
        p.tap("Replace with your video", exact=True)
        p.pick_media("Video")
        shot("35d_video_picked")
        p.tap("Upload", exact=True)
        p.find("Uploading", timeout=180)
        p.scroll_to_top()
        shot("35e_video_uploading")
        p.find("Delete your video", timeout=180)
        time.sleep(3)
        shot("35f_video_given")
    video.stop()
    log_out(teacher=True)

    # ---- Neha, placed ----
    p.tap("I'm a student")
    log_in(*WAITING)
    shot("27b_neha_today")  # the class of her batch, after the teacher placed her, with the sequence of her tag
    log_out()

    # ---- Asha: the class the teacher changed, and her practice, with the teacher's word on Surya Namaskar ----
    p.tap("I'm a student")
    log_in(*STUDENT)
    sequence()
    shot("06c_sequence_changed")  # the class under way, on the list the teacher changed, with Refresh
    if given:
        p.tap_scrolling(FILMED, exact=True)
        p.tap(f"Video: {FILMED}", exact=True)
        time.sleep(4)
        shot("35g_student_video")
    p.tab("Practice")
    time.sleep(2)
    shot("07_practice")
    p.find_scrolling("How each pose went", exact=True)
    shot("07b_practice_poses")
    p.tap("All", exact=True)
    time.sleep(1)
    shot("07c_all_poses")
    p.tap_scrolling("Surya Namaskar", exact=True)
    time.sleep(2)
    shot("08_item_history")  # the teacher's note, and her strain in today's class

    # ---- Asha: on her own, with the stopwatch ----
    p.tab("Practice")
    p.scroll_to_top()
    p.tap("Practise on your own")
    time.sleep(1)
    p.type_into("Search by name", "vajra")
    p.hide_keyboard()
    p.tap("Vajrasana", exact=True)
    p.tap("Clear the search", exact=True)
    p.type_into("Search by name", "cobra")
    p.hide_keyboard()
    p.tap("Bhujangasana", exact=True)
    p.tap("Clear the search", exact=True)
    time.sleep(1)
    shot("09_solo_choose")
    p.tap("Start (2)", exact=True)
    time.sleep(2)
    p.tap("Start the stopwatch")
    time.sleep(39)
    shot_at = time.time()
    shot("10a_solo_running")  # about 0:40, the animation beside it
    time.sleep(50 - (time.time() - shot_at))  # a hold of about a minute and a half, the dump's seconds included
    p.tap("Pause the stopwatch")
    p.tap_scrolling("Steady", exact=True)
    p.tap_scrolling("Add a note", exact=True)
    p.type_under("Add a note", "Cushion under the ankles; no knee pain")
    shot("10_solo_item")
    p.tap("Next pose", exact=True)
    p.tap("Start the stopwatch")
    time.sleep(40)
    p.tap("Pause the stopwatch")
    p.tap_scrolling("At ease", exact=True)
    p.tap("Finish", exact=True)
    time.sleep(1.3)
    shot("11_solo_saved")
    time.sleep(4)
    p.find_scrolling("How each pose went", exact=True)
    p.tap("All", exact=True)
    p.tap_scrolling("Vajrasana", exact=True)
    time.sleep(2)
    shot("12_history_solo")  # this practice the latest
    p.tab("Practice")
    time.sleep(2)
    shot("12b_practice_after_solo")  # as 07, with this practice counted
    month("12c_month")
    p.tap("Today. Class. On your own. Strain or pain")  # today, as it is spoken: all she did in this tour
    shot("12d_month_day")  # under the grid: the class with its moods, the practice, and what had strain
    p.tap("Previous month", exact=True)
    shot("12e_month_before")

    # ---- Asha: Sadhana and Me ----
    p.tab("Ask")
    p.find("My next class?", timeout=600)  # Gemma starts on the first visit
    shot("13_ask")
    p.tap_chip(p.own_asana(STUDENT[0], "en"), among="My next class?")  # the one that most needs attention: Surya Namaskar
    p.find("Looked at that asana", timeout=180)
    chat = p.conversation()
    answer = " ".join(chat[1:next(i for i, text in enumerate(chat) if "Looked at that asana" in text)])
    wrong = misreadings(answer)
    print(f"14_ask_asana: {'holds' if not wrong else 'wrong: ' + '; '.join(wrong)}\n  {answer}")
    if not any(text.startswith(f"{p.TEACHER_NAME} wrote · ") for text in chat):
        print("14_ask_asana: no card with the teacher's words under the answer")
    p.scroll_to_top()
    shot("14_ask_asana")  # the question, the answer, and the app's own card: her answers, her note and his words, as typed
    p.type_into("Ask Sadhana", "Please remember that my wrists ache after planks.")
    shot("14a_ask_typing")  # the box stays above the keyboard
    p.tap("Send", exact=True)
    p.find("Saved a note", timeout=180)
    p.hide_keyboard()
    time.sleep(1)
    shot("15_ask_remember")
    p.tap_chip("My week?", among="My next class?")
    p.find("Strain or pain in these days", timeout=180)  # the app's own card: every strain in the days the answer looked at
    time.sleep(1)
    shot("15b_ask_week")
    p.tab("Me")
    time.sleep(1.5)
    shot("16a_me")  # her photo, her batch and her tag
    p.find_scrolling("Log out", exact=True)
    p.scroll_down()
    shot("17_me_privacy")
    p.scroll_to_top()
    p.tap_scrolling("Health notes", exact=True)
    p.find("plank")  # in the words Gemma saved it in
    shot("16_health_notes")
    p.tap(f"Share with {p.TEACHER_NAME}", exact=True)
    time.sleep(1)
    shot("16c_share_asks")
    p.tap("Share", exact=True)  # in the dialog that asks first
    time.sleep(1.3)
    shot("16b_note_shared")

    # ---- Asha: Hindi and Marathi ----
    hindi, marathi = p.words("hi"), p.words("mr")
    p.set_language("hi")
    p.tab(hindi["tab_today"])
    time.sleep(1.5)
    shot("18_today_hindi")
    p.tap_scrolling(hindi["calendar"], exact=True)
    time.sleep(1)
    shot("18b_class_times_hindi")
    p.back()
    p.tab(hindi["tab_practice"])
    time.sleep(2)
    month("18c_month_hindi", "hi")
    p.tab(hindi["tab_ask"])
    p.clear_chat("hi")  # the English conversation stays on the phone; cleared, the Hindi one starts afresh
    p.tap_chip(p.own_asana(STUDENT[0], "hi"), among=hindi["sugg_class"])
    p.find(hindi["tool_progress"], timeout=180)
    time.sleep(1)
    shot("19_ask_hindi")
    p.set_language("mr", now="hi")
    p.tab(marathi["tab_practice"])
    time.sleep(2)
    shot("20_practice_marathi")
    month("20b_month_marathi", "mr")
    p.set_language("en", now="mr")
    log_out()

    # ---- the teacher in Hindi and Marathi ----
    p.tap("I'm the teacher")
    log_in(*TEACHER)
    p.set_language("hi", teacher=True)
    p.tab(hindi["tab_insights"])
    time.sleep(2)
    shot("36_insights_hindi")
    p.set_language("mr", now="hi", teacher=True)
    p.tab(marathi["tab_library"])
    time.sleep(2)
    shot("36b_library_marathi")
    p.set_language("en", now="mr", teacher=True)
    log_out(teacher=True)

    for name in ("student_tour", "teacher_tour"):
        make_small(viz.tours(version) / f"{name}_{version}.mp4", viz.tours(version) / f"{name}_{version}_small.mp4")
    viz.keep_screens(version)
    print(f"saved to {viz.screens(version)}")


def class_time() -> str:
    """When today's class of Batch 1 began, in India ("07:00"), the one Asha says how it went: the batch's own time
    while that class can still be answered (from its end until 12 hours after it), else the half hour two hours or so
    before now."""
    now = datetime.now(INDIA)
    usual = now.replace(hour=7, minute=0, second=0, microsecond=0)
    if usual + timedelta(minutes=60) <= now <= usual + timedelta(hours=12, minutes=50):
        return "07:00"
    start = now - timedelta(hours=2)
    start = max(start.replace(minute=30 if start.minute >= 30 else 0, second=0, microsecond=0), now.replace(hour=0, minute=0, second=0, microsecond=0))
    if now - start < timedelta(hours=1):
        raise SystemExit("the tour needs a class that is over, earlier today in India: run it from 1:00 in India on")
    return f"{start:%H:%M}"


def todays_class() -> str:
    """The start of today's class of Batch 1 in India (class_time()), in UTC, as the dev backend takes it."""
    hour, minute = map(int, os.environ["SCA_DEMO_CLASS_AT"].split(":"))
    return datetime.now(INDIA).replace(hour=hour, minute=minute, second=0, microsecond=0).astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def bring(text: str, y: int) -> None:
    """Scrolls so the element showing `text` sits at height `y` on the screen: a slow swipe, so the page stops there."""
    _, at = p.center(p.find(text))
    p.adb("shell", "input", "swipe", "540", "1200", "540", str(max(150, min(2200, 1200 + y - at))), "1500")
    time.sleep(1)


def misreadings(answer: str) -> list[str]:
    """Where an answer about Asha's Surya Namaskar parts from her data: at ease twice, then steady, then today with
    effort and a strain, whose note is on the card and not Gemma's to tell. Leaving one out is wrong, and so are words
    for the strain that the data does not hold, and counts that do not add up. Empty when nothing is found; read it as
    well."""
    text = answer.lower()
    wrong = [f"leaves out {what}" for what, words in (
        ("at ease", ("at ease",)), ("steady", ("steady",)), ("with effort", ("effort",)), ("the strain", ("strain", "pain")))
        if not any(w in text for w in words)]
    wrong += [f"says '{w}'" for w in ("slight", "mild", "minor", "a little", "a bit", "small", "severe", "always") if w in text]
    for sentence in re.split(r"(?<=[.!?])\s+", text):
        if re.search(r"\b(two|twice|both|three|all)\b(?:(?!ease)[^.;]){0,40}\bsteady\b|\bsteady\b[^.;]{0,20}\b(twice|two times|both)\b",
                     sentence):
            wrong.append(f"counts steady more than once: '{sentence}'")
        if re.search(r"\b(three|3|all|every)\b(?:(?!steady)[^.;]){0,40}\bat ease\b|\bat ease\b[^.;]{0,25}\b(three|3|all|every)\b", sentence):
            wrong.append(f"counts at ease more than twice: '{sentence}'")
    return wrong


def make_small(video: Path, small: Path) -> None:
    """A 540 px copy, the source for the GIFs and the narrated video."""
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(video), "-vf", "scale=540:-2,fps=24", "-c:v", "libx264",
                    "-crf", "30", "-preset", "slow", "-an", "-movflags", "+faststart", str(small)], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("version")
    parser.add_argument("--release", type=Path)
    parser.add_argument("--video", type=Path)
    args = parser.parse_args()
    main(args.version, args.release, args.video)
