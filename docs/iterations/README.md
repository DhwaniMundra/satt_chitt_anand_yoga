# How we iterate

Every version goes round the same loop, and every round leaves evidence in this folder.

```mermaid
flowchart LR
    A[Brief or finding] --> B[Build]
    B --> C[Tour on the emulator<br/>scripts/capture_tour.py]
    B --> D[Companion evaluation<br/>scripts/eval_phone.py]
    C --> E[Critique: read every screen<br/>and every answer]
    D --> E
    E --> F[Findings, fixes, tests]
    F --> B
```

1. **Build** from the brief, or from the last round's findings (including outside reviews).
2. **Tour.** `scripts/capture_tour.py <version>` drives the app on the emulator through the same steps every
   time (signing up with a preferred batch, a student's class, how it went, her class times and calendar, her practice
   and an asana's history, practice on her own, Ask, Me, Hindi and Marathi, a student waiting to be placed, then the
   teacher's screens) and saves screenshots and two screen recordings locally
   (`.local/visualization/`). `scripts/make_figures.py` turns
   each tour into one contact sheet in [`docs/media/iterations/`](../media/iterations/), so versions can be compared
   side by side.
3. **Evaluate the companion.** `scripts/eval_phone.py` asks Gemma, in the app on the phone, a fixed set of
   questions in English, Hindi and Marathi, runs coarse automatic checks, and writes every answer to `docs/evals/`.
   (Up to v0.6 the evaluations ran on the laptop's server, which v0.9 retired.) The checks only catch obvious
   failures; a person reads every answer.
4. **Critique.** Look at every screenshot and read every answer as a student would. Each problem becomes a finding
   with the image or answer that shows it.
5. **Fix and lock in.** Each fix gets a test where one is possible, so the same problem cannot quietly return
   (for example, every suggested question is tested in all three languages).

The people, check-ins and comments in the screenshots are demo data.

## What testing changed before the class used it

Each round, a script tours the app on an emulator and asks Gemma the same questions. Every screen and answer is read,
and each finding is fixed, with a test where one fits.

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

## What the class changed

v1.0 was published on 21 November 2026, and about 20 people in four batches used it. v1.1 comes from that use.

| What the class showed | What was decided | In v1.1 |
|---|---|---|
| Every class has its own structure, and the teacher changes it while teaching | One list for each class, started from a set format ([30](../decisions.md)) | The teacher changes a class's poses from the app; students refresh and keep their answers |
| A student who misses a class joins another, so every class holds every level | A batch is a time; a level is a tag ([15, 25](../decisions.md)) | Batch 1, 2 and 3, by day and time; each student follows the sequence of their tag |
| Students wanted all of their practice in one place | Show what was done, never what was missed ([28](../decisions.md)) | My month, on the Practice tab |
| Signing up asked too much at once | Ask only what is needed ([26](../decisions.md)) | Name, phone, password, group code and preferred batch; the rest is optional |
| The studio told of a student abroad who had come almost an hour late, before the app, after a change of clocks | The phone keeps the time ([24](../decisions.md)) | The class in the phone's calendar, fixed to India time, with a reminder |

Reading the AI's answers led to one more change: what the teacher and the student wrote is shown as typed
([29](../decisions.md)). Nothing a student had recorded was lost in the move to v1.1 ([27](../decisions.md)).

v1.2 comes from the use of v1.1.

| What the class said | What was decided | In v1.2 |
|---|---|---|
| Too much text; an asana should have a picture, and a clip for practising alone | Drawn animations now, the teacher's own videos when there are any ([31, 35, 36](../decisions.md)) | A picture for every pose, a short animation for 42 of 45, a gentler one where the pain management sequence asks for less |
| A student should be able to check in after class, and say later how it went | 7 days for coming and for the poses, 12 hours for the mood ([37](../decisions.md)) | "Were you in class?" on the Today tab, and the last week's classes behind it |
| The teacher should run the batches, the students and the poses | From the app, with past practice always kept ([33, 34](../decisions.md)) | Four tabs: Insights, Batches, Students, Library |
| "Not yet" is a strange thing to say; the companion should be more of a person | Plain words, and a name ([16](../decisions.md)) | "Still learning"; Sadhana, who says she is an AI on the phone |

The studio's Sheet records what the app is for
(attendance, moods, how each item went, strain or pain, notes on items, practice alone, the teacher's feedback). The
chat with the companion stays on the phones, and so do health notes unless a student shares one. The studio's backend has run
v1.2 since 1 January 2027, and the class has moved from the four level batches to the three by day and time
([how](../../appsscript/README.md#update-later)); each student's old level became their tag.

## Versions

| Version | What changed | Evidence |
|---|---|---|
| [v0.1](v0.1.md) | First build from the brief | [screens](../media/iterations/v0.1.jpg) |
| [v0.2](v0.2.md) | Fixes from the first tour: log-in switch, Hindi retrieval, sources, time zones | [screens](../media/iterations/v0.2.jpg), [`assistant_v0.2`](../evals/assistant_v0.2.md), [before and after](../media/figures/before_after.png) |
| [v0.3](v0.3.md) | Assistant: Marathi answers checked by reading them; a first prompt fix | [`assistant_v0.3`](../evals/assistant_v0.3.md) |
| [v0.4](v0.4.md) | An independent code review (15 fixes); Marathi answers from Marathi notes; two phones against one server; the narrated video; a README for readers | [screens](../media/iterations/v0.4.jpg), [two phones](../media/iterations/v0.4-two-phones.jpg), [`assistant_v0.4`](../evals/assistant_v0.4.md), [`marathi_experiments`](../evals/marathi_experiments.md), [`two_phones_v0.4`](../evals/two_phones_v0.4.md) |
| [v0.5](v0.5.md) | Ask becomes a practice companion: Gemma with tools over the student's own classes, moods and notes; E2B chosen for phones | [screens](../media/iterations/v0.5.jpg), [`companion_v0.5_e2b`](../evals/companion_v0.5_e2b.md), [`companion_v0.5_e4b`](../evals/companion_v0.5_e4b.md) |
| [v0.6](v0.6.md) | Gemma on the phone: an opt-in download; the chat and health notes stay on the phone | [`companion_probe`](../evals/companion_probe.md), [`companion_v0.6_e2b`](../evals/companion_v0.6_e2b.md) |
| [v0.7](v0.7.md) | A live backend on Google Sheets: an Apps Script web app the studio owns | [`appsscript/README.md`](../../appsscript/README.md) |
| [v0.9](v0.9.md) | A practice tracker: asanas in class and on one's own, the teacher's feedback, batches and the intake; Gemma answers about each asana; the release for testing | [screens](../media/iterations/v0.9.jpg), [`companion_v0.9_phone`](../evals/companion_v0.9_phone.md), [two phones before the release](../evals/two_phones_v0.9_first.md), [two phones without WhatsApp](../evals/two_phones_v0.9.md) |
| [v0.9.1](v0.9.1.md) | Works without WhatsApp; attendance without a check-in; the streak counted in classes; the fixes from two reviews | [two phones, 131 of 131](../evals/two_phones_v0.9.1.md) |
| [v1.0](v1.0.md) | Tested on the real backend; waits that feel natural, with answers saved on the phone first; the teacher moves a class from the app; Reset the studio; the fixes from three reviews | [two phones before the live test](../evals/two_phones_v1.0-hardening.md), [two phones, 178 of 178 and 173 of 173](../evals/two_phones_v1.0-natural-waits.md) |
| [v1.1](v1.1.md) | From the studio's feedback: batches by day and time, a tag for each student's level, a sign-up that asks for name, phone and preferred batch, the class in the phone's calendar, fixed to India time, with a reminder, and My month; each class's own sequence, changed also while it runs, with the students' answers kept; the fixes from a review | [screens](../media/iterations/v1.1.jpg), [`companion_v1.1_phone`](../evals/companion_v1.1_phone.md); [two phones, 268 of 268 and 263 of 263](../evals/two_phones_v1.1.md) |
| [v1.2](v1.2.md) | From the class's use of v1.1: pictures and short animations of the poses in place of text, checking in after class for a week, a photo for those who want one, and a companion with a name; the teacher runs the batches, the students and a library of poses from the app; the fixes from a review | [screens](../media/iterations/v1.2.jpg), [two phones, 394 of 394 and 389 of 389](../evals/two_phones_v1.2.md); [`companion_v1.2_phone`](../evals/companion_v1.2_phone.md) |

## Who did what

Dhwani Mundra wrote the brief (`instructions.md`, kept private) and directed every round in a Claude Code session:
what to build, what to fix, how the app and the repository should be organised, and what to leave out. Claude Code,
an AI coding agent, wrote the code and ran the tours and evaluations. In v0.4 two further agents worked from written
briefs (a code review, Marathi experiments); their reports were checked before anything was applied. From v0.9 on, one
Claude Code agent built each feature on its own branch, and the session Dhwani directed reviewed and merged it, or
sent it back with findings. Product decisions are recorded in [`../decisions.md`](../decisions.md).
