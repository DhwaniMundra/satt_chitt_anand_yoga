// The teacher's clips: uploading, finishing, replacing and removing one, what reaches the students, and that the
// script's own token never leaves it.
import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';
import test from 'node:test';
import { freshBackend, sheetOfV11, signup, teacherAndCode } from './helpers.mjs';
import { BLOCK } from './drive.mjs';

function studio(options) {
  const b = freshBackend(options);
  const { t, code } = teacherAndCode(b);
  return { b, t, s: signup(b, '9000000002', { code, name: 'Asha' }) };
}

const start = (b, t, bytes, item = 'bhujangasana') => b.call('POST', '/teacher/clips', { token: t.token, body: { item, bytes } });
const finish = (b, t, id) => b.call('POST', '/teacher/clips/' + id + '/finish', { token: t.token });
const clips = (b, who) => b.call('GET', '/clips', { token: who.token }).body.clips;
const fileOf = (b, url) => b.drive.files.get(new URL(url).searchParams.get('id'));

/** An item's clip, uploaded and finished. */
function upload(b, t, bytes = randomBytes(1000), item) {
  const opened = start(b, t, bytes.length, item);
  assert.equal(opened.status, 200, JSON.stringify(opened));
  assert.equal(b.drive.upload(opened.body.upload_url, bytes).status, 200);
  const done = finish(b, t, opened.body.id);
  assert.equal(done.status, 200, JSON.stringify(done));
  return done.body.clip;
}

test('a clip goes from the phone to Drive and to the students, and only the link is shared', () => {
  const { b, t, s } = studio();
  const video = randomBytes(5000);
  const opened = start(b, t, video.length);
  assert.match(opened.body.upload_url, /^https:\/\/www\.googleapis\.com\/upload\/drive\/v3\/files\?uploadType=resumable&upload_id=/);
  assert.deepEqual(clips(b, s), [], 'nothing to show until the file has arrived');
  b.drive.upload(opened.body.upload_url, video);
  const { clip } = finish(b, t, opened.body.id).body;
  assert.deepEqual(clips(b, s), [clip]);
  assert.deepEqual([clip.item, clip.bytes], ['bhujangasana', 5000]);
  const got = b.drive.download(clip.url, 'bytes=1000-');
  assert.equal(got.status, 206);
  assert.ok(got.body.equals(video.subarray(1000)));
  const file = fileOf(b, clip.url);
  assert.deepEqual(file.permissions, [{ id: 'anyoneWithLink', type: 'anyone', role: 'reader', allowFileDiscovery: false }]);
  assert.match(file.name, /^Bhujangasana \d{4}-\d\d-\d\d\.mp4$/);
  assert.equal(b.drive.files.get(file.parents[0]).name, 'Satt Chitt Anand clips');
});

test('the script\'s token goes to Google and nowhere else', () => {
  const { b, t, s } = studio();
  const doPost = b.context.doPost;
  const answers = [];
  b.context.doPost = (e) => {
    const out = doPost(e);
    answers.push(out.getContent());
    return out;
  };
  const clip = upload(b, t);
  clips(b, s);
  b.drive.failures.push([/^post \/upload/, 403, 'rateLimitExceeded']);
  start(b, t, 1000);
  b.call('DELETE', '/teacher/clips/' + clip.id, { token: t.token });
  const kept = [answers, b.state.logs, b.ss.sheets.map((sheet) => sheet.rows()), b.props.getProperties(), [...b.cache.map.values()]];
  assert.ok(answers.length >= 5 && b.drive.calls.length > 0);
  assert.ok(!JSON.stringify(kept).includes(b.drive.token));
});

test('an upload that broke off goes on from what Google has', () => {
  const { b, t } = studio();
  const video = randomBytes(3 * BLOCK + 100);
  const { id, upload_url: url } = start(b, t, video.length).body;
  const { session } = b.drive.put(new URL(url).searchParams.get('upload_id'));
  b.drive.append(session, video.subarray(0, 2 * BLOCK + 50));
  b.drive.cut(session);
  assert.deepEqual(finish(b, t, id), { status: 409, body: { detail: 'clip_not_arrived' } });
  const asked = b.drive.upload(url, null, 'bytes */' + video.length);
  assert.deepEqual([asked.status, asked.headers.Range], [308, 'bytes=0-' + (2 * BLOCK - 1)]);
  assert.equal(b.drive.upload(url, video.subarray(2 * BLOCK), 'bytes ' + 2 * BLOCK + '-' + (video.length - 1) + '/' + video.length).status, 200);
  const { clip } = finish(b, t, id).body;
  assert.ok(b.drive.download(clip.url).body.equals(video));
});

test('a new clip takes the old one\'s place: its link closes before it goes in the trash', () => {
  const { b, t, s } = studio();
  const first = upload(b, t);
  const other = upload(b, t, randomBytes(700), 'tadasana');
  b.drive.calls.length = 0;
  const second = upload(b, t, randomBytes(2000));
  assert.deepEqual(clips(b, s).map((c) => c.id), [other.id, second.id]);
  assert.equal(b.drive.download(first.url).status, 404);
  assert.equal(fileOf(b, first.url).trashed, true, 'kept for the owner, 30 days');
  assert.deepEqual(b.drive.calls.slice(-2).map((c) => c.split(' ')[0]), ['delete', 'patch']);
  assert.equal(b.drive.download(second.url).status, 200);
});

test('a removed clip is gone for everyone, and removing it twice is no error', () => {
  const { b, t, s } = studio();
  const clip = upload(b, t);
  for (let i = 0; i < 2; i++) assert.deepEqual(b.call('DELETE', '/teacher/clips/' + clip.id, { token: t.token }), { status: 200, body: { ok: true } });
  assert.deepEqual(clips(b, s), []);
  assert.equal(b.drive.download(clip.url).status, 404);
  assert.equal(finish(b, t, clip.id).status, 404);
});

test('a file Drive would not take away is off the app at once, and taken away at the next change', () => {
  const { b, t, s } = studio();
  const clip = upload(b, t);
  b.drive.failures.push([/^delete /, 500, 'backendError']);
  assert.equal(b.call('DELETE', '/teacher/clips/' + clip.id, { token: t.token }).status, 200);
  assert.deepEqual(clips(b, s), []);
  assert.equal(b.drive.download(clip.url).status, 200, 'its link still works');
  upload(b, t, randomBytes(10), 'tadasana');
  assert.equal(b.drive.download(clip.url).status, 404);
  const states = b.ss.getSheetByName('clips').rows().slice(1).map((r) => r[2]);
  assert.deepEqual(states, ['removed', 'live']);
});

test('finishing twice answers the same, and a file the owner deleted in Drive can still be removed here', () => {
  const { b, t, s } = studio();
  const clip = upload(b, t);
  const calls = b.drive.calls.length;
  assert.deepEqual(finish(b, t, clip.id), { status: 200, body: { clip } });
  assert.equal(b.drive.calls.length, calls);
  b.drive.files.delete(new URL(clip.url).searchParams.get('id'));
  assert.equal(b.call('DELETE', '/teacher/clips/' + clip.id, { token: t.token }).status, 200);
  assert.deepEqual(clips(b, s), []);
  assert.equal(b.ss.getSheetByName('clips').rows()[1][2], 'removed');
});

test('a clip removed, or whose item is deleted, while finish is at Google does not come back, and its link is closed', () => {
  // Its row is read before the lock and again under it: as we believe a flush lets it be (fakes.mjs).
  const { b, t, s } = studio({ staleReads: { flushRefreshes: true } });
  const open = (item) => {
    const bytes = randomBytes(300);
    const { id, upload_url: url } = start(b, t, bytes.length, item).body;
    b.drive.upload(url, bytes);
    return id;
  };
  const closed = () => [...b.drive.files.values()].filter((f) => f.mimeType === 'video/mp4').every((f) => f.trashed && !(f.permissions || []).length);
  const twin = b.twin();
  const pose = open('vajrasana');
  b.meanwhile({ lock: 1 }, () => assert.equal(twin.call('POST', '/teacher/library/vajrasana/delete', { token: t.token }).status, 200));
  assert.deepEqual(finish(b, t, pose), { status: 404, body: { detail: 'no_clip' } });
  assert.deepEqual([clips(b, s), closed()], [[], true]);
  const id = open('tadasana');
  b.meanwhile({ lock: 1 }, () => {
    assert.equal(finish(twin, t, id).status, 200);
    assert.equal(twin.call('DELETE', '/teacher/clips/' + id, { token: t.token }).status, 200);
  });
  assert.deepEqual(finish(b, t, id), { status: 404, body: { detail: 'no_clip' } }, 'a late copy of the request');
  assert.deepEqual([clips(b, s), closed()], [[], true]);
});

test('two copies of a finish at once show the clip once', () => {
  const { b, t, s } = studio();
  const bytes = randomBytes(300);
  const { id, upload_url: url } = start(b, t, bytes.length).body;
  b.drive.upload(url, bytes);
  const twin = b.twin();
  let first;
  b.meanwhile({ lock: 1 }, () => {
    first = finish(twin, t, id);
  });
  assert.deepEqual(finish(b, t, id), first);
  assert.deepEqual(clips(b, s), [first.body.clip]);
  assert.equal(b.drive.download(first.body.clip.url).status, 200);
});

test('the folder is made once, and again when the owner has deleted it', () => {
  const { b, t } = studio();
  const folders = () => [...b.drive.files.values()].filter((f) => f.mimeType.endsWith('.folder'));
  upload(b, t);
  upload(b, t, randomBytes(10), 'tadasana');
  assert.equal(folders().length, 1);
  folders()[0].trashed = true;
  upload(b, t, randomBytes(10), 'vajrasana');
  assert.equal(folders().length, 2);
});

test('who may do what, and what is refused', () => {
  const { b, t, s } = studio();
  const waiting = signup(b, '9000000003');
  assert.equal(start(b, s, 1000).status, 403);
  assert.equal(finish(b, s, 1).status, 403);
  assert.equal(b.call('DELETE', '/teacher/clips/1', { token: s.token }).status, 403);
  assert.deepEqual(b.call('GET', '/clips', { token: waiting.token }), { status: 403, body: { detail: 'pending' } });
  assert.equal(b.call('GET', '/clips').status, 401);
  assert.deepEqual(start(b, t, 1000, 'no_such_pose'), { status: 400, body: { detail: 'unknown_item' } });
  assert.equal(start(b, t, 20 * 1024 * 1024 + 1).status, 422);
  assert.equal(start(b, t, 0).status, 422);
  assert.deepEqual(finish(b, t, 99), { status: 404, body: { detail: 'no_clip' } });
  assert.equal(b.drive.calls.length, 0, 'nothing of this reached Google');
});

test('Drive full or failing is said as such, and nothing is recorded', () => {
  const { b, t } = studio();
  upload(b, t);
  b.drive.failures.push([/^post \/upload/, 403, 'storageQuotaExceeded'], [/^post \/upload/, 500, 'backendError']);
  assert.deepEqual(start(b, t, 1000), { status: 502, body: { detail: 'drive_full' } });
  assert.deepEqual(start(b, t, 1000), { status: 502, body: { detail: 'drive_failed' } });
  assert.equal(b.ss.getSheetByName('clips').rows().length, 2);
  assert.ok(b.state.logs.some((line) => line.includes('backendError')));
});

test('without permission to call Google, only a clip\'s upload fails, also on a Sheet where setup() has not run since v1.1', () => {
  for (const prepare of [() => {}, sheetOfV11]) {
    const b = freshBackend({ batches: 'studio' });
    prepare(b);
    const { t, code } = teacherAndCode(b);
    const s = signup(b, '9000000002', { code, batch: 'batch_1' });
    b.drive.fetch = () => {
      throw new Error('You do not have permission to call UrlFetchApp.fetch.');
    };
    const as = (who, method, path, body) => b.call(method, path, { token: who.token, body }).status;
    for (const path of ['/home', '/clips', '/curricula', '/me/practice', '/me/photo']) assert.equal(as(s, 'GET', path), 200, path);
    for (const path of ['/home', '/library', '/students', '/insights', '/photos?ids=2']) assert.equal(as(t, 'GET', '/teacher' + path), 200, path);
    assert.equal(as(t, 'POST', '/teacher/library/vajrasana/delete'), 200);
    assert.equal(as(t, 'POST', '/teacher/library/tadasana/confirm'), 200);
    assert.equal(as(t, 'POST', '/teacher/clips', { item: 'tadasana', bytes: 100 }), 500);
  }
});

test('a Sheet without the clips tab has no clips until setup() adds it', () => {
  const { b, t, s } = studio();
  b.ss.deleteSheet(b.ss.getSheetByName('clips'));
  assert.deepEqual(clips(b, s), []);
  b.context.setup();
  upload(b, t);
  assert.equal(clips(b, s).length, 1);
});
