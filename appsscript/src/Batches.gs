// ---------- Batches: the teacher makes, changes and deletes them ----------
// A batch is a row of the batches tab (batches_ reads it). The classes to come follow it at the next visit to the app
// (ensureWeek_), so nothing here touches the classes: one that someone has checked in to, or that starts within the hour,
// stays as it is.

/** A batch for the teacher: as everyone sees it (batchJson_), with its everyday link and how many active students it has. */
function teacherBatch_(ctx, key, lang) {
  const batch = batches_(ctx)[key];
  return Object.assign(batchJson_(batch, key, lang), { meet_link: batch.meet_link,
    students: ctx.db.t('users').rows.filter((u) => isActive_(u) && u.batch === key).length });
}

/** The cells of the batches tab `body` gives a value: the one name typed is the name in every language, and an empty link
 * is none. */
function batchCells_(body) {
  const cells = {};
  if (body.name !== null) {
    const name = typedName_(body.name);
    Object.assign(cells, { name: name, name_hi: name, name_mr: name });
  }
  if (body.days !== null) cells.days = DAYS_.filter((day) => body.days.indexOf(day) >= 0).join(', ');
  if (body.time !== null) cells.time = clockOf_(clockMinutes_(body.time));
  if (body.duration_min !== null) cells.duration_min = body.duration_min;
  if (body.meet_link !== undefined) cells.meet_link = (body.meet_link || '').trim() ? cleanMeetLink_(body.meet_link) : null;
  return cells;
}

/** A name the teacher typed, without the spaces around it; 422 empty_name when that leaves nothing. */
function typedName_(text) {
  const name = text.trim();
  if (!name) throw new HttpError_(422, 'empty_name');
  return name;
}

/** A new batch, open from now. Its key is the next "batch_<n>", closed batches counted. */
function createBatch_(ctx) {
  teacher_(ctx);
  const { query, body } = ctx.check({ query: QUERY_LANG_, body: BODY_.batch });
  const table = ctx.db.t('batches');
  const cells = batchCells_(body);
  const last = table.rows.reduce((top, r) => Math.max(top, Number((/^batch_(\d+)$/.exec(r.key) || [])[1] || 0)), 0);
  const row = sameRow_(table.rows, cells) || table.insert([Object.assign({ key: 'batch_' + (last + 1) }, cells)])[0];
  return { batch: teacherBatch_(ctx, row.key, query.lang) };
}

/** Changes a batch: what is left out stays. Only the link of a closed batch can be changed, for a class of it still to be
 * held. */
function updateBatch_(ctx) {
  teacher_(ctx);
  const { path, query, body } = ctx.check({ path: PATH_KEY_, query: QUERY_LANG_, body: BODY_.batchChanges });
  const row = batchRowOf_(ctx, path.key);
  const batch = batches_(ctx)[path.key];
  // A name sent back as the form showed it, in one language, leaves the names in the others.
  if (body.name !== null && [row.name, row.name_hi, row.name_mr].indexOf(body.name.trim()) >= 0) body.name = null;
  const cells = batchCells_(body);
  if (!batch.open && Object.keys(cells).some((col) => col !== 'meet_link')) throw new HttpError_(404, 'no_batch');
  // The words setup() wrote name the time of day ("Early morning in India"), so they do not outlive it.
  const moved = cells.time !== undefined && startMinutes_(cells.time) !== batch.start_min;
  if (moved && STUDIO.batches.some((b) => b.about.en === row.about)) Object.assign(cells, { about: '', about_hi: '', about_mr: '' });
  ctx.db.t('batches').update(row, cells);
  ctx.db.changedCache = true; // the week is made again, also for a time changed and changed back within ten minutes
  return { ok: true, meet_link: row.meet_link, batch: teacherBatch_(ctx, path.key, query.lang) };
}

/** Deletes a batch, in one step: each active student goes to the open batch `moves` gives them, logged as any move is, and
 * the batch is closed: its days are emptied and its row stays, for the names of its past classes. Anyone else in it (a
 * deactivated student) leaves it, logged with no batch to go to, so the classes they had stay theirs; and whoever had asked
 * for it has no batch asked for. Refused while an active student has nowhere to go (batch_has_students: one placed in it
 * since the teacher opened the page, say) and for the last open batch (last_batch). Deleting it again changes nothing.
 * The log is written first and the batch closed last, so a deletion Google cut short is finished by sending it again. */
function deleteBatch_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_KEY_, body: BODY_.batchMoves });
  const row = batchRowOf_(ctx, path.key);
  const batches = batches_(ctx);
  if (!batches[path.key].open) return { ok: true };
  if (openBatches_(batches).length === 1) throw new HttpError_(409, 'last_batch');
  const to = {};
  body.moves.forEach((m) => {
    if (m.to === path.key) throw new HttpError_(400, 'no_batch');
    openBatch_(ctx, m.to);
    to[m.student_id] = m.to;
  });
  const users = ctx.db.t('users');
  const students = users.rows.filter((u) => u.role === 'student' && u.batch === path.key);
  if (students.some((u) => isActive_(u) && !to[u.id])) throw new HttpError_(409, 'batch_has_students');
  const next = (u) => (isActive_(u) ? to[u.id] : null);
  const log = ctx.db.t('batch_changes');
  let id = log.nextId();
  const left = students.map((u) => ({ id: id++, student_id: u.id, from: path.key, to: next(u) || '', note: null, created_at: ctx.now }));
  const moves = students.map((u) => [users, u, { batch: next(u), batch_since: next(u) ? ctx.now : null, preferred_batch: null }]);
  const asked = users.rows.filter((u) => u.preferred_batch === path.key && students.indexOf(u) < 0).map((u) => [users, u, { preferred_batch: null }]);
  writeAll_([[log, null, left]].concat(moves, asked, [[ctx.db.t('batches'), row, { days: '' }]]));
  return { ok: true };
}

/** The row of the batches tab with this key, or 404 no_batch. */
function batchRowOf_(ctx, key) {
  const row = ctx.db.t('batches').rows.filter((r) => r.key === key)[0];
  if (!row) throw new HttpError_(404, 'no_batch');
  return row;
}
