// ---------- Update: a Sheet set up before v1.1 moves to the batches of v1.1 ----------
// Until v1.1 a batch was a level (Beginner, Intermediate, Advanced, Pain management) and its classes followed its
// curriculum. From v1.1 a batch is a time of the week that students of every level share, and a student's level is the
// tag the teacher gives them. The code of v1.1 runs on an old Sheet as it is; updateTo11() moves the Sheet over, once,
// at a quiet hour:
//   - each student of one of the four level batches (LEVEL_BATCHES_), closed by the owner already or not, takes its
//     curriculum as their tag, leaves the batch (logged in batch_changes, so the classes they had so far stay theirs)
//     and waits for the teacher to place them in a new batch, from the app. They stay approved and signed in, with
//     their practice;
//   - the level batches are closed: their days are emptied, so they have no more classes and take no students, and
//     their rows stay, for the names and sequences of their past classes and for their Meet links. Any other batch, one
//     the owner has added say, stays as it is, with its students;
//   - the batches of content/studio.json it does not have yet are added.
// The closed batches' classes still to come are removed as the app is next opened (ensureWeek_), but one that starts
// within the hour or that someone has checked in to. Running it again changes nothing.

const UPDATE_NOTE_ = 'v1.1: classes moved to batches by day and time';
const LEVEL_BATCHES_ = ['beginner', 'intermediate', 'advanced', 'pain_management']; // v1.0's batches, by key

/** What the update would do to the Sheet as it is: the level batches to close, the batches of content/studio.json to
 * add, and the students in a level batch, open or not. All empty once it has run, and on a Sheet set up with v1.1. */
function updatePlan_(db) {
  const rows = db.t('batches').rows.filter((r) => r.key);
  const closing = rows.filter((r) => LEVEL_BATCHES_.indexOf(r.key) >= 0 && batchDays_(r.days).length > 0);
  const adding = STUDIO.batches.filter((b) => !rows.some((r) => r.key === b.key));
  const students = db.t('users').rows.filter((u) => u.role === 'student' && LEVEL_BATCHES_.indexOf(u.batch) >= 0);
  return { closing: closing, adding: adding, students: students, nothing: !closing.length && !adding.length && !students.length };
}

/** Under the lock: the update. The columns v1.1 adds come first, with their formats. Each student's leaving is logged
 * before their row changes, so a run cut short can simply be run again. What it did: whether there was `nothing` to do,
 * the names of the batches closed and added, how many students left a level batch (`students`; one the teacher had
 * removed stays removed), how many took it as their tag (one the teacher had tagged already keeps that tag), and how
 * many students in all now wait to be placed, new ones too, as the teacher's Today tab counts them. */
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
    const rows = db.t('batches').rows;
    plan.students.forEach((u) => {
      const batch = rows.filter((r) => r.key === u.batch)[0];
      const level = [batch && batch.curriculum, u.batch].filter((key) => sequences.indexOf(key) >= 0)[0];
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
    return { nothing: plan.nothing, closed: plan.closing.map((r) => r.name || r.key), added: plan.adding.map((b) => b.name.en),
      students: plan.students.length, waiting: users.rows.filter(toPlace_).length, tagged: tagged };
  });
}

/** "A, B and C". */
function andList_(names) {
  return names.length > 1 ? names.slice(0, -1).join(', ') + ' and ' + names[names.length - 1] : names.join('');
}

function updateText_(done) {
  if (done.nothing) return 'Nothing to do: this Sheet already has the batches of v1.1.';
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
  if (plan.nothing) {
    ui.alert(title, updateText_(plan), ui.ButtonSet.OK);
    return;
  }
  const text = (plan.closing.length ? 'This closes ' + andList_(plan.closing.map((r) => r.name || r.key)) + ', which v1.1 does not have' : 'No batch is closed') +
    (plan.adding.length ? ', and adds ' + andList_(plan.adding.map((b) => b.name.en)) : '') + '.\n\n' +
    (plan.students.length ? count_(plan.students.length, 'student is', 'students are') + ' in the batches of v1.0. Each keeps their level ' +
      'as a tag, stays signed in with all their practice, and waits for the teacher to place them in a new batch from the app; until ' +
      'then, they see no classes.\n\n' : '') +
    'A closed batch keeps its row, with its days emptied, for the names of its past classes and its Meet link. Its classes still to ' +
    'come are removed, but one that starts within the hour or that someone has checked in to: do this at a quiet hour.\n\n' +
    'This is not undone from here. Go on?';
  if (ui.alert(title, text, ui.ButtonSet.YES_NO) !== ui.Button.YES) return;
  ui.alert(title, updateText_(updateTo11_(db)), ui.ButtonSet.OK);
}
