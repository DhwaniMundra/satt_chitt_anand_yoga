**Masked data: not the class's record. No row is a real student or a real class. It is modelled on how the class uses the app, to show that use.**

# The first ten days in class, masked

The class's own record stays with the studio. These files stand in for it: ten days, Saturday 21 to Monday
30 November 2026, made by [`scripts/make_masked_data.py`](../../scripts/make_masked_data.py) with a fixed seed.
The chart below is drawn from them.

![Masked data: each class's mood before and after, by batch and day, and how the items went in class](../media/figures/masked_data.png)

The top shows each class's average mood before and after, by batch and day, on the days each batch meets. The bottom
shows how the items of the classes went on the app's scale, and how often a student turned on "Felt strain or pain".
A few small stories run through the rows, such as a knee in Ushtrasana that the teacher answers the same day.

- **Stand-ins, not the class:** a teacher and 19 students with stand-in first names: 6 in Beginner, 6 in Intermediate, 3 in Advanced
  and 4 in Pain management. Two live abroad: one in California, whose 8:00 AM class is 6:30 PM the evening before, and
  one in London, whose 5:30 PM class is at noon. No phone numbers.
- **Classes** follow the batches by level the class had in those days, with v1.0
  ([`level_batches.json`](../../appsscript/test/level_batches.json)): Beginner, Intermediate and Advanced at 7:00, 8:00
  and 9:00 AM India time, Monday to Saturday; Pain management at 5:30 PM on Monday, Wednesday and Friday. No class on
  Sunday. Each class's items are its batch's sequence in `content/curriculum.json`.
- **The app's scales:** mood 1 Very low, 2 Low, 3 Okay, 4 Good, 5 Great; how an item went 1 Not yet, 2 With effort,
  3 Steady, 4 At ease; `strain_or_pain` is 1 when the student turned on "Felt strain or pain".
- **A few small stories** sit among the random rows: a knee in Ushtrasana and the teacher's advice, a back in
  Shalabhasana that eases with one leg at a time, and a note on the last day that waits for a reply.

| File | One row per |
|---|---|
| `people.csv` | person: the teacher, or a student with their batch, where they live, their class time there, the app's language and any pain they named when joining |
| `classes.csv` | class: its batch, date and time in India, length and sequence |
| `checkins.csv` | student at a class: mood before (at Join class) and after (blank if they did not say how it went) |
| `how_items_went.csv` | item a student rated, in class (`class_id`) or on their own (`practice_id`, with the stopwatch's `hold_s`), with any note |
| `practice_alone.csv` | practice on one's own: the student's local date and start, minutes and number of items |
| `teacher_notes.csv` | note from the teacher on a student's item, and the student's note it answers (`in_reply_to_entry`) |

Dates are the class's date in India; on one's own, the student's local date.

To make the files and the chart again: `tools/media-venv/bin/python scripts/make_masked_data.py`.
