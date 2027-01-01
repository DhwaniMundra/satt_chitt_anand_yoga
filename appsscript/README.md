# The live backend: Apps Script over a Google Sheet

The app's server is a Google Apps Script web app bound to one Google Sheet in the studio's Drive folder. It answers
every route the app uses, and the Sheet it keeps its data in doubles as a database the owner can read, query and
extend. It costs nothing, needs no computer left running, and keeps the studio's data in the studio's own Drive.

- [`dist/Code.gs`](dist/Code.gs): the code to paste, built from [`src/`](src/) and three files of `content/`.
- [`dist/appsscript.json`](dist/appsscript.json): the manifest, which goes with it (see step 3).

Contents: [Set up](#set-up-5-minutes) ·
[Clearing test data or starting again](#clearing-test-data-or-starting-again) ·
[The class in numbers](#the-class-in-numbers) · [How it works](#how-it-works) · [The envelope](#the-envelope) ·
[Routes](#routes) · [The Sheet](#the-sheet) · [The Dashboard](#the-dashboard) ·
[Limits for a class of ten](#limits-for-a-class-of-ten) · [Security](#security) · [Tests](#tests) ·
[Developing](#developing)

## Set up (5 minutes)

1. **The Sheet.** In the studio's Drive folder: New → Google Sheets. Name it, for example, "Satt Chitt Anand · live".
   Click **Share** and check that only you are listed: a Sheet in a shared folder is shared with everyone who can
   open the folder, and this one holds phone numbers and password hashes.
2. **The code.** In the Sheet: Extensions → Apps Script. Select everything in `Code.gs` and delete it. Open
   [`dist/Code.gs`](dist/Code.gs) on GitHub, click **Copy raw file** (or **Raw**, then select all), paste it into the
   editor and click Save (the disk icon).
3. **The manifest.** It states the permissions the script needs and switches on Google's Drive service, for the
   teacher's video clips, and sets the project's time zone to India (for the execution log). To paste it: Project
   Settings (the gear) → tick **Show "appsscript.json" manifest file in editor** → back in the Editor, open `appsscript.json`, replace its
   contents with [`dist/appsscript.json`](dist/appsscript.json), Save.
4. **Run setup.** In the toolbar's function menu pick **setup**, click **Run**, then **Review permissions**, choose
   your account and click **Allow**. It asks for three permissions: to see and edit the spreadsheet the script is
   installed in, to see and edit the Drive files the script makes itself (the clips), and no other file, and to connect
   to an external service (Google Drive). If Google shows "Google hasn't verified this app", that is expected for a script
   of one's own: click **Advanced** → **Go to … (unsafe)** → Allow. The execution log then shows the **teacher
   sign-up code** (give it to the teacher; it works once) and the group code. Both stay in the hidden `settings` tab.
5. **Deploy.** Deploy → New deployment → the gear next to "Select type" → **Web app**. Description: "v1.2".
   Execute as: **Me**. Who has access: **Anyone**. Click Deploy (allow again if asked) and copy the **Web app URL**
   (it ends in `/exec`). Opening it in a browser shows `{"status":200,"body":{"ok":true,...}}`.

"Anyone" means the app can reach it without a Google sign-in; the app does its own sign-in with phone numbers and
passwords, and "Execute as Me" means it reads and writes your Sheet as you. Keep the URL out of public places (this
repository included): anyone who has it can try to sign up, as a pending student whom the teacher has to approve.

### Update later

Open the Sheet → Extensions → Apps Script, select everything in `Code.gs`, paste the new
[`dist/Code.gs`](dist/Code.gs), and do the same with `appsscript.json` and the new
[`dist/appsscript.json`](dist/appsscript.json) (step 3 above says how to show it), Save. Then Deploy → **Manage
deployments** → the pencil (Edit) → Version: **New version** → Deploy. The URL stays the same. Running `setup` again is
always safe: it adds what is missing and leaves the data, the codes, the batches, the curriculum and an existing Dashboard
alone.

**To v1.2**, from v1.1, in this order, when no class is on or about to begin. The teacher's clips need two permissions that
v1.1 did not ask for. **Give them before you deploy**: a new version whose permissions have not been given may fail every
call, and with it everyone's app.

1. *Paste both files and Save*: `Code.gs` and `appsscript.json`, once `node appsscript/scripts/build.mjs --live` finds
   nothing against them: it refuses drafts that are still placeholder text, as `scripts/release.sh --publish` does too. The manifest is required from this version on. The app is
   not touched: a deployed web app goes on running the version it was deployed with.
2. *Run `setup`* from the editor's function menu. Google asks for the permissions: **Review permissions** → your account →
   **Advanced** → **Go to … (unsafe)** → **Allow**, as at the first set-up. Wait for "Set up." in the execution log. It adds
   the tabs `clips` and `photos` (hidden) and the new columns of `users` (`status_since`, `photo_at`) and `library` (the
   lists of each pose, `info_at`, `hidden`), all at the end of their header rows, and changes nothing that is there. v1.1
   goes on working on the Sheet with them.
3. *Deploy*: Deploy → **Manage deployments** → the pencil (Edit) → Version: **New version** → Deploy. The URL stays the same.
   Open it in a browser: `{"status":200,"body":{"ok":true,...}}`. Then open the app and see that it shows the next class.
4. *Then* the apps of v1.2 may be installed, in any order and over days: the app of v1.1 is served as before (the snapshot
   test checks it: every answer equal once the new fields are left out).
5. *Optional:* the Dashboard's notes call the first reaction "still learning" once you delete that tab and run `setup`
   again. Blocks you added to it yourself go with it.

If something is wrong after step 3, go back at once: Manage deployments → the pencil → Version: the one before → Deploy.
v1.1 reads the Sheet as v1.2 leaves it; a batch deleted meanwhile stays closed, and a deleted pose is back.

**To v1.1**, from v1.0, in two steps, so the class is never without a working backend.

1. *The code, any time.* Paste the new `Code.gs`, Save, then Deploy → **Manage deployments** → the pencil (Edit) →
   Version: **New version** → Deploy. Nothing changes for anyone yet: on the Sheet as it is, with its four level
   batches, this code answers the app of v1.0 as the code of v1.0 did (the snapshot test checks it: 105 recorded
   requests, every answer equal once the new fields are left out). The four new columns of `users`
   (`preferred_batch`, `tag`, `tag_since`, `tags_before`) and the one of `class_sessions` (`sequence`) add their headers
   when first written, as the columns of v1.0 did.
2. *The batches, at a quiet hour* (no class within the hour, nobody saying how a class went). Reload the Sheet and
   choose **Satt Chitt Anand → Move to the v1.1 batches…**, which says what it will do and asks; or, in the script
   editor, pick **updateTo11** and click **Run** (the execution log says what it did). It
   - closes the four level batches of v1.0 (Beginner, Intermediate, Advanced, Pain management): their `days` are
     emptied, so they get no more classes and take no students. Their rows stay, for the names of their past classes and
     their Meet links. Their classes still to come are removed at the next visit, except one that starts within the hour
     or that someone has checked in to. A batch you have added yourself stays open, with its students;
   - adds Batch 1, Batch 2 and Batch 3, with their days and times;
   - gives each student of a level batch, also of one you had closed before, that batch's level as their tag (dated from
     the day they were placed in it), and takes them out of the batch, logged in `batch_changes` with an empty `to` and
     the note "v1.1: classes moved to batches by day and time". They stay approved and signed in, with all their practice
     and their streak, and wait to be placed. A student the teacher had removed stays removed.

   It ends by saying how many students wait to be placed, new ones too. Run again, it finds nothing to do. It holds the
   script lock, so the app's writes wait a moment.
3. *Then, in the app (v1.1), the teacher* saves each new batch's Meet link (Today → Class links and group) and places
   each student in their batch (Students: they are listed first, as waiting). Until a student is placed they see no
   classes, so do steps 2 and 3 together, after telling the class which batch each of them is in.
4. *Optional:* for the Dashboard's new block (students per tag), delete the Dashboard tab and run `setup`.

The app of v1.0 goes on working after step 2, with two things to know: its sign-up sends no preferred batch (the
teacher asks), and its teacher's side cannot give a tag, so the teacher should update first. A student on v1.0 placed
in a new batch sees its classes, with the sequence of their tag.

**To v1.0**, from v0.9.1: paste the new `Code.gs`, Save, then Deploy → **Manage deployments** → the pencil (Edit) →
Version: **New version** → Deploy. There is nothing to run, nor any header to type: the two new columns,
`request_id` in `solo_sessions` and `time_set_by` in `class_sessions`, each add their header at the end of the tab's
header row the first time a value is written to them (a practice on one's own sent, a class's time changed by the
teacher); until then they read as empty. Running `setup` adds them too. The script now keeps two kinds of
entries in its own properties (Project Settings → Script Properties), both started by themselves: `last_id:users` and
`last_id:class_sessions`, the last id given, and `phone:+91…`, one for each number signed up from now on. Before
checking it, remove the test people from the Sheet's menu: the live test of v0.9.1 left accounts that share an id,
and v1.0 refuses a token or a lookup for a shared id (signed out, and a line in the execution log). Then run the
concurrency check ([below](#tests)). The app of v0.9.1 works with this backend as it is; the app of v1.0 also sends a
request id with sign-up and login, so a retry after a lost answer gets the first answer instead of `phone_taken`.

A Sheet made before v0.9.1 needs `setup` run once after pasting: it adds the `app_link` row to `settings` (optional:
paste a download link for the app into its value, and the invite says where to get the app) and makes the `time`
column of `batches` plain text, so a time typed there stays as typed. A time Sheets had already taken as a time of day
or a number (7.15) is written back as the text it stands for ("07:15"). The app of v0.9 works with this backend as it
is.

An older backend read a time typed as a time of day eight minutes late (07:00 as 07:08), so a Sheet may hold classes
made at 07:08. This backend reads 07:00, and on the next visit moves those classes to 07:00 in their own rows, keeping
their ids, Meet links and curricula, under the rule below; one already within an hour of its start, or checked in to,
stays at 07:08 for that day.

**When a batch's time or length changes**, the coming classes follow it on the next visit, one class per batch per
day: a class nobody has checked in to is moved to the new time in its own row, keeping its id, its own Meet link and
its curriculum, when both its old and its new start are more than an hour away. Otherwise it stays as it is (a time
changed to earlier than now leaves today's class where it was), and that day gets no second class. A class is removed
only from a day its batch no longer meets, under the same conditions. While a batch's time is no time (being retyped,
say), its classes are left as they are.

A Sheet made before v0.9 needs these steps once, after pasting the new `Code.gs`:
1. Run `setup`. It adds the `batches` and `batch_changes` tabs, the hidden `intake` and `intake_ratings` tabs, and the
   new columns, and leaves the data alone.
2. Delete by hand what batches replaced: the `classes` tab, the `class_key` column of `class_sessions`, and the
   `default_meet_link` row of `settings`. Each batch's Meet link is now set from the teacher's Today.
3. For the Dashboard's new blocks (students per batch, batch changes, pain areas), delete the Dashboard tab and run
   `setup` again.
4. Deploy a new version (above), then place each existing student in a batch from the app (Students).
   Students who signed up before then can tell the teacher about themselves from Me.

## Clearing test data or starting again

The Sheet has a menu of its own, **Satt Chitt Anand**, at the end of the menu bar (after Help). Each item that removes
anything first says what goes and what stays, and asks; nothing is removed until you say yes. It cannot be undone: a
removed row is gone (File → Version history can only bring back the whole Sheet as it was at an earlier time).

- **Remove test people…** removes everyone whose name starts with TEST (in capitals or not), and every row of theirs
  in every tab: their sign-ins, intake answers, check-ins, what they said after class about each item, practice on
  their own, their photo, shared notes, feedback sent from the app, the teacher's feedback to them on items, and their
  batch placements and moves. The dialog lists them by name and phone number and counts their rows. Everyone else and their
  rows stay, as do the batches, the curriculum, the classes and the settings. A phone signed in as one of them is
  signed out at its next request. A teacher whose name starts with TEST goes too, and the teacher code then works
  again.
- **Reset the studio…** removes everyone, the teacher too, and every row of those tabs, and empties what the teacher
  set on the batches and classes (each batch's everyday Meet link, each class's own link, curriculum and sequence, and a time
  the teacher gave a class, which goes back to its batch's), so the studio is as it was right after `setup`. What stays: the batches (names, days, times), the curriculum (`library`,
  `curricula`, `curriculum_items`), the classes (`class_sessions`), the settings (teacher code, group code, group link,
  app link) and the Dashboard. The Numbers tab is emptied. It asks twice: yes or no, then a box where you type RESET.
  Afterwards the teacher signs up again with the same teacher code, and students with the same group code.
- **New group code…** makes a new group code, as the teacher can from the app. The old code stops working for
  sign-ups; no one is signed out.
- **Move to the v1.1 batches…** is for a Sheet set up before v1.1, once: see [Update later](#update-later). On a
  Sheet that has the batches of v1.1 it says there is nothing to do.

Rows are deleted whole, so each tab keeps its header row and the Dashboard keeps working. The app's writes wait
while an item runs, so use the menu when no class is on. The numbers of the people removed are forgotten too, so they
can sign up again at once. Ids are never given again: after a reset the teacher's id follows the last one given, not 1.

The menu runs the code saved in the Apps Script editor, not the deployed web app: after pasting a new `Code.gs`,
Save is enough for the menu, and no new deployment is needed. Then reload the Sheet so the menu appears. Its items
need the Sheet open, so they cannot be run from the editor's Run menu.

## The class in numbers

**Satt Chitt Anand → The class in numbers** writes a tab named `Numbers`: one row for each week, from the first with a
class or a practice in it to this one, and a total. It is written afresh each time, and nothing else in the Sheet
changes. It holds counts only, with no name, id, phone number, note or health answer in it; what may be quoted of it is
below. The teacher, anyone whose name starts with TEST, and anyone no longer in the `users` tab are left out.

| Column | What it counts |
|---|---|
| Classes | classes at least one student came to: checked in, before it or after, or said how it went |
| Students | different students who came to a class or practised on their own; the total counts each once, so it is not the sum of the weeks |
| Attendances | students at each class, added up |
| After-class answers | times a student said after a class how it went: their mood, one item or more, or both |
| Items answered | times a student said something of an item (a reaction, strain or pain, or a note), after a class or on their own |
| Strain or pain | of those, the ones marked "felt strain or pain" |
| Strain or pain answered by the teacher | of those, the ones after which the teacher wrote to that student on that item in the app within 7 days |
| Practices on their own | practices a student did on their own and saved |
| Moves between batches | times the teacher moved a student from one batch to another; a first placement is not a move, nor is leaving a batch closed by the move to v1.1 |

The same definitions stand under the headings in the tab. A week runs from Monday to Sunday in India, and what was said
about a class or a practice counts in the week it was held. Strain said in the last 7 days may still get its answer, so
that column can go up for the latest weeks, as the others can while students still say that they came and how it went; an answer sent again keeps the moment its strain was first marked. It works
on a Sheet of v1.0, before the move to the batches of v1.1 and after it.

The total may be quoted. A single week may not: when one student came in it, its strain or pain is that student's.

## How it works

```
phone app ──POST {"method","path","query","token","body"}──▶ the web app's doPost(e)
                                                               │ parse the envelope, find the route
                                                               │ who is asking (token → tokens tab, cached)
                                                               │ check the inputs (422), apply the rules
                                                               │ read tabs (each at most once per request)
                                                               │ write under the script lock, then flush
phone app ◀──── HTTP 200 {"status": 401, "body": {...}} ───────┘
```

- **One request, one view of the Sheet.** A request reads a tab on first use with one `getValues()` call and keeps
  it, in step with its own writes. Columns are found by their header names.
- **Writes take the script lock** (`LockService.getScriptLock()`, waiting up to 20 s, else `503 busy`), and flush
  first, so what is read under it is the Sheet as it is now: Apps Script may answer a read of a tab from what the same
  request read of it before, so a tab read before the lock could come back under it without the rows another request
  wrote meanwhile (in the live test of v0.9.1, six sign-ups at once got the ids 2, 2, 2, 2, 3, 3). A route that writes
  holds it from start to finish, so what it reads and what it writes are consistent, or takes it only around its
  writes and reads the tabs it writes for the first time under it: sign-up and logout read the users and tokens tabs
  only there. Sign-up, login and a password change or reset do their slow password hash *before* taking the lock. A
  check-in, which many students send as class starts, reads everything else before the lock and, under it, only the
  check-ins tab and its one write. What a class sends together after it, or a student alone, reads who is asking, the
  class, whose class it is and the library before the lock, and under it only the tabs it writes: saying how each
  item went reads the check-ins and the practice entries there, a practice on one's own the solo sessions and the
  practice entries, a shared note and feedback their own tab. An intake save holds it for two reads and two or three
  writes, no row deleted.
  `/home` and `/teacher/home` take it only to make the week (below). Writes are flushed before the lock is let go.
- **Deleting a batch is done whole or not at all.** Its students' moves, their log and the closing of the batch are
  written together (`writeAll_`): when a write fails, or the flush that saves them, what was written is put back and the
  app is told it failed. If Google stops the script itself half way, the log is written first and the batch closed last, so
  sending the deletion again finishes it.
- **A write sent twice is written once.** The app sends a `request_id`, the same for each try of the same action,
  with every write it makes: sign-up and login; the check-in before class, "I was in class" after it, and saying how it went
  (the mood, and each item's answers); a practice on one's own (`/me/solo`); the intake (`PUT /me/intake`); a shared note (`/me/shared`);
  feedback (`/feedback`); a password change (`/me/password`); the language (`POST /me`); and the teacher's links,
  settings and curricula (every `PUT`), feedback on an item, batches and poses made, changed and deleted, batch moves and
  placements, deactivating a student or taking one back, a new group code, and new passwords for a student. Logout alone goes without one. The answer is kept for
  ten minutes in `CacheService`, by the login token's hash and the id (for sign-up and login, which carry no token,
  by the hash of the phone number, normalised, and the id), and a repeat gets it back instead of writing again. Only
  answers that succeeded are kept, but for sign-up and login, whose refusals are kept too (not `too_many_attempts`,
  which passes with time, nor `busy` or a 5xx), so a retry after a lost answer is not counted as another wrong try.
  Two copies that arrive together write once: a route that holds the lock throughout looks for the other's answer
  inside it, and those that take it only around their writes (sign-up, login, a password change, a new password for a
  student, saying how class went, a practice on one's own, a shared note, feedback) look again under it and keep
  their answer before letting it go. What a second tap would send under another id is harmless too: a batch or a pose
  just like one there already is not added again, and deleting one again changes nothing.
- **Ids** are the largest id + 1, worked out under the lock. A person's and a class's, which other rows point at, come
  from a counter in the script properties that never goes back (the larger of it and the largest id, + 1), so an id
  is never given twice: not after the Sheet's menu removes someone, nor when a read misses a row just written. Two
  `users` rows that share an id (copied by hand, or left by an older backend) are refused: a token for that id is
  signed out, the teacher's lookup answers `no_student`, and the execution log says so.
- **One account per number**: the `users` tab, read under the lock, says whether a number is taken. As a second guard,
  each sign-up keeps its number in the script properties; a number kept there for an account the `users` tab does not
  show is refused for six minutes (a read that missed a sign-up just written: no execution runs longer) and forgotten
  after (a row deleted by hand).
- **Batches and their classes**: a batch is a time of the week (as seeded: Batch 1 on Tuesday, Thursday and Saturday
  at 7:00, Batch 2 on the same days at 10:30, Batch 3 on Monday, Wednesday and Friday at 19:00, India time, an hour
  each), with its own Meet link, as the `batches` tab says. Students of every level share it. A student asks for one
  at sign-up (`preferred_batch`) and the teacher places them, in that one or another; a student who misses a class
  is moved by the teacher, for a day or for good, as before. A batch with no days is **closed**: it gets no classes,
  is not offered at sign-up or to the teacher, and takes no students (`no_batch`); its row stays for its past
  classes. The teacher makes, changes and deletes batches from the app; one deleted is closed so, as the level batches of
  before v1.1 are ([Update later](#update-later)), once each of its students has another. At least one stays open. The
  week is made on demand: a visit to `/home` or `/teacher/home` makes the next 7 days' classes match the batches,
  one class per batch per day: it adds each one missing, moves a class whose batch's time or length changed in its
  row (keeping its id, link and curriculum), and removes one from a day its batch no longer meets; it makes no class that
  would be over already (a day given to a batch after its hour), and moves or
  removes only a class nobody has checked in to whose start (old and new) is more than an hour away, and leaves a
  batch whose time is no time alone. A class the teacher gave a time of its own from the app (`time_set_by`) keeps
  it. It does so under the lock, with the classes read there, and then leaves a mark
  in the cache for the day, the batches' days, times and lengths, and the cache generation, so the visits after it
  take no lock; the mark lasts ten minutes, as the cache does, so a class row deleted by hand comes back within ten
  minutes. A visit that cannot have the lock goes on with the classes as they are, rather than answer `busy`.
- **Tags and sequences**: a student's level is the tag the teacher gives them, one of the keys of the `curricula`
  tab (Beginner, Intermediate, Advanced, Pain management as seeded) or none, kept in `users` with the moment it was
  given (`tag_since`) and the tags before it, each with the moment it ended (`tags_before`: "none until
  2026-12-23T02:35:00Z, beginner until …"). In class each student follows a sequence, found in this order: the one the
  teacher chose for that one class, for everyone in it; else the one of the student's tag; else the batch's own, where
  the `batches` tab names one (the level batches of v1.0); else the first in the `curricula` tab. A class that has begun
  goes by the tag the student had as it began, so a tag given after class, or while it runs, changes nothing in what
  they are asked about it. When only a later tag is known (one dated by hand, say), the practice summary leaves a past
  class's sequence null.
- **The library's three lists**: an item has the body parts it works on, its benefits and its cautions. Drafts come with the
  code, from [`content/pose_info.json`](../content/pose_info.json); only the teacher sees them, and what the teacher has
  typed over them, until they confirm the item. Confirming writes all three to the `library` tab as they stand, in every
  language, with the moment (`info_at`); students see them from then, and any later change at once. A list typed in one
  language empties the other two, which then show it as typed, so the languages never disagree. A deleted item is hidden:
  it leaves the library, the sequences and the classes to come, and keeps its name in past practice.
- **Photos**: a student's own, a JPEG of up to 48,000 characters in base64, in the hidden `photos` tab, for the student and
  the teacher alone. Only the photo routes read that tab, so its weight slows no other; every other answer says by
  `photo_at` whether there is a photo and since when, and the app asks only for those it has not kept.
- **Waiting to be placed**: a student who is pending (new), or approved with no batch (after the move to v1.1). The
  teacher's Today counts them and Students lists them first.
- **Whose class it is**: a class is a student's when they were in its batch at some moment while it ran, by their
  placements and moves (`batch_changes`) or a batch set by hand in the `users` tab (from its `batch_since`). That
  decides the check-in before class (`other_batch`), saying how it went without one, and the streak.
- **After a class there are two limits.** For 12 hours after it ended a student can say how they feel (the mood after
  class, which days later would not be that), and the teacher can change what was in it. For 7 days a student can say
  that they came ("I was in class") and how its poses went. Coming said late is a check-in with no mood: it counts in the
  student's own streak, the insights and the numbers as any other. For everyone else's streak a class was held only when
  someone checked in to it, or said that they came, no later than 12 hours after its end, so that nobody's falls because
  of what a classmate says days later. Nobody is noted as away, in the Sheet or in any answer: a class a student says
  nothing of stays just that.
- **Caching** (`CacheService`, ten minutes): the user a login token belongs to, and the settings. Each key carries a
  generation; a settings change, a logout, a password reset, or any hand edit in the Sheet (the `onEdit` trigger)
  starts a new generation after its writes are flushed, so no request reads a value older than the last write. A
  token row deleted by hand (deleting rows fires no `onEdit`) stops working within ten minutes. The lockout counters
  are kept in the cache too.
- **The studio content** (the name, the teacher, the batches as first seeded, three languages) is a constant in
  Code.gs, generated from `content/studio.json` by [`scripts/build.mjs`](scripts/build.mjs).

## The envelope

Apps Script web apps cannot read request headers or set an HTTP status, and take only GET and POST. So every call is
a POST to the web app URL whose body is one JSON object, and every answer is HTTP 200 with one JSON object.

**Request** (send it as `Content-Type: text/plain;charset=utf-8` or `application/json`):

| Field | Type | Meaning |
|---|---|---|
| `method` | `"GET"`, `"POST"`, `"PUT"` or `"DELETE"` (any case) | The HTTP method of the route. |
| `path` | string starting with `/` | The route, e.g. `/home` or `/sessions/12/checkin`. It may carry a query string (`/studio?lang=hi`). |
| `query` | object, optional | Query parameters, e.g. `{"lang": "hi", "days": 30}`. Values are read as text; they win over the same name in `path`. |
| `token` | string, optional | The login token from sign-up or login, with or without `Bearer `. Empty or absent when signed out. |
| `body` | object or `null`, optional | The JSON body of the route. |
| `app` | number, optional | The app's version code (8 for v1.2, 7 for v1.1; the app of v1.0 sends none). Not read: for the execution log, should it ever be needed. |
| `request_id` | string, optional | For a write: the same id for each try of the same action, so it is written once (above). For sign-up and login, the same id with the same phone number. |

**Answer:**

```json
{"status": 401, "body": {"detail": "signed_out"}}
```

`status` is the HTTP status of the answer and `body` its JSON: on success the route's object (`status` 200), on an
error `{"detail": "<code>"}` with the same codes the app already translates (`bad_login`, `pending`, `no_session`,
`checkin_closed`, ...), or for invalid inputs `status` 422 with `detail` a list of problems
`[{"type", "loc", "msg", "input"}]` (the app names the field from `loc`). Text lengths are counted in code points, as
the app counts them. Besides the routes' own errors:

| status | body | when |
|---|---|---|
| 400 | `{"detail": "bad_envelope", "why": "..."}` | the POST body is not an envelope (not JSON, no method or path) |
| 404 | `{"detail": "Not Found"}` | no such path (also `/chat`, `/ask` and `/me/notes`: the assistant runs on the phone) |
| 405 | `{"detail": "Method Not Allowed"}` | the path exists with another method |
| 500 | `{"detail": "Internal Server Error"}` | anything unexpected (the details go to the owner's execution log); `"not_set_up"` if a tab or column is missing |
| 503 | `{"detail": "busy"}` | the script lock was not free within 20 s |

A **GET** with no envelope (a browser, an uptime check) answers the health check:
`{"status":200,"body":{"ok":true,"assistant":"off","model":null}}`. No other answer has `assistant` or `model`, so the
app can tell it from a call's own answer: it is what the redirect's one-time address (below) gives when fetched a
second time.

The web app answers a POST with a 302 redirect to `script.googleusercontent.com`; follow it with a **GET**, as curl's
`-L` and `fetch` do. Do not re-send the POST to the new address.

```bash
curl -sL "$URL" -H 'Content-Type: text/plain' \
  -d '{"method":"POST","path":"/auth/login","body":{"phone":"98765 43210","password":"..."}}'
```

## Routes

"Writes" says whether the route writes to the Sheet (and so takes the lock). Every signed-in route answers 401
`signed_out` without a valid token; teacher routes answer 403 `teacher_only` to students.

| Route | Who | Writes | Answer and rules |
|---|---|---|---|
| `GET /health` | anyone | | `{ok, assistant: "off", model: null}` |
| `GET /studio?lang=` | anyone | | the studio in `en`, `hi` or `mr`: name, tagline, teacher, `batches: [{key, name, about, days, time, duration_min}]`: the open batches, each with its days (`["tue", "thu", "sat"]`), its start (`"07:00"`, null while it has none) and its length in minutes, all in India time, for the phone to show in its own time zone, put in its calendar and remind before |
| `POST /auth/signup` | anyone | yes | `{name, phone, password, role, code, lang, preferred_batch?}` → `{token, user}`. `preferred_batch` is the open batch a student asks for (`no_batch` for another; the app of v1.0 sends none), kept until the teacher places them. The phone is normalised (a bare 10-digit number is Indian, "+91 0…" is the same as "0…", a number from abroad starts with + and its country code). One teacher, with the teacher code (any case; 5 wrong in 15 minutes lock it). A student needs the group code, which the teacher gives with the invite (any case, and spaces, stars or a full stop around it ignored; 5 wrong for a number in 15 minutes lock it), and waits, pending, until the teacher places them in a batch. Errors: `bad_phone`, `teacher_exists`, `bad_teacher_code`, `too_many_attempts`, `bad_group_code`, `no_batch`, `phone_taken`. `user` is `{id, name, phone, role, status, lang, batch, batch_since, preferred_batch, tag, tag_since, status_since, photo_at}` here and everywhere: `tag` a key of the `curricula` tab or null, `tag_since` when it was given; `status` is `rejected` for a student the app calls deactivated, `status_since` when it last changed (null while it has not); `photo_at` when their photo was set, null without one |
| `POST /auth/login` | anyone | yes (a token) | `{phone, password}` → `{token, user}`: the account stored with the number exactly as typed, else the one whose number reads the same; `bad_login`; 5 failures for a number in 15 minutes → `too_many_attempts` |
| `POST /auth/logout` | anyone | yes | ends this token → `{ok: true}` |
| `GET /me` | signed in | | `{user, stats: {classes_joined, streak_days, mood_change, mood_pairs}}`. `streak_days` is the run of classes in a row the student came to: the classes of the batch they were in at the time of each, and any other they joined; a class still to come or under way does not break it, nor one nobody came to |
| `POST /me` | signed in | yes | `{name?, lang?, preferred_batch?}` → `{user}`. `preferred_batch`: a student changes the batch they ask for while they wait (`students_only`, `no_batch`) |
| `POST /me/password` | signed in | yes | `{current_password, new_password}` (6 to 200) → `{ok}`: the current password is checked under the login's brake (5 wrong in 15 minutes, counted with the logins); this login stays signed in and every other is signed out; `bad_password`, `too_many_attempts` |
| `GET /me/intake` | signed in | | `{intake}`: the student's own answers about themselves, or null before they fill them |
| `PUT /me/intake` | student | yes | `{age?, height_cm?, weight_kg?, food?, meals?, pain?, pain_note?, ratings?: [{item, reaction, pain}]}` → `{intake}`: every answer optional (left out or null, it is kept empty and comes back null), filled whenever the student wishes; age 5 to 100, height 80 to 230 cm, weight 15 to 250 kg, meals and the pain note up to 600; a second send replaces the first, so the app sends what stands. `food` one of `vegetarian`, `eggetarian`, `non_vegetarian`, `vegan`; `pain` areas like `knee, back` from knee, back, neck, shoulder, hip, other (`bad_pain_area`); `ratings` for the assessment asanas of `content/studio.json` only (`unknown_item`); `students_only`. The intake comes back with `suggested_tag`, for the teacher to give or not: any pain, Pain management; four or more poses of the self-assessment steady or at ease, Intermediate; else Beginner, never Advanced; null when the student said nothing of pain or of the poses. `suggested_batch` is for the app of v1.0, which preselects it: the level batch of that name while the Sheet has one open, else the batch the student asked for, else the first open one |
| `GET /me/photo` | signed in | | `{jpeg, photo_at}`: one's own photo in base64, both null without one |
| `PUT /me/photo` | student | yes | `{jpeg}` → `{photo_at}`: a JPEG in base64 with no line breaks, 48,000 characters at most (422); null removes it; `bad_photo`, `students_only` |
| `GET /me/practice?days=&lang=` | approved student, teacher | | the student's classes over the last `days` (1 to 90, default 7) with the sums done: `{period_days, classes_joined, average_mood_before, average_mood_after, by_class, classes, solo, items_in_class, items_on_own}`, moods from 1 (very low) to 5 (great), each class's `date` its India date (`2026-11-16`), `at` its start (ISO time, for the phone to name the day in its own time zone), its `curriculum` (the sequence the student followed, null when the Sheet no longer says: above) `strain`, the names of the items the student flagged for strain or pain, and `sequence`, the keys on the class's own list, if it had one; `solo` lists the sessions on one's own, `[{id, date, at, minutes, items, strain}]`, the item names in `lang`; `items_in_class` and `items_on_own` the five items practised most in the period in class and on one's own, kept apart, `[{asana, times, average_reaction, pain_times}]`, each average reaction from 1 (still learning) to 4 (at ease); `pending` |
| `POST /me/solo` | approved student | yes | practice on one's own: `{minutes, ended_at, entries: [{item, hold_s, reaction, pain, note}]}` → `{ok, id, saved}`. It ended at `ended_at` (ISO time, by the phone's clock; a send that waited for a connection keeps its day) when that is no more than 5 minutes ahead of the server's clock nor older than 3 days, else now, and began `minutes` before (up to 240). A send with a request id is written once however late it is sent again: the row keeps the id; `hold_s` is the stopwatch's seconds (a longer hold than 3600 is kept as 3600); a note is up to 1000; an item with nothing timed or said is not kept; `nothing_said` when none is left, `unknown_item` |
| `GET /me/asanas` | approved student, teacher | | `{items: [{item, in_class, solo, last, reaction_trend, pain_times, teacher_said}]}`: each item the student practised, in class or on their own, or had feedback on: those with strain or pain first, then those with the teacher's feedback (the latest first), then the most practised; `teacher_said` is the date of the latest feedback |
| `GET /me/asanas/{item}` | approved student, teacher | | one item's history, worked out in code: `{item, in_class, solo, first, last, reaction_trend: {early_average, recent_average, each}, holds: {recent_seconds, longest_seconds}, strain_or_pain: {times, last}, teacher_said: {date, text}, your_notes: [{date, text}], entries: [{date, at, kind, hold_s, reaction, pain, note}], feedback: [{date, at, text}]}`, `kind` being `class` or `solo`, `date` the India date and `at` the moment. The trend sets the first `each` reactions against the latest `each` (up to three), in class and on one's own together; `holds` are the stopwatch's, on one's own |
| `POST /me/shared` | approved student | yes | `{text}` (1 to 1000) → `{ok, id}`; the same words again return the same id; `pending`, `empty_note` |
| `GET /home?lang=` | signed in | the day's classes, once | `{user, batch, studio, sessions, after_checkin, after_class, recent, group_link}`: `sessions` are the student's batch's coming classes (none before they are placed), each `{id, starts_at, duration_min, batch: {key, name, about, days, time, duration_min}, meet_link, has_link, checked_in, curriculum, sequence}`, `curriculum` the student's sequence for that class (above), `sequence` the class's own list once the teacher has changed that one for this class, else null (`[{item, dose, unit, cue}]`, as in `/curricula`), links only for approved students. `batch` (the student's own, null before they are placed) has the same shape. `after_class` is the latest class that is the student's (above; none from before they were placed), or one they checked in to, whose after-class window is open (from 10 minutes before its end to 12 hours after), with `checked_in`, `sequence` and `said`: null before the student answers, then `{mood, items: [{item, reaction, pain, note}]}`, so the app can change it (a second send replaces the first). `after_checkin` is the same for the classes checked in to only, for the app of v0.9. `recent` lists every class of theirs that ended in the last 7 days, the newest first, each as `after_class` with `mood_open` (the mood after it can still be given) and `closes_at` (until when the rest can). `group_link` is the class group's, if the teacher gave one |
| `GET /curricula?lang=` | signed in | | `{library: [{key, type, level, sanskrit, name, english, aliases}], curricula: [{key, name, level, about, items: [{item, dose, unit, cue}]}]}`, from the curriculum tabs, names, about and cues in `lang`; `dose` is always a whole number, rounded down: "5 breaths" in the cell is 5, 2.5 is 2, and an empty or worded cell is 0; a count that is not whole comes as written in `dose_label` too ("2.5"). A library item also has `body_parts`, `benefits` and `cautions`, lists in `lang`, once the teacher has confirmed them, and never before, for the teacher either; and `hidden: true` when the teacher deleted it: it is then in no sequence, and here for its name in past practice |
| `POST /sessions/{session_id}/checkin` | approved student | yes | `{phase: before\|after, mood: 1..5}` → `{ok, stats}`. "before" from an hour before class to its end, for a class that is the student's (`other_batch`); "after" from 10 minutes before the end to 12 hours after, for a class checked in to or that is the student's (above): without a check-in before, it records that they came, with no mood before. `pending`, `no_session`, `checkin_closed` |
| `POST /sessions/{session_id}/came` | approved student | yes | `{came: true\|false}` → `{ok, stats}`. true: the student came, a check-in with no mood, for a class that is theirs or they checked in to (`other_batch`), from its start (`checkin_closed` before it) until 7 days after it ended (`after_closed`); again, it changes nothing. false takes it back, and writes nothing where there is none; `already_said` (409) once something was said of the class, and for a check-in with a mood. `pending`, `no_session` |
| `POST /sessions/{session_id}/practice` | approved student | yes | `{entries: [{item, reaction: 1..4\|null, pain: 0\|1, note?}]}` (at most 60, notes up to 1000) with `seen?: [{item}]` → `{ok, saved}`: how each item went, replacing what was sent before for this class; entries with nothing said are not kept. `seen` names the items whose earlier answers the form showed: an answer it did not show (from the student's other phone, say) is kept, and one answered here too keeps its strain and whatever was not said here; without `seen` (the app of v1.0) everything is replaced. An answer keeps the moment it was first given. Open from 10 minutes before the class ends until 7 days after it, and records coming in the same way; `checkin_closed`, `unknown_item`, `pending`, `no_session` |
| `POST /feedback` | signed in | yes | `{screen, text}` → `{ok}` |
| `GET /teacher/home?lang=` | teacher | the day's classes, once | `{sessions, earlier, batches, settings, pending_students}`: `sessions` are the classes of the next day that has some left (today, or tomorrow once today's are over), every batch's, each with `own_link`, `joined`, `joined_ids` (the ids of the students counted in it), `own_curriculum` (the sequence the teacher chose for this one class, null when each student follows their tag), `curriculum` (that one, else what a student with no tag follows: for the app of v1.0), `sequence` (the class's own list, as in `/home`) and `time_set` (the teacher gave it a time of its own); `earlier` today's classes already over, alike, to give one a later time; `batches` the open ones, each with its everyday `meet_link` and `students`, how many active ones it has; `pending_students` how many students wait to be placed |
| `POST /teacher/batches?lang=` | teacher | yes | `{name, days, time, duration_min, meet_link?}` → `{batch}`, as in `batches` above: a new batch, with a key of its own (`batch_4`), the name typed in all three languages. `days` like `["tue", "sat"]`, one at least; `time` its start in India (`"07:00"`), `duration_min` 10 to 180; `bad_time`, `bad_meet_link`, `empty_name` |
| `PUT /teacher/batches/{key}?lang=` | teacher | yes | any of the same → `{ok, meet_link, batch}`; what is left out stays. The classes to come follow the new days and time at the next visit ([above](#how-it-works)); the words `setup()` wrote about the batch, which name its time of day, go when its time changes. `meet_link` is the everyday link, for its classes without their own, checked and made plain as below; empty or null removes it. `bad_time`, `bad_meet_link`, `empty_name`, `no_batch` (also for a closed one, but for its link) |
| `POST /teacher/batches/{key}/delete` | teacher | yes | `{moves: [{student_id, to}]}` → `{ok}`: moves each active student to the open batch given for them (logged in `batch_changes`) and closes the batch, in one step; a deactivated student in it, and one waiting who asked for it, have that batch no more. Past classes and practice stay. Deleting it again changes nothing. `batch_has_students` (409) when an active student is given no batch, `last_batch` (409), `no_batch` |
| `PUT /teacher/sessions/{session_id}?lang=` | teacher | yes | `{meet_link}` → `{text}`, the class's message. A video call link, made plain: Google Meet (`https://meet.google.com/abc-defg-hij`, query, slash and capitals dropped; `g.co/meet/…` too), Zoom (`/j/<id>`, keeping `pwd` as given, or `/my/<name>`, on any `zoom.us` address), Microsoft Teams (a `/l/meetup-join/` link as given, or `/meet/<id>` keeping `p`, on `teams.microsoft.com` or `teams.live.com`) or Jitsi (`meet.jit.si/<room>`); `https://` added, words around it skipped; `bad_meet_link`, `no_session` |
| `GET /teacher/sessions/{session_id}/share?lang=` | teacher | | the class's message `{text}`, plain text for any app; `no_link`, `no_session` |
| `PUT /teacher/sessions/{session_id}/curriculum` | teacher | yes | `{curriculum}` → `{ok, curriculum}`: one sequence for everyone in this class, or null to go back to each student's tag; either takes the place of a list of the class's own; `no_curriculum`, `no_session` |
| `PUT /teacher/sessions/{session_id}/sequence` | teacher | yes | `{curriculum, items: [{item, dose, unit}]}` → `{ok}`: a list of this class's own, 1 to 40 poses in order, for everyone in it whatever their tags, and the curriculum it came from. The class's `own_curriculum` stays, for it to go back to. `dose` is a number as text (`"2.5"`), null for the pose's usual amount. At any time until 12 hours after the class; the answers already given stay. `sequence_closed`, `empty_sequence`, `unknown_item`, `no_curriculum`, `no_session` |
| `PUT /teacher/sessions/{session_id}/time?lang=` | teacher | yes | `{time, duration_min}` → the class as in `sessions` above. A class's own start in India (`"18:30"`) on its own date, and its length, 10 to 180 minutes (at 10, after class opens as it starts); the batch's time no longer moves it, until the studio is reset. A class already over today may start again later today. `bad_time`; `class_past` for a class of an earlier day, or a time that would be over already (start and length before now); `class_overlap` when it would overlap another class of its batch; `class_answered` once someone said how it went (answers after it, or practice), which belong to the time it was held; check-ins before it move with it |
| `GET /teacher/sessions/{session_id}/practice?lang=` | teacher | | how the class went: `{id, starts_at, curriculum, curricula, own_sequence, joined, came_later, answered, items: [{item, reactions: [still learning, with effort, steady, at ease], pain: [{name, note}], notes: [{name, text}]}]}`, items with strain or pain first, then the plan's order. `curricula` are the sequences the class followed: its own, else those the students who came followed in it, in the `curricula` tab's order; `curriculum` is the first of them, and the plan is all of theirs. With `own_sequence` true the plan is the class's own list; a pose taken out after someone answered it comes after the others. `came_later` is how many of those who came (`joined`) said so only after it had ended. A student whose row was deleted is "A former student", in `lang` |
| `PUT /teacher/settings` | teacher | yes | `{group_link?}` → `{group_link, group_code}`: the class group's link, optional. Any web link (a Telegram or Signal group, say; a WhatsApp invite is kept without its query), always https; a word with `http(s)://` is taken first, and one without needs a path (`t.me/x`), so "Mr.Sharma" or "7.00" is no link. Checked before it is saved (`bad_group_link`); empty or null removes it; left out, it stays |
| `POST /teacher/group_code` | teacher | yes | a new group code → `{group_code}` |
| `GET /teacher/invite?lang=` | teacher | | `{text}`: the invite, plain text for any app, with the group code and, once the owner sets `app_link` in the settings tab, where to get the app |
| `GET /teacher/students` | teacher | | `{students: [user + joined, created_at, intake]}`, those waiting to be placed first, then newest; `intake` as `/me/intake` gives it, with `suggested_tag` and `suggested_batch` |
| `GET /teacher/photos?ids=3,8` | teacher | | `{photos: [{user_id, jpeg, photo_at}]}`: the photos of the students asked for, those without one left out |
| `PUT /teacher/students/{user_id}/batch` | teacher | yes | `{batch, note?}` (the note up to 600) → `{ok, student}`: places the student in the batch (a new one, one waiting after the move to v1.1, or a move), approved from then, and the batch they asked for is forgotten; logged in `batch_changes`; `no_batch` (unknown or closed), `no_student` |
| `PUT /teacher/students/{user_id}/tag` | teacher | yes | `{tag}` → `{ok, student}`: the student's level, a key of the `curricula` tab, or null for none; whenever the teacher wishes. The student sees it on Me and follows its sequence in class from then. The same tag again keeps its date; `no_tag`, `no_student` |
| `POST /teacher/students/{user_id}/status` | teacher | yes | `{status: approved\|rejected}` → `{ok}`: deactivates a student (`rejected`), or takes one back into their batch; the practice stays. `needs_batch` for one with no batch (never placed, or theirs was deleted): place them instead, which also activates them; `no_student` |
| `GET /teacher/students/{user_id}/asanas`, `…/asanas/{item}` | teacher | | the same as `/me/asanas` and `/me/asanas/{item}`, for that student; `no_student` |
| `POST /teacher/students/{user_id}/feedback` | teacher | yes | `{item, text}` → `{ok, id}`: the teacher's word on one item, which the student sees with its history; `unknown_item`, `no_student` |
| `POST /teacher/students/{user_id}/password` | teacher | yes | a new 8-letter password, the student signed out everywhere → `{password}`, for the teacher to pass on (the student can change it from the Me tab); `no_student` |
| `GET /teacher/library?lang=` | teacher | | `{items: [{key, type, level, sanskrit, name, english, body_parts, benefits, cautions, confirmed, used_in}]}`: every item but the deleted ones, its three lists in `lang`, as saved or else as the draft has them; `confirmed` once students see them; `used_in` the keys of the curricula whose sequence has it |
| `POST /teacher/library?lang=` | teacher | yes | `{type, name, english?, sanskrit?, body_parts?, benefits?, cautions?}` → `{item}`, as above: a new item, `type` one of `asana`, `pranayama`, `meditation`; each list up to 12 entries of up to 200 characters. Confirmed from the start when it has any list, as the words are the teacher's own; `empty_name` |
| `PUT /teacher/library/{key}?lang=` | teacher | yes | any of the same → `{item}`; what is left out stays. On an item not confirmed, the lists sent are saved and wait for `confirm`, whatever is sent; `empty_name`, `no_item` |
| `POST /teacher/library/{key}/confirm?lang=` | teacher | yes | → `{item}`: the three lists, as the teacher sees them now, are written to the Sheet and shown to students. The one route that publishes a draft; `no_item` |
| `POST /teacher/library/{key}/delete` | teacher | yes | → `{ok}`: hides the item ([above](#how-it-works)), and takes its clip away as `DELETE /teacher/clips/{clip_id}` does; `no_item` |
| `GET /clips` | approved student, teacher | | `{clips: [{id, item, url, bytes, updated_at}]}`: the teacher's video for an item of the library, one per item at most; `url` is its public download at Google |
| `POST /teacher/clips` | teacher | yes | `{item, bytes}` (20 MB at most) → `{id, upload_url}`: opens an upload at Google; the phone PUTs the MP4 to `upload_url`, which is good for a week and needs no login; `unknown_item`, `drive_full`, `drive_failed` |
| `POST /teacher/clips/{clip_id}/finish` | teacher | yes | once the file has arrived whole → `{clip}`: shared by link and shown, in place of the item's clip before it; asked again, the same answer; `clip_not_arrived`, `no_clip` |
| `DELETE /teacher/clips/{clip_id}` | teacher | yes | → `{ok}`: no longer given to anyone, its link closed and its file in the trash of the studio's Drive |
| `GET /teacher/insights?lang=` | teacher | | the last 14 days of classes (named in `lang`), student counts, `mood_change` and `mood_pairs` over every class so far and `mood_change_14d` and `mood_pairs_14d` over those 14 days (null and 0 without a pair), the last 20 feedback notes; `days: [{date, joined}]`, how many students were in class on each of the last 14 days in India, the oldest first, those with no class too; `strains: [{student_id, name, item, at, note}]`, each answer with strain or pain given in the last 14 days, after class or on one's own, the newest first |
| `GET /teacher/shared` | teacher | | `{shared: [{id, user_id, student_id, name, text, created_at}], count}`, newest first, at most 50; `student_id` is the same as `user_id` |

Times are UTC ISO-8601 to the second (`2026-11-18T02:30:00Z` is 8:00 in India). A check-in is for the student's own batch's classes (`other_batch`).

## The Sheet

`setup()` makes these tabs, each with a header row. The code finds columns by name, so the owner may move them or
add columns of her own (to the right is tidiest); `setup()` adds back any column the code needs. A column that came
after the first Sheets were set up (`request_id`, `time_set_by`, `sequence`; in `users` `preferred_batch`, `tag`,
`tag_since`, `tags_before`, `status_since`, `photo_at`; in `library` those after `source`) reads as empty while a tab lacks it, and the first write of a value to it adds its header at
the end of the header row, under the lock.

| Tab | Columns | Notes |
|---|---|---|
| `Dashboard` | formulas | first tab; see below |
| `users` | id, name, phone, role, status, pw_hash, lang, created_at, batch, batch_since, preferred_batch, tag, tag_since, tags_before, status_since, photo_at | role `student`/`teacher`; status `pending`/`approved`/`rejected` (deactivated), `status_since` when it last changed; `batch` a key of `batches`, empty until placed; `preferred_batch` the one asked for at sign-up, emptied when placed; `tag` the level the teacher gave, a key of `curricula`, `tag_since` when, and `tags_before` those before it; `photo_at` when they set the photo in `photos` |
| `batches` | key, name, name_hi, name_mr, curriculum, days, time, duration_min, meet_link, about, about_hi, about_mr | seeded once from `content/studio.json`, then the teacher's to change from the app and the owner's to edit here: `days` like `mon, wed, fri` (empty closes the batch), `time` like `17:30` or `5:30 pm` in India (a plain text column, read as typed), `curriculum` empty as seeded (a sequence for everyone in its classes who has no tag: the level batches of before v1.1 had one), `meet_link` its everyday link |
| `batch_changes` | id, student_id, from, to, note, created_at | each placement and each move between batches, with the teacher's note: the review history. An empty `to` is a student taken out of a batch (the move to v1.1, or a deactivated student whose batch was deleted) |
| `class_sessions` | id, batch, starts_at, duration_min, meet_link, curriculum, updated_at, time_set_by, sequence | one per class of each batch, made a week ahead; `meet_link` and `curriculum` when the teacher set them for this one class (an empty `curriculum`: each student's tag); `time_set_by` is `teacher` once the teacher gave it a time of its own; `sequence` the class's own list, once the teacher changed that curriculum for it ([below](#a-classs-own-sequence)) |
| `checkins` | user_id, session_id, phase, mood, created_at, class, class_date | phase `before` (they came; saved after class for one who said so then) or `after`; mood 1 to 5, empty for one who came and gave none. `class` and `class_date` copy the class's batch name and India date, for queries; the code goes by session_id |
| `practice` | id, user_id, session_id, item, reaction, pain, note, created_at, item_name, week, solo_id, hold_s | how each item went, in a class (`session_id`) or on one's own (`solo_id`, with the stopwatch's `hold_s`): reaction 1 still learning, 2 with effort, 3 steady, 4 at ease (or blank), pain 1 for "felt strain or pain". `item_name` and `week` (its Monday) copy the item's name and the week, for queries |
| `solo_sessions` | id, user_id, started_at, ended_at, request_id | a student's practice on their own; its items are the `practice` rows with its id; `request_id` the phone's id for the send, so a send repeated days later is written once |
| `asana_feedback` | id, student_id, item, text, created_at | the teacher's feedback to one student on one item |
| `library` | key, type, level, sanskrit, name, english, aliases, source, body_parts, body_parts_hi, body_parts_mr, benefits, benefits_hi, benefits_mr, cautions, cautions_hi, cautions_mr, info_at, hidden | the asanas, pranayama and meditation the curricula draw on; type `asana`/`pranayama`/`meditation`, level 1 to 3, aliases comma-separated. The three lists are one entry a line, empty while only the draft exists, `-` for one saved with no entries; students see them only with a date in `info_at`, when the teacher confirmed them: clear it to take them back. `hidden` is 1 for an item the teacher deleted: clear it to bring the item back, without its clip |
| `clips` | id, item, state, file_id, link_id, bytes, created_at, changed_at | the teacher's videos, one row per upload: `state` is `uploading`, `live`, `closing` (off the app, its file still to be taken away) or `removed`; `file_id` is the file's id in Drive, `link_id` the permission that lets anyone with the link read it |
| `curricula` | key, name, name_hi, name_mr, level, about, about_hi, about_mr, source | the curricula the teacher picks from; the first is the default |
| `curriculum_items` | curriculum, position, item, dose, unit, cue, cue_hi, cue_mr | each curriculum's items in order; `dose` a number, as many as the unit says (words after it are ignored; an empty one shows the unit alone); unit `breaths`, `seconds`, `minutes`, `rounds` or `strokes` |
| `feedback` | id, user_id, screen, text, created_at | |
| `shared_notes` | id, user_id, text, created_at | notes students chose to share with the teacher |
| `intake` (hidden) | user_id, age, height_cm, weight_kg, food, meals, pain, pain_note, updated_at | each student's answers about themselves, each one optional, for the teacher to know them: health data, on the Dashboard only as counts |
| `intake_ratings` (hidden) | user_id, item, reaction, pain | the intake's self-assessment, one row per asana answered |
| `photos` (hidden) | user_id, jpeg, updated_at | each student's own photo, a small JPEG in base64; a removed one leaves no row |
| `tokens` (hidden) | token_hash, user_id, created_at | SHA-256 of each login token |
| `settings` (hidden) | key, value, about | teacher_code, group_code, group_link (optional, set from the app), app_link (optional, typed here: where students get the app, for the invite) |

How values are stored: text with a leading apostrophe, so Sheets keeps `+919876543210`, a code like `2E5K7Q` or a
name starting with `=` exactly as typed (never a number, a date or a formula); times as date cells shown in India
time (the spreadsheet's time zone is set to Asia/Kolkata); ids, moods and minutes as numbers.

The curriculum tabs (`library`, `curricula`, `curriculum_items`) are filled from
[`content/curriculum.json`](../content/curriculum.json) while they are empty, and are the owner's to edit after that:
a new curriculum is a row in `curricula` and its items in `curriculum_items`; a new item is a row in `library`. The
seeded curricula are a mock for the teacher to confirm (the note on `curricula`'s first cell names the sources).

### A class's own sequence

The `sequence` cell of a class in `class_sessions` is its own list of poses, in order, and everyone's in that class
whatever their tags:

```
from intermediate, sectional_breathing 2 minutes, surya_namaskar 4 rounds, vajrasana 2.5 minutes, shavasana 5 minutes
```

The teacher writes it from the app, and you can correct it here. Put a comma or a new line between poses. Name a pose by
its `key` in the `library` tab or by any of its names there, in any language; capitals, accents and the dot under a
Hindi letter do not matter. After it, a number and what it counts; with no number the pose has its usual amount. In
"Warrior 2 5 breaths" the 2 belongs to the name. Its cue is the usual one. An entry that names nothing in the library is passed over, and with nothing left the class follows its
`curriculum` again, as it does when you empty the cell. "from intermediate", at the start, is the set format the list came
from, by its key in `curricula`: the app of v1.0 shows that one for the class. `curriculum`, beside the list, is what
the teacher had chosen for the class before (empty: each student's tag), and what "Back to the set format" goes back to.

Editing by hand: the data tabs have a warning-only protection (Sheets asks "are you sure?"), and any edit makes the
script drop its cache. When typing text that looks like a number or a date (a code, a phone number), start it with
an apostrophe. Deleting a student's row by hand leaves their check-ins and other rows in place; the Sheet's menu
removes a person with all their rows ([Clearing test data or starting again](#clearing-test-data-or-starting-again)).

## The Dashboard

One tab of formulas, each block a single `QUERY` (click its first cell to read it): students by status, students per
batch, students per tag, the latest batch changes, pain areas from the intake (counts only), mood per class (average after and before, all time), every student with their batch
and check-in count, attendance per class by date,
mood by class and date, feedback with the student's name, shared notes, items with strain or pain in the last 14
days, and the average reaction per item, week by week (one column per week, headed by its Monday). Times show in
India time.

To extend it, add blocks anywhere, for example in column Z:

```
=QUERY(checkins!A1:G, "select F, count(A) where C = 'before' and G >= date '2026-11-01' group by F label count(A) 'check-ins'", 1)
```

`setup()` never rewrites an existing Dashboard. To get a fresh one (after a newer Code.gs, say), delete the tab and
run `setup` again. The formulas name columns by letter (`users!E` is status); if columns are moved, rebuild the
Dashboard this way.

## Limits for a class of ten

**Latency, measured** on the deployed web app (18 Nov 2026), end to end from the development machine, including the
redirect, with [`scripts/smoke.mjs`](scripts/smoke.mjs) (5 rounds) and 12 interleaved login/token pairs:

| Request | Touches | Median (min to max) |
|---|---|---|
| GET with no envelope | nothing | 1.07 s (0.66 to 3.3) |
| `/health`, `/studio` (en, hi, mr), 404, 405, 422, bad envelope | nothing | 0.81 to 1.08 s by request (0.68 to 3.9) |
| Sign-up with a wrong group code | settings, cached | 0.96 s (0.80 to 1.28) |
| `/home` with an unknown token | the tokens tab | 1.90 s (1.36 to 2.34) |
| Login with a wrong password | the users tab, the password hash, the lockout | 2.68 s (2.10 to 3.72) |
| The first request to read the Sheet after a quiet spell | | 2.7 s and 5.4 s (two runs) |

So Apps Script itself takes about a second per call, opening the Sheet and reading a tab about another second, and
the password hash with the lockout bookkeeping about 0.8 s (the difference of the login and token medians). A
student's `/home` (four tabs, settings and token cached) and a check-in (the lock, a write, a flush) were not timed
on the live Sheet, so as not to write rows to it; from the parts above, expect about 2 to 3 seconds for each.

**Quotas** (Google's published limits for a personal account; Workspace accounts have more):

- *Simultaneous executions: 30 per user.* The web app runs as the owner, so all students share these 30. Ten
  students opening the app at 8:00 use a handful.
- *6 minutes per execution*; a request here takes seconds.
- *One writer at a time.* Writes queue on the script lock, each holding it for about a second (an estimate from the
  reads above: read the tab, write, flush). A request that waits more than 20 s answers `503 busy`; ten check-ins
  at the same moment would wait about ten seconds at worst. The live test of v0.9.1 timed an intake save at 3.2 to
  4.6 s under the lock (it changed each cell on its own and deleted and rewrote its self-assessment rows), so with
  ten or eleven sent at once 16 of 29 answered `busy`. v1.0 holds the lock for the intake's two reads and two or three
  block writes, with no row deleted: counted on the fakes, 6 or 7 calls to the Sheet under the lock where there were
  about 20. The app of v1.0 waits up to 45 s for an answer.
- *CacheService*: values up to 100 KB, kept at most 6 hours and possibly evicted earlier. An eviction costs only
  speed, except that recent failed logins are forgotten.
- *10 million cells per spreadsheet.* A year of the class is about 365 sessions, 7,300 check-ins and 70,000 practice
  rows (below), some 760,000 cells.

**The practice tab grows fastest:** about 10 students × 19 items × 7 days ≈ 1,300 rows a week, 70,000 a year. Each
request that reads it (a student's `/home`, the after-class send, the teacher's review of a class) reads the whole tab,
so its time grows with the rows. Measured on the Node fakes with a seeded year (69,350 rows), each of those requests
took 0.26 to 0.27 s, against 1 ms with a fresh tab; Sheets reads cells more slowly than the fakes, so the live cost is
higher. The remedy, once a year: copy the `practice` tab, name the copy `practice_2026`, and delete the copied rows
from `practice` (the app reads only `practice`).
- *URL fetches: 20,000 a day.* Only the teacher's clips use them: about six calls for each one uploaded, none for
  one watched.
- No triggers run on a timer, no e-mail: none of those quotas apply.

## Security

- **Few permissions.** Code.gs carries `@OnlyCurrentDoc` and the manifest asks for `spreadsheets.currentonly`, the
  spreadsheet the script is bound to; `drive.file`, the files in Drive the script made itself; and
  `script.external_request`, which its calls to the Drive API need. It can open no other file in the owner's Drive.
- **The script's Google token stays in the script.** It opens the Sheet too, so a phone is never given it: to upload a
  clip, a phone gets the address of one upload, which takes one file of the size announced and nothing else.
- **The teacher's clips are open to anyone who has their link.** The app gives the links to approved members only, and
  Google lists them in no search, but a link passed on works for whoever gets it, without signing in, until the clip is
  replaced or removed. A file in Drive's trash still opens by its link, so the link is closed first.
- **Photos, health answers, strain notes and phone numbers** go to the teacher and the student they are about, and to no one
  else. A photo is in the Sheet, not in Drive, and has no address. Drafts about a pose's benefits and cautions go to the
  teacher alone until they confirm them.
- **Execute as me, access anyone.** Requests run as the owner without a Google sign-in; the app authenticates its
  users itself. The URL is the only address of the backend: it is not in this repository.
- **Passwords** are salted (16 random bytes) and stretched: 100 SHA-256 digests in a row, each over about 128,000
  characters made from the previous digest, the salt and the password, about 12.8 MB hashed per guess. Apps Script
  has no PBKDF2, and each call to `Utilities.computeDigest` has a fixed overhead, so the work goes into long inputs
  rather than many short calls. A login spends about 0.8 s on this and the lockout bookkeeping (measured above). The rounds and length are stored with each hash
  (`sha256x$100$131072$<salt>$<hash>`), so they can be raised without breaking existing passwords. An unknown phone
  number is checked against a dummy hash of the same cost, so timing does not reveal who has an account.
- **Login tokens** are 32 random bytes (43 characters), stored only as their SHA-256; the cache keys are those
  hashes too. A token lasts until logout, a password reset, or its person's removal from the Sheet's menu. The answer
  to a sign-up or login sent with a request id, token included, is kept in the script's cache for ten minutes, for
  the app's retry (the same phone number and request id); the request id is a random UUID made on the phone.
- **The script properties** hold the last ids given and, for each number signed up since v1.0, its account's id: no
  password, hash or token. Only the script and its owner can read them.
- **Randomness** comes from `Utilities.getUuid()` (Java's `UUID.randomUUID()`, a `SecureRandom`), hashed: tokens,
  salts, the teacher and group codes, temporary passwords.
- **Guessing is slowed:** 5 wrong passwords for a number, 5 wrong teacher codes, or 5 wrong group codes from one
  number at sign-up, within 15 minutes, and that key is refused until the window has passed. The group code has 32⁶
  (about a billion) values, and each try takes a second.
- **Text cannot become a formula**: every text value is written with a leading apostrophe.
- **The Sheet must stay private.** It holds phone numbers, password hashes and the codes. The `settings` and
  `tokens` tabs are hidden, which keeps them off screen, not from someone the file is shared with. To show the
  teacher the Dashboard, share a separate spreadsheet that reads it with `IMPORTRANGE`, not this one.
- **Errors** reach the app as a code only; stack traces go to the owner's execution log (Apps Script → Executions).
- **Sign-ups are open** to anyone with the URL, as pending students the teacher approves or rejects.

## Tests

One command, Node 22's built-in test runner, no packages and no Google account:

```bash
node --test 'appsscript/test/*.test.mjs'
```

On the studio laptop, Node is in `tools/node/bin` (`export PATH=$PWD/tools/node/bin:$PATH`). The tests load
`dist/Code.gs` (the file that gets pasted) into a Node `vm` context with small fakes of `SpreadsheetApp`,
`LockService`, `CacheService`, `PropertiesService`, `Utilities`, `ContentService` and `Logger` ([`test/fakes.mjs`](test/fakes.mjs)).
The fake Sheet behaves like Sheets where it matters: a fixed grid, at least one row kept below the frozen header,
and text that looks like a number, a boolean, a date or a formula is read as one unless it starts with an
apostrophe. The menu's dialogs are answered by the test. Except where a test asks for the batches of v1.1
(`freshBackend({batches: 'studio'})`), the Sheet under test has the four level batches of v1.0
([`test/level_batches.json`](test/level_batches.json)), as the live Sheet does until it is moved: so the tests written
for v1.0 also say that v1.1 serves such a Sheet as before.

No test reads the real clock: each runs at a fixed moment (`NOW` in [`test/helpers.mjs`](test/helpers.mjs),
Wednesday 6:00 in India), and a test about a particular moment pins its own. To check that the suite holds at any
moment, run it at others, for example just after a class, around midnight in India, and from Sunday into Monday:

```bash
for t in 2026-11-19T03:28:00Z 2026-11-18T18:31:00Z 2026-11-22T18:31:00Z; do
  SCA_TEST_NOW=$t node --test 'appsscript/test/*.test.mjs' | grep '^# fail'
done
```

- [`bundle.test.mjs`](test/bundle.test.mjs): `dist/` is the build of `src/` and the content files; the one scope;
  `setup()`, and run again on a Sheet in use; the main path.
- [`api.test.mjs`](test/api.test.mjs): every route's rules: one teacher and the teacher code in any case, the group
  code (pasted with stars or a full stop too), pending and approved, phone numbers however typed (from abroad, and
  "+91 0…"), the call links people paste, the optional group link of any kind, check-in windows, saying how class
  went without a check-in, the streak in classes (a Mon, Wed, Fri batch, a move), the check-in's lock, lockouts and
  their expiry, password resets and changes, the invite, the week of classes and their curricula (one per batch per
  day: a changed time moves them, keeping their links), a time typed in the batches tab (a time of day dated 1899, a
  number like 7.15), the batch at a class's time, two accounts for one number, a deleted student in a class review.
- [`practice.test.mjs`](test/practice.test.mjs): `/me/practice` (the sums, the items with strain, the days clamp, languages,
  rounding as Python's `round()`), `/me/shared` and `/teacher/shared`.
- [`sequence.test.mjs`](test/sequence.test.mjs): a class's own list: changed while the class runs, for everyone in it;
  the answers given before a change, one on a pose taken out among them, and the review's order; a set format or each
  student's tag in its place; when it can be changed; what is refused; a list typed in the Sheet, odd entries passed
  over, a number in a pose's name; a Sheet without the column; the reset.
- [`curriculum.test.mjs`](test/curriculum.test.mjs): the curriculum tabs seeded once, `/curricula` in each
  language, a dose typed as words or left empty, each class's curriculum and its default, the after-class practice
  send (its window, its checks, replacing, an answer from the student's other phone kept), and the teacher's review of a
  class.
- [`history.test.mjs`](test/history.test.mjs): a student's history per item (the trend, strain or pain, the notes,
  the list), and the teacher's feedback on an item.
- [`intake.test.mjs`](test/intake.test.mjs): the intake: filling and changing it, the batch it points to, the checks
  (a pain note in Hindi, counted in code points), and that only the student and the teacher read it.
- [`solo.test.mjs`](test/solo.test.mjs): practice on one's own: what is kept, the holds (one over an hour kept as an
  hour), the history mixing classes and sessions on one's own, the practice summary, and the rules.
- [`store.test.mjs`](test/store.test.mjs): the envelope, a write repeated with its request id, validation shapes, text
  kept as typed, hashed tokens and passwords, columns by name, ids, the lock (busy, always let go), a failure inside a
  route, growing tabs, a full tab losing its every row (a logout, a new password), the cache and its invalidation,
  the Dashboard's formulas.
- [`numbers.test.mjs`](test/numbers.test.mjs): the Numbers tab: each column's count by week and in all, a class not yet
  started, the week's Monday in India, who is left out, the 7 days for the teacher's answer to the second, an empty
  Sheet, that nothing of anyone's reaches the tab and no other tab changes, a Sheet of v1.0 before and after its move,
  and the reset emptying it.
- [`reset.test.mjs`](test/reset.test.mjs): the Sheet's menu: which tabs hold a person's rows; removing the test
  people (theirs go, everyone else's rows stay as they were); a removed person's token refused at once, a write
  replayed with its request id bringing nothing back, a login that overlaps the removal; resetting the studio (what
  stays, the links, class curricula and class times the teacher set put back, the codes working again); a tab whose
  rows fill its grid; the lock; the dialogs and the RESET box; a new group code.
- [`class_time.test.mjs`](test/class_time.test.mjs): a class's own time from the teacher: what students see, the
  week's making leaving it, a class over today started again later with check-in and after class open at once, the
  check-ins moving with it, the rules (times, lengths, overlap, an earlier day, answers said, the teacher only), and
  the reset giving it back to its batch.
- [`concurrency.test.mjs`](test/concurrency.test.mjs): two requests at once, each run in the middle of another
  (`meanwhile()` in the fakes), with the Sheet read as we believe Apps Script reads it when requests overlap (below):
  sign-ups (two numbers, or one number twice), logouts, the first visits of a day, a class moved while the week is
  made, intakes, a login and the menu
  overlapping a removal or a logout, two copies of a password change or of a new password for a student, and what a
  class sends together (how each item went, a practice on one's own, a shared note, feedback: two students, and two
  copies of one request id, with the Sheet calls each makes under the lock); then the guards that hold whatever a
  read misses (ids that never repeat, one account per number, a shared id refused, sign-up, login and a new password
  answered again for their request id, refusals of sign-up and login too) and the intake's calls under the lock.
- [`v11.test.mjs`](test/v11.test.mjs): v1.1 on a Sheet set up with it: the three batches and their week, sign-up
  with a preferred batch and the placement, tags (given, changed, removed, the rules), each student's sequence by
  tag and a class's own for everyone, what a class review covers, an intake with any answer left out, a closed batch,
  a tag against a level batch's own sequence, the practice summary's past sequences, a tag given once a class has begun.
- [`batches.test.mjs`](test/batches.test.mjs): the teacher's batches: made, changed and deleted; the classes that follow a
  new day or time, and those that stay (checked in to, within the hour); a deletion sent twice, two copies at once, and
  one that fails at each of its writes in turn, which leaves the Sheet as it was; what is refused.
- [`students.test.mjs`](test/students.test.mjs): since when a student is deactivated, the insights' days and strains, whose
  note is whose.
- [`came.test.mjs`](test/came.test.mjs): checking in after class and answering days later: the two limits to the minute,
  taking it back, whose class it was (after a move, or its batch deleted), the streaks of the one who says so and of the
  others, a late copy of a send, and that nobody is noted as away.
- [`photos.test.mjs`](test/photos.test.mjs): a photo set, replaced and removed, who is given it, what is refused, and that
  no other route reads its tab.
- [`library.test.mjs`](test/library.test.mjs): the drafts only the teacher sees, and that no route but `confirm` publishes one
  (each is called in turn); a list typed in one language; new items, and deleted ones with their clips.
- [`clips.test.mjs`](test/clips.test.mjs): the teacher's clips on a stand-in for Google Drive
  ([`test/drive.mjs`](test/drive.mjs), which also serves the dev backend): an upload, one that broke off, replacing and
  removing, a file Drive would not take away, the folder, who may do what, Drive full or failing, and that the script's
  token is in no answer, log, tab, property or cache.
- [`update.test.mjs`](test/update.test.mjs): the move of a v1.0 Sheet in use to the batches of v1.1: tags, the log,
  the streak and the practice as they were, a class checked in to that day kept and answerable, the teacher placing
  everyone again, a closed batch refusing; a level batch closed before the move, and a batch of the owner's own; run
  twice, and on a Sheet of v1.1; a Sheet without the new columns; the menu's dialog; the lock.
- [`snapshot.test.mjs`](test/snapshot.test.mjs): a regression snapshot, 114 requests and their recorded answers
  ([`test/snapshot/`](test/snapshot/)), on a Sheet with the level batches of v1.0: the first 105 are v1.0's own, and
  their answers are v1.0's with the fields of v1.1 added; every status and every body must match. A field added since
  the recording is named in the test (`ADDED`) and left out of the comparison. It runs twice: on a Sheet as `setup()` makes it,
  and on one where `setup()` has not run since v1.1, without the tabs and columns that came after. The tests of each new
  part end on such a Sheet too.
  After a deliberate change to the answers, `node appsscript/test/snapshot/record.mjs` records them again; read its diff before committing.

**Stale reads.** The fakes can read the Sheet as we believe Apps Script does when two requests overlap, from the live
test of v0.9.1 (six sign-ups at once got duplicate ids in six rows, while the intake, which read its tabs only under
the lock, stayed right): a request's first read of a tab takes a copy of all its cells, and its later reads of that
tab are answered from the copy, which follows its own writes but not anyone else's, while the tab's size is always
read afresh; `SpreadsheetApp.flush()` drops the copies. The model is not proven. `concurrency.test.mjs` runs each case
in it and in a worst case where a flush refreshes nothing, so that only a tab first read under the lock is read right;
`SCA_STALE_READS=1` (or `=worst`) runs the whole suite in either.

[`scripts/smoke.mjs`](scripts/smoke.mjs) checks the deployed web app with requests that write no row:
`SCA_WEBAPP_URL=<url> node appsscript/scripts/smoke.mjs 5`. Its failed logins use numbers that cannot be real
mobiles (`+91 1…`); its one wrong teacher code counts toward that code's lockout (5 in 15 minutes), so before the
teacher has signed up, run it at most once a quarter of an hour.

[`scripts/concurrency.mjs`](scripts/concurrency.mjs) checks what the live test of v0.9.1 found, and writes rows:
`SCA_WEBAPP_URL=<url> SCA_GROUP_CODE=<group code> node appsscript/scripts/concurrency.mjs 6` sends 6 sign-ups at once
("TEST concurrency 01" and on, numbers `+91 10000 7…` that cannot be real mobiles) with a second copy of the first
number, and checks that every one is answered with an id of its own, that the number sent twice has one account (the
other copy 409), that a later sign-up of a taken number gets 409, that each token's `GET /me` shows its own name, and
that a sign-up sent again with its request id gets the first answer. It prints each answer, its time and a summary.
Then remove the test people from the Sheet's menu.

## Developing

- [`src/`](src/): `Main.gs` (the envelope, the router, the request context and the lock), `Validate.gs` (input
  checks), `Store.gs` (tabs, encoding, the cache), `Auth.gs` (passwords, tokens, codes, phone numbers, lockouts,
  who is asking), `Studio.gs` (batches and their classes, India time, the week, the sums, call and group links, the
  messages for the class), `Routes.gs` (one
  function per route), `Practice.gs` (the curriculum, each class's plan, how each item went, practice on one's own,
  each student's history per item, the teacher's feedback), `Batches.gs` (the teacher's batches), `Library.gs` (the
  teacher's library), `Photos.gs` (students' photos), `Clips.gs` (the teacher's clips, in Drive), `Intake.gs` (a student's answers about themselves and the
  batch they point to), `Setup.gs` (`setup()`, the
  curriculum seed and the Dashboard), `Reset.gs` (the Sheet's menu: removing the test people, resetting the studio, a
  new group code), `Numbers.gs` (the class in numbers), `Update.gs` (the move of a Sheet set up before v1.1 to its batches), `appsscript.json`.
- `node appsscript/scripts/build.mjs` writes `dist/Code.gs` and `dist/appsscript.json`; `--check` fails if they are
  out of date (the tests check this too), and `--live` also if `content/pose_info.json` is still placeholder text. Commit `dist/` with every change to `src/` or to `content/studio.json`,
  `content/curriculum.json` and `content/pose_info.json`.
- Only `setup`, `updateTo11`, `doGet`, `doPost`, `onEdit` and `onOpen` are public, with the five functions the Sheet's
  menu calls (`classInNumbers`, `removeTestPeople`, `resetStudio`, `newGroupCode`, `moveToNewBatches`); every other function ends in
  `_`, so the editor's Run menu lists just those (run `setup`, and `updateTo11` once; the others are for the web app,
  the triggers and the menu). The work of the menu's
  items is in `writeNumbers_(db)`, `removeTestPeople_(db)`, `resetStudio_(db)` and `newGroupCode_(db)`.
- `loadBackend()` in [`test/fakes.mjs`](test/fakes.mjs) runs Code.gs locally, as a stand-in backend for app
  development: it returns `{ss, state, cache, props, context, evaluate, call, execution, meanwhile, twin, Date,
  clock}`, where `call(method, path, {query, token, body, requestId})` goes through the envelope as one execution,
  `state.offsetMs` / `state.frozenMs` move or stop the clock, and `twin()` and `meanwhile()` run a second request in
  the middle of one.
