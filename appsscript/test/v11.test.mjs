// What v1.1 adds, on the batches its setup() makes from content/studio.json: three times of the week that students of
// every level share. A student asks for a batch at sign-up and waits for the teacher; the teacher's tag is the student's
// level, and sets the sequence they follow in class; every answer of the intake is optional.
import assert from 'node:assert/strict';
import test from 'node:test';
import { classStarted, freshBackend, setting, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

/** A v1.1 studio on Wednesday 18 November 2026, 6:00 in India: Batch 3 meets today at 19:00, Batches 1 and 2 tomorrow. */
function studio() {
  const b = freshBackend({ batches: 'studio', now: WEDNESDAY_6AM });
  const { t, code } = teacherAndCode(b);
  return { b, t, code };
}

const join = (b, phone, more = {}) => b.call('POST', '/auth/signup', {
  body: Object.assign({ name: 'Student ' + phone, phone, password: 'secret1', code: setting(b, 'group_code') }, more),
});
const as = (b, who, method, path, body) => b.call(method, path, { token: who.token, body });
const home = (b, who) => as(b, who, 'GET', '/home').body;
const iso = (ms) => new Date(Math.floor(ms / 1000) * 1000).toISOString().replace('.000Z', 'Z');
const sequence = (b, who, key) => as(b, who, 'GET', '/curricula').body.curricula.find((c) => c.key === key).items.map((i) => i.item);

test('setup makes the batches of v1.1: three times of the week, an hour each, in India time', () => {
  const { b, t } = studio();
  const batches = b.call('GET', '/studio', { query: { lang: 'mr' } }).body.batches;
  assert.deepEqual(batches.map((x) => [x.key, x.name, x.days, x.time, x.duration_min]), [
    ['batch_1', 'बॅच १', ['tue', 'thu', 'sat'], '07:00', 60], ['batch_2', 'बॅच २', ['tue', 'thu', 'sat'], '10:30', 60],
    ['batch_3', 'बॅच ३', ['mon', 'wed', 'fri'], '19:00', 60]]);
  const day = as(b, t, 'GET', '/teacher/home').body;
  assert.deepEqual(day.sessions.map((s) => [s.batch.key, s.starts_at, s.duration_min, s.curriculum, s.own_curriculum]),
    [['batch_3', '2026-11-18T13:30:00Z', 60, 'beginner', null]], 'Wednesday: Batch 3 alone, 19:00 in India');
  assert.deepEqual(day.batches.map((x) => [x.key, x.meet_link]), [['batch_1', null], ['batch_2', null], ['batch_3', null]]);
  const india = (date) => new Date(date.getTime() + 330 * 60000).toISOString().slice(0, 16);
  const week = b.ss.getSheetByName('class_sessions').rows().slice(1).map((r) => r[1] + ' ' + india(r[2])).sort();
  assert.deepEqual(week, [
    'batch_1 2026-11-19T07:00', 'batch_1 2026-11-21T07:00', 'batch_1 2026-11-24T07:00',
    'batch_2 2026-11-19T10:30', 'batch_2 2026-11-21T10:30', 'batch_2 2026-11-24T10:30',
    'batch_3 2026-11-18T19:00', 'batch_3 2026-11-20T19:00', 'batch_3 2026-11-23T19:00'], 'Tue, Thu, Sat and Mon, Wed, Fri; none on Sunday');
});

test('a student signs up with the batch they prefer and waits; the teacher places them, there or elsewhere', () => {
  const { b, t } = studio();
  const first = join(b, '9000000002', { preferred_batch: 'batch_2' });
  assert.equal(first.status, 200, JSON.stringify(first));
  assert.deepEqual([first.body.user.status, first.body.user.batch, first.body.user.preferred_batch, first.body.user.tag, first.body.user.tag_since],
    ['pending', null, 'batch_2', null, null]);
  assert.deepEqual(join(b, '9000000003', { preferred_batch: 'beginner' }), { status: 400, body: { detail: 'no_batch' } }, 'not a batch here');
  const second = join(b, '9000000003'); // an app before v1.1 names none
  assert.deepEqual([second.status, second.body.user.preferred_batch], [200, null]);
  const teacher = b.call('POST', '/auth/signup', { body: { name: 'x', phone: '9000000009', password: 'secret1', role: 'teacher', code: 'nope', preferred_batch: 'batch_1' } });
  assert.equal(teacher.body.detail, 'bad_teacher_code', 'the code is checked first');

  const one = { token: first.body.token, user: first.body.user };
  const waiting = home(b, one);
  assert.deepEqual([waiting.batch, waiting.sessions, waiting.user.preferred_batch, waiting.studio.batches.length], [null, [], 'batch_2', 3]);
  assert.equal(as(b, one, 'POST', '/me', { preferred_batch: 'batch_3' }).body.user.preferred_batch, 'batch_3', 'they may change their mind');
  assert.deepEqual(as(b, one, 'POST', '/me', { preferred_batch: 'nope' }), { status: 400, body: { detail: 'no_batch' } });
  assert.deepEqual(as(b, t, 'POST', '/me', { preferred_batch: 'batch_1' }), { status: 403, body: { detail: 'students_only' } });
  assert.equal(as(b, one, 'POST', '/me', { lang: 'hi' }).body.user.preferred_batch, 'batch_3', 'left out, it stays');

  const list = as(b, t, 'GET', '/teacher/students').body.students;
  assert.deepEqual(list.map((x) => [x.id, x.status, x.preferred_batch]).sort(), [[one.user.id, 'pending', 'batch_3'], [second.body.user.id, 'pending', null]]);
  assert.equal(as(b, t, 'GET', '/teacher/home').body.pending_students, 2);

  // The teacher places the first where they asked, and the second in another batch.
  const placed = as(b, t, 'PUT', '/teacher/students/' + one.user.id + '/batch', { batch: 'batch_3', note: 'As asked' });
  assert.deepEqual([placed.status, placed.body.student.batch, placed.body.student.status, placed.body.student.preferred_batch],
    [200, 'batch_3', 'approved', null], 'what they asked for is answered, and forgotten');
  as(b, t, 'PUT', '/teacher/students/' + second.body.user.id + '/batch', { batch: 'batch_1' });
  assert.equal(as(b, t, 'GET', '/teacher/home').body.pending_students, 0);
  const mine = home(b, one);
  assert.deepEqual([mine.batch.key, mine.batch.days, mine.batch.time, mine.batch.duration_min], ['batch_3', ['mon', 'wed', 'fri'], '19:00', 60]);
  assert.deepEqual(mine.sessions.map((s) => [s.batch.key, s.starts_at, s.duration_min]), [['batch_3', '2026-11-18T13:30:00Z', 60],
    ['batch_3', '2026-11-20T13:30:00Z', 60], ['batch_3', '2026-11-23T13:30:00Z', 60]], 'their batch only: Monday, Wednesday and Friday at 19:00 in India');
  assert.deepEqual(home(b, { token: second.body.token }).sessions.map((s) => s.starts_at),
    ['2026-11-19T01:30:00Z', '2026-11-21T01:30:00Z', '2026-11-24T01:30:00Z'], 'Batch 1: Tuesday, Thursday and Saturday at 7:00');
});

test('the teacher tags a student with their level, changes it whenever, and removes it; both see it', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_3' });
  const waiting = signup(b, '9000000003');
  const tag = (who, value) => as(b, t, 'PUT', '/teacher/students/' + who.user.id + '/tag', { tag: value });
  const given = tag(s, 'beginner');
  const since = iso(b.clock());
  assert.deepEqual([given.status, given.body.ok, given.body.student.tag, given.body.student.tag_since], [200, true, 'beginner', since]);
  assert.deepEqual([home(b, s).user.tag, as(b, s, 'GET', '/me').body.user.tag_since], ['beginner', since], 'the student sees it');
  b.state.offsetMs += 3 * 86400000;
  assert.equal(tag(s, 'beginner').body.student.tag_since, since, 'the same tag again keeps its date');
  const moved = tag(s, 'intermediate').body.student;
  assert.deepEqual([moved.tag, moved.tag_since], ['intermediate', iso(b.clock())], 'a new level, from today');
  assert.equal(tag(waiting, 'pain_management').body.student.tag, 'pain_management', 'one still waiting can be tagged');
  const seen = as(b, t, 'GET', '/teacher/students').body.students;
  assert.deepEqual(seen.map((x) => [x.id, x.tag]), [[waiting.user.id, 'pain_management'], [s.user.id, 'intermediate']]);
  const none = tag(s, null).body.student;
  assert.deepEqual([none.tag, none.tag_since], [null, null]);

  assert.deepEqual(tag(s, 'expert'), { status: 400, body: { detail: 'no_tag' } }, 'a tag is one of the curricula');
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + s.user.id + '/tag', {}).status, 422);
  assert.deepEqual(as(b, s, 'PUT', '/teacher/students/' + s.user.id + '/tag', { tag: 'advanced' }), { status: 403, body: { detail: 'teacher_only' } });
  assert.deepEqual(tag({ user: { id: t.user.id } }, 'advanced'), { status: 404, body: { detail: 'no_student' } });
  assert.deepEqual(b.ss.getSheetByName('users').rows()[0].slice(10, 14), ['preferred_batch', 'tag', 'tag_since', 'tags_before']);
});

test('in class each student follows the sequence of their tag; one the teacher chooses for a class is everyone\'s', () => {
  const { b, t, code } = studio();
  const tagged = signup(b, '9000000002', { code, batch: 'batch_3' });
  const plain = signup(b, '9000000003', { code, batch: 'batch_3' });
  as(b, t, 'PUT', '/teacher/students/' + tagged.user.id + '/tag', { tag: 'intermediate' });
  const plans = (who) => home(b, who).sessions.map((s) => s.curriculum);
  assert.deepEqual(plans(tagged), ['intermediate', 'intermediate', 'intermediate']);
  assert.deepEqual(plans(plain), ['beginner', 'beginner', 'beginner'], 'with no tag, the first sequence');
  const today = home(b, tagged).sessions[0].id;
  const choose = (curriculum) => as(b, t, 'PUT', '/teacher/sessions/' + today + '/curriculum', { curriculum });
  assert.deepEqual(choose('pain_management'), { status: 200, body: { ok: true, curriculum: 'pain_management' } });
  assert.deepEqual(plans(tagged), ['pain_management', 'intermediate', 'intermediate'], 'that class alone');
  assert.deepEqual(plans(plain), ['pain_management', 'beginner', 'beginner']);
  const day = () => as(b, t, 'GET', '/teacher/home').body.sessions.map((s) => [s.id, s.curriculum, s.own_curriculum]);
  assert.deepEqual(day(), [[today, 'pain_management', 'pain_management']]);
  assert.deepEqual(choose(null), { status: 200, body: { ok: true, curriculum: null } }, 'back to each student\'s tag');
  assert.deepEqual(day(), [[today, 'beginner', null]]);
  assert.deepEqual(plans(tagged), ['intermediate', 'intermediate', 'intermediate']);
  assert.deepEqual(choose('nope'), { status: 400, body: { detail: 'no_curriculum' } });
  assert.equal(as(b, t, 'PUT', '/teacher/sessions/' + today + '/curriculum', {}).status, 422);
});

test('a class\'s review covers the sequences of those who came, or the one the teacher chose for it', () => {
  const { b, t, code } = studio();
  const tagged = signup(b, '9000000002', { code, batch: 'batch_3' });
  const plain = signup(b, '9000000003', { code, batch: 'batch_3' });
  const away = signup(b, '9000000004', { code, batch: 'batch_3' });
  as(b, t, 'PUT', '/teacher/students/' + tagged.user.id + '/tag', { tag: 'intermediate' });
  as(b, t, 'PUT', '/teacher/students/' + away.user.id + '/tag', { tag: 'advanced' });
  b.state.offsetMs += 3600000;
  const session = classStarted(b, 50, 'batch_3');
  const beginner = sequence(b, t, 'beginner');
  const intermediate = sequence(b, t, 'intermediate');
  const said = intermediate.find((item) => !beginner.includes(item));
  for (const who of [tagged, plain]) assert.equal(as(b, who, 'POST', '/sessions/' + session + '/checkin', { phase: 'before', mood: 3 }).status, 200);
  assert.equal(as(b, tagged, 'POST', '/sessions/' + session + '/practice', { entries: [{ item: said, reaction: 3 }] }).status, 200);
  const review = () => as(b, t, 'GET', '/teacher/sessions/' + session + '/practice').body;
  const mixed = review();
  assert.deepEqual([mixed.curricula, mixed.curriculum, mixed.joined, mixed.answered], [['beginner', 'intermediate'], 'beginner', 2, 1],
    'the two who came: one with no tag, one Intermediate; not the Advanced student who stayed away');
  assert.deepEqual(mixed.items.map((i) => i.item), beginner.concat(intermediate.filter((item) => !beginner.includes(item))), 'each item once');
  assert.deepEqual(mixed.items.find((i) => i.item === said).reactions, [0, 0, 1, 0]);
  as(b, t, 'PUT', '/teacher/sessions/' + session + '/curriculum', { curriculum: 'advanced' });
  const chosen = review();
  const advanced = sequence(b, t, 'advanced');
  assert.deepEqual([chosen.curricula, chosen.curriculum], [['advanced'], 'advanced']);
  assert.deepEqual(chosen.items.map((i) => i.item), advanced.concat(advanced.includes(said) ? [] : [said]), 'and what was answered besides');
});

test('every answer of the intake is optional, and a student sends it when they wish', () => {
  const { b, t } = studio();
  const r = join(b, '9000000002', { preferred_batch: 'batch_2' });
  const s = { token: r.body.token, user: r.body.user };
  const send = (body) => as(b, s, 'PUT', '/me/intake', body);
  const empty = send({});
  assert.equal(empty.status, 200, JSON.stringify(empty));
  const { updated_at: at, ...rest } = empty.body.intake;
  assert.deepEqual(rest, { age: null, height_cm: null, weight_kg: null, food: null, meals: null, pain: [], pain_note: null, ratings: [],
    suggested_batch: 'batch_2', suggested_tag: null });
  assert.equal(at, iso(b.clock()));
  const knee = send({ pain: 'knee' }).body.intake;
  assert.deepEqual([knee.age, knee.pain, knee.suggested_tag], [null, ['knee'], 'pain_management'], 'pain alone points to Pain management');
  const all = (reaction) => ['tadasana', 'vrikshasana', 'trikonasana', 'vajrasana', 'bhujangasana', 'paschimottanasana'].map((item) => ({ item, reaction }));
  const steady = send({ age: 34, ratings: all(4) }).body.intake;
  assert.deepEqual([steady.age, steady.pain, steady.food, steady.suggested_tag], [34, [], null, 'intermediate'], 'a second send replaces the first');
  assert.equal(send({ food: 'vegan', ratings: all(2) }).body.intake.suggested_tag, 'beginner');
  assert.equal(send({ weight_kg: 60 }).body.intake.suggested_tag, null, 'nothing about pain or the poses: no ground for a tag');
  for (const bad of [{ age: 4 }, { height_cm: 300 }, { food: 'meat' }, { ratings: null }, { ratings: [{ item: 'tadasana', reaction: 9 }] }]) {
    assert.equal(send(bad).status, 422, JSON.stringify(bad));
  }
  assert.deepEqual(send({ ratings: [{ item: 'sirsasana', reaction: 2 }] }), { status: 400, body: { detail: 'unknown_item' } });
  const seen = as(b, t, 'GET', '/teacher/students').body.students[0].intake;
  assert.deepEqual([seen.age, seen.height_cm, seen.weight_kg, seen.food], [null, null, 60, null], 'the teacher reads what was given');
  assert.deepEqual(as(b, s, 'GET', '/me/intake').body.intake, seen);
  as(b, t, 'PUT', '/teacher/students/' + s.user.id + '/batch', { batch: 'batch_1' });
  assert.equal(as(b, s, 'GET', '/me/intake').body.intake.suggested_batch, 'batch_1', 'for an app before v1.1: an open batch, the first when none was asked for');
});

test('a batch with no days is closed: not offered, no students placed, no classes; its name stays', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_2' });
  assert.equal(home(b, s).sessions.length, 3);
  const sheet = b.ss.getSheetByName('batches');
  const row = sheet.rows().findIndex((r) => r[0] === 'batch_2') + 1;
  sheet.getRange(row, sheet.rows()[0].indexOf('days') + 1).setValue('');
  b.context.onEdit({});
  assert.deepEqual(b.call('GET', '/studio').body.batches.map((x) => x.key), ['batch_1', 'batch_3']);
  assert.deepEqual(as(b, t, 'GET', '/teacher/home').body.batches.map((x) => x.key), ['batch_1', 'batch_3']);
  assert.deepEqual(join(b, '9000000003', { preferred_batch: 'batch_2' }), { status: 400, body: { detail: 'no_batch' } });
  assert.deepEqual(as(b, t, 'PUT', '/teacher/students/' + s.user.id + '/batch', { batch: 'batch_2' }), { status: 400, body: { detail: 'no_batch' } });
  const mine = home(b, s);
  assert.deepEqual([mine.batch.name, mine.batch.days, mine.sessions], ['Batch 2', [], []], 'its classes to come are gone');
});

test('on a Sheet that still has the level batches, a tag wins over the batch\'s sequence, and one with no tag follows the batch\'s', () => {
  const b = freshBackend({ now: WEDNESDAY_6AM });
  const { t, code } = teacherAndCode(b);
  const tagged = signup(b, '9000000002', { code, batch: 'intermediate' });
  const plain = signup(b, '9000000003', { code, batch: 'intermediate' });
  as(b, t, 'PUT', '/teacher/students/' + tagged.user.id + '/tag', { tag: 'advanced' });
  assert.deepEqual([...new Set(home(b, tagged).sessions.map((s) => s.curriculum))], ['advanced']);
  assert.deepEqual([...new Set(home(b, plain).sessions.map((s) => s.curriculum))], ['intermediate']);
});

test('the practice summary names the sequence a past class had for the student, where the Sheet still says', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_3' });
  const plain = signup(b, '9000000003', { code, batch: 'batch_3' });
  const tag = (value) => as(b, t, 'PUT', '/teacher/students/' + s.user.id + '/tag', { tag: value });
  tag('beginner');
  const first = classStarted(b, 50, 'batch_3');
  for (const who of [s, plain]) as(b, who, 'POST', '/sessions/' + first + '/checkin', { phase: 'before', mood: 3 });
  b.state.offsetMs += 2 * 86400000;
  tag('intermediate'); // she moves up
  b.state.offsetMs += 2 * 3600000;
  const second = classStarted(b, 50, 'batch_3');
  as(b, s, 'POST', '/sessions/' + second + '/checkin', { phase: 'before', mood: 4 });
  const third = classStarted(b, 20, 'batch_3');
  as(b, t, 'PUT', '/teacher/sessions/' + third + '/curriculum', { curriculum: 'pain_management' });
  as(b, s, 'POST', '/sessions/' + third + '/checkin', { phase: 'before', mood: 4 });
  b.state.offsetMs += 3600000;
  const classes = (who) => as(b, who, 'GET', '/me/practice').body.classes.map((c) => c.curriculum);
  assert.deepEqual(classes(s), ['beginner', 'intermediate', 'pain_management'], 'the tag of each class\'s start; the class\'s own');
  assert.deepEqual(classes(plain), ['beginner'], 'never tagged: the first sequence');
  const users = b.ss.getSheetByName('users');
  users.getRange(users.rows().findIndex((r) => r[0] === s.user.id) + 1, users.rows()[0].indexOf('tags_before') + 1).setValue('soon until later, ?');
  b.context.onEdit({});
  assert.deepEqual(classes(s), [null, 'intermediate', 'pain_management'], 'where the Sheet keeps nothing of the tag before: not known');
});

test('a tag given once a class has begun changes nothing in that class: she is asked about what she did in it', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_3' });
  const tag = (value) => assert.equal(as(b, t, 'PUT', '/teacher/students/' + s.user.id + '/tag', { tag: value }).status, 200);
  const today = home(b, s).sessions[0]; // Batch 3 at 19:00
  const at = (hhmm) => {
    b.state.offsetMs += Date.parse('2026-11-18T' + hhmm + ':00+05:30') - b.clock();
  };
  const plan = () => [home(b, s).after_class, ...home(b, s).sessions].filter((c) => c).map((c) => c.curriculum);
  at('19:10');
  assert.equal(as(b, s, 'POST', '/sessions/' + today.id + '/checkin', { phase: 'before', mood: 3 }).status, 200);
  tag('advanced');
  assert.deepEqual(plan(), ['beginner', 'advanced', 'advanced'], 'under way: as it began; the classes to come, her new tag');
  at('20:05');
  assert.deepEqual(plan(), ['beginner', 'advanced', 'advanced']);
  tag('intermediate'); // the first tag was a slip of the finger
  assert.deepEqual(plan(), ['beginner', 'intermediate', 'intermediate'], 'two tags since: still as it began');
  assert.equal(as(b, s, 'POST', '/sessions/' + today.id + '/practice', { entries: [{ item: 'tadasana', reaction: 2, pain: 1 }] }).status, 200);
  assert.deepEqual(as(b, t, 'GET', '/teacher/sessions/' + today.id + '/practice').body.curricula, ['beginner'], 'the review covers what she did');
  tag(null);
  assert.deepEqual(plan(), ['beginner', 'beginner', 'beginner']);
  assert.match(b.ss.getSheetByName('users').rows().find((r) => r[0] === s.user.id)[13],
    /^none until 2026-11-18T13:40:\d\dZ, advanced until 2026-11-18T14:35:\d\dZ, intermediate until 2026-11-18T14:35:\d\dZ$/, 'as the Sheet keeps it');
  // The next class she begins with the tag she has by then.
  tag('advanced');
  b.state.offsetMs += 2 * 86400000 - 60 * 60000; // Friday, 19:05
  assert.deepEqual(plan().slice(0, 1), ['advanced']);
});
