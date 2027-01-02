// The teacher's library: the drafts only the teacher sees, what confirming publishes, a list typed in one language, new
// items and deleted ones.
import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';
import test from 'node:test';
import { classStarted, freshBackend, sheetOfV11, signup, teacherAndCode, WEDNESDAY_6AM } from './helpers.mjs';

const LISTS = ['body_parts', 'benefits', 'cautions'];
const draftOf = (name) => Object.fromEntries(LISTS.map((list) => [list,
  Object.fromEntries(['en', 'hi', 'mr'].map((lang) => [lang, [`draft ${name} ${list} ${lang} 1`, `draft ${name} ${list} ${lang} 2`]]))]));

/** A studio whose drafts are of two items, tadasana and vajrasana. */
function studio(prepare = () => {}) {
  const b = freshBackend({ batches: 'studio', now: WEDNESDAY_6AM });
  b.evaluate('POSE_INFO.items = ' + JSON.stringify({ tadasana: { ...draftOf('tadasana'), sources: ['x'] }, vajrasana: draftOf('vajrasana') }));
  prepare(b);
  const { t, code } = teacherAndCode(b);
  return { b, t, code, s: signup(b, '9000000002', { code, batch: 'batch_3', name: 'Asha' }) };
}

const as = (b, who, method, path, { body, lang = 'en', requestId } = {}) => b.call(method, path, { token: who.token, body, query: { lang }, requestId });
const library = (b, t, lang) => as(b, t, 'GET', '/teacher/library', { lang }).body.items;
const shown = (b, t, key, lang) => library(b, t, lang).find((i) => i.key === key);
const curricula = (b, who, lang) => as(b, who, 'GET', '/curricula', { lang }).body;
const given = (b, who, key, lang) => curricula(b, who, lang).library.find((i) => i.key === key);
const put = (b, t, key, body, lang) => as(b, t, 'PUT', '/teacher/library/' + key, { body, lang });
const confirm = (b, t, key, lang) => as(b, t, 'POST', '/teacher/library/' + key + '/confirm', { lang });
const remove = (b, t, key) => as(b, t, 'POST', '/teacher/library/' + key + '/delete');
const listsOf = (item) => LISTS.map((list) => item[list]);
const draft = (name, lang) => LISTS.map((list) => draftOf(name)[list][lang]);

test('the library gives the teacher each item with its draft, in the language asked, and where it is used', () => {
  const { b, t } = studio();
  const item = shown(b, t, 'tadasana');
  assert.deepEqual(Object.keys(item), ['key', 'type', 'level', 'sanskrit', 'name', 'english', ...LISTS, 'confirmed', 'used_in']);
  assert.deepEqual([item.type, item.name, item.english, item.confirmed], ['asana', 'Tadasana', 'Mountain pose', false]);
  assert.deepEqual(listsOf(item), draft('tadasana', 'en'));
  assert.deepEqual(listsOf(shown(b, t, 'tadasana', 'mr')), draft('tadasana', 'mr'));
  const { curricula: all } = curricula(b, t);
  assert.deepEqual(item.used_in, all.filter((c) => c.items.some((i) => i.item === 'tadasana')).map((c) => c.key));
  assert.ok(item.used_in.length > 0);
  assert.deepEqual(listsOf(shown(b, t, 'halasana')), [[], [], []], 'an item without a draft');
});

test('confirming publishes the three lists as the teacher sees them, in every language, once', () => {
  const { b, t, s } = studio();
  const done = confirm(b, t, 'tadasana', 'hi');
  assert.deepEqual([done.status, done.body.item.confirmed, listsOf(done.body.item)], [200, true, draft('tadasana', 'hi')]);
  for (const lang of ['en', 'hi', 'mr']) assert.deepEqual(listsOf(given(b, s, 'tadasana', lang)), draft('tadasana', lang));
  const row = () => JSON.stringify(b.ss.getSheetByName('library').rows());
  const before = row();
  b.state.offsetMs += 60000;
  assert.deepEqual(confirm(b, t, 'tadasana', 'hi').body, done.body);
  assert.equal(row(), before, 'the moment of the first stays');
  b.evaluate('POSE_INFO.items = {}');
  assert.deepEqual(listsOf(given(b, s, 'tadasana')), draft('tadasana', 'en'), 'the Sheet holds them, whatever later drafts say');
  assert.equal(confirm(b, t, 'halasana').body.item.confirmed, true);
  assert.deepEqual(listsOf(given(b, s, 'halasana')), [[], [], []]);
});

test('a list changed before the item is confirmed waits with the other drafts; one left empty stays empty', () => {
  const { b, t, s } = studio();
  const saved = put(b, t, 'tadasana', { benefits: [' Steadies  the legs ', ''], cautions: [] }).body.item;
  assert.deepEqual([saved.confirmed, saved.benefits, saved.cautions, saved.body_parts], [false, ['Steadies the legs'], [], draft('tadasana', 'en')[0]]);
  assert.deepEqual(shown(b, t, 'tadasana'), saved);
  assert.ok(!('benefits' in given(b, s, 'tadasana')));
  confirm(b, t, 'tadasana');
  assert.deepEqual(listsOf(given(b, s, 'tadasana')), [draft('tadasana', 'en')[0], ['Steadies the legs'], []]);
  assert.deepEqual(given(b, s, 'tadasana', 'hi').cautions, [], 'the draft he removed is not back in another language');
});

test('a list typed in one language is shown as typed in the others; the lists not typed keep their languages', () => {
  const { b, t, s } = studio();
  confirm(b, t, 'tadasana');
  put(b, t, 'tadasana', { cautions: ['घुटनों में दर्द हो तो न करें'] }, 'hi');
  for (const lang of ['en', 'hi', 'mr']) {
    assert.deepEqual(given(b, s, 'tadasana', lang).cautions, ['घुटनों में दर्द हो तो न करें'], lang);
    assert.deepEqual(given(b, s, 'tadasana', lang).benefits, draft('tadasana', lang)[1]);
  }
  put(b, t, 'tadasana', { benefits: draft('tadasana', 'mr')[1] }, 'mr');
  assert.deepEqual(given(b, s, 'tadasana').benefits, draft('tadasana', 'en')[1], 'sent back as shown: nothing is lost');
});

test('a name corrected is everyone\'s at once, and says nothing of the lists', () => {
  const { b, t, s } = studio();
  const item = put(b, t, 'vajrasana', { name: ' Vajrasan ', english: 'Kneeling pose' }).body.item;
  assert.deepEqual([item.name, item.english, item.type, item.confirmed], ['Vajrasan', 'Kneeling pose', 'asana', false]);
  const theirs = given(b, s, 'vajrasana');
  assert.deepEqual([theirs.name, theirs.english, theirs.sanskrit], ['Vajrasan', 'Kneeling pose', 'वज्रासन']);
  assert.deepEqual(Object.keys(theirs), ['key', 'type', 'level', 'sanskrit', 'name', 'english', 'aliases']);
});

test('no route but confirm, and a new item with lists of its own, shows a student a list not confirmed', () => {
  const { b, t, code, s } = studio();
  const other = signup(b, '9000000003', { code, batch: 'batch_3' });
  const session = classStarted(b, 50, 'batch_3');
  b.context.onEdit({});
  put(b, t, 'tadasana', { cautions: ['draft typed by the teacher'] });
  const typed = Object.fromEntries(LISTS.map((list) => [list, ['draft ' + list]]));
  const publishes = ['POST /teacher/library', 'POST /teacher/library/{key}/confirm'];
  const routes = JSON.parse(b.evaluate('JSON.stringify(routes_().map(([method, path]) => [method, path]))'));
  const seen = () => JSON.stringify(['en', 'hi', 'mr'].flatMap((lang) => routes.filter(([method, path]) => method === 'GET' && !path.startsWith('/teacher/'))
    .map(([, path]) => as(b, s, 'GET', path.replace('{item}', 'tadasana'), { lang }))));
  let calls = 0;
  for (const [method, path] of routes) {
    if (method === 'GET' || path.startsWith('/auth/') || publishes.includes(method + ' ' + path)) continue;
    const body = { ...typed, type: 'asana', name: 'Tadasana', item: 'tadasana', text: 'x', screen: 'me', status: 'approved', tag: null, batch: 'batch_3',
      phase: 'after', mood: 3, minutes: 5, entries: [{ item: 'tadasana', reaction: 1 }], bytes: 10, info_at: 1, confirmed: true };
    const at = path.replace('{key}', path.includes('batches') ? 'batch_1' : 'tadasana').replace('{user_id}', other.user.id)
      .replace('{session_id}', session).replace('{clip_id}', 1);
    for (const who of [other, t]) as(b, who, method, at, { body });
    assert.doesNotMatch(seen(), /draft/, method + ' ' + path);
    calls++;
  }
  assert.ok(calls > 20, calls + ' routes');
  assert.match(JSON.stringify(library(b, t)), /draft/);
});

test('an item the teacher adds: its key, its lists theirs from the start, a name without Devanagari served as it is', () => {
  const { b, t, s } = studio();
  const add = (body, lang, requestId) => as(b, t, 'POST', '/teacher/library', { body: { type: 'asana', ...body }, lang, requestId });
  const made = add({ name: ' Ashtānga Namaskara ', english: 'Eight-limbed pose', benefits: ['Warms the arms'] }, 'en', 'a-1');
  assert.equal(made.status, 200, JSON.stringify(made));
  assert.deepEqual(made.body.item, { key: 'ashtanga_namaskara', type: 'asana', level: 1, sanskrit: '', name: 'Ashtānga Namaskara', english: 'Eight-limbed pose',
    body_parts: [], benefits: ['Warms the arms'], cautions: [], confirmed: true, used_in: [] });
  assert.deepEqual([given(b, s, 'ashtanga_namaskara', 'hi').sanskrit, given(b, s, 'ashtanga_namaskara', 'hi').benefits], ['Ashtānga Namaskara', ['Warms the arms']]);
  const again = { name: ' Ashtānga Namaskara ', english: 'Eight-limbed pose', benefits: ['Warms the arms'] };
  assert.deepEqual(add(again, 'en', 'a-1').body, made.body);
  assert.deepEqual(add(again, 'en', 'a-2').body, made.body, 'a second tap');
  assert.equal(library(b, t).length, 46);

  const plain = add({ name: 'सूर्य भेदन', type: 'pranayama' }, 'hi').body.item;
  assert.deepEqual([plain.key, plain.confirmed], ['pranayama', false], 'no list: nothing confirmed');
  assert.ok(!('benefits' in given(b, s, 'pranayama')));
  assert.equal(add({ name: 'Tadasana' }).body.item.key, 'tadasana_x2', 'a key already taken is not given again');

  const solo = as(b, s, 'POST', '/me/solo', { body: { minutes: 3, entries: [{ item: 'ashtanga_namaskara', reaction: 2 }] } });
  assert.equal(solo.status, 200);
  b.state.offsetMs += 1000;
  assert.deepEqual(as(b, s, 'GET', '/me/practice', { lang: 'hi' }).body.solo[0].items, ['Ashtānga Namaskara']);
});

test('a deleted item leaves the library, the sequences and the classes to come; past practice keeps its name', () => {
  const { b, t, s } = studio();
  const today = as(b, t, 'GET', '/teacher/home').body.sessions[0];
  const held = classStarted(b, 50, 'batch_3');
  const list = { curriculum: 'beginner', items: [{ item: 'vajrasana', dose: '2', unit: 'minutes' }, { item: 'tadasana', dose: null }] };
  for (const id of [today.id, held]) assert.equal(as(b, t, 'PUT', '/teacher/sessions/' + id + '/sequence', { body: list }).status, 200);
  assert.equal(as(b, s, 'POST', '/sessions/' + held + '/practice', { body: { entries: [{ item: 'vajrasana', reaction: 2, pain: 1 }] } }).status, 200);
  const sequence = () => curricula(b, s).curricula[0].items.map((i) => i.item);
  const before = sequence();
  assert.ok(before.includes('vajrasana'));
  for (let i = 0; i < 2; i++) assert.deepEqual(remove(b, t, 'vajrasana'), { status: 200, body: { ok: true } });

  assert.equal(shown(b, t, 'vajrasana'), undefined);
  assert.deepEqual(sequence(), before.filter((i) => i !== 'vajrasana'));
  const home = as(b, s, 'GET', '/home').body;
  assert.deepEqual(home.sessions.find((x) => x.id === today.id).sequence.map((i) => i.item), ['tadasana']);
  assert.deepEqual(home.after_class.sequence.map((i) => [i.item, i.dose]), [['vajrasana', 2], ['tadasana', home.after_class.sequence[1].dose]], 'the class held had it');
  assert.deepEqual([given(b, s, 'vajrasana').name, given(b, s, 'vajrasana').hidden], ['Vajrasana', true]);
  assert.deepEqual(as(b, s, 'GET', '/me/practice').body.classes[0].strain, ['Vajrasana']);
  assert.equal(as(b, t, 'GET', '/teacher/sessions/' + held + '/practice').body.items[0].item, 'vajrasana');
  assert.equal(as(b, s, 'POST', '/me/solo', { body: { minutes: 3, entries: [{ item: 'vajrasana', reaction: 2 }] } }).status, 200,
    'a practice a phone sends late is kept');
  for (const call of [() => put(b, t, 'vajrasana', { name: 'x' }), () => confirm(b, t, 'vajrasana'), () => remove(b, t, 'nope')]) {
    assert.deepEqual(call(), { status: 404, body: { detail: 'no_item' } });
  }
});

test('a class held after an item was deleted is reviewed without it; with every item of a sequence deleted, all goes on', () => {
  const { b, t, s } = studio();
  const [first, ...others] = curricula(b, s).curricula[0].items.map((i) => i.item);
  remove(b, t, first);
  const held = classStarted(b, 60, 'batch_3');
  as(b, s, 'POST', '/sessions/' + held + '/came', { body: { came: true } });
  const review = () => as(b, t, 'GET', '/teacher/sessions/' + held + '/practice').body.items.map((i) => i.item);
  assert.deepEqual(review(), others);
  others.forEach((item) => remove(b, t, item));
  assert.deepEqual([curricula(b, s).curricula[0].items, review()], [[], []]);
  for (const [who, path] of [[s, '/home'], [s, '/me/practice'], [t, '/teacher/home'], [t, '/teacher/library']]) assert.equal(as(b, who, 'GET', path).status, 200);
});

test('a deleted item\'s clip goes as a removed one does, also one still on its way', () => {
  const { b, t, s } = studio();
  const upload = (item) => {
    const bytes = randomBytes(500);
    const { id, upload_url: url } = as(b, t, 'POST', '/teacher/clips', { body: { item, bytes: bytes.length } }).body;
    b.drive.upload(url, bytes);
    return id;
  };
  const finish = (id) => as(b, t, 'POST', '/teacher/clips/' + id + '/finish');
  const { clip } = finish(upload('vajrasana')).body;
  const other = finish(upload('tadasana')).body.clip;
  const late = upload('vajrasana');
  assert.equal(remove(b, t, 'vajrasana').status, 200);
  assert.deepEqual(as(b, s, 'GET', '/clips').body.clips, [other]);
  assert.equal(b.drive.download(clip.url).status, 404);
  assert.deepEqual(finish(late), { status: 404, body: { detail: 'no_clip' } });
  assert.deepEqual(as(b, t, 'POST', '/teacher/clips', { body: { item: 'vajrasana', bytes: 10 } }), { status: 400, body: { detail: 'unknown_item' } });
  const calls = b.drive.calls.length;
  remove(b, t, 'halasana');
  assert.equal(b.drive.calls.length, calls, 'nothing to ask Google about an item with no clip');
});

test('who may change the library, and what is refused', () => {
  const { b, t, s } = studio();
  for (const [method, path] of [['GET', ''], ['POST', ''], ['PUT', '/tadasana'], ['POST', '/tadasana/confirm'], ['POST', '/tadasana/delete']]) {
    assert.deepEqual(as(b, s, method, '/teacher/library' + path, { body: {} }), { status: 403, body: { detail: 'teacher_only' } });
    assert.equal(b.call(method, '/teacher/library' + path, { body: {} }).status, 401);
  }
  const add = (body) => as(b, t, 'POST', '/teacher/library', { body: { type: 'asana', name: 'New', ...body } });
  assert.deepEqual(add({ benefits: ['x', 7] }).body.detail.map((e) => [e.type, e.loc.join('.')]), [['string_type', 'body.benefits.1']]);
  for (const bad of [{ type: 'dance' }, { name: '' }, { cautions: 'one' }, { cautions: ['x'.repeat(201)] }, { cautions: Array(13).fill('x') }]) {
    assert.equal(add(bad).status, 422, JSON.stringify(bad).slice(0, 60));
    assert.equal(put(b, t, 'tadasana', bad).status, 422);
  }
  assert.deepEqual(put(b, t, 'tadasana', { name: ' ' }), { status: 422, body: { detail: 'empty_name' } });
  assert.deepEqual(put(b, t, 'constructor', { name: 'x' }), { status: 404, body: { detail: 'no_item' } });
  assert.equal(library(b, t).length, 45);
});

test('on a Sheet where setup() has not run since v1.1, the library is read, and its columns come with the first change', () => {
  const { b, t, s } = studio(sheetOfV11);
  const sheet = b.ss.getSheetByName('library');
  const width = sheet.rows()[0].length;
  assert.deepEqual(listsOf(shown(b, t, 'tadasana')), draft('tadasana', 'en'));
  put(b, t, 'tadasana', { name: 'Tadasan' });
  assert.equal(sheet.rows()[0].length, width);
  confirm(b, t, 'tadasana');
  assert.deepEqual(listsOf(given(b, s, 'tadasana', 'mr')), draft('tadasana', 'mr'));
  assert.equal(remove(b, t, 'vajrasana').status, 200);
  assert.equal(given(b, s, 'vajrasana').hidden, true);
  const columns = sheet.rows()[0];
  b.context.setup();
  assert.deepEqual(sheet.rows()[0], columns, 'setup() finds them there');
});
