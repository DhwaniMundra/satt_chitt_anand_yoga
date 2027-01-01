// The teacher's batches: making, changing and deleting them, what the classes to come do, and that a deletion is done
// once and whole.
import assert from 'node:assert/strict';
import test from 'node:test';
import { FakeRange } from './fakes.mjs';
import { freshBackend, sheetOfV11, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

/** A studio on Wednesday 18 November 2026, 6:00 in India: Batch 3 meets today at 19:00, Batches 1 and 2 tomorrow. */
function studio(prepare = () => {}) {
  const b = freshBackend({ batches: 'studio', now: WEDNESDAY_6AM });
  prepare(b);
  const { t, code } = teacherAndCode(b);
  return { b, t, code };
}

const as = (b, who, method, path, body, requestId) => b.call(method, path, { token: who.token, body, requestId });
const home = (b, who) => as(b, who, 'GET', '/home').body;
const day = (b, t) => as(b, t, 'GET', '/teacher/home').body;
const change = (b, t, key, body) => as(b, t, 'PUT', '/teacher/batches/' + key, body);
const remove = (b, t, key, moves = [], requestId) => as(b, t, 'POST', '/teacher/batches/' + key + '/delete', { moves }, requestId);
const starts = (b, batch) => b.ss.getSheetByName('class_sessions').rows().slice(1).filter((r) => r[1] === batch)
  .map((r) => new Date(r[2].getTime() + 330 * 60000).toISOString().slice(5, 16)).sort();
/** A tab's rows as objects by column. */
function rows(b, tab) {
  const [header, ...lines] = b.ss.getSheetByName(tab).rows();
  return lines.map((line) => Object.fromEntries(header.map((h, i) => [h, line[i]])));
}
const userOf = (b, who) => rows(b, 'users').find((u) => u.id === who.user.id);
const at = (b, iso) => {
  b.state.offsetMs += Date.parse(iso) - b.clock();
};

const evening = { name: ' Early birds ', days: ['sat', 'mon'], time: '6:15', duration_min: 45, meet_link: 'meet.google.com/abc-defg-hij' };

test('a new batch: its key from the server, one name in every language, its classes made at the next visit', () => {
  const { b, t, code } = studio();
  const made = as(b, t, 'POST', '/teacher/batches', evening);
  assert.deepEqual(made, { status: 200, body: { batch: { key: 'batch_4', name: 'Early birds', about: '', days: ['mon', 'sat'], time: '06:15',
    duration_min: 45, meet_link: 'https://meet.google.com/abc-defg-hij', students: 0 } } });
  assert.equal(b.call('GET', '/studio', { query: { lang: 'mr' } }).body.batches[3].name, 'Early birds');
  const s = signup(b, '9000000002', { code, batch: 'batch_4' });
  assert.deepEqual(home(b, s).sessions.map((x) => [x.starts_at, x.duration_min]), [['2026-11-21T00:45:00Z', 45], ['2026-11-23T00:45:00Z', 45]]);
  assert.equal(day(b, t).batches.find((x) => x.key === 'batch_4').students, 1);
});

test('a new batch sent twice is made once, with its request id or as a second tap', () => {
  const { b, t } = studio();
  const first = as(b, t, 'POST', '/teacher/batches', evening, 'new-1');
  assert.deepEqual(as(b, t, 'POST', '/teacher/batches', evening, 'new-1'), first);
  assert.deepEqual(as(b, t, 'POST', '/teacher/batches', evening, 'new-2'), first);
  assert.equal(rows(b, 'batches').length, 4);
  assert.equal(as(b, t, 'POST', '/teacher/batches', { ...evening, time: '08:00' }).body.batch.key, 'batch_5');
  remove(b, t, 'batch_5');
  assert.equal(as(b, t, 'POST', '/teacher/batches', { ...evening, time: '08:00' }).body.batch.key, 'batch_6', 'a key is not given again');
});

test('what a batch needs, and who may change one', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_1' });
  const make = (body, who = t) => as(b, who, 'POST', '/teacher/batches', { ...evening, ...body });
  assert.deepEqual(make({ days: [] }).body.detail.map((e) => [e.type, e.loc.join('.')]), [['too_short', 'body.days']]);
  assert.deepEqual(make({ days: ['tue', 'someday'] }).body.detail.map((e) => [e.type, e.loc.join('.')]), [['literal_error', 'body.days.1']]);
  for (const bad of [{ days: 'tue' }, { name: '' }, { duration_min: 5 }, { duration_min: 200 }, { time: null }]) assert.equal(make(bad).status, 422, JSON.stringify(bad));
  assert.deepEqual(make({ name: '  ' }), { status: 422, body: { detail: 'empty_name' } });
  assert.deepEqual(make({ time: '25:00' }), { status: 400, body: { detail: 'bad_time' } });
  assert.deepEqual(make({ meet_link: 'https://evil.example/meet' }), { status: 400, body: { detail: 'bad_meet_link' } });
  assert.equal(rows(b, 'batches').length, 3);
  for (const call of [() => make({}, s), () => change(b, s, 'batch_1', { name: 'Mine' }), () => remove(b, s, 'batch_1')]) {
    assert.deepEqual(call(), { status: 403, body: { detail: 'teacher_only' } });
  }
  assert.equal(b.call('POST', '/teacher/batches/batch_1/delete', { body: { moves: [] } }).status, 401);
  for (const call of [() => change(b, t, 'nope', { name: 'x' }), () => remove(b, t, 'nope')]) assert.deepEqual(call(), { status: 404, body: { detail: 'no_batch' } });
});

test('changing a batch: what is not sent stays, and its classes to come follow the new days and time', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_1' });
  change(b, t, 'batch_1', { meet_link: 'meet.google.com/abc-defg-hij' });
  const first = home(b, s).sessions;
  const later = change(b, t, 'batch_1', { time: '08:30' }).body.batch;
  assert.deepEqual([later.name, later.days, later.time, later.duration_min, later.meet_link, later.students],
    ['Batch 1', ['tue', 'thu', 'sat'], '08:30', 60, 'https://meet.google.com/abc-defg-hij', 1]);
  assert.equal(later.about, '', 'the words of setup() said early morning');
  assert.deepEqual(home(b, s).sessions.map((x) => [x.id, x.starts_at.slice(11, 16)]), first.map((x) => [x.id, '03:00']), 'the same classes, moved');
  change(b, t, 'batch_1', { time: '07:00' });
  assert.deepEqual(home(b, s).sessions.map((x) => x.starts_at), first.map((x) => x.starts_at), 'and back, within the ten minutes the week is marked as made');
  change(b, t, 'batch_1', { days: ['wed'], duration_min: 90 });
  home(b, s);
  assert.deepEqual(starts(b, 'batch_1'), ['11-18T07:00'], 'Wednesdays alone: today\'s');
});

test('a class someone has checked in to, or within the hour, stays when its batch changes', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_3' });
  const other = signup(b, '9000000003', { code, batch: 'batch_1' });
  const evening3 = home(b, s).sessions[0];
  at(b, '2026-11-18T18:10:00+05:30');
  assert.equal(as(b, s, 'POST', '/sessions/' + evening3.id + '/checkin', { phase: 'before', mood: 3 }).status, 200);
  change(b, t, 'batch_3', { days: ['tue', 'thu'], time: '20:00' });
  home(b, s);
  assert.deepEqual(starts(b, 'batch_3'), ['11-18T19:00', '11-19T20:00', '11-24T20:00'], 'today\'s stays; Friday\'s and Monday\'s go');
  at(b, '2026-11-19T06:30:00+05:30');
  change(b, t, 'batch_1', { time: '09:00' });
  assert.equal(home(b, other).sessions[0].starts_at, '2026-11-19T01:30:00Z', 'half an hour away: as the students expect it');
  assert.equal(home(b, other).sessions[1].starts_at, '2026-11-21T03:30:00Z');
});

test('a day or a time given to a batch once its hour has passed makes no class of that morning', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_1' });
  at(b, '2026-11-18T15:00:00+05:30'); // a Wednesday
  home(b, s);
  change(b, t, 'batch_1', { days: ['tue', 'wed', 'thu', 'sat'] });
  as(b, t, 'POST', '/teacher/batches', { name: 'New', days: ['wed'], time: '07:00', duration_min: 60 });
  const mine = home(b, s);
  assert.deepEqual([mine.recent, mine.after_class], [[], null], 'nobody is asked about a class that never was');
  assert.deepEqual(day(b, t).earlier, []);
  assert.deepEqual(starts(b, 'batch_1'), ['11-19T07:00', '11-21T07:00', '11-24T07:00']);
  at(b, '2026-11-19T01:00:00+05:30');
  home(b, s);
  assert.deepEqual([starts(b, 'batch_1').at(-1), starts(b, 'batch_4')], ['11-25T07:00', ['11-25T07:00']], 'from next Wednesday on');
  // One whose hour has come but is not over is made.
  at(b, '2026-11-19T10:45:00+05:30');
  change(b, t, 'batch_4', { days: ['thu'], time: '10:30' });
  assert.ok((home(b, s), starts(b, 'batch_4')).includes('11-19T10:30'));
});

test('a name sent back as it was shown, in one language, leaves the others; a new one is every language\'s', () => {
  const { b, t } = studio();
  const names = () => ['en', 'hi', 'mr'].map((lang) => b.call('GET', '/studio', { query: { lang } }).body.batches[0].name);
  change(b, t, 'batch_1', { name: 'बैच 1', duration_min: 50 });
  assert.deepEqual(names(), ['Batch 1', 'बैच 1', 'बॅच १']);
  change(b, t, 'batch_1', { name: 'Sunrise' });
  assert.deepEqual(names(), ['Sunrise', 'Sunrise', 'Sunrise']);
});

test('a time moved to earlier than now leaves today\'s class where the students expect it', () => {
  const { b, t, code } = studio();
  const s = signup(b, '9000000002', { code, batch: 'batch_3' });
  home(b, s);
  change(b, t, 'batch_3', { time: '05:00' });
  const mine = home(b, s);
  assert.deepEqual(mine.sessions.map((x) => x.starts_at), ['2026-11-18T13:30:00Z', '2026-11-19T23:30:00Z', '2026-11-22T23:30:00Z']);
  assert.deepEqual(mine.recent, []);
});

/** Batch 2 with an active, a deactivated and a waiting student, and one of Batch 1. */
function fullBatch(prepare) {
  const { b, t, code } = studio(prepare);
  const people = {
    asha: signup(b, '9000000002', { code, batch: 'batch_2', name: 'Asha' }),
    dev: signup(b, '9000000003', { code, batch: 'batch_2', name: 'Dev' }),
    gone: signup(b, '9000000004', { code, batch: 'batch_2', name: 'Gone' }),
    other: signup(b, '9000000005', { code, batch: 'batch_1', name: 'Other' }),
    waiting: signup(b, '9000000006', { name: 'Waiting' }),
  };
  as(b, people.waiting, 'POST', '/me', { preferred_batch: 'batch_2' });
  as(b, t, 'POST', '/teacher/students/' + people.gone.user.id + '/status', { status: 'rejected' });
  const moves = [{ student_id: people.asha.user.id, to: 'batch_1' }, { student_id: people.dev.user.id, to: 'batch_3' }];
  return { b, t, ...people, moves };
}

test('deleting a batch moves its students, closes it and clears it for those who were not in class; nothing is lost', () => {
  const { b, t, asha, dev, gone, other, waiting, moves } = fullBatch();
  const held = home(b, asha).sessions[0]; // Thursday 10:30
  at(b, '2026-11-19T10:00:00+05:30');
  assert.equal(as(b, asha, 'POST', '/sessions/' + held.id + '/checkin', { phase: 'before', mood: 3 }).status, 200);
  at(b, '2026-11-19T11:40:00+05:30');
  const streak = as(b, asha, 'GET', '/me').body.stats.streak_days;
  const before = rows(b, 'users');
  assert.deepEqual(remove(b, t, 'batch_2', moves), { status: 200, body: { ok: true } });

  assert.deepEqual([userOf(b, asha).batch, userOf(b, dev).batch, userOf(b, other).batch], ['batch_1', 'batch_3', 'batch_1']);
  assert.deepEqual([userOf(b, gone).batch, userOf(b, gone).status, userOf(b, waiting).preferred_batch], ['', 'rejected', '']);
  assert.deepEqual(rows(b, 'users').map((u) => [u.id, u.name, u.phone, u.status, u.pw_hash]), before.map((u) => [u.id, u.name, u.phone, u.status, u.pw_hash]));
  assert.deepEqual(rows(b, 'batch_changes').map((c) => [c.student_id, c.from, c.to]), [[asha.user.id, 'batch_2', 'batch_1'],
    [dev.user.id, 'batch_2', 'batch_3'], [gone.user.id, 'batch_2', '']]);
  const row = rows(b, 'batches').find((r) => r.key === 'batch_2');
  assert.deepEqual([row.days, row.name, row.time], ['', 'Batch 2', '10:30'], 'its row stays');
  assert.deepEqual(day(b, t).batches.map((x) => [x.key, x.students]), [['batch_1', 2], ['batch_3', 1]]);
  assert.deepEqual(starts(b, 'batch_2'), ['11-19T10:30'], 'the class held stays, those to come go');
  const mine = home(b, asha);
  assert.deepEqual([mine.batch.key, mine.after_class.id, mine.after_class.batch.name], ['batch_1', held.id, 'Batch 2']);
  assert.equal(as(b, asha, 'GET', '/me').body.stats.streak_days, streak);
  const again = as(b, t, 'POST', '/teacher/students/' + gone.user.id + '/status', { status: 'approved' });
  assert.deepEqual(again, { status: 400, body: { detail: 'needs_batch' } });
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + gone.user.id + '/batch', { batch: 'batch_1' }).body.student.status, 'approved');
});

test('a batch deleted twice is deleted once: the same request again, or a second tap', () => {
  const { b, t, moves } = fullBatch();
  const first = remove(b, t, 'batch_2', moves, 'del-1');
  const after = JSON.stringify(b.ss.sheets.map((s) => s.rows()));
  assert.deepEqual(remove(b, t, 'batch_2', moves, 'del-1'), first);
  assert.deepEqual(remove(b, t, 'batch_2', moves, 'del-2'), first);
  assert.equal(JSON.stringify(b.ss.sheets.map((s) => s.rows())), after);
  b.cache.clear(); // the answer kept for the request is gone
  assert.deepEqual(remove(b, t, 'batch_2', moves, 'del-1'), first);
  assert.equal(JSON.stringify(b.ss.sheets.map((s) => s.rows())), after);
});

test('two copies of a deletion at once move everyone once', () => {
  const { b, t, moves } = fullBatch();
  let copy;
  const twin = b.twin();
  b.meanwhile({ lock: 1 }, () => {
    copy = remove(twin, t, 'batch_2', moves, 'del-1');
  });
  assert.deepEqual(remove(b, t, 'batch_2', moves, 'del-1'), { status: 200, body: { ok: true } });
  assert.deepEqual(copy, { status: 200, body: { ok: true } });
  assert.equal(rows(b, 'batch_changes').length, 3);
});

test('a batch is not deleted while a student has nowhere to go, nor the last one', () => {
  const { b, t, asha, dev, moves } = fullBatch();
  const sheets = () => JSON.stringify(['users', 'batches', 'batch_changes'].map((tab) => rows(b, tab)));
  const before = sheets();
  assert.deepEqual(remove(b, t, 'batch_2', moves.slice(1)), { status: 409, body: { detail: 'batch_has_students' } });
  for (const to of ['batch_2', 'nope']) {
    assert.deepEqual(remove(b, t, 'batch_2', [moves[0], { student_id: dev.user.id, to }]), { status: 400, body: { detail: 'no_batch' } });
  }
  assert.equal(remove(b, t, 'batch_2', [{ student_id: asha.user.id }]).status, 422);
  assert.equal(sheets(), before);
  assert.equal(remove(b, t, 'batch_2', moves).status, 200);
  assert.equal(remove(b, t, 'batch_3', [{ student_id: dev.user.id, to: 'batch_1' }]).status, 200);
  assert.deepEqual(remove(b, t, 'batch_1', moves), { status: 409, body: { detail: 'last_batch' } });
  assert.deepEqual(remove(b, t, 'batch_3'), { status: 200, body: { ok: true } }, 'a second tap on the one before it');
  assert.deepEqual(change(b, t, 'batch_2', { days: ['mon'] }), { status: 404, body: { detail: 'no_batch' } }, 'a deleted batch is not changed');
  assert.equal(change(b, t, 'batch_2', { meet_link: 'meet.google.com/abc-defg-hij' }).status, 200, 'but for the link of a class still to be held');
});

/** Runs `call` with the n-th write to the Sheet failing: before anything of it is written, or after all of it. */
function failingWrite(n, when, call) {
  const { setValues } = FakeRange.prototype;
  let writes = 0;
  FakeRange.prototype.setValues = function (values) {
    if (++writes !== n) return setValues.call(this, values);
    if (when === 'after') setValues.call(this, values);
    throw new Error('Service Spreadsheets failed while accessing document');
  };
  try {
    return call();
  } finally {
    FakeRange.prototype.setValues = setValues;
  }
}

test('a deletion that fails at any write, or as Google saves it, leaves nothing half done and can be sent again', () => {
  for (const when of ['before', 'after']) {
    const { b, t, moves } = fullBatch();
    const sheets = () => JSON.stringify(b.ss.sheets.map((s) => [s.name, s.rows()]));
    const before = sheets();
    const { flush } = b.ss;
    let flushes = 0;
    b.ss.flush = function () {
      if (++flushes === 2) throw new Error('Service Spreadsheets failed'); // the first is the lock's own
      return flush.call(this);
    };
    assert.equal(remove(b, t, 'batch_2', moves, 'del').status, 500);
    b.ss.flush = flush;
    assert.equal(sheets(), before, 'the flush');
    let n = 1;
    let r;
    for (; (r = failingWrite(n, when, () => remove(b, t, 'batch_2', moves, 'del'))).status !== 200; n++) {
      assert.deepEqual(r, { status: 500, body: { detail: 'Internal Server Error' } });
      assert.equal(sheets(), before, when + ' write ' + n);
      assert.equal(b.state.lockHeld, 0);
    }
    assert.ok(n > 5, n - 1 + ' writes, each of them failed once');
    assert.equal(rows(b, 'batch_changes').length, 3);
  }
});

test('on a Sheet where setup() has not run since v1.1, batches are made, changed and deleted', () => {
  const { b, t, asha, gone, moves } = fullBatch(sheetOfV11);
  assert.equal(as(b, t, 'POST', '/teacher/batches', evening).body.batch.key, 'batch_4');
  assert.equal(change(b, t, 'batch_4', { name: 'Dawn' }).body.batch.name, 'Dawn');
  assert.deepEqual(remove(b, t, 'batch_2', moves), { status: 200, body: { ok: true } });
  assert.deepEqual([userOf(b, asha).batch, userOf(b, gone).batch], ['batch_1', '']);
});
