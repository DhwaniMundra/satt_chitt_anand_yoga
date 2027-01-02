# Changelog

Every release of Satt Chitt Anand, newest first. Each version's download and full notes are on the
[releases page](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases); the reasons behind the changes are in
[`docs/decisions.md`](docs/decisions.md).

## [1.2](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.2) · 1 January 2027

From the class's use of v1.1.

**Added**
- A picture for each pose, and a short animation for 42 of the 45, on the pose's page and above the stopwatch. In the pain
  management sequence nine of them show a gentler version.
- The teacher's own video of a pose, 20 seconds at most, in place of its animation. It is kept in the studio's Google Drive.
- "I was there", after class, for a student who did not check in, and how the poses went, for 7 days.
- The teacher makes, changes and deletes batches from the app.
- The Library tab: the body parts, benefits and cautions of each pose, drafts until the teacher confirms them; poses added
  and deleted.
- A student's photo, kept in the studio's Google Sheet; in the app only the student and the teacher see it.
- "Before you try this", a card under Sadhana's answers on back pain, knees, neck, blood pressure, pregnancy, periods, Surya Namaskar and pranayama: the
  app's own lines on who should skip what, when to stop and when to see a doctor; a general line or two under those on
  poses, diabetes and chair yoga. For ten poses the card begins with the pose's own caution.
- Hindi notes for Sadhana on the health topics, beside the Marathi ones, both drafted with AI.
- Students deactivated and activated again, in a list of their own.
- The Studio tab, about the teacher and the name.
- In the Insights tab: students in class each day, and whose each strain or pain is.

**Changed**
- The teacher's app has four tabs, Insights, Batches, Students and Library, and opens on Insights.
- The Today tab shows the next class and its poses in pictures, in place of the full list.
- The practice companion is called Sadhana. She says that she is an AI on the phone. A line under the chat says that she can be wrong.
- The reaction "Not yet" is "Still learning".
- A student with no tag sees nothing about tags.
- What the teacher wrote about a pose shows under Sadhana's answer only when the question is how that pose has gone, not under one
  on an illness or on how to do it.
- At sign-up, a batch's card has its name, days and time, and nothing else.
- For chest pain or pressure, fainting or severe breathlessness, Sadhana's notes say to call 112 at once.
- The teacher sets a class's time with AM and PM, not as "18:30".
- The backend asks for two more permissions, for the files it makes itself in the studio's Google Drive.

**Fixed**
- The words about the companion's download said that it "goes on if you close the app". They now say that the download
  continues, and that the app tells you when it is ready.
- When the server's replies came late, the teacher could see one student's poses on another's page.
- With one student on two phones, a change to an answer on one could stay hidden on the other.
- In "Change password", the box for the new password is named "New password".

## [1.1](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.1) · 23 December 2026

From the class's use of v1.0. Live since 24 December 2026, when the studio's backend was updated
([steps](appsscript/README.md#update-later)).

**Added**
- The teacher changes a class's poses from the app, before, during or after it. Students tap Refresh, and their answers
  carry over by pose; an answer on a pose taken out is kept, and still sent.
- My month: a calendar of classes, practice on one's own, and strain or pain. It never marks a missed class.
- Add to my calendar: the batch's classes in the phone's calendar, fixed to India time, and a reminder before class.
- A tag for each student's level, given by the teacher.
- In the Ask tab, what the student wrote about a strain and what the teacher wrote about the asana, shown as they typed
  it, and every strain or pain in the days asked about, listed by the app itself.
- For the studio, in the Sheet's menu: The class in numbers, counts for each week with no names.

**Changed**
- Batches are days and times, not levels.
- Signing up asks for a name, a phone number, a password, the group code and a preferred batch. The questions about
  oneself are optional, at any time.
- Gemma no longer retells what people wrote, and is told whether an asana has become easier or harder. It can still call
  an asana that has become harder "progressing", so the app shows the student's own words under the answer.

**Fixed**
- Gemma called a strain "slight" when the student had not. Such a word is now taken out.
- The keyboard no longer opens by itself, over the tabs, on coming back to the app from another one.
- A class the teacher opens shows from its top, with its day and time, and stays open while the list is read again.
- After pulling the Today tab to refresh and flicking it, the next tap could do nothing.
- With one account on two phones, answering on one could erase what the other had sent. An answer the form never showed is
  now kept.

## [1.0](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v1.0) · 21 November 2026

The first version the class used.

**Added**
- Answers are saved on the phone at once and sent in the background, with "Not sent yet" until they land.
- A breathing circle while the app connects.
- The teacher can give one class another time.
- For the studio, in the Sheet's menu: remove test people, reset the studio, new group code.

**Changed**
- The app opens on what was seen last and refreshes behind it.

**Fixed**
- A practice sent again after ten minutes could be written twice.

## [0.9.1](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v0.9.1) · 20 November 2026 · test release

**Added**
- A student who joined class without checking in can still say how it went.
- Change password.

**Changed**
- The app works without WhatsApp: every share opens the phone's own share menu.
- The streak counts classes in a row, not days.

**Fixed**
- Class times typed in the Sheet were read eight minutes late.

## [0.9](https://github.com/DhwaniMundra/satt_chitt_anand_yoga/releases/tag/v0.9) · 19 November 2026 · test release

The first test release: batches, one tap for each asana with a flag for strain or pain, each asana's history with the
teacher's feedback, practice on one's own with a stopwatch, and Gemma on the phone, in English, Hindi and Marathi.

Versions before 0.9 were built for development only: [the iteration log](docs/iterations/README.md).
