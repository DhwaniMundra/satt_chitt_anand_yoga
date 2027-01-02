// The paste bundle itself: it is up to date with the sources, it loads, setup() builds the Sheet, and the main path
// (sign up, log in, the Today screen) works through the envelope.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import test from 'node:test';
import { bundle, CODE_PATH, isPlaceholder, MANIFEST_PATH } from '../scripts/build.mjs';
import { ROOT } from './fakes.mjs';
import { freshBackend, setting, signup, testBackend, WEDNESDAY_6AM } from './helpers.mjs';

test('dist/ is the build of src/ and studio.json', () => {
  const { code, manifest } = bundle();
  assert.equal(readFileSync(CODE_PATH, 'utf8'), code, 'run node appsscript/scripts/build.mjs');
  assert.equal(readFileSync(MANIFEST_PATH, 'utf8'), manifest);
});

test('the studio, curriculum and pose constants are their content files, in a fresh build too', () => {
  const b = testBackend({ code: bundle().code });
  const content = (file) => JSON.parse(readFileSync(join(ROOT, '..', 'content', file), 'utf8'));
  assert.deepEqual(JSON.parse(b.evaluate('JSON.stringify(STUDIO)')), content('studio.json'));
  assert.deepEqual(JSON.parse(b.evaluate('JSON.stringify(CURRICULUM)')), content('curriculum.json'));
  assert.deepEqual(JSON.parse(b.evaluate('JSON.stringify(POSE_INFO)')), content('pose_info.json'));
});

test('placeholder text is known as such in each language, for the check before the live Sheet', () => {
  const file = (text) => JSON.stringify({ items: { tadasana: { benefits: { en: ['Steadies the legs'], hi: [text] } } } });
  for (const text of ['PLACEHOLDER TEXT', 'Placeholder benefit', 'नमूना लाभ', 'नमुना फायदा']) assert.ok(isPlaceholder(file(text)), text);
  assert.ok(!isPlaceholder(file('पैर मज़बूत होते हैं')));
});

test('the bundle asks for this spreadsheet, the Drive files it makes itself, and calls to Google\'s Drive alone', () => {
  const code = readFileSync(CODE_PATH, 'utf8');
  assert.match(code.slice(0, 200), /@OnlyCurrentDoc/);
  assert.doesNotMatch(code, /DriveApp|GmailApp|openById|openByUrl/);
  assert.equal(code.match(/UrlFetchApp\.fetch/g).length, 1, 'every call out goes through drive_');
  assert.equal(code.match(/getOAuthToken/g).length, 1);
  const manifest = JSON.parse(readFileSync(MANIFEST_PATH, 'utf8'));
  assert.deepEqual(manifest.oauthScopes, ['spreadsheets.currentonly', 'drive.file', 'script.external_request'].map((s) => 'https://www.googleapis.com/auth/' + s));
  assert.equal(manifest.timeZone, 'Asia/Kolkata');
  assert.deepEqual(manifest.webapp, { executeAs: 'USER_DEPLOYING', access: 'ANYONE_ANONYMOUS' });
});

test('setup builds the tabs, makes the codes once, and can run again', () => {
  const b = testBackend();
  const message = b.context.setup();
  const names = b.ss.getSheets().map((s) => s.getName());
  assert.equal(names[0], 'Dashboard');
  for (const tab of ['users', 'class_sessions', 'checkins', 'feedback', 'shared_notes', 'tokens', 'settings', 'practice', 'asana_feedback',
    'batch_changes', 'batches', 'library', 'curricula', 'curriculum_items']) {
    assert.ok(names.includes(tab), tab);
  }
  assert.ok(!names.includes('Sheet1'), 'the empty first tab is removed');
  assert.equal(b.ss.timeZone, 'Asia/Kolkata');
  assert.deepEqual(b.ss.getSheetByName('users').rows()[0],
    ['id', 'name', 'phone', 'role', 'status', 'pw_hash', 'lang', 'created_at', 'batch', 'batch_since', 'preferred_batch', 'tag', 'tag_since',
      'tags_before', 'status_since', 'photo_at']);
  // The batches of content/studio.json: a time of the week each, an hour long, with no curriculum of their own.
  assert.deepEqual(b.ss.getSheetByName('batches').rows().slice(1).map((r) => [r[0], r[1], r[4], r[5], r[6], r[7]]), [
    ['batch_1', 'Batch 1', '', 'tue, thu, sat', '07:00', 60], ['batch_2', 'Batch 2', '', 'tue, thu, sat', '10:30', 60],
    ['batch_3', 'Batch 3', '', 'mon, wed, fri', '19:00', 60]]);
  assert.ok(b.ss.getSheetByName('settings').isSheetHidden() && b.ss.getSheetByName('tokens').isSheetHidden());
  const teacherCode = setting(b, 'teacher_code');
  const groupCode = setting(b, 'group_code');
  assert.match(teacherCode, /^[A-HJ-NP-Z2-9]{8}$/);
  assert.match(groupCode, /^[A-HJ-NP-Z2-9]{6}$/);
  assert.ok(message.includes(teacherCode) && message.includes(groupCode));
  b.context.setup();
  assert.equal(setting(b, 'teacher_code'), teacherCode);
  assert.equal(setting(b, 'group_code'), groupCode);
  assert.equal(b.ss.getSheets().length, names.length);
});

test('setup run again on a Sheet in use adds the app_link row and changes nothing the owner entered', () => {
  const b = freshBackend();
  const settings = b.ss.getSheetByName('settings');
  const keys = () => settings.rows().map((r) => r[0]);
  assert.deepEqual(keys(), ['key', 'teacher_code', 'group_code', 'group_link', 'app_link']);
  assert.match(settings.rows()[4][2], /^Optional: where students get the app/);
  const appRow = keys().indexOf('app_link') + 1;
  settings.getRange(appRow, 2).setValue("'https://example.org/sca.apk");
  settings.getRange(appRow - 1, 2).setValue("'https://t.me/sattchitt");
  const batches = b.ss.getSheetByName('batches');
  batches.getRange(2, batches.rows()[0].indexOf('time') + 1).setValue("'06:45");
  const before = b.ss.getSheets().map((s) => [s.getName(), JSON.stringify(s.rows())]);
  b.context.setup();
  assert.deepEqual(b.ss.getSheets().map((s) => [s.getName(), JSON.stringify(s.rows())]), before);
  assert.equal(b.call('GET', '/studio').body.batches[0].time, '06:45');
});

test('a GET answers the health check in the envelope, with fields no other answer has', () => {
  const b = testBackend();
  const out = b.context.doGet({ parameter: {} });
  assert.deepEqual(JSON.parse(out.getContent()), { status: 200, body: { ok: true, assistant: 'off', model: null } });
});

test('sign up, log in and the Today screen', () => {
  const b = freshBackend({ now: WEDNESDAY_6AM });
  const teacher = signup(b, '9000000001', { role: 'teacher', code: 'teach123' });
  assert.equal(teacher.user.phone, '+919000000001');
  const groupCode = b.call('GET', '/teacher/home', { token: teacher.token }).body.settings.group_code;
  const student = signup(b, '98765 43210', { code: groupCode.toLowerCase() });
  assert.equal(student.user.status, 'approved');
  const login = b.call('POST', '/auth/login', { body: { phone: '+91 98765 43210', password: 'secret1' } });
  assert.equal(login.status, 200);
  const home = b.call('GET', '/home', { token: login.body.token, query: { lang: 'hi' } });
  assert.equal(home.status, 200);
  assert.equal(home.body.batch.name, 'शुरुआती');
  assert.equal(home.body.sessions.length, 6, 'Beginner, Wednesday to Tuesday, Sunday off');
  assert.equal(home.body.studio.name, 'सत्·चित्·आनन्द योग');
  assert.match(home.body.sessions[0].starts_at, /^\d{4}-\d\d-\d\dT01:30:00Z$/); // 7:00 in India
  assert.equal(b.ss.getSheetByName('class_sessions').rows().length - 1, 21, 'every batch\'s week');
  b.state.offsetMs = 3 * 3600000; // 9:00, the day's class over: the other five until midnight
  assert.equal(b.call('GET', '/home', { token: login.body.token }).body.sessions.length, 5);
  b.state.offsetMs = 18 * 3600000 + 1000; // just past midnight: Thursday to Wednesday
  assert.equal(b.call('GET', '/home', { token: login.body.token }).body.sessions.length, 6);
  assert.equal(b.call('GET', '/home', { token: 'nope' }).status, 401);
});
