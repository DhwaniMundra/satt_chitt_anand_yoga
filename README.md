# Satt Chitt Anand

**A yoga class tracker for Android,** in English, Hindi and Marathi. Students record how each pose felt in their live online
class, and the teacher sees any strain or pain and replies.

[![Latest release](https://img.shields.io/github/v/release/DhwaniMundra/satt_chitt_anand_yoga?label=release&color=3F5B45)](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest) ![Android 8 or later](https://img.shields.io/badge/Android-8%2B-3F5B45) ![English, Hindi, Marathi](https://img.shields.io/badge/languages-English%20%C2%B7%20%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80%20%C2%B7%20%E0%A4%AE%E0%A4%B0%E0%A4%BE%E0%A4%A0%E0%A5%80-3F5B45)

**[Download for Android](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest)** · **[Watch the video](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/download/v1.2/satt_chitt_anand_v1.2.mp4)** (1:30) · [What is new in v1.2](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.2)

<p>
  <img src="docs/media/readme/app_loop.webp" width="100%" alt="The app at work, with made-up students. Join class in one tap. Check in, even after class. Say how each pose felt: with effort, strain, and a note. Your teacher sees it, and replies. Practise on your own, with an animation and a stopwatch. See your whole month. Ask Sadhana, your AI companion. For teachers: batches, students, poses. In English, Hindi and Marathi.">
</p>

## About

Online yoga classes run on a video call and a chat group. How each pose felt goes unsaid, and little is remembered from week
to week. This app keeps that record, shows students their own progress, and brings any strain or pain to the teacher, who
replies. It was made with Satt Chitt Anand Yoga Classes, and about 20 people there, the teacher and the students, have used it
since 21 November 2026, with their consent. The people in the pictures are made up.

<p>
  <a href="https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/download/v1.2/satt_chitt_anand_v1.2.mp4"><img src="docs/media/readme/video_v1.2.jpg" width="60%" alt="Watch the video of the app, 1 minute 30 seconds, without sound"></a>
</p>

## For students

<p>
  <img src="docs/media/screens/today.png" width="24%" alt="A student's Today tab: were you in class, the next class, its poses, the next seven days">
  <img src="docs/media/screens/pose.png" width="24%" alt="Trikonasana, its animation playing">
  <img src="docs/media/screens/month.png" width="24%" alt="The Practice tab's month: classes, practice on one's own, and strain or pain">
  <img src="docs/media/screens/ask.png" width="24%" alt="The Ask tab: Sadhana's answer on arthritis and Vajrasana, with the app's own card under it">
</p>

- **Today:** the next class at your local time, its video call link, and its poses in pictures.
- **After class:** one tap for how each pose went, and a flag for strain or pain, for up to 7 days.
- **Practice on your own:** one pose at a time, with a short animation and a stopwatch.
- **Your month:** every class and every practice in one calendar. A missed class is never marked.
- **Your teacher's replies,** kept with the pose they are about.
- **Reminders** before class, and the class in your phone's calendar.

## For teachers

<p>
  <img src="docs/media/screens/insights.png" width="24%" alt="The teacher's Insights tab: strain or pain, mood before and after, the day's classes">
  <img src="docs/media/screens/batches.png" width="24%" alt="The Batches tab: each batch's days, time and students">
  <img src="docs/media/screens/students.png" width="24%" alt="The Students tab: who waits for a batch, and the list">
  <img src="docs/media/screens/library.png" width="24%" alt="The Library tab: the poses in pictures, most with an animation">
</p>

- **Insights:** who had strain or pain in the last two weeks, moods before and after class, and today's classes.
- **Batches:** add, change or delete them, and share each class's link.
- **Students:** each one's batch, level, photo, answers and practice, with room to reply on any pose.
- **Library:** 45 poses, breaths and meditations. Add your own, or put a 20-second video in an animation's place.
- **Each class's own sequence,** which you can change before, during or after class.

## Sadhana, the AI companion

Sadhana answers questions in the app's Ask tab, such as "How is my Trikonasana going?", from the student's own practice and the
studio's notes. She runs on the phone, and the chat stays there. She is optional: a 2.6 GB download, for phones with 6 GB of
memory. Under an answer about health, the app itself, not the AI, shows who should skip what.

She makes mistakes, and the app says so under every chat. Read by hand, 18 of 21 answers to the standard test questions held, and 6 of 12 to new ones on poses and
illnesses ([every answer](docs/evals/companion_v1.2_phone.md)).

## Privacy and health

- **On the phone only:** the chat with Sadhana, and a student's health notes unless the student shares one with the teacher.
- **In the studio's Google Sheet:** attendance, moods, how each pose felt, photos, and what students say about themselves. In the
  app, only the student and the teacher see them; anyone the studio lets open the Sheet can too.
- **Not medical advice.** Sadhana does not diagnose. Signs of an emergency get a fixed reply with the numbers to call in India.
- **The cautions were drafted with AI, and no doctor has read them.** The teacher has read the lines on the app's cards, but not
  yet the newest ones. No yoga teacher has checked the animations. The Hindi and Marathi texts wait for native readers.

## Install

**For a student** of the studio:
1. On an Android phone (Android 8 or later, 64-bit), download the app from the [latest release](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/latest).
2. Open the file, and allow the installation when Android asks.
3. Create an account with your phone number, the group code from your teacher, and the batch you prefer.

**For a studio of its own:** [set up the backend](appsscript/README.md#set-up-5-minutes) in a Google Sheet, then
[build the app](docs/DEVELOPMENT.md#run-it) with its address. The studio's name, teacher and batches are in
[`content/studio.json`](content/studio.json).

## How it works

```mermaid
flowchart LR
    S[Student's phone<br/>the app + Sadhana] <--> B[Google Apps Script]
    T[Teacher's phone<br/>the app] <--> B
    B <--> G[(The studio's<br/>Google Sheet)]
    T -- videos --> D[(The studio's<br/>Google Drive)]
    D -- videos --> S
```

There is no server to run: the [backend](appsscript/README.md) is a script over the studio's own Google Sheet. Videos have been
tested with a stand-in for Google Drive, not yet with a real upload.

**Built with** Kotlin and Jetpack Compose · Google Apps Script over a Google Sheet · Gemma 4 E2B on the phone with LiteRT-LM ·
Media3 for the videos.

## For developers

```bash
scripts/demo.sh         # the backend on demo data, an emulator, and the app; demo.sh stop ends it
```

Set-up, the demo's logins, tests and releases: [`docs/DEVELOPMENT.md`](docs/DEVELOPMENT.md).

## More

- [Release notes](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases), with each version's download
- [Changelog](CHANGELOG.md), version by version
- How it was designed and tested: [decisions](docs/decisions.md) · [each round](docs/iterations/README.md) ·
  [evaluations](docs/evals/)

## Credits

Designed and directed by **Dhwani Mundra**: the brief, the product decisions, and every round of critique and changes.
The code, tours and evaluations were written with **Claude Code**, an AI coding agent, working from her direction.
Studio content: Satt Chitt Anand Yoga Classes.
