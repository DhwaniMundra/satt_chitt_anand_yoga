// ---------- Numbers: the class in numbers, written by the owner from the Sheet's menu ----------
// The menu's "The class in numbers" writes the Numbers tab afresh: one row for each week, from the first with a class
// or a practice in it to this one, and a total. The tab holds counts only: no name, id, phone number, note or health
// answer. Each column's definition stands under its heading, so a number quoted from it can be quoted with what it
// counts. The other tabs are only read, without the lock, so no student waits for it.

const NUMBERS_TAB_ = 'Numbers';
const REPLY_WITHIN_MS_ = 7 * DAY_MS_;
const NUMBERS_ABOUT_ = 'Counts only. Left out: the teacher, anyone whose name starts with TEST, and anyone no longer in the users tab. ' +
  'A week runs from Monday to Sunday in India, and what was said about a class or a practice counts in the week it was held. ' +
  'The total may be quoted, a single week not: when one student came in it, its numbers are that student\'s.';
// The columns after the week's Monday: [what numbers_ counts, the heading, the definition under it].
const NUMBERS_ = [
  ['classes', 'Classes', 'Classes at least one student came to: checked in, before it or after, or said how it went.'],
  ['students', 'Students', 'Different students who came to a class or practised on their own. The total counts each student once, so it is not ' +
    'the sum of the weeks.'],
  ['attendances', 'Attendances', 'Students at each class, added up: five students at one class are 5.'],
  ['answers', 'After-class answers', 'Times a student said after a class how it went: their mood, one item or more, or both.'],
  ['items', 'Items answered', 'Times a student said something of an item (a reaction, strain or pain, or a note), after a class or a practice ' +
    'on their own. An item only timed is not counted.'],
  ['strain', 'Strain or pain', 'Of the items answered, those marked "felt strain or pain".'],
  ['replies', 'Strain or pain answered by the teacher', 'Of those, the ones after which the teacher wrote to that student on that item in ' +
    'the app within 7 days. What the teacher said in class or elsewhere is not known here.'],
  ['alone', 'Practices on their own', 'Practices a student did on their own and saved in the app.'],
  ['moves', 'Moves between batches', 'Times the teacher moved a student from one batch to another. A first placement is not a move.'],
];

/** The counts of NUMBERS_ as the Sheet is at `now`: {weeks: [{monday, counts}], total: counts}, `counts` by column.
 * Each column counts different things (a class, a student, a student at a class, a row of a tab), so each is kept as
 * the set of those seen, by week and in all. */
function numbers_(db, now) {
  const students = {};
  db.t('users').rows.forEach((u) => {
    if (u.role === 'student' && !isTestName_(u.name)) students[u.id] = true;
  });
  const theirs = (tab, col) => db.t(tab).rows.filter((r) => students[r[col]] === true);
  const byWeek = {};
  const inAll = {};
  const count = (column, at, what) => {
    const monday = mondayOf_(at);
    [byWeek[monday] || (byWeek[monday] = {}), inAll].forEach((seen) => (seen[column] || (seen[column] = new Set())).add(what));
  };

  const heldAt = {}; // a class's start, once it has started
  db.t('class_sessions').rows.forEach((s) => {
    if (s.starts_at !== null && s.starts_at <= now) heldAt[s.id] = s.starts_at;
  });
  const who = (r) => r.user_id + ' at ' + r.session_id;
  theirs('checkins', 'user_id').filter((c) => heldAt[c.session_id]).forEach((c) => {
    const at = heldAt[c.session_id];
    if (c.phase === 'before') {
      count('classes', at, c.session_id);
      count('students', at, c.user_id);
      count('attendances', at, who(c));
    } else {
      count('answers', at, who(c));
    }
  });
  const aloneAt = {};
  theirs('solo_sessions', 'user_id').filter((s) => s.started_at !== null).forEach((s) => {
    aloneAt[s.id] = s.started_at;
    count('students', s.started_at, s.user_id);
    count('alone', s.started_at, s._row);
  });
  const written = {}; // when the teacher wrote to a student on an item
  theirs('asana_feedback', 'student_id').forEach((f) => {
    const key = f.student_id + ' on ' + f.item;
    (written[key] || (written[key] = [])).push(f.created_at);
  });
  theirs('practice', 'user_id').forEach((p) => {
    const at = p.solo_id !== null ? aloneAt[p.solo_id] : heldAt[p.session_id];
    if (!at || (p.reaction === null && p.pain !== 1 && p.note === null)) return;
    if (p.solo_id === null) count('answers', at, who(p));
    count('items', at, p._row);
    if (p.pain !== 1) return;
    count('strain', at, p._row);
    const replied = (written[p.user_id + ' on ' + p.item] || []).some((t) => t > p.created_at && t - p.created_at <= REPLY_WITHIN_MS_);
    if (replied) count('replies', at, p._row);
  });
  theirs('batch_changes', 'student_id').filter((c) => c.from && c.to && c.from !== c.to && c.created_at !== null)
    .forEach((c) => count('moves', c.created_at, c._row));

  const counts = (seen) => {
    const out = {};
    NUMBERS_.forEach(([column]) => {
      out[column] = seen[column] ? seen[column].size : 0;
    });
    return out;
  };
  const weeks = [];
  const mondays = Object.keys(byWeek).map(Number);
  if (mondays.length) {
    for (let monday = Math.min.apply(null, mondays); monday <= mondayOf_(now); monday += 7 * DAY_MS_) {
      weeks.push({ monday: monday, counts: counts(byWeek[monday] || {}) });
    }
  }
  return { weeks: weeks, total: counts(inAll) };
}

/** Writes the Numbers tab, over what it held: when it was counted and what is left out, the headings, their
 * definitions, a row per week and the total. The tab. */
function writeNumbers_(db) {
  const now = Date.now();
  const found = numbers_(db, now);
  const ss = db.ss();
  const sheet = ss.getSheetByName(NUMBERS_TAB_) || ss.insertSheet(NUMBERS_TAB_);
  sheet.clear();
  const row = (first, counts) => [first].concat(NUMBERS_.map(([column]) => counts[column]));
  const lines = [['Week'].concat(NUMBERS_.map(([, heading]) => heading)), ['The Monday it begins on.'].concat(NUMBERS_.map(([, , definition]) => definition))]
    .concat(found.weeks.map((w) => row(new Date(w.monday), w.counts)), [row('Total', found.total)]);
  const width = lines[0].length;
  const last = lines.length + 2;
  if (last > sheet.getMaxRows()) sheet.insertRowsAfter(sheet.getMaxRows(), last - sheet.getMaxRows());
  sheet.getRange('A1').setValue('The class in numbers, counted on ' + istDate_(now) + ' at ' + istClock_(now) + ', India time').setFontWeight('bold');
  sheet.getRange('A2').setValue(NUMBERS_ABOUT_);
  sheet.getRange(3, 1, lines.length, width).setValues(lines);
  sheet.getRange(3, 1, 1, width).setFontWeight('bold').setWrap(true);
  sheet.getRange(4, 1, 1, width).setWrap(true).setVerticalAlignment('top');
  if (found.weeks.length) sheet.getRange(5, 1, found.weeks.length, 1).setNumberFormat(DATE_FORMAT_);
  sheet.getRange(last, 1, 1, width).setFontWeight('bold');
  sheet.setColumnWidths(1, width, 150);
  sheet.setFrozenRows(4);
  warnOnEdit_(sheet);
  return sheet;
}

/** Empties the Numbers tab, if there is one. */
function clearNumbers_(db) {
  const sheet = db.ss().getSheetByName(NUMBERS_TAB_);
  if (sheet) sheet.clear();
}

/** The menu's "The class in numbers": writes the Numbers tab and shows it. */
function classInNumbers() {
  const sheet = writeNumbers_(new Db_());
  SpreadsheetApp.getActiveSpreadsheet().setActiveSheet(sheet);
}
