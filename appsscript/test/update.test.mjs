// A Sheet in use since v1.0, with a batch per level, moved to the batches of v1.1 (Update.gs): the students keep their
// level as a tag and everything they did, the old batches are closed, not deleted, and the teacher places each student
// in a new batch from the app. The move is run here as the owner runs it: from the script editor, or the Sheet's menu.
import assert from 'node:assert/strict';
import test from 'node:test';
import { addRow, attend, DAY, freshBackend, MIN, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

const as = (b, who, method, path, body, query) => b.call(method, path, { token: who.token, body, query });
const tab = (b, name) => b.ss.getSheetByName(name).rows();
const snapshot = (b, names) => Object.fromEntries(names.map((name) => [name, JSON.stringify(b.ss.getSheetByName(name).data)]));
/** A tab's rows as objects by header name. */
const rows = (b, name) => {
  const [header, ...lines] = tab(b, name);
  return lines.filter((line) => line[0] !== '').map((line) => Object.fromEntries(header.map((h, i) => [h, line[i]])));
};

/** A studio on v1.0's batches, Wednesday 6:00 in India: Asha and Ravi placed long ago (by hand, with no move logged),
 * Meera placed by the teacher in the app and already tagged Advanced, Neha waiting, Sunil removed. Asha came to
 * Beginner three days ago and yesterday, and missed the class between, which Ravi's classmate held. */
function inUse() {
  const b = freshBackend({ now: WEDNESDAY_6AM });
  const { t, code } = teacherAndCode(b);
  const asha = signup(b, '9000000002', { code, name: 'Asha', batch: 'beginner' });
  const mate = signup(b, '9000000003', { code, name: 'Classmate', batch: 'beginner' });
  const ravi = signup(b, '9000000004', { code, name: 'Ravi', batch: 'pain_management' });
  const meera = signup(b, '9000000005', { name: 'Meera' });
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + meera.user.id + '/batch', { batch: 'intermediate', note: 'Steady' }).status, 200);
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + meera.user.id + '/tag', { tag: 'advanced' }).status, 200);
  const neha = signup(b, '9000000006', { name: 'Neha' });
  const sunil = signup(b, '9000000007', { code, name: 'Sunil', batch: 'beginner' });
  assert.equal(as(b, t, 'POST', '/teacher/students/' + sunil.user.id + '/status', { status: 'rejected' }).status, 200);
  attend(b, asha.user.id, 'beginner', 3, 3, 4);
  attend(b, mate.user.id, 'beginner', 2, 3, 4);
  attend(b, asha.user.id, 'beginner', 1, 2, 4);
  return { b, t, asha, mate, ravi, meera, neha, sunil };
}

test('a Sheet from v1.0 moves to the v1.1 batches: tags from the old batches, everyone kept, the teacher to place each', () => {
  const { b, t, asha, mate, ravi, meera, neha, sunil } = inUse();
  // Before: the week's classes are made, and Asha checks in to today's 7:00 class, which then is hers whatever follows.
  const today = as(b, asha, 'GET', '/home').body.sessions[0];
  assert.deepEqual([today.batch.key, today.starts_at], ['beginner', '2026-11-18T01:30:00Z']);
  assert.equal(as(b, asha, 'POST', '/sessions/' + today.id + '/checkin', { phase: 'before', mood: 3 }).status, 200);
  const stats = as(b, asha, 'GET', '/me').body.stats;
  assert.deepEqual([stats.classes_joined, stats.streak_days], [3, 2], 'today and yesterday; the class she missed two days ago ends the run');
  const practice = as(b, asha, 'GET', '/me/practice', undefined, { days: 30 }).body;
  assert.deepEqual(practice.classes.map((c) => [c.class, c.curriculum]), [['Beginner', 'beginner'], ['Beginner', 'beginner']],
    'the two classes she has been to before today');
  const since = rows(b, 'users').find((u) => u.id === asha.user.id).batch_since;

  const message = b.context.updateTo11();
  assert.equal(message, 'Done. Closed: Beginner, Intermediate, Advanced and Pain management. Added: Batch 1, Batch 2 and Batch 3. ' +
    '5 students wait to be placed in a batch; 4 students took their old batch as their tag. Next, in the app, the teacher saves each new ' +
    'batch\'s Meet link (Today, under "Class links and group") and places each student in their batch (Students).');

  // The batches tab: the four level batches closed (no days), their rows, names and curricula kept; the three new ones.
  assert.deepEqual(rows(b, 'batches').map((r) => [r.key, r.name, r.curriculum, r.days, r.time]), [
    ['beginner', 'Beginner', 'beginner', '', '07:00'], ['intermediate', 'Intermediate', 'intermediate', '', '08:00'],
    ['advanced', 'Advanced', 'advanced', '', '09:00'], ['pain_management', 'Pain management', 'pain_management', '', '17:30'],
    ['batch_1', 'Batch 1', '', 'tue, thu, sat', '07:00'], ['batch_2', 'Batch 2', '', 'tue, thu, sat', '10:30'],
    ['batch_3', 'Batch 3', '', 'mon, wed, fri', '19:00']]);
  // The students: out of their batches, their level kept as a tag since they were placed in it; nobody's status changed.
  const users = Object.fromEntries(rows(b, 'users').map((u) => [u.name, u]));
  assert.deepEqual(['Asha', 'Classmate', 'Ravi', 'Meera', 'Neha', 'Sunil'].map((name) => [users[name].status, users[name].batch, users[name].tag]), [
    ['approved', '', 'beginner'], ['approved', '', 'beginner'], ['approved', '', 'pain_management'],
    ['approved', '', 'advanced'], ['pending', '', ''], ['rejected', '', 'beginner']], 'Meera keeps the tag the teacher gave her; Neha was in no batch');
  assert.equal(users.Asha.tag_since.getTime(), since.getTime(), 'Beginner since she was placed in the Beginner batch');
  assert.deepEqual(rows(b, 'batch_changes').map((c) => [c.student_id, c.from, c.to, c.note]), [
    [meera.user.id, '', 'intermediate', 'Steady'],
    [asha.user.id, 'beginner', '', 'v1.1: classes moved to batches by day and time'],
    [mate.user.id, 'beginner', '', 'v1.1: classes moved to batches by day and time'],
    [ravi.user.id, 'pain_management', '', 'v1.1: classes moved to batches by day and time'],
    [meera.user.id, 'intermediate', '', 'v1.1: classes moved to batches by day and time'],
    [sunil.user.id, 'beginner', '', 'v1.1: classes moved to batches by day and time']], 'each leaving is logged');

  // Asha in the app: signed in, approved, in no batch and with no classes, her tag and all she did as before.
  const home = as(b, asha, 'GET', '/home').body;
  assert.deepEqual([home.user.status, home.user.batch, home.user.tag, home.batch, home.sessions], ['approved', null, 'beginner', null, []]);
  assert.deepEqual(home.studio.batches.map((x) => x.key), ['batch_1', 'batch_2', 'batch_3']);
  assert.deepEqual(as(b, asha, 'GET', '/me').body.stats, stats, 'the classes she had stay hers: the same run, the same count');
  assert.deepEqual(as(b, asha, 'GET', '/me/practice', undefined, { days: 30 }).body, practice, 'past classes keep their names and sequences');
  assert.equal(as(b, asha, 'POST', '/me', { preferred_batch: 'batch_1' }).body.user.preferred_batch, 'batch_1', 'she can say which batch she would like');

  // The teacher: the three batches, five to place (four from the closed batches and Neha), and today's classes: the
  // 7:00 Beginner class someone has checked in to stays, the other level classes are gone, Batch 3 meets at 19:00.
  const day = as(b, t, 'GET', '/teacher/home').body;
  assert.deepEqual(day.batches.map((x) => x.key), ['batch_1', 'batch_2', 'batch_3']);
  assert.equal(day.pending_students, 5);
  assert.deepEqual(day.sessions.map((s) => [s.batch.key, s.batch.name, s.starts_at, s.curriculum]),
    [['beginner', 'Beginner', '2026-11-18T01:30:00Z', 'beginner'], ['batch_3', 'Batch 3', '2026-11-18T13:30:00Z', 'beginner']]);
  const coming = rows(b, 'class_sessions').filter((r) => r.starts_at.getTime() > b.clock()).map((r) => r.batch);
  assert.deepEqual([...new Set(coming)].sort(), ['batch_1', 'batch_2', 'batch_3', 'beginner'], 'no other class of a closed batch is left to come');
  const list = as(b, t, 'GET', '/teacher/students').body.students;
  assert.deepEqual(list.slice(0, 5).map((x) => x.name).sort(), ['Asha', 'Classmate', 'Meera', 'Neha', 'Ravi'], 'those to place come first');
  assert.equal(list.find((x) => x.id === asha.user.id).preferred_batch, 'batch_1');
  assert.deepEqual(as(b, t, 'PUT', '/teacher/students/' + asha.user.id + '/batch', { batch: 'beginner' }), { status: 400, body: { detail: 'no_batch' } },
    'a closed batch takes no one');
  assert.match(as(b, t, 'GET', '/teacher/insights').body.sessions.map((s) => s.class).join(), /^Beginner(,Beginner)+$/, 'past classes keep their names');

  // Her class of this morning is still hers to answer, though its batch has closed.
  b.state.offsetMs += 110 * MIN; // 7:50, as it ends
  assert.equal(as(b, asha, 'GET', '/home').body.after_class.id, today.id);
  assert.equal(as(b, asha, 'POST', '/sessions/' + today.id + '/checkin', { phase: 'after', mood: 4 }).status, 200);
  assert.equal(as(b, asha, 'POST', '/sessions/' + today.id + '/practice', { entries: [{ item: 'tadasana', reaction: 3 }] }).status, 200);

  // The teacher places her: Batch 1's classes, her own level's sequence, and her run goes on.
  const placed = as(b, t, 'PUT', '/teacher/students/' + asha.user.id + '/batch', { batch: 'batch_1' });
  assert.deepEqual([placed.status, placed.body.student.batch, placed.body.student.tag, placed.body.student.preferred_batch], [200, 'batch_1', 'beginner', null]);
  const hers = as(b, asha, 'GET', '/home').body;
  assert.deepEqual(hers.sessions.map((s) => [s.batch.key, s.starts_at, s.curriculum]), [['batch_1', '2026-11-19T01:30:00Z', 'beginner'],
    ['batch_1', '2026-11-21T01:30:00Z', 'beginner'], ['batch_1', '2026-11-24T01:30:00Z', 'beginner']]);
  assert.deepEqual(as(b, asha, 'GET', '/me').body.stats.streak_days, stats.streak_days);
  assert.deepEqual(rows(b, 'batch_changes').slice(-1).map((c) => [c.student_id, c.from, c.to]), [[asha.user.id, '', 'batch_1']]);
  // Meera, Advanced, placed in the same batch, follows her own sequence there.
  as(b, t, 'PUT', '/teacher/students/' + meera.user.id + '/batch', { batch: 'batch_1' });
  assert.deepEqual([...new Set(as(b, meera, 'GET', '/home').body.sessions.map((s) => s.curriculum))], ['advanced']);
  // Sunil, removed before, stays removed until the teacher places him.
  assert.deepEqual(as(b, t, 'POST', '/teacher/students/' + sunil.user.id + '/status', { status: 'approved' }), { status: 400, body: { detail: 'needs_batch' } });
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + sunil.user.id + '/batch', { batch: 'batch_3' }).body.student.status, 'approved');
});

test('the move runs once: again, or on a Sheet set up with v1.1, it changes nothing', () => {
  const { b } = inUse();
  b.context.updateTo11();
  const tabs = ['batches', 'users', 'batch_changes', 'class_sessions'];
  const after = snapshot(b, tabs);
  assert.equal(b.context.updateTo11(), 'Nothing to do: this Sheet already has the batches of v1.1.');
  assert.deepEqual(snapshot(b, tabs), after);

  const fresh = freshBackend({ batches: 'studio' });
  const { t, code } = teacherAndCode(fresh);
  signup(fresh, '9000000002', { code, batch: 'batch_2' });
  const before = snapshot(fresh, tabs);
  assert.equal(fresh.context.updateTo11(), 'Nothing to do: this Sheet already has the batches of v1.1.');
  assert.deepEqual(snapshot(fresh, tabs), before);
  assert.equal(as(fresh, t, 'GET', '/teacher/home').body.pending_students, 0);
});

test('a level batch the owner had closed already gives its students up too; a batch of the owner\'s own stays as it is', () => {
  const { b, asha, mate, ravi } = inUse();
  const batches = b.ss.getSheetByName('batches');
  const at = (key, column) => [batches.rows().findIndex((r) => r[0] === key) + 1, batches.rows()[0].indexOf(column) + 1];
  batches.getRange(...at('beginner', 'days')).setValue(''); // closed by hand, Asha and her classmate still in it
  addRow(b, 'batches', { key: 'batch_4', name: 'Batch 4', days: 'mon', time: '08:00', duration_min: 60 });
  const users = b.ss.getSheetByName('users');
  users.getRange(users.rows().findIndex((r) => r[0] === ravi.user.id) + 1, users.rows()[0].indexOf('batch') + 1).setValue('batch_4');
  b.context.onEdit({});
  assert.match(b.context.updateTo11(), /^Done\. Closed: Intermediate, Advanced and Pain management\. Added: .*\. 4 students wait to be placed in a batch; 3 students took/,
    'Asha, her classmate, Meera and Neha');
  const now = Object.fromEntries(rows(b, 'users').map((u) => [u.id, [u.batch, u.tag]]));
  assert.deepEqual([now[asha.user.id], now[mate.user.id], now[ravi.user.id]], [['', 'beginner'], ['', 'beginner'], ['batch_4', '']]);
  assert.equal(rows(b, 'batches').find((r) => r.key === 'batch_4').days, 'mon', 'and Batch 4 goes on');
  // Once every level batch is closed and the new ones are there, one student left behind is still taken.
  users.getRange(users.rows().findIndex((r) => r[0] === mate.user.id) + 1, users.rows()[0].indexOf('batch') + 1).setValue('beginner');
  b.context.onEdit({});
  assert.match(b.context.updateTo11(), /^Done\. 4 students wait/);
  assert.equal(rows(b, 'users').find((u) => u.id === mate.user.id).batch, '');
});

test('a Sheet from before the columns of v1.1 takes them with the move, and until then is served as it is', () => {
  const { b, t, asha } = inUse();
  // As the live Sheet is: no preferred_batch, tag or tag_since columns (Meera's tag aside, which added two of them).
  const sheet = b.ss.getSheetByName('users');
  const header = sheet.rows()[0];
  assert.deepEqual(header.slice(10, 14), ['preferred_batch', 'tag', 'tag_since', 'tags_before'], 'setup() made them here');
  const later = header.slice(10).map(() => '');
  for (let r = 1; r <= sheet.getLastRow(); r++) sheet.getRange(r, 11, 1, later.length).setValues([later]);
  b.context.onEdit({});
  assert.equal(as(b, asha, 'GET', '/home').body.user.tag, null);
  assert.equal(as(b, t, 'GET', '/teacher/students').status, 200);
  b.context.updateTo11();
  assert.deepEqual(sheet.rows()[0].slice(10, 14), ['preferred_batch', 'tag', 'tag_since', 'tags_before']);
  assert.equal(as(b, asha, 'GET', '/home').body.user.tag, 'beginner');
});

test('the menu\'s "Move to the v1.1 batches…" says what it will do and asks first', () => {
  const { b } = inUse();
  const { state, context } = b;
  const tabs = ['batches', 'users', 'batch_changes'];
  const before = snapshot(b, tabs);
  state.answers.push('NO');
  context.moveToNewBatches();
  const [ask] = state.dialogs.splice(0);
  assert.equal(ask.buttons, 'YES_NO');
  assert.match(ask.prompt, /^This closes Beginner, Intermediate, Advanced and Pain management, which v1\.1 does not have, and adds Batch 1, Batch 2 and Batch 3\./);
  assert.match(ask.prompt, /5 students are in the batches of v1\.0\. Each keeps their level as a tag/);
  assert.deepEqual(snapshot(b, tabs), before, 'No: nothing changed');
  state.answers.push('YES');
  context.moveToNewBatches();
  const [, done] = state.dialogs.splice(0);
  assert.match(done.prompt, /^Done\. Closed: Beginner, Intermediate, Advanced and Pain management\. Added: Batch 1, Batch 2 and Batch 3\. 5 students wait/);
  context.moveToNewBatches();
  assert.deepEqual(state.dialogs.splice(0).map((d) => d.prompt), ['Nothing to do: this Sheet already has the batches of v1.1.']);
});

test('the move waits for the app\'s writes: it takes the script lock', () => {
  const { b } = inUse();
  const tabs = ['batches', 'users', 'batch_changes'];
  const before = snapshot(b, tabs);
  b.state.lockFree = false;
  assert.throws(() => b.context.updateTo11(), /busy writing to the Sheet/);
  assert.deepEqual(snapshot(b, tabs), before);
  b.state.lockFree = true;
  const locks = b.state.locks;
  assert.match(b.context.updateTo11(), /^Done\./);
  assert.deepEqual([b.state.locks, b.state.lockHeld], [locks + 1, 0]);
});
