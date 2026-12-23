// A class's own sequence: the teacher starts from a curriculum and changes it for that class alone, also while it runs.
// Everyone in it follows the list, whatever their tags; answers already given stay; the owner can correct it in the
// Sheet, where no entry, however odd, stops a screen; an app of v1.0 goes on with the curriculum it came from.
import assert from 'node:assert/strict';
import test from 'node:test';
import { freshBackend, MIN, signup, teacherAndCode } from './helpers.mjs';

const HOUR = 60 * MIN;
const THURSDAY_730 = Date.parse('2026-11-19T02:00:00Z'); // 7:30 in India: Batch 1's class, 7:00 to 8:00, is under way
const as = (b, who, method, path, body, query) => b.call(method, path, { token: who.token, body, query });

/** Batch 1's class under way, with Asha (tagged Intermediate before it) and Ravi (no tag) in the batch. */
function live() {
  const b = freshBackend({ batches: 'studio', now: THURSDAY_730 - HOUR });
  const { t, code } = teacherAndCode(b);
  const asha = signup(b, '9000000002', { code, name: 'Asha', batch: 'batch_1' });
  const ravi = signup(b, '9000000003', { code, name: 'Ravi', batch: 'batch_1' });
  assert.equal(as(b, t, 'PUT', '/teacher/students/' + asha.user.id + '/tag', { tag: 'intermediate' }).status, 200);
  b.state.offsetMs += HOUR;
  const id = as(b, t, 'GET', '/teacher/home').body.sessions.find((s) => s.batch.key === 'batch_1').id;
  const save = (items, curriculum = 'intermediate', lang) => as(b, t, 'PUT', '/teacher/sessions/' + id + '/sequence', { curriculum, items }, { lang });
  return { b, t, asha, ravi, id, save };
}
const pose = (item, dose, unit) => ({ item, dose, unit });
const LIST = [pose('tadasana', '5', 'breaths'), pose('vajrasana', '2.5', 'minutes'), pose('shavasana', '5', 'minutes')];
/** The class as a student's Today tab has it. */
const mine = (b, who, id) => as(b, who, 'GET', '/home').body.sessions.find((s) => s.id === id);
/** The class's row, a cell by its column. */
function cell(b, id, column, value) {
  const sheet = b.ss.getSheetByName('class_sessions');
  const [header, ...rows] = sheet.rows();
  const at = rows.findIndex((r) => r[0] === id);
  if (value === undefined) return rows[at][header.indexOf(column)];
  sheet.getRange(at + 2, header.indexOf(column) + 1).setValue(value);
  b.context.onEdit({});
}

test('the teacher changes a class while it runs: everyone in it follows the list, whatever their tags', () => {
  const { b, t, asha, ravi, id, save } = live();
  assert.deepEqual([mine(b, asha, id).curriculum, mine(b, asha, id).sequence, mine(b, ravi, id).curriculum], ['intermediate', null, 'beginner']);
  const saved = save(LIST);
  assert.equal(saved.status, 200, JSON.stringify(saved));
  assert.deepEqual(saved.body, { ok: true });
  const his = as(b, t, 'GET', '/teacher/home').body.sessions.find((s) => s.id === id);
  assert.deepEqual([his.curriculum, his.own_curriculum, his.sequence.length], ['intermediate', null, 3],
    'as his day shows it: the format it came from, and what it goes back to');
  assert.equal(cell(b, id, 'sequence'), 'from intermediate, tadasana 5 breaths, vajrasana 2.5 minutes, shavasana 5 minutes', 'as it reads in the Sheet');

  const cues = Object.fromEntries(as(b, asha, 'GET', '/curricula').body.curricula.flatMap((c) => c.items.map((i) => [c.key + ' ' + i.item, i.cue])));
  for (const who of [asha, ravi]) {
    assert.deepEqual(mine(b, who, id).sequence, [
      { item: 'tadasana', dose: 5, unit: 'breaths', cue: cues['beginner tadasana'] }, // not in Intermediate: the first that has it
      { item: 'vajrasana', dose: 2, unit: 'minutes', cue: cues['beginner vajrasana'], dose_label: '2.5' },
      { item: 'shavasana', dose: 5, unit: 'minutes', cue: cues['intermediate shavasana'] }]);
    assert.equal(mine(b, who, id).curriculum, 'intermediate', 'the format it came from, which an app of v1.0 shows');
  }
  const other = as(b, asha, 'GET', '/home').body.sessions.filter((s) => s.id !== id);
  assert.ok(other.length > 0 && other.every((s) => s.sequence === null), 'this class only');
  assert.match(as(b, asha, 'GET', '/home', undefined, { lang: 'mr' }).body.sessions[0].sequence[0].cue, /[ऀ-ॿ]/, 'the cue in the language asked');
  save(LIST.slice(1));
  assert.deepEqual(mine(b, ravi, id).sequence.map((i) => i.item), ['vajrasana', 'shavasana'], 'and changed again');
  assert.equal(as(b, t, 'GET', '/teacher/home').body.sessions.find((s) => s.id === id).sequence.length, 2);
});

test('answers given before a change stay, on a pose taken out too, and its strain leads the review', () => {
  const { b, t, asha, id, save } = live();
  save(LIST);
  b.state.offsetMs += 25 * MIN; // 7:55: how it went is open
  const said = [{ item: 'tadasana', reaction: 3 }, { item: 'vajrasana', reaction: 2, pain: 1, note: 'Knee' }];
  assert.equal(as(b, asha, 'POST', '/sessions/' + id + '/practice', { entries: said }).status, 200);
  save([pose('bhujangasana', '5', 'breaths'), pose('tadasana', '3', 'breaths'), pose('shavasana', '5', 'minutes')]);
  const after = as(b, asha, 'GET', '/home').body.after_class;
  assert.deepEqual([after.sequence.map((i) => i.item), after.said.items.map((i) => i.item)],
    [['bhujangasana', 'tadasana', 'shavasana'], ['tadasana', 'vajrasana']]);
  // She answers again, the pose taken out among them, and says how the new one went.
  const again = said.concat([{ item: 'bhujangasana', reaction: 4 }]);
  assert.deepEqual(as(b, asha, 'POST', '/sessions/' + id + '/practice', { entries: again }).body, { ok: true, saved: 3 });
  const review = () => as(b, t, 'GET', '/teacher/sessions/' + id + '/practice').body;
  assert.deepEqual([review().own_sequence, review().curriculum, review().items.map((i) => i.item)],
    [true, 'intermediate', ['vajrasana', 'bhujangasana', 'tadasana', 'shavasana']], 'strain first, then the class\'s own order');
  assert.deepEqual(review().items[0].pain, [{ name: 'Asha', note: 'Knee' }]);
  as(b, asha, 'POST', '/sessions/' + id + '/practice', { entries: again.map((e) => ({ ...e, pain: 0 })) });
  assert.deepEqual(review().items.map((i) => i.item), ['bhujangasana', 'tadasana', 'shavasana', 'vajrasana'], 'with no strain, the pose taken out comes last');
  b.state.offsetMs += 10 * MIN; // the class is over
  const practice = as(b, asha, 'GET', '/me/practice').body.classes;
  assert.deepEqual(practice.map((c) => [c.curriculum, c.sequence]), [['intermediate', ['bhujangasana', 'tadasana', 'shavasana']]], 'to repeat it alone');
});

test('a set format takes the list\'s place, and so does each student\'s tag', () => {
  const { b, t, asha, ravi, id, save } = live();
  const set = (curriculum) => as(b, t, 'PUT', '/teacher/sessions/' + id + '/curriculum', { curriculum });
  const back = () => as(b, t, 'GET', '/teacher/home').body.sessions.find((s) => s.id === id).own_curriculum;
  set('beginner');
  save(LIST);
  assert.equal(back(), 'beginner', 'chosen for the class before it had a list from Intermediate');
  assert.deepEqual(set('intermediate').body, { ok: true, curriculum: 'intermediate' });
  assert.deepEqual([mine(b, ravi, id).sequence, mine(b, ravi, id).curriculum, cell(b, id, 'sequence')], [null, 'intermediate', '']);
  save(LIST);
  set(null);
  assert.deepEqual([mine(b, asha, id), mine(b, ravi, id)].map((s) => [s.sequence, s.curriculum]), [[null, 'intermediate'], [null, 'beginner']]);
});

test('from the moment the class exists until its after-class answers close', () => {
  const { b, t, save, id } = live();
  const coming = as(b, t, 'GET', '/teacher/home').body.sessions.at(-1);
  assert.equal(as(b, t, 'PUT', '/teacher/sessions/' + coming.id + '/sequence', { curriculum: 'beginner', items: LIST }).status, 200, 'one to come');
  b.state.offsetMs += 12 * HOUR + 30 * MIN; // 20:00: 12 hours after the class
  assert.equal(save(LIST).status, 200);
  const earlier = as(b, t, 'GET', '/teacher/home').body.earlier.find((s) => s.id === id);
  assert.equal(earlier.sequence.length, 3, 'a class over today, corrected to what was done');
  b.state.offsetMs += 1000;
  assert.deepEqual(save(LIST), { status: 400, body: { detail: 'sequence_closed' } });
});

test('what is refused: no poses, one outside the library, an unknown curriculum, a student', () => {
  const { b, asha, id, save } = live();
  assert.deepEqual(save([]).body, { detail: 'empty_sequence' });
  assert.deepEqual(save([pose('juggling', '5', 'breaths')]).body, { detail: 'unknown_item' });
  assert.deepEqual(save(LIST, 'expert').body, { detail: 'no_curriculum' });
  assert.equal(save(Array.from({ length: 41 }, () => LIST[0])).status, 422);
  assert.equal(as(b, asha, 'PUT', '/teacher/sessions/' + id + '/sequence', { curriculum: 'beginner', items: LIST }).status, 403);
  assert.equal(cell(b, id, 'sequence'), '', 'nothing was written');
});

test('the owner types a list in the Sheet: any name of a pose, with an amount or without; what means nothing is passed over', () => {
  const { b, ravi, id } = live();
  const typed = (text) => {
    cell(b, id, 'sequence', text);
    const home = as(b, ravi, 'GET', '/home');
    assert.equal(home.status, 200, JSON.stringify(text));
    const s = home.body.sessions.find((x) => x.id === id);
    return s.sequence && s.sequence.map((i) => [i.item, i.dose_label || i.dose, i.unit].join(' '));
  };
  assert.deepEqual(typed('Vajrasana 3 minutes\nतदासन, ताड़ासन; Corpse pose, nadi_shodhana: १२ rounds'),
    ['vajrasana 3 minutes', 'tadasana 5 breaths', 'shavasana 5 minutes', 'nadi_shodhana 12 rounds']);
  assert.deepEqual(typed('  vajrasana 2 , , VAJRASANA 1.5 each side'), ['vajrasana 2 minutes', 'vajrasana 1.5 each side']);
  assert.deepEqual(typed('juggling 5 balls, 7, vajrasana'), ['vajrasana 1 minutes']);
  assert.deepEqual(typed('From Advanced: \ntadasana, matsyasana'), ['tadasana 5 breaths', 'matsyasana 1 minutes'], 'the usual amounts there, else elsewhere');
  assert.equal(mine(b, ravi, id).curriculum, 'advanced');
  for (const odd of ['juggling', ',,;', '   ', 'a\r\nb\rc', '= SUM(A1)', 5, 2.5, true, new Date(b.clock()), 'x'.repeat(5000), '((((', 'constructor, __proto__']) {
    assert.equal(typed(odd), null, 'nothing of it left: the class follows its curriculum (' + String(odd).slice(0, 20) + ')');
  }
  assert.equal(mine(b, ravi, id).curriculum, 'beginner');

  // A number in a pose's name: the longest name the library has, then the amount.
  assert.deepEqual(typed('Warrior 2 5 breaths, warrior 2'), ['virabhadrasana 5 breaths', 'virabhadrasana 2 breaths'], 'the library has Warrior alone');
  const library = b.ss.getSheetByName('library');
  const [header, ...poses] = library.rows();
  library.getRange(poses.findIndex((r) => r[0] === 'trikonasana') + 2, header.indexOf('aliases') + 1).setValue('triangle, Warrior 2');
  assert.deepEqual(typed('Warrior 2 5 breaths, warrior 2, Warrior 2: 1.5 minutes, Warrior 3 breaths'),
    ['trikonasana 5 breaths', 'trikonasana 5 breaths', 'trikonasana 1.5 minutes', 'virabhadrasana 3 breaths']);
});

test('a Sheet from before it has no such column: read as it is, and the first list saved adds the column', () => {
  const { b, asha, id, save } = live();
  const sheet = b.ss.getSheetByName('class_sessions');
  const at = sheet.rows()[0].indexOf('sequence') + 1;
  assert.equal(at, sheet.getLastColumn(), 'the last column');
  sheet.getRange(1, at).setValue('');
  b.context.onEdit({});
  assert.equal(mine(b, asha, id).sequence, null);
  assert.equal(save(LIST).status, 200);
  assert.equal(sheet.rows()[0][at - 1], 'sequence');
  assert.equal(mine(b, asha, id).sequence.length, 3);
});

test('Reset the studio takes it out, as it does the class\'s curriculum', () => {
  const { b, id, save } = live();
  save(LIST);
  b.evaluate('resetStudio_(new Db_())');
  assert.deepEqual([cell(b, id, 'sequence'), cell(b, id, 'curriculum')], ['', '']);
});
