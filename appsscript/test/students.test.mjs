// The teacher's list of students and the insights: since when a student has their status, the days and the strains of
// the last two weeks, and who a shared note is from.
import assert from 'node:assert/strict';
import test from 'node:test';
import { addRow, attend, classStarted, DAY, freshBackend, MIN, sheetOfV11, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

function studio(prepare = () => {}) {
  const b = freshBackend({ batches: 'studio', now: WEDNESDAY_6AM });
  prepare(b);
  const { t, code } = teacherAndCode(b);
  const asha = signup(b, '9000000002', { code, batch: 'batch_3', name: 'Asha' });
  const dev = signup(b, '9000000003', { code, batch: 'batch_3', name: 'Dev' });
  return { b, t, code, asha, dev };
}

const as = (b, who, method, path, body) => b.call(method, path, { token: who.token, body });
const iso = (ms) => new Date(Math.floor(ms / 1000) * 1000).toISOString().replace('.000Z', 'Z');
const insights = (b, t) => as(b, t, 'GET', '/teacher/insights').body;

for (const [sheet, prepare] of [['a Sheet of v1.2', undefined], ['a Sheet where setup() has not run since v1.1', sheetOfV11]]) {
  test('a deactivated student has the moment of it, kept when it is sent again, and a new one when taken back: ' + sheet, () => {
    const { b, t, asha } = studio(prepare);
    const student = () => as(b, t, 'GET', '/teacher/students').body.students.find((s) => s.id === asha.user.id);
    const set = (status) => assert.deepEqual(as(b, t, 'POST', '/teacher/students/' + asha.user.id + '/status', { status }), { status: 200, body: { ok: true } });
    assert.deepEqual([student().status, student().status_since], ['approved', null]);
    set('rejected');
    const since = iso(b.clock());
    assert.deepEqual([student().status, student().status_since, student().batch], ['rejected', since, 'batch_3']);
    b.state.offsetMs += DAY;
    set('rejected');
    assert.equal(student().status_since, since);
    assert.equal(as(b, asha, 'GET', '/home').body.user.status_since, since, 'the student reads their own');
    set('approved');
    assert.deepEqual([student().status, student().status_since], ['approved', iso(b.clock())]);
  });
}

test('a placement dates the status of a new student, and a move to another batch leaves it', () => {
  const { b, t } = studio();
  const s = signup(b, '9000000004');
  const place = (batch) => as(b, t, 'PUT', '/teacher/students/' + s.user.id + '/batch', { batch }).body.student;
  const since = iso(b.clock());
  assert.equal(place('batch_1').status_since, since);
  b.state.offsetMs += DAY;
  assert.equal(place('batch_2').status_since, since);
});

test('the insights count the students in class on each of the last 14 days in India, those with no class too', () => {
  const { b, t, asha, dev } = studio();
  const came = (who, id) => addRow(b, 'checkins', { user_id: who.user.id, session_id: id, phase: 'before', mood: 3, created_at: b.clock() });
  const yesterday = classStarted(b, 11 * 60, 'batch_3'); // 19:00 on Tuesday in India
  const late = classStarted(b, 7 * 60, 'batch_2'); // 23:00 the same evening
  const first = classStarted(b, 13 * 24 * 60 + 5 * 60, 'batch_1'); // 1:00 on the first of the 14 days
  const before = classStarted(b, 13 * 24 * 60 + 7 * 60, 'batch_1'); // 23:00 on the day before it
  [[asha, yesterday], [dev, yesterday], [asha, late], [dev, first], [asha, before]].forEach(([who, id]) => came(who, id));
  const soon = classStarted(b, -30, 'batch_1');
  came(asha, soon);
  const { days } = insights(b, t);
  assert.equal(days.length, 14);
  assert.deepEqual([days[0].date, days[13].date], ['2026-11-05', '2026-11-18'], 'today last');
  assert.deepEqual(days.filter((d) => d.joined), [{ date: '2026-11-05', joined: 1 }, { date: '2026-11-17', joined: 2 }],
    'a student at two classes counts once; a class still to come not yet');
});

test('the insights list each answer with strain or pain of the last 14 days, the newest first', () => {
  const { b, t, asha, dev } = studio();
  const session = classStarted(b, 50, 'batch_3');
  const say = (who, entries) => assert.equal(as(b, who, 'POST', '/sessions/' + session + '/practice', { entries }).status, 200);
  say(asha, [{ item: 'vajrasana', reaction: 2, pain: 1, note: ' Left knee ' }, { item: 'tadasana', reaction: 3 }]);
  const inClass = iso(b.clock());
  b.state.offsetMs += 10 * MIN;
  assert.equal(as(b, dev, 'POST', '/me/solo', { minutes: 5, entries: [{ item: 'bhujangasana', pain: 1 }] }).status, 200);
  const alone = iso(b.clock());
  addRow(b, 'practice', { id: 90, user_id: asha.user.id, session_id: session, item: 'halasana', pain: 1, created_at: b.clock() - 14 * DAY - MIN });
  addRow(b, 'practice', { id: 91, user_id: 999, session_id: session, item: 'halasana', pain: 1, created_at: b.clock() });
  b.context.onEdit({});
  assert.deepEqual(insights(b, t).strains, [
    { student_id: dev.user.id, name: 'Dev', item: 'bhujangasana', at: alone, note: null },
    { student_id: asha.user.id, name: 'Asha', item: 'vajrasana', at: inClass, note: 'Left knee' },
  ], 'not one older, nor one of someone no longer in the users tab');
  assert.deepEqual(as(b, asha, 'GET', '/teacher/insights'), { status: 403, body: { detail: 'teacher_only' } });
});

test('the insights give the mood change of the last 14 days beside that of every class so far', () => {
  const { b, t, asha, dev } = studio();
  const moods = () => {
    const i = insights(b, t);
    return [i.mood_change, i.mood_pairs, i.mood_change_14d, i.mood_pairs_14d];
  };
  assert.deepEqual(moods(), [null, 0, null, 0]);
  attend(b, asha.user.id, 'batch_3', 20, 2, 5);
  assert.deepEqual(moods(), [3, 1, null, 0]);
  attend(b, asha.user.id, 'batch_3', 5, 3, 4);
  attend(b, dev.user.id, 'batch_3', 5, 2, 4);
  attend(b, dev.user.id, 'batch_3', 3, 2, null); // no mood after: no pair
  assert.deepEqual(moods(), [2, 3, 1.5, 2]);
});

test('the teacher\'s day names who checked in to each class, as many as it counts', () => {
  const { b, t, asha, dev } = studio();
  const over = classStarted(b, 90, 'batch_1');
  addRow(b, 'checkins', { user_id: asha.user.id, session_id: over, phase: 'before', mood: 3, created_at: b.clock() });
  addRow(b, 'checkins', { user_id: asha.user.id, session_id: over, phase: 'after', mood: 4, created_at: b.clock() });
  const evening = as(b, t, 'GET', '/teacher/home').body.sessions[0];
  assert.deepEqual([evening.joined, evening.joined_ids], [0, []]);
  b.state.offsetMs += Date.parse('2026-11-18T18:30:00+05:30') - b.clock();
  for (const who of [dev, asha]) assert.equal(as(b, who, 'POST', '/sessions/' + evening.id + '/checkin', { phase: 'before', mood: 3 }).status, 200);
  const { sessions, earlier } = as(b, t, 'GET', '/teacher/home').body;
  assert.deepEqual([sessions[0].joined, sessions[0].joined_ids], [2, [dev.user.id, asha.user.id]]);
  const first = earlier.find((s) => s.id === over);
  assert.deepEqual([first.joined, first.joined_ids], [1, [asha.user.id]]);
  const moved = as(b, t, 'PUT', '/teacher/sessions/' + evening.id + '/time', { time: '19:30', duration_min: 60 }).body;
  assert.deepEqual([moved.joined, moved.joined_ids], [2, [dev.user.id, asha.user.id]]);
});

test('a shared note says which student it is from', () => {
  const { b, t, dev } = studio();
  as(b, dev, 'POST', '/me/shared', { text: 'My left knee hurts' });
  assert.deepEqual(as(b, t, 'GET', '/teacher/shared').body.shared.map((n) => [n.student_id, n.name, n.text]), [[dev.user.id, 'Dev', 'My left knee hurts']]);
});
