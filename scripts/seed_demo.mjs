// Writes a data file for the dev backend filled with SYNTHETIC demo data, for demos, tours and screenshots. Every
// person, check-in and comment is invented: never present the Insights screen of the demo as results.
//
//   node scripts/seed_demo.mjs data/demo.json
//
// Logins (password demo123): teacher 9800000001; students 9800000002 to 9800000010, each in a batch but 9800000007
// (Neha), who asked for Batch 2 and waits for the teacher to place her; the last two (Jaya, Vikram) are deactivated.
// People sign up through the API, as in the app; the past classes, check-ins and practice on one's own, which the API
// cannot date in the past, are written straight into the Sheet's tabs.
import { existsSync, readFileSync } from 'node:fs';
import { addRow, DAY, MIN } from '../appsscript/test/helpers.mjs';
import { open } from './dev_backend.mjs';

const PASSWORD = 'demo123';
const SPAN = 20; // days of classes before today, each batch's, with what the students said of each item
// Before those, back to here: the morning classes Asha and Meera came to, with their moods alone, so that Asha's calendar
// holds the month before this one whole, whatever the day the demo is made.
const EARLIER = 62;
// The ones of those Asha missed, though the class was held, counted back from the latest (0): a class now and then, and
// a week away. And the one in which her hamstrings hurt.
const ASHA_MISSED = [1, 6, 7, 8, 12];
const ASHA_HAMSTRINGS = 4;
// Numbers 9800000002 on, in this order; Neha (9800000007) waits to be placed, in the batch she asked for.
const STUDENTS = ['Asha Kulkarni', 'Meera Iyer', 'Rohan Desai', 'Kavita Joshi', 'Sunil Patil', 'Neha Rao', 'Priya Menon', 'Jaya Bhat', 'Vikram Rao'];
// The students the teacher deactivated, by index in STUDENTS, and how many days ago: before the last SPAN days.
const DEACTIVATED = new Map([[7, 24], [8, 33]]);
// Those with a photo, by index in STUDENTS: drawn portraits without a face, in scripts/demo_photos/.
const PHOTOS = new Map([[0, 'asha_kulkarni'], [1, 'meera_iyer'], [2, 'rohan_desai'], [3, 'kavita_joshi'], [8, 'vikram_rao']]);
// Each student's intake, by index in STUDENTS: [age, cm, kg, food, meals, pain areas, pain note, self-assessment as
// tadasana, vrikshasana, trikonasana, vajrasana, bhujangasana, paschimottanasana, each a reaction (1 still learning to 4
// at ease, a trailing ! for strain or pain)]. Every answer is optional: Rohan gave his age and food and tried three of the
// poses, and Sunil has said nothing yet (null). Neha, still waiting, names a knee: her answers point to the Pain
// management tag.
const INTAKES = [
  [46, 158, 62, 'vegetarian', 'Poha or upma; dal, rice and sabzi; two rotis at night', 'knee', 'Left knee stiff when kneeling', '3 2 2 1! 2 1'],
  [38, 165, 58, 'vegetarian', 'Idli or dosa; rice, sambar and vegetables', null, null, '4 3 4 3 3 3'],
  [29, null, null, 'non_vegetarian', null, null, null, '3 2 3'],
  [61, 155, 70, 'vegetarian', 'Thepla and tea; dal, rice and kadhi', 'knee, back', 'Knee pain on stairs; lower back stiff in the mornings', '3 1 2 1! 2 1!'],
  null,
  [35, 162, 64, 'vegan', 'Poha; rice, dal and greens', 'knee', 'Right knee clicks when I squat', '4 3 3 2! 3 2'],
  [32, 160, 55, 'vegetarian', 'Fruit and nuts; rice, rajma and salad', null, null, '4 3 4 3 4 3'],
];
const ASSESSMENT = ['tadasana', 'vrikshasana', 'trikonasana', 'vajrasana', 'bhujangasana', 'paschimottanasana'];
// The teacher's placements and moves: (student by index, days ago, to, note). A batch is a time of the week, shared by
// every level: Asha, Meera and Priya come in the early morning, Kavita mid-morning, Sunil in the evening, and Rohan
// moved from the morning to the evening.
const PLACEMENTS = [
  [0, 62, 'batch_1', 'Mornings, before work.'],
  [1, 62, 'batch_1', null],
  [2, 20, 'batch_1', null],
  [3, 20, 'batch_2', 'Mid-morning: her knees are stiff early in the day.'],
  [4, 20, 'batch_3', null],
  [6, 20, 'batch_1', null],
  [7, 62, 'batch_1', null],
  [8, 62, 'batch_1', null],
  [2, 8, 'batch_3', 'Evenings suit his shifts better.'],
];
// A day in Asha's story is given in days ago, or as 'c3': the day of her class three before her latest (c0), so that the
// story is the same whatever the weekday the demo is made on, her batch meeting three days a week.
// The teacher's tags, each student's level, whose sequence they follow in class: (student by index, [[tag, since]], the
// oldest first). Asha moved up to Intermediate after a review, on the evening of c3: three classes of its sequence
// since, before today's. The users tab keeps the latest tag and its date.
const TAGS = [
  [0, [['beginner', 62], ['intermediate', 'c3']]],
  [1, [['intermediate', 20]]],
  [2, [['beginner', 20]]],
  [3, [['pain_management', 20]]],
  [4, [['advanced', 20]]],
  [6, [['intermediate', 20]]],
];
const TODAY_BATCH = 'batch_1'; // Asha's: its class is held today whatever the weekday, for the tour
// When that class began, in India ("19:30"), if not at the batch's own time: for a tour run at an hour when the class of
// 7:00 can no longer be answered (scripts/capture_tour.py sets it). The class then has a time of its own, as when the
// teacher moves one from the app.
const TODAY_AT = process.env.SCA_DEMO_CLASS_AT || null;
const WAITING = { name: 'Neha Rao', asks: 'batch_2' };
const FEEDBACK = [
  ['Asha Kulkarni', 'I like seeing how I felt before and after each class.'],
  ['Rohan Desai', 'Join button is easy. I missed the link once because I opened WhatsApp first.'],
  ['Meera Iyer', 'Please add the Marathi names of the poses.'],
];
const IST_MS = 330 * MIN;
const CURRICULUM = JSON.parse(readFileSync(new URL('../content/curriculum.json', import.meta.url), 'utf8'));
// The teacher's feedback on an item: (student, by index in STUDENTS; item; days ago, or the evening of a class of
// Asha's; text).
const TEACHER_FEEDBACK = [
  [0, 'vajrasana', 'c5', 'Keep a cushion under the ankles, and come out at the first sign of knee pain.'],
  [0, 'bhujangasana', 4, 'Lift with the back, not the hands; elbows close.'],
  [0, 'vajrasana', 2, 'Much steadier this week. Two minutes is enough for now.'],
  [0, 'setu_bandhasana', 1, 'Lower the hips halfway this week and let the back settle.'],
  [1, 'trikonasana', 3, 'Hand on the shin is fine; keep the chest open.'],
  [2, 'vakrasana', 2, 'Twist from the belly, not the shoulders; less is more for now.'],
  [3, 'pavanamuktasana', 2, 'Hands under the thigh worked well; keep it gentle, one knee at a time.'],
];
// How an item goes for a student over the two weeks, as [first reaction, latest reaction] (1 still learning to 4 at
// ease):
// most improve, some are steady from the start, some are still an effort, and a few dip. Asha's and Kavita's are fixed,
// for the tour.
const SHAPES = [[2, 4], [2, 3], [3, 4], [2, 4], [3, 3], [4, 4], [3, 3], [2, 2], [1, 2], [3, 2]];
const KAVITA_SHAPES = {
  pavanamuktasana: [2, 4], setu_bandhasana: [1, 3], shalabhasana: [2, 3], tadasana: [3, 4], makarasana: [3, 4], vakrasana: [2, 3],
  sectional_breathing: [3, 4], bhujangasana: [2, 3], nadi_shodhana: [3, 4], bhramari: [3, 4], shavasana: [4, 4],
};
const ASHA_SHAPES = {
  vajrasana: [2, 4], bhujangasana: [2, 4], trikonasana: [2, 3], vrikshasana: [1, 3], tadasana: [3, 3], shavasana: [4, 4],
  sectional_breathing: [3, 4], vakrasana: [2, 2], padahastasana: [2, 2], setu_bandhasana: [3, 2], kapalabhati: [3, 2],
};
// What Asha wrote after some classes, by item and class: Vajrasana while she followed the Beginner sequence (the
// teacher's word on the cushion came after c5), Setu Bandhasana and Trikonasana in the Intermediate one.
const ASHA_NOTES = {
  'vajrasana:c6': 'Left knee pinched after a minute',
  'vajrasana:c5': 'Still the left knee; came out early',
  'vajrasana:c3': 'Cushion under the ankles helped',
  'trikonasana:c1': 'Hand reached the shin today',
  'setu_bandhasana:c1': 'Lower back tight; came down early',
  'padahastasana:c4': 'Hamstrings still pull; bent knees',
};
// The classes in which Asha felt strain or pain, each with her note above: the knee twice, early on, and the back once.
const ASHA_STRAIN = ['vajrasana:c6', 'vajrasana:c5', 'setu_bandhasana:c1'];
// Today's 7:00 class of Batch 1: the moods before and after of the two who have said how it went.
const TODAY_MOODS = { 'Meera Iyer': [3, 5], 'Priya Menon': [2, 4] };
// Health notes students shared with the teacher from their phones: (student by index, text).
const SHARED = [
  [3, 'Left knee aches after climbing stairs; the supported variations help.'],
  [1, 'Lower back is stiff on cold mornings, better after the first rounds.'],
];
// The pose the teacher added to the library, and the one whose drafts they confirmed.
const ADDED_POSE = { type: 'asana', name: 'Ashtanga Namaskara', english: 'Eight-limbed pose', sanskrit: 'अष्टांग नमस्कार',
  body_parts: ['Arms', 'Chest', 'Knees'], benefits: ['Demo text: prepares the arms for Bhujangasana'], cautions: ['Demo text: a folded mat under the knees'] };
const CONFIRMED_POSE = 'bhujangasana';
// Practice on one's own: (student by index, days ago, minutes, [item, seconds held, reaction, pain, note]).
const SOLO = [
  [0, 11, 15, [['vajrasana', 45, 2], ['tadasana', 60, 3], ['bhujangasana', 20, 2]]],
  [0, 9, 20, [['vajrasana', 60, 2], ['tadasana', 60, 3], ['bhujangasana', 25, 3]]],
  [0, 6, 18, [['vajrasana', 80, 3], ['bhujangasana', 30, 3], ['trikonasana', 30, 2]]],
  [0, 4, 25, [['vajrasana', 100, 3, 0, 'Cushion, no pain'], ['bhujangasana', 30, 3], ['trikonasana', 30, 3], ['vrikshasana', 40, 2],
    ['trataka', 180, 2, 0, 'Candle at arm\'s length; eyes watered']]], // trataka only ever on her own
  [0, 59, 10, [['nadi_shodhana', 180, 2], ['makarasana', 120, 3]]],
  [0, 50, 12, [['nadi_shodhana', 180, 2], ['makarasana', 120, 3]]],
  [0, 45, 15, [['nadi_shodhana', 240, 2], ['makarasana', 180, 3]]],
  [0, 36, 12, [['nadi_shodhana', 240, 3], ['shavasana', 300, 4]]],
  [0, 31, 15, [['nadi_shodhana', 240, 3], ['shavasana', 300, 4]]],
  [0, 27, 14, [['padahastasana', 20, 1, 1, 'Pulled behind the knees; stopped'], ['makarasana', 180, 4]]],
  [0, 23, 15, [['nadi_shodhana', 300, 3], ['shavasana', 300, 4]]],
  [0, 2, 22, [['vajrasana', 120, 4, 0, 'Two minutes, no pain'], ['bhujangasana', 40, 4], ['trikonasana', 40, 3], ['vrikshasana', 45, 3],
    ['trataka', 240, 3]]],
  [1, 8, 30, [['trikonasana', 40, 3], ['nadi_shodhana', 300, 4], ['dhyana', 600, 3]]],
  [1, 3, 25, [['trikonasana', 45, 3], ['nadi_shodhana', 300, 4], ['dhyana', 600, 4]]],
  [3, 5, 12, [['pavanamuktasana', 60, 3, 0, 'Left knee fine with hands under the thigh'], ['makarasana', 120, 4]]],
];

/** mulberry32: the same demo on every run. */
function random(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function main(file) {
  if (existsSync(file)) {
    console.error(file + ' exists; delete it first so the demo starts clean');
    process.exit(1);
  }
  const b = open(file, 'DEMO1994');
  const ok = (r) => {
    if (r.status !== 200) throw new Error(JSON.stringify(r));
    return r.body;
  };
  const signup = (name, phone, role, code, lang, asks) =>
    ok(b.call('POST', '/auth/signup', { body: { name, phone, password: PASSWORD, role, code, lang, preferred_batch: asks || null } }));

  const teacher = signup('Teacher (demo)', '9800000001', 'teacher', 'DEMO1994', 'en');
  const groupCode = ok(b.call('GET', '/teacher/home', { token: teacher.token })).settings.group_code;
  const studio = JSON.parse(b.evaluate('JSON.stringify(STUDIO)'));
  const meetCodes = ['abc-defg-hij', 'bcd-efgh-ijk', 'cde-fghi-jkl'];
  studio.batches.forEach((batch, i) => {
    ok(b.call('PUT', '/teacher/batches/' + batch.key, { token: teacher.token, body: { meet_link: 'https://meet.google.com/' + meetCodes[i % 3] } }));
  });
  const students = STUDENTS.map((name, i) => ({ name, ...signup(name, '98000000' + String(i + 2).padStart(2, '0'), 'student', groupCode,
    i % 3 ? 'en' : 'hi', name === WAITING.name ? WAITING.asks : null) }));
  INTAKES.forEach((answers, i) => {
    if (!answers) return;
    const [age, cm, kg, food, meals, pain, note, self] = answers;
    const ratings = self.split(' ').map((v, j) => ({ item: ASSESSMENT[j], reaction: Number(v[0]), pain: v.endsWith('!') ? 1 : 0 }));
    ok(b.call('PUT', '/me/intake', { token: students[i].token,
      body: { age, height_cm: cm, weight_kg: kg, food, meals, pain, pain_note: note, ratings } }));
  });
  const today = Math.floor((b.clock() + IST_MS) / DAY);
  const days = ['mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun'];
  const weekday = (ago) => days[(today - ago + 3) % 7]; // 1 Jan 1970 was a Thursday
  // The days ago of Asha's batch's classes before today, the latest first: 'c0', 'c1' and on.
  const ashaDays = studio.batches.find((batch) => batch.key === TODAY_BATCH).days;
  const ashaClasses = Array.from({ length: SPAN }, (_, i) => i + 1).filter((ago) => ashaDays.indexOf(weekday(ago)) >= 0);
  const daysAgo = (when) => (typeof when === 'string' ? ashaClasses[Number(when.slice(1))] : when);
  const ashaClass = (ago) => 'c' + ashaClasses.indexOf(ago);
  const evening = (when) => (today - daysAgo(when)) * DAY - IST_MS + 19 * 60 * MIN;
  PLACEMENTS.forEach(([who, ago, to, note], i) => {
    const s = students[who];
    addRow(b, 'batch_changes', { id: i + 1, student_id: s.user.id, from: s.batch, to, note, created_at: evening(ago) });
    s.batch = to;
    s.since = evening(ago);
  });
  PHOTOS.forEach((file, i) => {
    const jpeg = readFileSync(new URL('demo_photos/' + file + '.jpg', import.meta.url)).toString('base64');
    ok(b.call('PUT', '/me/photo', { token: students[i].token, body: { jpeg } }));
  });
  ok(b.call('POST', '/teacher/library', { token: teacher.token, body: ADDED_POSE }));
  ok(b.call('POST', '/teacher/library/' + CONFIRMED_POSE + '/confirm', { token: teacher.token }));
  const users = b.ss.getSheetByName('users');
  const header = users.rows()[0];
  students.filter((s) => s.batch).forEach((s) => {
    const row = users.rows().findIndex((r) => r[0] === s.user.id) + 1;
    users.getRange(row, header.indexOf('status') + 1).setValue("'approved");
    users.getRange(row, header.indexOf('batch') + 1).setValue("'" + s.batch);
    users.getRange(row, header.indexOf('batch_since') + 1).setValue(new Date(s.since));
  });
  DEACTIVATED.forEach((ago, who) => {
    const row = users.rows().findIndex((r) => r[0] === students[who].user.id) + 1;
    users.getRange(row, header.indexOf('status') + 1).setValue("'rejected");
    users.getRange(row, header.indexOf('status_since') + 1).setValue(new Date(evening(ago)));
  });
  TAGS.forEach(([who, steps]) => {
    const [tag, ago] = steps[steps.length - 1];
    const row = users.rows().findIndex((r) => r[0] === students[who].user.id) + 1;
    users.getRange(row, header.indexOf('tag') + 1).setValue("'" + tag);
    users.getRange(row, header.indexOf('tag_since') + 1).setValue(new Date(evening(ago)));
  });
  /** The batch a student was in `ago` days ago, at class time; none once deactivated. */
  const batchOn = (s, ago) => (ago <= DEACTIVATED.get(students.indexOf(s)) ? undefined
    : PLACEMENTS.filter(([who, when]) => students[who] === s && when > ago).map(([, , to]) => to).pop());
  /** The sequence a student followed `ago` days ago: their tag's then; with no tag, the first. */
  const sequenceOn = (s, ago) => {
    const steps = (TAGS.find(([who]) => students[who] === s) || [0, []])[1];
    return steps.filter(([, when]) => daysAgo(when) > ago).map(([tag]) => tag).pop() || CURRICULUM.curricula[0].key;
  };

  // The last SPAN days of each batch's classes; most students joining most of their batch's classes and saying after
  // class how most items of their own sequence went (their tag's then), each item along its own shape. Asha and Kavita
  // join every class. Then today's class of Batch 1 (at 7:00, or at SCA_DEMO_CLASS_AT), which Meera and Priya joined
  // and said how it went; Asha joins it and says how it went in the tour (scripts/capture_tour.py), which must run
  // after that class and within 12 hours of it. The moods differ from class to class, as days do.
  const plans = {};
  CURRICULUM.curricula.forEach((c) => {
    plans[c.key] = c.items.map((i) => i.item);
  });
  const names = {};
  CURRICULUM.library.forEach((i) => {
    names[i.key] = i.name;
  });
  const rng = random(7);
  const pick = (list) => list[Math.floor(rng() * list.length)];
  let id = b.ss.getSheetByName('class_sessions').rows().slice(1).reduce((top, r) => Math.max(top, Number(r[0]) || 0), 0) + 1;
  let entry = 1;
  const asha = students[0];
  const kavita = students[3];
  const shapes = {};
  // Asha's Surya Namaskar since she moved up to Intermediate: at ease twice, then steady in her latest class before
  // today. In the tour it takes effort, with a strain in the wrists.
  const fixed = (s, item, ago) => (s === asha && item === 'surya_namaskar' ? (ago === ashaClasses[0] ? 3 : 4) : null);
  const shape = (s, item) => {
    const key = s.user.id + ':' + item;
    if (!shapes[key]) shapes[key] = (s === asha && ASHA_SHAPES[item]) || (s === kavita && KAVITA_SHAPES[item]) || pick(SHAPES);
    return shapes[key];
  };
  for (let ago = SPAN; ago >= 0; ago--) studio.batches.forEach((batch) => {
    const day = today - ago;
    const now = ago === 0; // today: Asha's batch's class only, whatever the weekday
    if (now ? batch.key !== TODAY_BATCH : batch.days.indexOf(weekday(ago)) < 0) return;
    const [hour, minute] = (now && TODAY_AT ? TODAY_AT : batch.time).split(':').map(Number);
    const start = day * DAY - IST_MS + (hour * 60 + minute) * MIN;
    const name = batch.name.en;
    const week = (day - ((day + 3) % 7)) * DAY - IST_MS;
    // Today's class is in the Sheet already when the batch meets today (setup() makes the week's classes), and is
    // moved if it has a time of its own; the days before are added here.
    const sessions = b.ss.getSheetByName('class_sessions');
    const head = sessions.rows()[0];
    const startCol = head.indexOf('starts_at');
    const at = sessions.rows().findIndex((r, i) => i > 0 && r[head.indexOf('batch')] === batch.key && r[startCol] instanceof Date &&
      Math.floor((r[startCol].getTime() + IST_MS) / DAY) === day);
    const ownTime = now && TODAY_AT ? { time_set_by: 'teacher' } : {};
    const sid = at > 0 ? sessions.rows()[at][head.indexOf('id')] : id++;
    if (at < 0) {
      addRow(b, 'class_sessions', { id: sid, batch: batch.key, starts_at: start, duration_min: batch.duration_min, updated_at: start, ...ownTime });
    } else if (sessions.rows()[at][startCol].getTime() !== start) {
      sessions.getRange(at + 1, startCol + 1).setValue(new Date(start));
      sessions.getRange(at + 1, head.indexOf('time_set_by') + 1).setValue("'teacher");
    }
    const base = pick([2, 3, 3, 4]); // how the day's class began for most
    students.filter((s) => batchOn(s, ago) === batch.key).forEach((s) => {
      if (now && s === asha) return; // she joins it in the tour
      if (!now && s !== asha && s !== kavita && rng() < 0.3) return;
      const moods = now && TODAY_MOODS[s.name];
      const before = moods ? moods[0] : Math.min(5, Math.max(1, base + pick([-1, 0, 0, 1])));
      const row = { user_id: s.user.id, session_id: sid, class: name, class_date: day * DAY - IST_MS };
      addRow(b, 'checkins', { ...row, phase: 'before', mood: before, created_at: start - 3 * MIN });
      if (!now && s !== asha && s !== kavita && rng() >= 0.8) return;
      const after = moods ? moods[1] : Math.min(5, before + pick([0, 1, 1, 2]));
      addRow(b, 'checkins', { ...row, phase: 'after', mood: after, created_at: start + 60 * MIN });
      plans[sequenceOn(s, ago)].forEach((item) => {
        const note = s === asha ? ASHA_NOTES[item + ':' + ashaClass(ago)] : undefined;
        // Not every item gets an answer; one with a note or of the tour's story does.
        if (!note && fixed(s, item, ago) === null && rng() < (s === asha || s === kavita ? 0.1 : 0.25)) return;
        const [first, latest] = shape(s, item);
        const reaction = Math.round(first + ((latest - first) * (SPAN - ago)) / (SPAN - 1) + (rng() - 0.5) * 0.6);
        const dipping = latest < first && ago <= 4;
        const pain = s === asha ? ASHA_STRAIN.includes(item + ':' + ashaClass(ago))
          : s === kavita ? ['pavanamuktasana', 'setu_bandhasana'].includes(item) && ago >= 8 : (dipping && rng() < 0.4) || rng() < 0.01;
        const said = fixed(s, item, ago) || Math.min(4, Math.max(1, reaction));
        addRow(b, 'practice', { id: entry++, user_id: s.user.id, session_id: sid, item, reaction: said,
          pain: pain ? 1 : 0, note, created_at: start + 60 * MIN, item_name: names[item], week: new Date(week) });
      });
    });
  });
  const morning = studio.batches.find((batch) => batch.key === TODAY_BATCH);
  const mood = random(11);
  const theirs = random(13); // the moods of those deactivated since
  let nth = 0;
  for (let ago = SPAN + 1; ago <= EARLIER; ago++) {
    if (ashaDays.indexOf(weekday(ago)) < 0) continue;
    const day = today - ago;
    const [hour, minute] = morning.time.split(':').map(Number);
    const start = day * DAY - IST_MS + (hour * 60 + minute) * MIN;
    addRow(b, 'class_sessions', { id, batch: morning.key, starts_at: start, duration_min: morning.duration_min, updated_at: start });
    const came = (s, next) => {
      const row = { user_id: s.user.id, session_id: id, class: morning.name.en, class_date: day * DAY - IST_MS };
      const before = 2 + Math.floor(next() * 3);
      addRow(b, 'checkins', { ...row, phase: 'before', mood: before, created_at: start - 3 * MIN });
      addRow(b, 'checkins', { ...row, phase: 'after', mood: Math.min(5, before + Math.floor(next() * 3)), created_at: start + 60 * MIN });
    };
    [asha, students[1]].filter((s) => s !== asha || !ASHA_MISSED.includes(nth)).forEach((s) => came(s, mood));
    [...DEACTIVATED.keys()].map((i) => students[i]).filter((s) => batchOn(s, ago) === morning.key).forEach((s) => came(s, theirs));
    if (nth === ASHA_HAMSTRINGS) {
      addRow(b, 'practice', { id: entry++, user_id: asha.user.id, session_id: id, item: 'padahastasana', reaction: 1, pain: 1,
        note: 'Hamstrings, both sides', created_at: start + 60 * MIN, item_name: names.padahastasana, week: new Date((day - ((day + 3) % 7)) * DAY - IST_MS) });
    }
    id++;
    nth++;
  }
  SOLO.forEach(([who, ago, minutes, items], i) => {
    const day = today - ago;
    const started = evening(ago); // 7 in the evening
    const ended = started + minutes * MIN;
    addRow(b, 'solo_sessions', { id: i + 1, user_id: students[who].user.id, started_at: started, ended_at: ended });
    items.forEach(([item, hold, reaction, pain, note]) => {
      addRow(b, 'practice', { id: entry++, user_id: students[who].user.id, solo_id: i + 1, item, hold_s: hold, reaction, pain: pain || 0,
        note, created_at: ended, item_name: names[item], week: new Date((day - ((day + 3) % 7)) * DAY - IST_MS) });
    });
  });
  TEACHER_FEEDBACK.forEach(([who, item, ago, text], i) => {
    addRow(b, 'asana_feedback', { id: i + 1, student_id: students[who].user.id, item, text,
      created_at: typeof ago === 'string' ? evening(ago) : b.clock() - ago * DAY });
  });
  for (const [who, text] of SHARED) ok(b.call('POST', '/me/shared', { token: students[who].token, body: { text } }));
  for (const [name, text] of FEEDBACK) {
    ok(b.call('POST', '/feedback', { token: students.find((s) => s.name === name).token, body: { screen: 'me', text } }));
  }
  b.context.onEdit({});
  b.save();
  console.log('demo data written to ' + file);
}

main(process.argv[2] || 'data/demo.json');
