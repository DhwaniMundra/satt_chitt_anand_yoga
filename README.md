# Satt Chitt Anand

**A yoga class tracker.** Students record every class, follow their progress pose by pose, and get their teacher's
feedback on any strain or pain. The teacher runs every batch from the same app and sees who needs attention first. It
works in English, Hindi and Marathi, with a private AI assistant that runs on the phone.

[![Latest release](https://img.shields.io/github/v/release/DhwaniMundra/satt_chitt_anand_yoga?label=release&color=3F5B45)](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest)
![Android 8 or later](https://img.shields.io/badge/Android-8%2B-3F5B45)
![English, Hindi, Marathi](https://img.shields.io/badge/languages-English%20%C2%B7%20%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80%20%C2%B7%20%E0%A4%AE%E0%A4%B0%E0%A4%BE%E0%A4%A0%E0%A5%80-3F5B45)

**[Download for Android](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest)** · [Release log](#release-log) ·
[Watch the 2:43 film](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/download/v0.9.1/satt_chitt_anand_film_720p.mp4) (recorded on v0.9.1)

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
  <img src="docs/media/screens/today.png" width="24%" alt="A student's Today tab">
  <img src="docs/media/screens/after_class.png" width="24%" alt="After class: how each item went">
  <img src="docs/media/screens/month.png" width="24%" alt="My month: classes, practice on one's own, and strain or pain">
  <img src="docs/media/screens/ask.png" width="24%" alt="The Ask tab: Gemma on the phone">
</p>

**For a student**
- **Joining:** a name, a phone number, the group code and the batch they prefer; the teacher confirms the batch. A
  few questions for the teacher are optional, at any time.
- **The Today tab:** the next class in their own time zone, with the sequence of their level and the Meet link; after
  class, one tap per item and a flag for strain or pain.
- **Class times:** the batch's classes in the phone's calendar, fixed to India time, and a reminder before each
  class.
- **The Practice tab:** how each asana has gone, in class and alone, and what the teacher wrote; My month, a calendar of
  what was done; a stopwatch for practice on one's own.
- **The Ask tab:** Gemma 4 on the phone, answering from their own practice and the studio's notes: "How is my Setu
  Bandhasana going?" What they and the teacher wrote is shown under the answer, as they typed it.

<p>
  <img src="docs/media/screens/class_sequence.png" width="24%" alt="The teacher changes a class's poses">
  <img src="docs/media/screens/feedback.png" width="24%" alt="The teacher's feedback on an asana">
  <img src="docs/media/screens/review.png" width="24%" alt="A class's review, strain or pain first">
  <img src="docs/media/screens/insights.png" width="24%" alt="The Insights tab: mood before and after">
</p>

**For the teacher**
- **The Today tab:** a card per batch with the class's Meet link, to share anywhere; each student follows the sequence
  of their own tag, or the teacher chooses one for the whole class and changes its poses, also while the class runs;
  Change time moves one class.
- **The Students tab:** the batch a new student asked for and their answers; placing and moving students; a tag for
  each student's level (Beginner, Intermediate, Advanced, Pain management), which the student also sees; feedback on
  any asana.
- **The Insights tab:** mood before and after each class, and how each class went, strain or pain first.

## Design decisions

| Choice | Why |
|---|---|
| **One tap per item:** not yet, with effort, steady or at ease, plus a flag for strain or pain | Seconds after class, in words a student would use. Strain leads the class review |
| **A privacy split.** The Gemma chat and health notes stay on the phone; check-ins, moods, reactions, notes on items, a new student's answers and the teacher's feedback go to the studio's Sheet | The teacher needs the practice record. A health note leaves the phone only if its student shares it |
| **Gemma on the phone:** Gemma 4 E2B, a 2.6 GB opt-in download, with tools that see one student's data and do the sums in code | Questions never leave the phone. E2B matched the larger E4B. Left to add up rows itself, Gemma once got the sum wrong |
| **A Google Sheet as the backend**, under an Apps Script web app | Free, with nothing to run, and every table is a tab the studio can read and correct |
| **WhatsApp as one way to share.** A phone number is the account; shares go through Android's share sheet | The studio asked: a student may not use WhatsApp, and a class may keep in touch elsewhere |
| **The streak counted in classes** of the student's batch | Batches do not meet daily. Counted in days, a Mon, Wed, Fri student never had a streak above 1 |
| **Batches are times; a level is a tag** the teacher gives each student | The studio asked: a student who misses a class joins another, so every class holds several levels. The tag chooses the sequence each student sees |
| **Class times fixed to India time**, in the phone's own calendar and in a reminder from the app | A student abroad converted the time herself, missed a change of daylight saving time, and joined almost an hour late. The calendar entry moves by itself when her clocks change, and the studio needs no e-mail address |
| **Each class has its own sequence,** started from a set format and changed from the app, also during class | No two classes are the same, and the teacher changes them while teaching. Answers go by pose, so those already given stay; one on a pose taken out is still sent |
| **People's own words are shown, not retold** by the AI | Reading its answers showed Gemma changing the teacher's advice and calling a strain "slight". Under an answer, the app shows what each wrote |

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
([29](docs/decisions.md)). Nothing a student had recorded is lost in the move to v1.1 ([27](docs/decisions.md)).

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
| **[1.1](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.1)** | 23 December 2026 | The teacher changes a class while teaching; My month; classes in the phone's calendar; batches as times, levels as tags; a shorter sign-up; people's own words under the AI's answers |
| [1.0](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.0) | 21 November 2026 | The first version the class used: answers saved on the phone first, a breathing circle while connecting, one class moved to another time |
| [0.9.1](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v0.9.1) | 20 November 2026 | Test release: works without WhatsApp, the streak counted in classes |
| [0.9](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v0.9) | 19 November 2026 | First test release: batches, one tap for each asana, the teacher's feedback, Gemma on the phone |

Every change, version by version: [`CHANGELOG.md`](CHANGELOG.md).

## In class

About 20 people in the four batches, the teacher and the students, have used
[v1.0](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.0) since 21 November 2026, with their consent. The studio's Sheet records what the app is for
(attendance, moods, how each item went, strain or pain, notes on items, practice alone, the teacher's feedback). The
Gemma chat stays on the phones, and so do health notes unless a student shares one. v1.1 is live: the
studio's backend has run it since 24 December 2026. The class moves to the three new batches next
([how](appsscript/README.md#update-later)), and the four level batches then become each student's tag.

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
- **Gemma 4 E2B runs on the phone.** Its tools hand it only that student's data, with the sums done in code. A phone
  with too little memory is told so.

## Careful with health

- Gemma never diagnoses, promises a cure or advises on medicine. Emergency signs get a fixed reply with 112 and
  Tele-MANAS (14416) before any model runs.
- What a student says about themselves is for them and the teacher; the Sheet's Dashboard shows it only as counts.
- **How often Gemma is right:** read by hand, 18 of 21 answers hold, and 12 of 18 to questions it had not been tried on
  ([every answer](docs/evals/companion_v1.1_phone.md)). Questions typed in Hindi or Marathi with Latin letters fail most.
  So nothing that matters depends on it: the app itself shows every strain, and what people wrote.
- The Marathi health notes were read by a second Marathi speaker. The app's newest Hindi and Marathi lines wait for a
  native reader.

## Try it

The app for Android is on the [releases page](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest).
To run everything on the laptop that holds the toolchain:

```bash
scripts/demo.sh         # the dev backend on demo data, the 6 GB emulator with Gemma, and the app; demo.sh stop ends it
```

Password `demo123`: the teacher `9800000001`; students `9800000002` to `9800000006` and `9800000008`; `9800000007` is
waiting to be placed. The demo's people and practice are synthetic.

## Credits

Designed and directed by **Dhwani Mundra**: the brief, the product decisions, and every round of critique and changes.
The code, tours and evaluations were written with **Claude Code**, an AI coding agent, working from her direction.
Studio content: Satt Chitt Anand Yoga Classes.
