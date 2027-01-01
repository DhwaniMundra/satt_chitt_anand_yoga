// A student's own photo: who sets it and who is given it, what is refused, and that no other route reads its tab.
import assert from 'node:assert/strict';
import test from 'node:test';
import { DAY, freshBackend, sheetOfV11, signup, teacherAndCode } from './helpers.mjs';

function studio(prepare = () => {}) {
  const b = freshBackend();
  prepare(b);
  const { t, code } = teacherAndCode(b);
  return { b, t, asha: signup(b, '9000000002', { code, name: 'Asha' }), dev: signup(b, '9000000003', { code, name: 'Dev' }) };
}

const as = (b, who, method, path, { body, query, requestId } = {}) => b.call(method, path, { token: who.token, body, query, requestId });
const save = (b, who, jpeg, requestId) => as(b, who, 'PUT', '/me/photo', { body: { jpeg }, requestId });
const photos = (b, who, ids) => as(b, who, 'GET', '/teacher/photos', { query: { ids } });
const iso = (ms) => new Date(Math.floor(ms / 1000) * 1000).toISOString().replace('.000Z', 'Z');
/** A file of `bytes` bytes that begins as a JPEG does, in base64. */
const jpeg = (bytes, fill = 7) => Buffer.concat([Buffer.from([0xff, 0xd8, 0xff, 0xe0]), Buffer.alloc(bytes - 4, fill)]).toString('base64');

test('a student sets a photo, replaces it and removes it; the teacher sees it, by its moment in the lists', () => {
  const { b, t, asha, dev } = studio();
  const listed = () => as(b, t, 'GET', '/teacher/students').body.students.find((s) => s.id === asha.user.id).photo_at;
  assert.deepEqual(as(b, asha, 'GET', '/me/photo').body, { jpeg: null, photo_at: null });
  assert.equal(listed(), null);
  const first = jpeg(36000); // 48,000 characters, as large as one may be
  assert.equal(first.length, 48000);
  const at = iso(b.clock());
  assert.deepEqual(save(b, asha, first), { status: 200, body: { photo_at: at } });
  assert.deepEqual(as(b, asha, 'GET', '/me/photo').body, { jpeg: first, photo_at: at });
  assert.deepEqual([listed(), as(b, asha, 'GET', '/home').body.user.photo_at], [at, at]);
  save(b, dev, jpeg(900));
  b.state.offsetMs += DAY;
  const second = jpeg(5000, 9);
  const later = iso(b.clock());
  assert.equal(save(b, asha, second).body.photo_at, later);
  assert.deepEqual(photos(b, t, asha.user.id + ',999').body, { photos: [{ user_id: asha.user.id, jpeg: second, photo_at: later }] });
  assert.equal(photos(b, t, asha.user.id + ',' + dev.user.id).body.photos.length, 2);
  for (let i = 0; i < 2; i++) assert.deepEqual(save(b, asha, null), { status: 200, body: { photo_at: null } });
  assert.deepEqual([listed(), photos(b, t, String(asha.user.id)).body.photos], [null, []]);
  assert.equal(b.ss.getSheetByName('photos').rows().length, 2, 'the header and Dev\'s: a removed photo is not kept');
});

test('a photo is for its student and the teacher alone', () => {
  const { b, t, asha, dev } = studio();
  save(b, asha, jpeg(900));
  assert.deepEqual(photos(b, dev, String(asha.user.id)), { status: 403, body: { detail: 'teacher_only' } });
  assert.deepEqual(as(b, dev, 'GET', '/me/photo').body, { jpeg: null, photo_at: null });
  for (const [method, path] of [['GET', '/me/photo'], ['PUT', '/me/photo'], ['GET', '/teacher/photos']]) assert.equal(b.call(method, path).status, 401);
  assert.deepEqual(save(b, t, jpeg(900)), { status: 403, body: { detail: 'students_only' } });
  assert.deepEqual(as(b, t, 'GET', '/me/photo').body, { jpeg: null, photo_at: null });
  assert.ok(b.ss.getSheetByName('photos').isSheetHidden());
  const waiting = signup(b, '9000000004');
  assert.equal(save(b, waiting, jpeg(900)).status, 200, 'one still waiting may have one too');
});

test('what is not a small JPEG is refused, and changes nothing', () => {
  const { b, asha } = studio();
  const kept = jpeg(900);
  save(b, asha, kept);
  const png = Buffer.from([0x89, 0x50, 0x4e, 0x47, 13, 10]).toString('base64');
  for (const bad of ['', 'x', png, kept.slice(0, -1), kept.slice(0, 76) + '\n' + kept.slice(76), '/9j/=HYPERLINK("x")==']) {
    assert.deepEqual(save(b, asha, bad), { status: 400, body: { detail: 'bad_photo' } }, bad.slice(0, 20));
  }
  assert.equal(save(b, asha, jpeg(36003)).body.detail[0].type, 'string_too_long');
  assert.equal(as(b, asha, 'PUT', '/me/photo', { body: {} }).status, 422);
  assert.equal(as(b, asha, 'GET', '/me/photo').body.jpeg, kept);
});

test('only the photo routes read the photos tab', () => {
  const { b, t, asha } = studio();
  save(b, asha, jpeg(900));
  const sheet = b.ss.getSheetByName('photos');
  let reads = 0;
  const { getDataRange } = sheet;
  sheet.getDataRange = function () {
    reads++;
    return getDataRange.call(this);
  };
  const id = asha.user.id;
  for (const [who, paths] of [[asha, ['/me', '/home', '/me/practice', '/me/asanas', '/curricula', '/me/intake']],
    [t, ['/teacher/home', '/teacher/students', '/teacher/insights', '/teacher/shared', '/teacher/students/' + id + '/asanas']]]) {
    for (const path of paths) assert.equal(as(b, who, 'GET', path).status, 200, path);
  }
  assert.equal(as(b, asha, 'POST', '/me', { body: { lang: 'hi' } }).status, 200);
  assert.equal(as(b, t, 'POST', '/teacher/students/' + id + '/status', { body: { status: 'rejected' } }).status, 200);
  assert.equal(b.call('POST', '/auth/login', { body: { phone: '9000000002', password: 'secret1' } }).status, 200);
  assert.equal(reads, 0);
  photos(b, t, String(id));
  assert.equal(reads, 1);
});

test('two students saving a photo at once, and one saved twice: a row each', () => {
  const { b, asha, dev } = studio();
  const twin = b.twin();
  b.meanwhile({ lock: 1 }, () => save(twin, dev, jpeg(900), 'p-2'));
  const first = save(b, asha, jpeg(600), 'p-1');
  b.state.offsetMs += 60000;
  assert.deepEqual(save(b, asha, jpeg(600), 'p-1'), first);
  assert.deepEqual(b.ss.getSheetByName('photos').rows().slice(1).map((r) => r[0]), [dev.user.id, asha.user.id]);
});

test('on a Sheet without the photos tab there are no photos until setup() adds it; the menu still removes people', () => {
  const { b, t, asha } = studio(sheetOfV11);
  assert.deepEqual(as(b, asha, 'GET', '/me/photo').body, { jpeg: null, photo_at: null });
  assert.deepEqual(photos(b, t, String(asha.user.id)).body, { photos: [] });
  assert.deepEqual(save(b, asha, jpeg(900)), { status: 500, body: { detail: 'not_set_up' } });
  signup(b, '9000000009', { name: 'TEST one' });
  assert.equal(b.evaluate('removeTestPeople_(new Db_()).people'), 1);
  b.context.setup();
  assert.equal(save(b, asha, jpeg(900)).status, 200);
});
