// ---------- Update: a Sheet set up before v1.1 moves to the batches of v1.1 ----------
// Until v1.1 a batch was a level (Beginner, Intermediate, Advanced, Pain management) and its classes followed its
// curriculum. From v1.1 a batch is a time of the week that students of every level share, and a student's level is the
// tag the teacher gives them. The code of v1.1 runs on an old Sheet as it is; updateTo11() moves the Sheet over, once,
// at a quiet hour:
//   - each student of a batch that content/studio.json no longer has takes that batch's curriculum as their tag,
//     leaves the batch (logged in batch_changes, so the classes they had so far stay theirs) and waits for the teacher
//     to place them in a new batch, from the app. They stay approved and signed in, with their practice;
//   - that batch is closed: its days are emptied, so it has no more classes and takes no students, and its row stays,
//     for the names and sequences of its past classes and for its Meet link;
//   - the batches of content/studio.json it does not have yet are added.
// The closed batches' classes still to come are removed as the app is next opened (ensureWeek_), but one that starts
// within the hour or that someone has checked in to. Running it again changes nothing.

const UPDATE_NOTE_ = 'v1.1: classes moved to batches by day and time';

/** What the update would do to the Sheet as it is: the batch rows to close, the batches of content/studio.json to add,
 * and the students in the batches to close. All empty once it has run, and on a Sheet set up with v1.1. */
function updatePlan_(db) {
  const rows = db.t('batches').rows.filter((r) => r.key);
  const wanted = STUDIO.batches.map((b) => b.key);
  const closing = rows.filter((r) => wanted.indexOf(r.key) < 0 && batchDays_(r.days).length > 0);
  const adding = STUDIO.batches.filter((b) => !rows.some((r) => r.key === b.key));
  const students = db.t('users').rows.filter((u) => u.role === 'student' && u.batch && closing.some((r) => r.key === u.batch));
  return { closing: closing, adding: adding, students: students };
}

/** Under the lock: the update. The columns v1.1 adds come first, with their formats. Each student's leaving is logged
 * before their row changes, so a run cut short can simply be run again. What it did: the names of the batches closed
 * and added, how many students left them (`students`), how many of those now wait to be placed (the approved ones:
 * one the teacher had removed stays removed) and how many took their batch as their tag (one the teacher had tagged
 * already keeps that tag). */
function updateTo11_(db) {
  return menuLock_(db, () => {
    const ss = db.ss();
    DATA_TABS_.concat(OWNER_TABS_).forEach((name) => ensureTab_(ss, name));
    SpreadsheetApp.flush();
    db.dropAll();
    const plan = updatePlan_(db);
    const now = Date.now();
    const sequences = db.t('curricula').rows.filter((r) => r.key).map((r) => r.key);
    const log = db.t('batch_changes');
    let id = log.nextId();
    log.insert(plan.students.map((u) => ({ id: id++, student_id: u.id, from: u.batch, to: '', note: UPDATE_NOTE_, created_at: now })));
    const users = db.t('users');
    let tagged = 0;
    plan.students.forEach((u) => {
      const batch = plan.closing.filter((r) => r.key === u.batch)[0];
      const level = [batch.curriculum, batch.key].filter((key) => sequences.indexOf(key) >= 0)[0];
      const changes = { batch: null, batch_since: null };
      if (!u.tag && level) {
        changes.tag = level;
        changes.tag_since = u.batch_since || now; // their level since they were placed in its batch
        tagged++;
      }
      users.update(u, changes);
    });
    const batches = db.t('batches');
    plan.closing.forEach((r) => batches.update(r, { days: '' }));
    batches.insert(plan.adding.map(batchRow_));
    SpreadsheetApp.flush();
    plainTextTimes_(ss);
    return { closed: plan.closing.map((r) => r.name || r.key), added: plan.adding.map((b) => b.name.en), students: plan.students.length,
      waiting: plan.students.filter(toPlace_).length, tagged: tagged };
  });
}

/** "A, B and C". */
function andList_(names) {
  return names.length > 1 ? names.slice(0, -1).join(', ') + ' and ' + names[names.length - 1] : names.join('');
}

function updateText_(done) {
  if (!done.closed.length && !done.added.length) return 'Nothing to do: this Sheet already has the batches of v1.1.';
  return 'Done.' + (done.closed.length ? ' Closed: ' + andList_(done.closed) + '.' : '') +
    (done.added.length ? ' Added: ' + andList_(done.added) + '.' : '') + ' ' +
    count_(done.waiting, 'student waits', 'students wait') + ' to be placed in a batch' +
    (done.tagged ? '; ' + count_(done.tagged, 'student', 'students') + ' took their old batch as their tag' : '') + '. Next, in the app, the teacher saves each ' +
    'new batch\'s Meet link (Today, under "Class links and group") and places each student in their batch (Students).';
}

/** Run from the script editor, as setup() is: moves this Sheet to the v1.1 batches, and says what it did. */
function updateTo11() {
  const message = updateText_(updateTo11_(new Db_()));
  Logger.log(message);
  return message;
}

/** The menu's "Move to the v1.1 batches…": says first what it will do, and asks. */
function moveToNewBatches() {
  const ui = SpreadsheetApp.getUi();
  const title = 'Move to the v1.1 batches';
  const db = new Db_();
  const plan = updatePlan_(db);
  if (!plan.closing.length && !plan.adding.length) {
    ui.alert(title, updateText_({ closed: [], added: [] }), ui.ButtonSet.OK);
    return;
  }
  const text = (plan.closing.length ? 'This closes ' + andList_(plan.closing.map((r) => r.name || r.key)) + ', which v1.1 no longer has' : 'No batch is closed') +
    (plan.adding.length ? ', and adds ' + andList_(plan.adding.map((b) => b.name.en)) : '') + '.\n\n' +
    (plan.students.length ? count_(plan.students.length, 'student is', 'students are') + ' in the batches to close. Each keeps their level ' +
      'as a tag, stays signed in with all their practice, and waits for the teacher to place them in a new batch from the app; until ' +
      'then, they see no classes.\n\n' : '') +
    'A closed batch keeps its row, with its days emptied, for the names of its past classes and its Meet link. Its classes still to ' +
    'come are removed, but one that starts within the hour or that someone has checked in to: do this at a quiet hour.\n\n' +
    'This is not undone from here. Go on?';
  if (ui.alert(title, text, ui.ButtonSet.YES_NO) !== ui.Button.YES) return;
  ui.alert(title, updateText_(updateTo11_(db)), ui.ButtonSet.OK);
}
