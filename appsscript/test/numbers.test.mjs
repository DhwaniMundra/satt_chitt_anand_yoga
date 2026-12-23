// The menu's "The class in numbers": what each column counts, week by week in India, who is left out, and that the
// Numbers tab holds counts and nothing of anyone's.
import assert from 'node:assert/strict';
import test from 'node:test';
import { addRow, classStarted, DAY, freshBackend, MIN, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

const HOUR = 60 * MIN;
const COLUMNS = ['classes', 'students', 'attendances', 'answers', 'items', 'strain', 'replies', 'alone', 'moves'];
const ZEROS = COLUMNS.map(() => 0);

/** A studio on a Wednesday, 6:00 in India, its people signed up and nothing done yet, with short ways to write what
 * they did straight into the Sheet, as days ago. */
function studio(batches) {
  const b = freshBackend({ now: WEDNESDAY_6AM, batches });
  const { t, code } = teacherAndCode(b);
  const student = (phone, name) => signup(b, phone, { code, name, batch: batches === 'studio' ? 'batch_1' : 'beginner' }).user.id;
  const ids = { teacher: t.user.id, asha: student('9000000002', 'Asha Kulkarni'), ravi: student('9000000003', 'Ravi Shah'),
    test: student('9000000004', ' test Meera') };
  let id = 1000;
  const at = (daysAgo) => b.clock() - daysAgo * DAY;
  return {
    b, t, ids, at,
    class: (daysAgo) => (addRow(b, 'class_sessions', { id: ++id, batch: 'beginner', starts_at: at(daysAgo), duration_min: 55, updated_at: at(daysAgo) }), id),
    came: (who, session, before = 3) => addRow(b, 'checkins', { user_id: who, session_id: session, phase: 'before', mood: before, created_at: b.clock() }),
    mood: (who, session) => addRow(b, 'checkins', { user_id: who, session_id: session, phase: 'after', mood: 4, created_at: b.clock() }),
    alone: (who, daysAgo) => (addRow(b, 'solo_sessions', { id: ++id, user_id: who, started_at: at(daysAgo), ended_at: at(daysAgo) + 20 * MIN }), id),
    said: (who, where, item, answer, saidAt = b.clock()) => addRow(b, 'practice', { id: ++id, user_id: who, item, pain: 0, created_at: saidAt, ...where, ...answer }),
    wrote: (to, item, when) => addRow(b, 'asana_feedback', { id: ++id, student_id: to, item, text: 'Ease the knee, Asha', created_at: when }),
    moved: (who, from, to, daysAgo) => addRow(b, 'batch_changes', { id: ++id, student_id: who, from, to, created_at: at(daysAgo) }),
  };
}

/** The Numbers tab after the menu's item is run: its weeks as [Monday, counts…], the total's counts, and the lines
 * above them. */
function numbers(b) {
  b.context.classInNumbers();
  const rows = b.ss.getSheetByName('Numbers').rows();
  const end = rows.findIndex((r) => r[0] === 'Total');
  assert.equal(end, rows.length - 1, 'the total is the last row');
  const india = (d) => new Date(d.getTime() + 330 * MIN).toISOString().slice(0, 10);
  return { head: rows.slice(0, 4), weeks: rows.slice(4, end).map(([monday, ...counts]) => [india(monday), ...counts]), total: rows[end].slice(1) };
}
/** One column of the total. */
const total = (b, column) => numbers(b).total[COLUMNS.indexOf(column)];

test('each column counts what its definition says, week by week in India, and in all', () => {
  const s = studio();
  const { asha, ravi } = s.ids;
  // Week of 2 November: a class both came to. Asha gave a mood and two items, one with strain; Ravi one item, no mood.
  const first = s.class(14);
  s.came(asha, first);
  s.came(ravi, first, null); // said how it went without checking in
  s.mood(asha, first);
  s.said(asha, { session_id: first }, 'vajrasana', { reaction: 2, pain: 1 }, s.at(14) + HOUR);
  s.said(asha, { session_id: first }, 'tadasana', { note: 'Taller' });
  s.said(ravi, { session_id: first }, 'tadasana', { reaction: 3 });
  s.wrote(asha, 'vajrasana', s.at(12));
  // Week of 9 November: nothing. Week of 16 November: two classes, and a practice on Asha's own with a strain.
  const second = s.class(2);
  const third = s.class(1);
  s.came(asha, second);
  s.came(asha, third);
  s.mood(asha, third);
  const alone = s.alone(asha, 1.5);
  s.said(asha, { solo_id: alone }, 'bhujangasana', { pain: 1, hold_s: 30 });
  s.said(asha, { solo_id: alone }, 'dhyana', { hold_s: 300 }); // timed, nothing said
  s.moved(ravi, '', 'beginner', 14); // his first placement
  s.moved(ravi, 'beginner', 'advanced', 1);

  const { weeks, total: all } = numbers(s.b);
  //                                    classes students attend. answers items strain replies alone moves
  assert.deepEqual(weeks, [['2026-11-02', 1, 2, 2, 2, 3, 1, 1, 0, 0],
    ['2026-11-09', ...ZEROS],
    ['2026-11-16', 2, 1, 2, 1, 1, 1, 0, 1, 1]]);
  assert.deepEqual(all, [3, 2, 4, 3, 4, 2, 1, 1, 1], 'the sums, but for the students: each once');
});

test('a class no student came to, and one not started yet, are not counted', () => {
  const s = studio();
  s.class(1);
  s.came(s.ids.asha, s.class(-0.04)); // checked in; it starts in an hour
  assert.deepEqual(numbers(s.b), { head: numbers(s.b).head, weeks: [], total: ZEROS });
});

test('a week begins on Monday at midnight in India', () => {
  const s = studio();
  const midnight = Date.parse('2026-11-15T18:30:00Z'); // Monday 16 November there
  s.came(s.ids.asha, s.class((s.b.clock() - midnight + MIN) / DAY));
  s.came(s.ids.asha, s.class((s.b.clock() - midnight) / DAY));
  assert.deepEqual(numbers(s.b).weeks.map((w) => w.slice(0, 2)), [['2026-11-09', 1], ['2026-11-16', 1]]);
});

test('the teacher, anyone whose name starts with TEST and anyone no longer in the users tab are left out', () => {
  const s = studio();
  const session = s.class(1);
  for (const who of [s.ids.teacher, s.ids.test, 999]) {
    s.came(who, session);
    s.mood(who, session);
    s.said(who, { session_id: session }, 'vajrasana', { pain: 1 }, s.at(1));
    s.wrote(who, 'vajrasana', s.at(0.5));
    s.alone(who, 1);
    s.moved(who, 'beginner', 'advanced', 1);
  }
  assert.deepEqual(numbers(s.b).total, ZEROS);
  s.came(s.ids.asha, session);
  assert.deepEqual(numbers(s.b).total, [1, 1, 1, 0, 0, 0, 0, 0, 0], 'Asha at that class, and no one else');
});

test('strain is answered when the teacher wrote to that student on that item, after it and within 7 days', () => {
  const felt = (write) => {
    const s = studio();
    const session = s.class(10);
    s.came(s.ids.asha, session);
    const said = s.at(10) + HOUR;
    s.said(s.ids.asha, { session_id: session }, 'vajrasana', { pain: 1 }, said);
    write(s, said);
    assert.equal(total(s.b, 'strain'), 1);
    return total(s.b, 'replies');
  };
  assert.equal(felt((s, said) => s.wrote(s.ids.asha, 'vajrasana', said + 7 * DAY)), 1, '7 days to the second');
  assert.equal(felt((s, said) => s.wrote(s.ids.asha, 'vajrasana', said + 7 * DAY + 1000)), 0, 'a second later');
  assert.equal(felt((s, said) => s.wrote(s.ids.asha, 'vajrasana', said - 1000)), 0, 'before it');
  assert.equal(felt((s, said) => s.wrote(s.ids.asha, 'tadasana', said + DAY)), 0, 'another item');
  assert.equal(felt((s, said) => s.wrote(s.ids.ravi, 'vajrasana', said + DAY)), 0, 'another student');
  assert.equal(felt((s, said) => [1, 2].forEach((d) => s.wrote(s.ids.asha, 'vajrasana', said + d * DAY))), 1, 'written on twice, answered once');
});

test('a strain already answered stays answered when the student sends her answers again', () => {
  const s = studio();
  const { b, ids } = s;
  const session = classStarted(b, 60);
  const asha = { token: b.call('POST', '/auth/login', { body: { phone: '9000000002', password: 'secret1' } }).body.token };
  const send = (entries) => assert.equal(b.call('POST', '/sessions/' + session + '/practice', { token: asha.token, body: { entries } }).status, 200);
  const strain = { item: 'vajrasana', reaction: 2, pain: 1 };
  send([strain, { item: 'tadasana', reaction: 3 }]);
  b.state.offsetMs += HOUR;
  s.wrote(ids.asha, 'vajrasana', b.clock());
  s.wrote(ids.asha, 'tadasana', b.clock());
  b.state.offsetMs += HOUR;
  send([{ ...strain, note: 'Left knee' }, { item: 'tadasana', reaction: 3, pain: 1 }]);
  assert.deepEqual([total(b, 'strain'), total(b, 'replies')], [2, 1], 'the strain marked only now is not answered by what was written before it');
});

test('an empty Sheet gets the headings, the definitions and a total of zeros', () => {
  const b = freshBackend({ now: WEDNESDAY_6AM });
  const { head, weeks, total: all } = numbers(b);
  assert.deepEqual([weeks, all], [[], ZEROS]);
  assert.equal(head[0][0], 'The class in numbers, counted on 2026-11-18 at 6:00 AM, India time');
  assert.match(head[1][0], /^Counts only\. Left out: the teacher, anyone whose name starts with TEST.*The total may be quoted, a single week not: /);
  assert.equal(head[2].filter((heading) => heading !== '').length, COLUMNS.length + 1);
  assert.ok(head[3].every((definition) => /\.$/.test(definition)), 'each heading has its definition under it');
});

test('the tab holds counts only, is written over each time, changes no other tab, and asks before a hand edit', () => {
  const s = studio();
  const { b, ids } = s;
  const session = s.class(8);
  s.came(ids.asha, session);
  s.said(ids.asha, { session_id: session }, 'vajrasana', { pain: 1, note: 'Left knee pinched' }, s.at(8));
  s.wrote(ids.asha, 'vajrasana', s.at(7));
  const others = () => JSON.stringify(b.ss.getSheets().filter((x) => x.getName() !== 'Numbers').map((x) => [x.getName(), x.data]));
  const before = others();
  const { weeks } = numbers(b);
  assert.equal(weeks.length, 2);
  assert.equal(others(), before);
  assert.equal(b.ss.active.getName(), 'Numbers', 'shown once written');

  const sheet = b.ss.getSheetByName('Numbers');
  const cells = sheet.rows().slice(4).flat().filter((v) => v !== '');
  assert.ok(cells.every((v) => typeof v === 'number' || v instanceof Date || v === 'Total'), 'below the headings: Mondays and counts');
  const text = JSON.stringify(sheet.rows());
  for (const theirs of ['Asha', 'Kulkarni', 'Ravi', 'Meera', '90000000', 'knee', 'Vajrasana', 'vajrasana']) assert.ok(!text.includes(theirs), theirs);

  sheet.getRange(40, 2).setValue(12); // left from another time
  assert.deepEqual(numbers(b).weeks, weeks);
  assert.deepEqual(sheet.getProtections().map((p) => p.warningOnly), [true], 'protected once, with a warning');
  sheet.maxRows = sheet.getLastRow(); // the owner deleted the empty rows below
  b.state.offsetMs = 7 * DAY;
  assert.equal(numbers(b).weeks.length, 3, 'a week later, a row more');
});

test('it reads the Sheet of v1.0, before the move to the batches of v1.1 and after it', () => {
  const s = studio();
  s.came(s.ids.asha, s.class(1));
  s.moved(s.ids.asha, 'intermediate', 'beginner', 3);
  const users = s.b.ss.getSheetByName('users');
  for (let r = 1; r <= users.getLastRow(); r++) users.getRange(r, 11, 1, 3).setValues([['', '', '']]); // the columns v1.1 adds
  const before = numbers(s.b);
  assert.deepEqual(before.total, [1, 1, 1, 0, 0, 0, 0, 0, 1]);
  s.b.context.updateTo11();
  assert.deepEqual(numbers(s.b), before, 'leaving a closed batch, to wait for the teacher, is no move');
  s.moved(s.ids.asha, '', 'batch_2', 0);
  assert.equal(total(s.b, 'moves'), 1, 'nor is being placed again');
});

test('Reset the studio empties the tab', () => {
  const s = studio('studio');
  s.came(s.ids.asha, s.class(1));
  numbers(s.b);
  s.b.state.answers.push('YES', ['OK', 'RESET']);
  s.b.context.resetStudio();
  assert.match(s.b.state.dialogs[0].prompt, /The Numbers tab is emptied\./);
  assert.equal(s.b.ss.getSheetByName('Numbers').getLastRow(), 0);
  assert.deepEqual(numbers(s.b).total, ZEROS);
});
