// A regression snapshot of the API: the requests in snapshot/scenario.json at a frozen moment, and the answers recorded
// for them (snapshot/recorded.json). Every status and every JSON body must match. Login tokens and the two random values
// a step names (a reset password, a new group code) are left out; validation errors are compared by (type, location).
// Fields added since the recording are named in ADDED and left out where the recording lacks them, so what the app in use
// reads is still compared with what was recorded for it. The same answers come from a Sheet where setup() has not run
// since v1.1, without the tabs and columns that came after it. A deliberate change to the answers is re-recorded with snapshot/record.mjs.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import test from 'node:test';
import { sheetOfV11 } from './helpers.mjs';
import { answers, HERE } from './snapshot/run.mjs';

const recorded = JSON.parse(readFileSync(join(HERE, 'recorded.json'), 'utf8'));

/** Fields the answers have gained since they were recorded: `strain`, in each class and practice of /me/practice;
 * `sequence`, a class's own list; `own_sequence`, whether a class review follows one; `students`, how many a batch has, and
 * `batch`, the batch as the teacher's change leaves it; `status_since` and `photo_at`, of a person; `student_id`, of a
 * shared note; `days`, `strains` and the moods of 14 days, of the insights; `joined_ids`, who checked in to a class;
 * `recent`, the classes of the last days a student can answer; and `came_later`, in a class review. */
const ADDED = ['strain', 'sequence', 'own_sequence', 'students', 'batch', 'status_since', 'photo_at', 'student_id', 'days', 'strains',
  'mood_change_14d', 'mood_pairs_14d', 'joined_ids', 'recent', 'came_later'];

/** `now` without the fields of ADDED that `then`, the recorded answer, does not have. */
function asRecorded(now, then) {
  if (Array.isArray(now)) return now.map((v, i) => asRecorded(v, Array.isArray(then) ? then[i] : undefined));
  if (!now || typeof now !== 'object') return now;
  const had = (key) => Boolean(then) && Object.hasOwn(then, key);
  return Object.fromEntries(Object.entries(now).filter(([key]) => had(key) || !ADDED.includes(key))
    .map(([key, v]) => [key, asRecorded(v, had(key) ? then[key] : undefined)]));
}

function normalize(value, skip) {
  if (Array.isArray(value)) return value.map((v) => normalize(v, skip));
  if (value && typeof value === 'object') {
    const out = {};
    for (const [key, v] of Object.entries(value)) {
      if (key === 'token' || skip.includes(key)) out[key] = '<varies>';
      else if (key === 'detail' && Array.isArray(v)) out[key] = v.map((e) => e.type + ' ' + e.loc.join('.')).sort();
      else out[key] = normalize(v, skip);
    }
    return out;
  }
  return value;
}

function matchesRecorded(now) {
  now.forEach(({ call, answer, skip }, i) => {
    assert.deepEqual(normalize(asRecorded(answer, recorded[i]), skip), normalize(recorded[i], skip), '#' + i + ' ' + call);
  });
  assert.equal(now.length, recorded.length);
}

test('every answer matches the recorded one', () => matchesRecorded(answers()));

test('and on a Sheet where setup() has not run since v1.1', () => matchesRecorded(answers(sheetOfV11)));
