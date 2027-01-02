// Checking in after class, and saying later how it went: the two limits (12 hours for the mood and the teacher's changes,
// 7 days for coming and the poses), whose class it was, what it does to the counts and the streaks, and that nobody is
// ever noted as away.
import assert from 'node:assert/strict';
import test from 'node:test';
import { addRow, classStarted, DAY, freshBackend, MIN, sheetOfV11, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

const HOUR = 60 * MIN;

/** Asha and Dev in Batch 3, on Wednesday 18 November 2026, 6:00 in India. */
function studio(prepare = () => {}) {
  const b = freshBackend({ batches: 'studio', now: WEDNESDAY_6AM });
  prepare(b);
  const { t, code } = teacherAndCode(b);
  const asha = signup(b, '9000000002', { code, batch: 'batch_3', name: 'Asha' });
  const dev = signup(b, '9000000003', { code, batch: 'batch_3', name: 'Dev' });
  return { b, t, code, asha, dev };
}

const as = (b, who, method, path, body, requestId) => b.call(method, path, { token: who.token, body, requestId });
const came = (b, who, id, value = true, requestId) => as(b, who, 'POST', '/sessions/' + id + '/came', { came: value }, requestId);
const say = (b, who, id, entries = [{ item: 'vajrasana', reaction: 3 }]) => as(b, who, 'POST', '/sessions/' + id + '/practice', { entries });
const mood = (b, who, id, phase = 'after') => as(b, who, 'POST', '/sessions/' + id + '/checkin', { phase, mood: 4 });
const home = (b, who) => as(b, who, 'GET', '/home').body;
const recent = (b, who, id) => home(b, who).recent.find((s) => s.id === id);
const streak = (b, who) => as(b, who, 'GET', '/me').body.stats.streak_days;
const checkins = (b) => b.ss.getSheetByName('checkins').rows().slice(1).map((r) => r.slice(0, 4));
/** A class of `batch` that ended `ago` ms ago, 55 minutes long; its id. */
const ended = (b, ago, batch = 'batch_3') => classStarted(b, ago / MIN + 55, batch);
const refused = (status, detail) => ({ status, body: { detail } });

test('"I was in class", days later: a check-in with no mood, counted as any other, and only once', () => {
  const { b, t, asha } = studio();
  const id = ended(b, 3 * DAY);
  assert.equal(recent(b, asha, id).checked_in, false);
  const first = came(b, asha, id);
  assert.deepEqual([first.status, first.body.ok, first.body.stats.classes_joined, first.body.stats.mood_pairs], [200, true, 1, 0]);
  assert.deepEqual(came(b, asha, id).body, first.body);
  assert.deepEqual(checkins(b), [[asha.user.id, id, 'before', '']]);
  const mine = recent(b, asha, id);
  assert.deepEqual([mine.checked_in, mine.said, mine.mood_open], [true, null, false]);
  const insights = as(b, t, 'GET', '/teacher/insights').body;
  assert.equal(insights.sessions.find((s) => s.id === id).joined, 1);
  assert.equal(insights.days.reduce((n, d) => n + d.joined, 0), 1);
  assert.equal(as(b, t, 'GET', '/teacher/students').body.students.find((s) => s.id === asha.user.id).joined, 1);
});

test('two limits after class: 12 hours for the mood and the teacher\'s changes, 7 days for coming and the poses', () => {
  const { b, t, asha, dev } = studio();
  const id = ended(b, 0);
  const closes = new Date(b.clock() + 7 * DAY).toISOString().replace('.000Z', 'Z');
  const list = (who = t) => as(b, who, 'PUT', '/teacher/sessions/' + id + '/sequence', { curriculum: 'beginner', items: [{ item: 'vajrasana' }] });
  b.state.offsetMs += 12 * HOUR;
  assert.deepEqual([recent(b, asha, id).mood_open, recent(b, asha, id).closes_at], [true, closes]);
  assert.deepEqual([mood(b, asha, id).status, list().status], [200, 200]);
  b.state.offsetMs += MIN;
  assert.equal(recent(b, asha, id).mood_open, false);
  assert.equal(home(b, asha).after_class, null, 'for v1.1, the window it knows');
  assert.deepEqual(mood(b, dev, id), refused(400, 'checkin_closed'));
  assert.deepEqual(list(), refused(400, 'sequence_closed'));
  b.state.offsetMs += 7 * DAY - 12 * HOUR - MIN;
  assert.deepEqual([came(b, dev, id).status, say(b, asha, id).status, recent(b, dev, id).checked_in], [200, 200, true], 'to the last minute');
  b.state.offsetMs += MIN;
  for (const value of [true, false]) assert.deepEqual(came(b, dev, id, value), refused(400, 'after_closed'));
  assert.deepEqual(say(b, asha, id), refused(400, 'checkin_closed'));
  assert.equal(recent(b, asha, id), undefined);
});

test('it can be said from the start of class, not before it', () => {
  const { b, asha } = studio();
  const id = classStarted(b, -10, 'batch_3');
  assert.deepEqual(came(b, asha, id), refused(400, 'checkin_closed'));
  b.state.offsetMs += 10 * MIN;
  assert.equal(came(b, asha, id).status, 200);
  assert.equal(home(b, asha).sessions.find((s) => s.id === id).checked_in, true);
});

test('taken back while nothing is said of the class; not once something is, nor a check-in with a mood', () => {
  const { b, asha, dev } = studio();
  const id = ended(b, DAY);
  came(b, asha, id);
  assert.deepEqual([came(b, asha, id, false).body.stats.classes_joined, checkins(b)], [0, []]);
  came(b, asha, id);
  say(b, asha, id);
  assert.deepEqual(came(b, asha, id, false), refused(409, 'already_said'));
  as(b, asha, 'POST', '/sessions/' + id + '/practice', { entries: [] }); // what was said taken back first
  assert.equal(came(b, asha, id, false).status, 200);
  const today = classStarted(b, 50, 'batch_3'); // five minutes of it left, when the app already asks
  mood(b, asha, today, 'before');
  came(b, dev, today);
  b.state.offsetMs += 2 * HOUR;
  assert.deepEqual(came(b, asha, today, false), refused(409, 'already_said'));
  assert.equal(came(b, dev, today, false).status, 200, '"I was there" in the last minutes of class');
  assert.equal(recent(b, dev, today).checked_in, false);
  const evening = ended(b, HOUR);
  mood(b, asha, evening);
  assert.deepEqual(came(b, asha, evening, false), refused(409, 'already_said'), 'a mood is something said');
});

test('a class moved to later the same day after "I was there": it can still be taken back', () => {
  const { b, t, asha } = studio();
  const id = classStarted(b, 70, 'batch_3');
  came(b, asha, id);
  const moved = as(b, t, 'PUT', '/teacher/sessions/' + id + '/time', { time: '09:00', duration_min: 60 }).body;
  assert.deepEqual(moved.joined_ids, [asha.user.id], 'a check-in moves with its class');
  assert.equal(home(b, asha).sessions.find((s) => s.id === id).checked_in, true);
  assert.equal(came(b, asha, id, false).status, 200, 'before the class begins again');
  assert.equal(home(b, asha).sessions.find((s) => s.id === id).checked_in, false);
  b.state.offsetMs += 3 * HOUR + 30 * MIN;
  came(b, asha, id);
  b.state.offsetMs += 2 * HOUR;
  assert.deepEqual([came(b, asha, id, false).status, recent(b, asha, id).checked_in], [200, false], 'and after it');
});

test('"not this time" writes nothing, and no answer says who was away', () => {
  const { b, t, asha, dev } = studio();
  const id = ended(b, DAY);
  came(b, dev, id);
  home(b, asha);
  const sheet = () => JSON.stringify(b.ss.sheets.map((s) => s.rows()));
  const before = sheet();
  assert.equal(came(b, asha, id, false).status, 200);
  assert.equal(sheet(), before);
  const review = as(b, t, 'GET', '/teacher/sessions/' + id + '/practice').body;
  assert.deepEqual([review.joined, review.came_later], [1, 1]);
  const { days, sessions, strains } = as(b, t, 'GET', '/teacher/insights').body;
  assert.doesNotMatch(JSON.stringify([review, days, sessions, strains]), /Asha|absent|missed|away/);
});

test('the review counts those who said they came only after the class had ended', () => {
  const { b, t, asha, dev, code } = studio();
  const other = signup(b, '9000000004', { code, batch: 'batch_3' });
  const id = classStarted(b, 20, 'batch_3');
  came(b, asha, id); // during class
  const review = () => {
    const r = as(b, t, 'GET', '/teacher/sessions/' + id + '/practice').body;
    return [r.joined, r.came_later, r.answered];
  };
  assert.deepEqual(review(), [1, 0, 0]);
  b.state.offsetMs += 2 * DAY;
  came(b, dev, id);
  say(b, other, id); // saying how it went, without a check-in, is coming too
  say(b, asha, id);
  assert.deepEqual(review(), [3, 2, 2]);
});

test('recent: the classes of the last 7 days that were theirs, the newest first, each as after_class has it', () => {
  const { b, asha } = studio();
  const old = ended(b, 7 * DAY + MIN);
  const first = ended(b, 5 * DAY);
  ended(b, 4 * DAY, 'batch_1');
  const last = ended(b, HOUR);
  const running = classStarted(b, 50, 'batch_3');
  say(b, asha, first, [{ item: 'vajrasana', reaction: 2, pain: 1, note: 'Left knee' }]);
  const { recent: list, after_class: after } = home(b, asha);
  assert.deepEqual(list.map((s) => s.id), [last, first], 'not one still running, one older, nor another batch\'s');
  assert.ok(!list.some((s) => [old, running].includes(s.id)));
  assert.deepEqual(list[1].said, { mood: null, items: [{ item: 'vajrasana', reaction: 2, pain: 1, note: 'Left knee' }] });
  assert.equal(after.id, running);
  b.state.offsetMs += 10 * MIN;
  const now = home(b, asha);
  const { mood_open: open, closes_at: closes, ...same } = now.recent[0];
  assert.deepEqual(same, now.after_class);
  assert.deepEqual([open, typeof closes], [true, 'string']);
});

test('whose class it was goes by its time: a move between batches changes nothing in the classes before it', () => {
  const { b, t, asha } = studio();
  const before = ended(b, 2 * DAY);
  const theirs = ended(b, 2 * DAY, 'batch_1');
  b.state.offsetMs += MIN;
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + asha.user.id + '/batch', { batch: 'batch_1' }).status, 200);
  b.state.offsetMs += DAY;
  const after = ended(b, 2 * HOUR);
  const mine = ended(b, 2 * HOUR, 'batch_1');
  assert.deepEqual(home(b, asha).recent.map((s) => s.id), [mine, before]);
  assert.deepEqual([came(b, asha, before).status, came(b, asha, mine).status], [200, 200]);
  for (const id of [theirs, after]) for (const value of [true, false]) assert.deepEqual(came(b, asha, id, value), refused(403, 'other_batch'));
});

test('a class of a batch deleted since, and one with a list of its own, can be answered as it was', () => {
  const { b, t, asha, dev } = studio();
  const id = ended(b, HOUR);
  as(b, t, 'PUT', '/teacher/sessions/' + id + '/sequence', { curriculum: 'beginner', items: [{ item: 'halasana', dose: '3', unit: 'breaths' }] });
  const moves = [asha, dev].map((who) => ({ student_id: who.user.id, to: 'batch_1' }));
  assert.equal(as(b, t, 'POST', '/teacher/batches/batch_3/delete', { moves }).status, 200);
  b.state.offsetMs += 2 * DAY;
  const shown = recent(b, asha, id);
  assert.deepEqual([shown.batch.name, shown.sequence.map((i) => i.item), shown.curriculum], ['Batch 3', ['halasana'], 'beginner']);
  assert.deepEqual([came(b, asha, id).status, say(b, asha, id, [{ item: 'halasana', reaction: 1 }]).status], [200, 200]);
  const row = b.ss.getSheetByName('checkins').rows()[1];
  assert.equal(row[5], 'Batch 3');
  assert.deepEqual(as(b, t, 'GET', '/teacher/sessions/' + id + '/practice').body.items.map((i) => i.item), ['halasana']);
});

/** Three classes of Batch 3, the first and the last of which Asha and Dev both came to, and nobody yet the second. */
function gap() {
  const { b, asha, dev } = studio();
  const classes = [5, 3, 1].map((days) => ended(b, days * DAY));
  for (const who of [asha, dev]) [0, 2].forEach((i) => came(b, who, classes[i]));
  return { b, asha, dev, second: classes[1], streaks: () => [streak(b, asha), streak(b, dev)] };
}

test('a class checked in to days later is in that student\'s own streak, and leaves the others\' as they are', () => {
  const { b, asha, dev, second, streaks } = gap();
  assert.deepEqual(streaks(), [2, 2], 'nobody came to the second: probably not held');
  assert.equal(came(b, asha, second).body.stats.streak_days, 3);
  assert.deepEqual(streaks(), [3, 2]);
  assert.equal(came(b, dev, second).body.stats.streak_days, 3, 'it is in Dev\'s once Dev says so too');
});

test('a late check-in taken back leaves every streak as it was', () => {
  const { b, asha, second, streaks } = gap();
  came(b, asha, second);
  assert.equal(came(b, asha, second, false).body.stats.streak_days, 2);
  assert.deepEqual(streaks(), [2, 2]);
});

test('a class someone came to, or said so of within 12 hours after it, was held: it is in everyone\'s streak', () => {
  for (const [late, left] of [[0, 0], [MIN, 1]]) {
    const { b, asha, dev } = studio();
    came(b, dev, ended(b, DAY));
    const id = ended(b, 12 * HOUR + late);
    came(b, asha, id);
    assert.deepEqual([streak(b, asha), streak(b, dev)], [1, left], late ? 'a minute later: Asha\'s alone' : 'at 12 hours: held');
  }
});

test('a send that comes again, or twice at once, is written once, and a late copy does not undo what came after', () => {
  const { b, asha } = studio();
  const id = ended(b, DAY);
  const twin = b.twin();
  let copy;
  b.meanwhile({ lock: 1 }, () => {
    copy = came(twin, asha, id, true, 'came-1');
  });
  assert.deepEqual(came(b, asha, id, true, 'came-1'), copy);
  assert.equal(checkins(b).length, 1);
  came(b, asha, id, false, 'came-2');
  assert.deepEqual(came(b, asha, id, true, 'came-1'), copy);
  assert.deepEqual(checkins(b), []);
});

test('who may say it, and what is refused', () => {
  const { b, t, asha } = studio();
  const id = ended(b, DAY);
  const waiting = signup(b, '9000000005');
  assert.equal(b.call('POST', '/sessions/' + id + '/came', { body: { came: true } }).status, 401);
  assert.deepEqual(came(b, waiting, id), refused(403, 'pending'));
  assert.deepEqual([home(b, waiting).recent, came(b, t, id)], [[], refused(403, 'other_batch')]);
  assert.deepEqual(came(b, asha, 999), refused(404, 'no_session'));
  for (const body of [{}, { came: 'yes' }, { came: null }]) assert.equal(as(b, asha, 'POST', '/sessions/' + id + '/came', body).status, 422);
  as(b, t, 'POST', '/teacher/students/' + asha.user.id + '/status', { status: 'rejected' });
  assert.deepEqual([home(b, asha).recent, came(b, asha, id)], [[], refused(403, 'pending')]);
  assert.deepEqual(checkins(b), []);
});

test('on a Sheet where setup() has not run since v1.1, with rows typed by hand', () => {
  const { b, asha } = studio(sheetOfV11);
  const id = ended(b, DAY);
  addRow(b, 'checkins', { user_id: 77, session_id: id, phase: 'before' });
  assert.equal(came(b, asha, id).status, 200);
  assert.equal(recent(b, asha, id).checked_in, true);
});
