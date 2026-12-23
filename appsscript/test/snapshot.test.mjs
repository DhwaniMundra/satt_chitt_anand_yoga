// A regression snapshot of the API: the requests in snapshot/scenario.json at a frozen moment, and the answers recorded
// for them (snapshot/recorded.json). Every status and every JSON body must match. Login tokens and the two random values
// a step names (a reset password, a new group code) are left out; validation errors are compared by (type, location).
// Fields added since the recording are named in ADDED and left out, so what the app in use reads is still compared with
// what was recorded for it. A deliberate change to the answers is re-recorded with snapshot/record.mjs.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import test from 'node:test';
import { answers, HERE } from './snapshot/run.mjs';

const recorded = JSON.parse(readFileSync(join(HERE, 'recorded.json'), 'utf8'));

/** Fields the answers have gained since they were recorded: `strain`, in each class and practice of /me/practice;
 * `sequence`, a class's own list; and `own_sequence`, whether a class review follows one. */
const ADDED = ['strain', 'sequence', 'own_sequence'];

function normalize(value, skip) {
  if (Array.isArray(value)) return value.map((v) => normalize(v, skip));
  if (value && typeof value === 'object') {
    const out = {};
    for (const [key, v] of Object.entries(value)) {
      if (ADDED.includes(key)) continue;
      if (key === 'token' || skip.includes(key)) out[key] = '<varies>';
      else if (key === 'detail' && Array.isArray(v)) out[key] = v.map((e) => e.type + ' ' + e.loc.join('.')).sort();
      else out[key] = normalize(v, skip);
    }
    return out;
  }
  return value;
}

test('every answer matches the recorded one', () => {
  const now = answers();
  now.forEach(({ call, answer, skip }, i) => {
    assert.deepEqual(normalize(answer, skip), normalize(recorded[i], skip), '#' + i + ' ' + call);
  });
  assert.equal(now.length, recorded.length);
});
