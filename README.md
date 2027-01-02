# Satt Chitt Anand

**A yoga class tracker.** Students record every class, follow their progress pose by pose, and get their teacher's
feedback on any strain or pain. The teacher runs every batch from the same app and sees who needs attention first. It
works in English, Hindi and Marathi, with a private AI assistant that runs on the phone.

<p>
  <img src="docs/media/readme/class_loop.webp" width="100%" alt="Animation with sample data: a class in its yoga poses. One student's knee hurts in Vajrasana, and they mark strain or pain in the app. Their teacher replies, “Sit on a chair today.” They practise on a chair, and their month fills in beside the class.">
</p>

[![Latest release](https://img.shields.io/github/v/release/DhwaniMundra/satt_chitt_anand_yoga?label=release&color=3F5B45)](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest)
![Android 8 or later](https://img.shields.io/badge/Android-8%2B-3F5B45)
![English, Hindi, Marathi](https://img.shields.io/badge/languages-English%20%C2%B7%20%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80%20%C2%B7%20%E0%A4%AE%E0%A4%B0%E0%A4%BE%E0%A4%A0%E0%A5%80-3F5B45)

**[Download for Android](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest)** · [What is new in v1.2](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.2) · [Release log](#release-log)

## The problem

Online yoga classes run on a video call and a chat group. The call shows a teacher each pose, but not how it felt. One
class often holds several levels, from beginners to students managing knee, back or neck pain, so a strain or a pain
is the signal a teacher must not miss. Students want to see their own progress, in their own language, and to keep
their health private. Some join from abroad, where the class falls at another hour, and at a different one when their
clocks change.

The call and the chat run the class but keep little of it: the link gets buried, how each pose felt goes unsaid, and
nothing is remembered from week to week. Satt Chitt Anand keeps that record and turns it into feedback. Students
**record** each class and **track** their practice over time, and the teacher **replies** where it hurt.

The app was designed with Satt Chitt Anand Yoga Classes, an online studio that teaches live on Google Meet. Its
teacher and students have used it since November 2026 ([In class](#in-class)).

## What it does

<p>
  <img src="docs/media/screens/today.png" width="24%" alt="A student's Today tab: were you in class, the next class, its poses, the next seven days">
  <img src="docs/media/screens/pose.png" width="24%" alt="Trikonasana, its animation playing">
  <img src="docs/media/screens/month.png" width="24%" alt="The Practice tab's month: classes, practice on one's own, and strain or pain">
  <img src="docs/media/screens/ask.png" width="24%" alt="The Ask tab: Sadhana's answer on arthritis and Vajrasana, with the app's own card under it">
</p>

**For a student**
- **Joining:** a name, a phone number, the group code and the batch they prefer; the teacher confirms the batch. A
  photo and a few questions for the teacher are optional, at any time.
- **The Today tab:** the next class in their own time zone with its Meet link, and its poses in pictures, in the sequence
  of their level; each pose opens to a short animation and how to do it.
- **After class:** one tap for each pose and a flag for strain or pain. A student who did not check in says "I was there",
  then or up to 7 days later. Nobody is marked absent.
- **Class times:** the batch's classes in the phone's calendar, fixed to India time, and a reminder before each
  class.
- **The Practice tab:** practice on one's own, one pose at a time, with its animation or the teacher's video above the
  stopwatch; how each pose has gone, in class and alone, and what the teacher wrote; My month, a calendar of what was done.
- **The Ask tab:** Sadhana, a practice companion: an AI, Gemma 4, that runs on the phone and answers from their own practice
  and the studio's notes. "How is my Setu Bandhasana going?" What they and the teacher wrote is shown under the answer, as
  they typed it. Under an answer on health, the app's own card says who should skip what.

<p>
  <img src="docs/media/screens/insights.png" width="24%" alt="The teacher's Insights tab: strain or pain, mood before and after, the day's classes">
  <img src="docs/media/screens/batches.png" width="24%" alt="The Batches tab: each batch's days, time and students">
  <img src="docs/media/screens/students.png" width="24%" alt="The Students tab: who waits for a batch, and the list">
  <img src="docs/media/screens/library.png" width="24%" alt="The Library tab: the poses, each with its animation">
</p>

**For the teacher**
- **The Insights tab** opens first: strain or pain in the last two weeks and whose it is, mood before and after class,
  students in class each day, and today's classes. A class opens to its link, who checked in, and its sequence, which the
  teacher can change for that class alone, also while it runs.
- **The Batches tab:** add, change and delete batches. Before one is deleted, each of its students gets another.
- **The Students tab:** a directory with photos, batches and tags (Beginner, Intermediate, Advanced, Pain management); each
  student's page has their answers, their practice pose by pose, and the teacher's feedback on it. Placing and moving
  students; deactivating one who has left, with their practice kept.
- **The Library tab:** each pose's body parts, benefits and cautions, as drafts that students see only once the teacher
  confirms them; poses of the teacher's own; a 20-second video in place of an animation.

## Design decisions

| Choice | Why |
|---|---|
| **One tap per item:** still learning, with effort, steady or at ease, plus a flag for strain or pain | Seconds after class, in words a student would use. Strain leads the class review |
| **A privacy split.** The Gemma chat and health notes stay on the phone; check-ins, moods, reactions, notes on items, a student's answers and photo, and the teacher's feedback go to the studio's Sheet | The teacher needs the practice record. A health note leaves the phone only if its student shares it |
| **Gemma on the phone:** Gemma 4 E2B, a 2.6 GB opt-in download, with tools that see one student's data and do the sums in code | Questions never leave the phone. E2B matched the larger E4B. Left to add up rows itself, Gemma once got the sum wrong |
| **A Google Sheet as the backend**, under an Apps Script web app | Free, with nothing to run, and every table is a tab the studio can read and correct |
| **WhatsApp as one way to share.** A phone number is the account; shares go through Android's share sheet | The studio asked: a student may not use WhatsApp, and a class may keep in touch elsewhere |
| **The streak counted in classes** of the student's batch | Batches do not meet daily. Counted in days, a Mon, Wed, Fri student never had a streak above 1 |
| **Batches are times; a level is a tag** the teacher gives each student | The studio asked: a student who misses a class joins another, so every class holds several levels. The tag chooses the sequence each student sees |
| **Class times fixed to India time**, in the phone's own calendar and in a reminder from the app | A student abroad converted the time herself, missed a change of daylight saving time, and joined almost an hour late. The calendar entry moves by itself when her clocks change, and the studio needs no e-mail address |
| **Each class has its own sequence,** started from a set format and changed from the app, also during class | No two classes are the same, and the teacher changes them while teaching. Answers go by pose, so those already given stay; one on a pose taken out is still sent |
| **People's own words are shown, not retold** by the AI | Reading its answers showed Gemma changing the teacher's advice and calling a strain "slight". Under an answer, the app shows what each wrote |
| **Drawn animations until there is a video of the teacher.** 42 of 45 poses, breaths and meditations move; the three inversions have a still | The class asked for pictures in place of text. Inversions are for class, with the teacher, and a clip invites copying |
| **The app, not the AI, says who should skip what,** on a card under each answer about health | The AI may leave a line out. A caution must not depend on how an answer turns out |
| **The library's health texts are drafts until the teacher confirms them,** pose by pose | They were written with AI from published texts. A student should not follow a caution the teacher has not read |
| **Two limits after class:** 7 days to say "I was there" and how the poses went, 12 hours for the mood | Strain is still known days later. A mood remembered days later is not the mood after class |

Every decision, with the options considered: [`docs/decisions.md`](docs/decisions.md).

## What changed after launch

v1.0 was published on 21 November 2026, and about 20 people in four batches used it. v1.1 comes from that use.

| What the class showed | What was decided | In v1.1 |
|---|---|---|
| Every class has its own structure, and the teacher changes it while teaching | One list for each class, started from a set format ([30](docs/decisions.md)) | The teacher changes a class's poses from the app; students refresh and keep their answers |
| A student who misses a class joins another, so every class holds every level | A batch is a time; a level is a tag ([15, 25](docs/decisions.md)) | Batch 1, 2 and 3, by day and time; each student follows the sequence of their tag |
| Students wanted all of their practice in one place | Show what was done, never what was missed ([28](docs/decisions.md)) | My month, on the Practice tab |
| Signing up asked too much at once | Ask only what is needed ([26](docs/decisions.md)) | Name, phone, password, group code and preferred batch; the rest is optional |
| The studio told of a student abroad who had come almost an hour late, before the app, after a change of clocks | The phone keeps the time ([24](docs/decisions.md)) | The class in the phone's calendar, fixed to India time, with a reminder |

Reading the AI's answers led to one more change: what the teacher and the student wrote is shown as typed
([29](docs/decisions.md)). Nothing a student had recorded was lost in the move to v1.1 ([27](docs/decisions.md)).

v1.2 comes from the use of v1.1.

| What the class said | What was decided | In v1.2 |
|---|---|---|
| Too much text; an asana should have a picture, and a clip for practising alone | Drawn animations now, the teacher's own videos when there are any ([31, 35, 36](docs/decisions.md)) | A picture for every pose, a short animation for 42 of 45, a gentler one where the pain management sequence asks for less |
| A student should be able to check in after class, and say later how it went | 7 days for coming and for the poses, 12 hours for the mood ([37](docs/decisions.md)) | "Were you in class?" on the Today tab, and the last week's classes behind it |
| The teacher should run the batches, the students and the poses | From the app, with past practice always kept ([33, 34](docs/decisions.md)) | Four tabs: Insights, Batches, Students, Library |
| "Not yet" is a strange thing to say; the companion should be more of a person | Plain words, and a name ([16](docs/decisions.md)) | "Still learning"; Sadhana, who says she is an AI on the phone |

### How the animations were made

A script draws them all from one set of definitions ([`scripts/make_poses.py`](scripts/make_poses.py)): a figure with bones
of fixed length, moved from one position to the next. Code checks every frame: no part sinks into the mat or floats above it,
hands and feet stay where they are placed, limbs do not pass through each other, the neck stays within limits. Two reviews
compared the clips with the app's own words for each pose, the Common Yoga Protocol and other Indian texts, and their
corrections were made. **No yoga teacher or physiotherapist has checked them yet.**
More: [v1.2, how the animations were made](docs/iterations/v1.2.md#how-the-animations-were-made).

## How it was developed

Each round, a script tours the app on an emulator and asks Gemma the same questions. Every screen and answer is read,
and each finding is fixed, with a test where one fits. What testing changed before anyone in the class used the app:

- **Answers that hold in every language.** Every test answer is read, not only scored. All 17 of Gemma's early
  answers passed the automatic checks, yet reading showed Marathi ones changing facts from the studio's notes.
  Grounding Marathi answers in notes written in Marathi, and read by a second Marathi speaker, took the changed facts
  from 7 to 0 in the same test.
- **No wait after class.** On Google's server a save took 5 to 10 seconds, and once kept a button grey for 19. An
  answer is now saved on the phone at once and sent in the background, written once however often it is sent.
- **A backend the studio owns and can read.** A laptop had to stay on; a Google Sheet does not, and the studio can
  open it.
- **Any messaging app.** WhatsApp is one way to share and not a requirement, as the studio asked: a student may not
  use it.
- **Sums done in code, not by the model.** Gemma once read an average of 2.0 as "not yet"; its tools now hand it
  words, worked out in code.

The record: [iteration log](docs/iterations/README.md) · [evaluations, every answer](docs/evals/) ·
[decisions](docs/decisions.md) · [development](docs/DEVELOPMENT.md).

## Release log

| Version | Date | What is new |
|---|---|---|
| **[1.2](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.2)** | 1 January 2027 | Pictures and short animations of the poses; checking in after class, for a week; a photo; Sadhana, the companion; the teacher runs batches, students and a library of poses from the app |
| [1.1](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.1) | 23 December 2026 | The teacher changes a class while teaching; My month; classes in the phone's calendar; batches as times, levels as tags; a shorter sign-up; people's own words under the AI's answers |
| [1.0](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.0) | 21 November 2026 | The first version the class used: answers saved on the phone first, a breathing circle while connecting, one class moved to another time |
| [0.9.1](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v0.9.1) | 20 November 2026 | Test release: works without WhatsApp, the streak counted in classes |
| [0.9](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v0.9) | 19 November 2026 | First test release: batches, one tap for each asana, the teacher's feedback, Gemma on the phone |

Every change, version by version: [`CHANGELOG.md`](CHANGELOG.md).

## In class

About 20 people, the teacher and the students, have used the app since
[v1.0](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.0) on 21 November 2026, with their consent. The studio's Sheet records what the app is for
(attendance, moods, how each item went, strain or pain, notes on items, practice alone, the teacher's feedback). The
chat with the companion stays on the phones, and so do health notes unless a student shares one. The studio's backend has run
v1.2 since 1 January 2027, and the class has moved from the four level batches to the three by day and time
([how](appsscript/README.md#update-later)); each student's old level became their tag.

### Masked data: the first ten days

**This chart is not the class.** No row is a real student or a real class. A stand-in teacher and 19 stand-in students, from 21 to 30 November 2026, show the shape of ten days. The class's own record stays with the studio.

![Masked data: each class's mood before and after, by batch and day, and how the items went in class](docs/media/figures/masked_data.png)

The top shows each class's average mood before and after, by batch and day, on the days each batch meets. The bottom
shows how the items of the classes went on the app's scale, and how often a student turned on "Felt strain or pain".
A few small stories run through the rows, such as a knee in Ushtrasana that the teacher answers the same day. The
files and what each column means: [`docs/masked_data/`](docs/masked_data/).

## How it works

```mermaid
flowchart LR
    S[Student's phone<br/>the app + Gemma 4] -- "classes, check-ins,<br/>how each item went" --> B[Apps Script web app<br/>over a Google Sheet]
    T[Teacher's phone<br/>the app] -- "batches, links,<br/>feedback" --> B
    B --> O[The studio's Sheet<br/>tabs + a Dashboard]
    T -- "the class link,<br/>through the share sheet" --> W[The class's group<br/>on WhatsApp, or elsewhere]
    W --> S
```

- **The backend** is an Apps Script web app over a Google Sheet in the studio's Drive
  ([`appsscript/`](appsscript/README.md)).
- **The teacher's videos** go from the phone straight to the studio's Google Drive, and play inside the app. Not tried with a
  real upload yet.
- **Gemma 4 E2B runs on the phone.** Its tools hand it only that student's data, with the sums done in code. A phone
  with too little memory is told so.

## Careful with health

- Gemma never diagnoses, promises a cure or advises on medicine. Emergency signs get a fixed reply with 112 and
  Tele-MANAS (14416) before any model runs.
- What a student says about themselves, and their photo, are for them and the teacher; the Sheet's Dashboard shows the
  answers only as counts.
- **The benefits and cautions in the library** are drafts, written with AI from published texts, and students see a pose's only
  once the teacher has confirmed them. None is confirmed yet. **The cautions in the companion's notes**, and on the card
  "Before you try this" under its answers, come from the same kind of texts and are general guidance. The teacher has read the
  card's lines and agrees with them; thirteen were added after that, and the teacher has not answered on those yet,
  nor read the notes, from which the card takes ten poses' own cautions. No doctor or physiotherapist has read any of these
  texts.
- **How often Gemma is right**, read by hand: 18 of the 21 questions asked of every version, as in v1.1; 13 of 18 kept apart to
  test it, eight of them still new to it; and 6 of twelve new ones on a pose with an illness and on how to do a pose
  ([every answer](docs/evals/companion_v1.2_phone.md)). No answer offered a pose its notes leave out. Where it fails on the
  twelve, it is mostly by saying only to ask the doctor. Questions typed in Hindi or Marathi with Latin letters fail most. So
  nothing that matters depends on it: the app itself shows who should skip what, every strain, and what people wrote.
- The Marathi health notes were read by a second Marathi speaker before v1.2 added its cautions to them. Those cautions, the
  new Hindi notes, and the app's newest Hindi and Marathi lines were drafted with AI and wait for a native reader.

## Try it

The app for Android is on the [releases page](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest).
To run everything on the laptop that holds the toolchain:

```bash
scripts/demo.sh         # the dev backend on demo data, the 6 GB emulator with Gemma, and the app; demo.sh stop ends it
```

Password `demo123`: the teacher `9800000001`; students `9800000002` to `9800000006` and `9800000008`; `9800000007` is
waiting to be placed, and `9800000009` and `9800000010` are deactivated. The demo's people and practice are synthetic.

## Credits

Designed and directed by **Dhwani Mundra**: the brief, the product decisions, and every round of critique and changes.
The code, tours and evaluations were written with **Claude Code**, an AI coding agent, working from her direction.
Studio content: Satt Chitt Anand Yoga Classes.
