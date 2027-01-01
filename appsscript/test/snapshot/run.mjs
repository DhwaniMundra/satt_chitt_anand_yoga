// The snapshot's scenario: the requests of scenario.json, made at a frozen moment on a fresh backend. Each answer comes
// with the keys its step leaves out of the comparison (random values such as a reset password).
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { loadBackend, ROOT } from '../fakes.mjs';
import { attend, classStarted, levelBatches, setSetting } from '../helpers.mjs';

export const HERE = join(ROOT, 'test', 'snapshot');

/** [{call: "METHOD /path", answer: {status, body}, skip: [keys]}], in order; `change` has its way with the Sheet first. */
export function answers(change = () => {}) {
  const steps = JSON.parse(readFileSync(join(HERE, 'scenario.json'), 'utf8'));
  const b = loadBackend({ now: Date.parse('2026-11-18T03:00:00Z') }); // 8:30 in India, during the day's class
  b.context.setup();
  // The batches of a Sheet set up with v1.0, a batch per level: the scenario was recorded on them, and its answers show
  // that such a Sheet is served as before, with what v1.1 adds. The batches v1.1 sets up are in v11.test.mjs.
  levelBatches(b);
  change(b);
  setSetting(b, 'teacher_code', 'TEACH123');
  setSetting(b, 'group_code', 'GRP234');
  // The week's classes are in the Sheet already, as on one in use, where they are made days ahead.
  b.state.offsetMs = -3 * 3600000;
  b.evaluate("ensureWeek_(new Context_({ token: '' }, {}))");
  b.state.offsetMs = 0;
  const tokens = {};
  const out = [];
  for (const step of steps) {
    if (step.do === 'class_started') classStarted(b, step.minutes);
    else if (step.do === 'attend') attend(b, step.user, step.class, step.days, step.before, step.after);
    else {
      const [method, path, query = {}, body = null, who = null] = step.call;
      const answer = b.call(method, path, { query, body, token: who ? tokens[who] || who : '' });
      if (step.save && answer.status === 200) tokens[step.save] = answer.body.token;
      out.push({ call: method + ' ' + path, answer: answer, skip: step.normalize || [] });
    }
  }
  return out;
}
