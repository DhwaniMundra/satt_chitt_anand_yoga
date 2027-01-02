// ---------- Routes: one function per route ----------
// Each checks who is asking first, then the inputs, then the rules: a signed-out request is a 401 whatever its inputs,
// and a bad input is a 422 before any rule is applied. Routes marked LOCK_ in routes_() run entirely under the script
// lock; the others take it only around their writes, so a slow password hash never holds up everyone else, and read
// the tabs they write for the first time under it wherever they can (Context_.lock says why).

// ---------- public ----------

/** ok, with two fields no other answer has, so the app can tell the health check from a call's own answer: what the
 * redirect's one-time target gives when it is fetched a second time. */
function health_() {
  return { ok: true, assistant: 'off', model: null };
}

function studio_(ctx) {
  const { query } = ctx.check({ query: QUERY_LANG_ });
  return studioJson_(ctx, query.lang);
}

/** One teacher, with the teacher code, which then works no more; students with the group code, which the teacher
 * gives with the invite, and who then wait for the teacher to place them in a batch: the one they asked for
 * (`preferred_batch`, an open batch, else 400 no_batch; an app that does not ask names none) or another. The code is
 * checked first, under its brake on guessing, then the slow password hash is done; the users tab is read only under the
 * lock after it, so a sign-up another request has just written cannot be missed, and a number already taken costs one
 * hash. One number, one account: the users tab says so, and the numbers kept in the script properties (phoneHeld_) say it again. */
function signup_(ctx) {
  const { body } = ctx.check({ body: BODY_.signup });
  const phone = normalizePhone_(body.phone);
  // A code copied from a message may bring spaces, stars or a full stop with it.
  const code = body.code.replace(/^[^A-Za-z0-9]+|[^A-Za-z0-9]+$/g, '').toUpperCase();
  const teacher = body.role === 'teacher';
  const key = teacher ? 'login:teacher-code' : 'group-code:' + phone;
  ctx.lock(() => {
    if (attemptsBlocked_(key)) throw new HttpError_(429, 'too_many_attempts');
    if (!codeMatches_(ctx, code, teacher ? 'teacher_code' : 'group_code')) {
      attemptsFail_(key);
      throw new HttpError_(400, teacher ? 'bad_teacher_code' : 'bad_group_code');
    }
  }, true);
  const preferred = teacher ? null : (body.preferred_batch || '').trim() || null;
  if (preferred !== null) openBatch_(ctx, preferred);
  const pwHash = hashPassword_(body.password);
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this sign-up, with its request id, that had the lock first
    if (kept) return kept;
    const users = ctx.db.t('users');
    if (teacher && users.rows.some((u) => u.role === 'teacher')) throw new HttpError_(409, 'teacher_exists');
    if (users.rows.some((u) => phoneOf_(u) === phone) || phoneHeld_(ctx, phone, users)) throw new HttpError_(409, 'phone_taken');
    const user = users.insert([{
      id: newIds_(ctx, 'users', 1), name: body.name.trim(), phone: phone, role: body.role, status: teacher ? 'approved' : 'pending',
      pw_hash: pwHash, lang: body.lang, created_at: ctx.now, preferred_batch: preferred,
    }])[0];
    holdPhone_(ctx, phone, user.id);
    return keepAnswer_(ctx.request, signIn_(ctx, user));
  });
}

/** The open batch with this key, or 400 no_batch: a closed one (no days) takes no students. */
function openBatch_(ctx, key) {
  const batch = batches_(ctx)[key];
  if (!batch || !batch.open) throw new HttpError_(400, 'no_batch');
  return batch;
}

/** Teacher and group codes are compared in capitals, so "yoga2024" and "YOGA2024" are the same code. */
function codeMatches_(ctx, code, key) {
  const want = (ctx.db.setting(key) || '').trim().toUpperCase();
  return want !== '' && code === want;
}

function login_(ctx) {
  const { body } = ctx.check({ body: BODY_.login });
  const phone = normalizePhone_(body.phone);
  const key = 'login:' + phone;
  // Counted as a failure until the password proves right, so parallel guesses cannot slip past the limit.
  ctx.lock(() => {
    if (attemptsBlocked_(key)) throw new HttpError_(429, 'too_many_attempts');
    attemptsFail_(key);
  }, true);
  // The account stored with the number exactly as typed first (two may be stored, with and without a 0 after +91),
  // then the one whose number reads the same. Read before the lock, for the slow password check; read again under it.
  const users = ctx.db.t('users').rows;
  const typed = normalizePhone_(body.phone, true);
  const user = users.filter((u) => u.phone === typed)[0] || users.filter((u) => phoneOf_(u) === phone)[0];
  const ok = checkPassword_(body.password, user ? user.pw_hash : DUMMY_HASH_); // the same work for an unknown number
  if (!user || !ok) throw new HttpError_(401, 'bad_login');
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this login, with its request id, that had the lock first
    // The users tab is read again under the lock: an account removed from the Sheet's menu, or given a new password,
    // while this one was checked gets no token.
    const still = userById_(ctx.db.t('users').rows, user.id);
    if (!kept && (!still || still.pw_hash !== user.pw_hash)) throw new HttpError_(401, 'bad_login');
    attemptsClear_(key);
    return kept || keepAnswer_(ctx.request, signIn_(ctx, still));
  });
}

// ---------- signed in ----------

/** Forgets this login's token. The tokens tab is read only under the lock: rows are deleted by their number, and one
 * read before it could point at another person's row by then. */
function logout_(ctx) {
  if (!ctx.token) return { ok: true };
  const hash = sha256Hex_(ctx.token);
  ctx.lock(() => {
    const tokens = ctx.db.t('tokens');
    const mine = tokens.rows.filter((r) => r.token_hash === hash);
    if (!mine.length) return;
    tokens.remove(mine);
    ctx.db.changedCache = true;
  });
  return { ok: true };
}

function me_(ctx) {
  const user = currentUser_(ctx);
  return { user: userJson_(user), stats: practiceStats_(ctx, user) };
}

/** A student (or the teacher) changing their own password: the current one first, under the login's brake on
 * guessing. This login stays signed in; every other is signed out. Who is asking is read before the lock, for the slow
 * password check; the rows written are those of the users and tokens tabs as read again under it. */
function changePassword_(ctx) {
  const user = currentUser_(ctx);
  const { body } = ctx.check({ body: BODY_.password });
  const key = 'login:' + phoneOf_(user);
  // Counted as a failure until the password proves right, as at login.
  ctx.lock(() => {
    if (attemptsBlocked_(key)) throw new HttpError_(429, 'too_many_attempts');
    attemptsFail_(key);
  }, true);
  if (!checkPassword_(body.current_password, user.pw_hash)) {
    // A copy of this change may have changed it after this one looked for its answer: that copy kept its answer
    // before its write could be read.
    const kept = replayed_(ctx.request);
    if (kept) return kept;
    throw new HttpError_(400, 'bad_password');
  }
  const pwHash = hashPassword_(body.new_password);
  const mine = sha256Hex_(ctx.token);
  return ctx.lock(() => {
    attemptsClear_(key);
    const kept = replayed_(ctx.request); // a copy of this change, with its request id, that had the lock first
    if (kept) return kept;
    const users = ctx.db.t('users');
    const me = userById_(users.rows, user.id);
    if (!me) throw new HttpError_(401, 'signed_out');
    users.update(me, { pw_hash: pwHash });
    const tokens = ctx.db.t('tokens');
    tokens.remove(tokens.rows.filter((r) => r.user_id === user.id && r.token_hash !== mine));
    ctx.db.changedCache = true;
    return keepAnswer_(ctx.request, { ok: true });
  });
}

/** One's own name or language, and for a student the batch they ask for (an open one, else 400 no_batch), which the
 * teacher sees until they are placed. What is left out stays as it is. */
function updateMe_(ctx) {
  const user = currentUser_(ctx);
  const { body } = ctx.check({ body: BODY_.me });
  const changes = {};
  if (body.name !== null) changes.name = body.name.trim();
  if (body.lang !== null) changes.lang = body.lang;
  if (body.preferred_batch !== null) {
    if (user.role !== 'student') throw new HttpError_(403, 'students_only');
    openBatch_(ctx, body.preferred_batch);
    changes.preferred_batch = body.preferred_batch;
  }
  ctx.db.t('users').update(user, changes);
  return { user: userJson_(user) };
}

/** What the get_my_practice tool on the phone hands Gemma: this student's classes over the last `days` days. */
function myPractice_(ctx) {
  const user = member_(ctx);
  const { query } = ctx.check({ query: { days: F_.int({ def: 7 }), lang: QUERY_LANG_.lang } });
  return practiceSummary_(ctx, user, query.days, query.lang);
}

/** One note the student chose to share with the teacher. Sharing the same words again returns the same note. The lock
 * holds the shared notes alone. */
function shareNote_(ctx) {
  const user = member_(ctx);
  const { body } = ctx.check({ body: BODY_.shared });
  if (user.role !== 'student') throw new HttpError_(403, 'pending');
  const text = body.text.trim();
  if (!text) throw new HttpError_(422, 'empty_note');
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this share, with its request id, that had the lock first
    if (kept) return kept;
    const notes = ctx.db.t('shared_notes');
    let row = notes.rows.filter((n) => n.user_id === user.id && n.text === text)[0];
    if (!row) row = notes.insert([{ id: notes.nextId(), user_id: user.id, text: text, created_at: ctx.now }])[0];
    return keepAnswer_(ctx.request, { ok: true, id: row.id });
  }, true);
}

/** Everything the student's Today tab needs in one call. */
function home_(ctx) {
  const user = currentUser_(ctx);
  const { query } = ctx.check({ query: QUERY_LANG_ });
  const lang = query.lang;
  const member = user.status === 'approved';
  // A student sees only their batch's classes, once placed. Made first, so the classes this call adds have their
  // curriculum below.
  const coming = member && user.batch ? upcoming_(ctx, 7, user.batch) : [];
  const batches = batches_(ctx);
  const checkins = ctx.db.t('checkins').rows.filter((c) => c.user_id === user.id);
  const joined = {};
  const answered = {};
  checkins.forEach((c) => {
    if (c.phase === 'before') joined[c.session_id] = true;
    else answered[c.session_id] = true;
  });
  const practice = ctx.db.t('practice').rows.filter((p) => p.user_id === user.id);
  practice.forEach((p) => {
    answered[p.session_id] = true;
  });
  const plan = sessionCurricula_(ctx, user); // each class's sequence for this student
  const sessions = coming.map((r) => {
    const s = sessionJson_(r, lang, member, batches);
    s.checked_in = Boolean(joined[r.id]);
    s.curriculum = plan[r.id];
    s.sequence = ownSequence_(ctx, r, lang);
    return s;
  });
  // The class to say how it went: the latest whose after-class window is open, with what was said about it so far
  // (null before an answer), so it can be said or changed. `after_checkin` is one the student checked in to;
  // `after_class` may also be one of theirs (ownClasses_) that they did not check in to (having joined
  // from the class's message), with `checked_in` saying which. `recent` is every class of theirs that has ended and can
  // still be answered (answersClose_), the newest first, with `mood_open` while the mood after it can be too.
  const all = ctx.db.t('class_sessions').rows;
  const latest = (list) => list.filter((s) => afterOpen_(s, ctx.now)).sort((a, b) => b.starts_at - a.starts_at)[0];
  const said = (open) => {
    if (!open) return null;
    const out = sessionJson_(open, lang, false, batches);
    out.curriculum = plan[open.id];
    out.sequence = ownSequence_(ctx, open, lang);
    out.checked_in = Boolean(joined[open.id]);
    const mood = checkins.filter((c) => c.session_id === open.id && c.phase === 'after').map((c) => c.mood)[0];
    out.said = !answered[open.id] ? null : {
      mood: mood === undefined ? null : mood,
      items: practice.filter((p) => p.session_id === open.id)
        .map((p) => ({ item: p.item, reaction: p.reaction, pain: p.pain, note: p.note })),
    };
    return out;
  };
  const own = ownClasses_(ctx, user);
  const afterJoined = latest(all.filter((s) => joined[s.id]));
  const afterOwn = latest(all.filter((s) => joined[s.id] || own(s)));
  const recent = all.filter((s) => endOf_(s) <= ctx.now && answersOpen_(s, ctx.now) && (joined[s.id] || own(s)))
    .sort((a, b) => b.starts_at - a.starts_at)
    .map((s) => Object.assign(said(s), { mood_open: afterOpen_(s, ctx.now), closes_at: isoTime_(answersClose_(s)) }));
  // Classes are for approved students only: one waiting or removed gets none, nor a class to say how it went.
  return {
    user: userJson_(user),
    batch: member && user.batch ? batchJson_(batches[user.batch], user.batch, lang) : null,
    studio: studioJson_(ctx, lang),
    sessions: sessions,
    after_checkin: member ? said(afterJoined) : null,
    after_class: member ? said(afterOwn) : null,
    recent: member ? recent : [],
    group_link: member ? ctx.db.setting('group_link') : null,
  };
}

/** A mood before class ("before", from an hour before it to its end) or after it ("after", in the after-class
 * window). Many students check in as class starts, so everything but the check-ins tab is read before the lock, and
 * under it only that tab, read afresh, and the one write. */
function checkin_(ctx) {
  const user = currentUser_(ctx);
  const { path, body } = ctx.check({ path: PATH_SESSION_, body: BODY_.checkin });
  if (user.status !== 'approved') throw new HttpError_(403, 'pending');
  const row = sessionRow_(ctx, path.session_id);
  // A class is the student's when they were in its batch at some moment while it ran ([ownClasses_]); one checked in
  // to can be answered after it in any case.
  const own = ownClasses_(ctx, user)(row);
  if (body.phase === 'before' && user.role === 'student' && !own) throw new HttpError_(403, 'other_batch');
  const entry = (phase, mood) => Object.assign({ user_id: user.id, session_id: row.id, phase: phase, mood: mood, created_at: ctx.now },
    checkinCopy_(ctx, row));
  const before = entry('before', body.phase === 'before' ? body.mood : null);
  const after = entry('after', body.mood);
  ctx.lock(() => {
    ctx.db.forget('checkins');
    const checkins = ctx.db.t('checkins');
    const mine = (phase) => checkins.rows.filter((c) => c.user_id === user.id && c.session_id === row.id && c.phase === phase)[0];
    const joined = mine('before');
    const open = body.phase === 'before'
      ? row.starts_at - CHECKIN_BEFORE_MIN_ * 60000 <= ctx.now && ctx.now <= endOf_(row)
      : afterOpen_(row, ctx.now) && Boolean(joined || own);
    if (!open) throw new HttpError_(400, 'checkin_closed');
    const existing = mine(body.phase);
    if (existing) checkins.update(existing, { mood: body.mood });
    else if (body.phase === 'before') checkins.insert([before]);
    // Saying how class went with no check-in before it (having joined from the class's message) records coming to
    // it, with no mood before.
    else checkins.insert(joined ? [after] : [before, after]);
  }, true);
  return { ok: true, stats: practiceStats_(ctx, user) };
}

/** "I was in class": records that the student came to a class of theirs, as a check-in with no mood, from its start until
 * answersClose_; said again, it changes nothing. `came` false takes that back, while nothing is said of the class: also in
 * its last minutes, or once it was moved to later that day. A check-in with a mood stays. A student who never said they
 * came is not noted as away. */
function came_(ctx) {
  const user = currentUser_(ctx);
  const { path, body } = ctx.check({ path: PATH_SESSION_, body: BODY_.came });
  if (user.status !== 'approved') throw new HttpError_(403, 'pending');
  const row = sessionRow_(ctx, path.session_id);
  const own = ownClasses_(ctx, user)(row);
  const coming = cameRow_(ctx, user, row);
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this send, with its request id, that had the lock first
    if (kept) return kept;
    const checkins = ctx.db.t('checkins');
    const mine = checkins.rows.filter((c) => c.user_id === user.id && c.session_id === row.id);
    const joined = mine.filter((c) => c.phase === 'before')[0];
    if (!(joined || own)) throw new HttpError_(403, 'other_batch');
    if (body.came && ctx.now < row.starts_at) throw new HttpError_(400, 'checkin_closed');
    if (ctx.now > answersClose_(row)) throw new HttpError_(400, 'after_closed');
    if (body.came && !joined) checkins.insert([coming]);
    if (!body.came && joined) {
      const said = mine.length > 1 || ctx.db.t('practice').rows.some((p) => p.user_id === user.id && p.session_id === row.id);
      if (said || joined.mood !== null) throw new HttpError_(409, 'already_said');
      checkins.remove([joined]);
    }
    return keepAnswer_(ctx.request, { ok: true, stats: practiceStats_(ctx, user) });
  }, true);
}

/** Feedback on the app. The lock holds the feedback tab alone. */
function feedback_(ctx) {
  const user = currentUser_(ctx);
  const { body } = ctx.check({ body: BODY_.feedback });
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this message, with its request id, that had the lock first
    if (kept) return kept;
    const table = ctx.db.t('feedback');
    table.insert([{ id: table.nextId(), user_id: user.id, screen: body.screen, text: body.text.trim(), created_at: ctx.now }]);
    return keepAnswer_(ctx.request, { ok: true });
  }, true);
}

// ---------- teacher ----------

/** The teacher's day: the classes of the next day that has some left (today, or tomorrow once today's are over),
 * every batch's, each with its curriculum and link; today's classes already over (`earlier`), to give one a later time;
 * the open batches, as the teacher sees them (teacherBatch_); the settings; and how many students wait to be placed (toPlace_). */
function teacherHome_(ctx) {
  teacher_(ctx);
  const { query } = ctx.check({ query: QUERY_LANG_ });
  const ahead = upcoming_(ctx, 100); // first, so the classes this call adds have their curriculum below
  const batches = batches_(ctx);
  const joined = {};
  ctx.db.t('checkins').rows.forEach((c) => {
    if (c.phase === 'before') (joined[c.session_id] || (joined[c.session_id] = [])).push(c.user_id);
  });
  const plan = sessionCurricula_(ctx);
  const day = ahead.length ? istDay_(ahead[0].starts_at) : null;
  const today = istDay_(ctx.now);
  const show = (r) => teacherSession_(ctx, r, query.lang, batches, joined, plan);
  const earlier = ctx.db.t('class_sessions').rows
    .filter((r) => istDay_(r.starts_at) === today && r.starts_at + r.duration_min * 60000 <= ctx.now && batches[r.batch])
    .sort((a, b) => a.starts_at - b.starts_at || String(a.batch).localeCompare(String(b.batch)));
  return {
    sessions: ahead.filter((r) => istDay_(r.starts_at) === day).map(show),
    earlier: earlier.map(show),
    batches: openBatches_(batches).map((key) => teacherBatch_(ctx, key, query.lang)),
    settings: { group_link: ctx.db.setting('group_link'), group_code: ctx.db.setting('group_code') },
    pending_students: ctx.db.t('users').rows.filter(toPlace_).length,
  };
}

/** One class's own link, and the message to share it. */
function setLink_(ctx) {
  teacher_(ctx);
  const { path, query, body } = ctx.check({ path: PATH_SESSION_, query: QUERY_LANG_, body: BODY_.link });
  const row = sessionRow_(ctx, path.session_id);
  const link = cleanMeetLink_(body.meet_link || '');
  ctx.db.t('class_sessions').update(row, { meet_link: link, updated_at: ctx.now });
  return shareFor_(ctx, row, query.lang);
}

/** A class's own time, on its own India date: its start ("18:30") and length, set by the teacher, which the batch's time
 * then no longer moves (ensureWeek_). A class already over today may start again later today. Refused for a class of
 * an earlier day, and for a time that would be over already (both class_past: at 15:00, "6:30" for the 18:30 class
 * would close its check-in and open after class at once); one that would overlap another class of its batch
 * (class_overlap); and one with after-class answers or practice said about it (class_answered), which belong to the
 * time it was held. Check-ins before it move with it. The class as the teacher's day shows it. */
function setTime_(ctx) {
  teacher_(ctx);
  const { path, query, body } = ctx.check({ path: PATH_SESSION_, query: QUERY_LANG_, body: BODY_.time });
  const minutes = clockMinutes_(body.time);
  const row = sessionRow_(ctx, path.session_id);
  const day = istDay_(row.starts_at);
  if (day < istDay_(ctx.now)) throw new HttpError_(400, 'class_past');
  const start = istMidnight_(day) + minutes * 60000;
  const end = start + body.duration_min * 60000;
  if (end <= ctx.now) throw new HttpError_(400, 'class_past');
  const classes = ctx.db.t('class_sessions');
  if (classes.rows.some((r) => r.id !== row.id && r.batch === row.batch && r.starts_at < end && start < r.starts_at + r.duration_min * 60000)) {
    throw new HttpError_(400, 'class_overlap');
  }
  const answered = ctx.db.t('checkins').rows.some((c) => c.session_id === row.id && c.phase === 'after') ||
    ctx.db.t('practice').rows.some((p) => p.session_id === row.id);
  if (answered) throw new HttpError_(400, 'class_answered');
  classes.update(row, { starts_at: start, duration_min: body.duration_min, time_set_by: 'teacher', updated_at: ctx.now });
  return teacherSession_(ctx, row, query.lang, batches_(ctx));
}

/** A class as the teacher's day shows it: with whether it has its own link, who checked in and how many, the sequence the
 * teacher chose for it (`own_curriculum`; null while each student follows their tag), the class's own list once the
 * teacher made one (`sequence`), `curriculum` for an app that shows only one (the one that list came from; else the one
 * chosen; else the one a student with no tag gets), and whether the teacher gave it a time of its own. */
function teacherSession_(ctx, row, lang, batches, joined, plan) {
  const s = sessionJson_(row, lang, true, batches);
  s.own_link = row.meet_link !== null && row.meet_link !== '';
  const ids = joined ? joined[row.id] || []
    : ctx.db.t('checkins').rows.filter((c) => c.session_id === row.id && c.phase === 'before').map((c) => c.user_id);
  Object.assign(s, { joined: ids.length, joined_ids: ids });
  s.curriculum = (plan || sessionCurricula_(ctx))[row.id];
  s.own_curriculum = ownCurriculum_(ctx, row);
  s.sequence = ownSequence_(ctx, row, lang);
  s.time_set = Boolean(row.time_set_by);
  return s;
}

function share_(ctx) {
  teacher_(ctx);
  const { path, query } = ctx.check({ path: PATH_SESSION_, query: QUERY_LANG_ });
  return shareFor_(ctx, sessionRow_(ctx, path.session_id), query.lang);
}

/** The class group's link, optional: given, it is checked before it is saved; empty or null, it is removed. */
function updateSettings_(ctx) {
  teacher_(ctx);
  const { body } = ctx.check({ body: BODY_.settings });
  if (body.group_link !== undefined) {
    ctx.db.setSetting('group_link', (body.group_link || '').trim() ? cleanGroupLink_(body.group_link) : null);
  }
  return { group_link: ctx.db.setting('group_link'), group_code: ctx.db.setting('group_code') };
}

function rotateGroupCode_(ctx) {
  teacher_(ctx);
  ctx.db.setSetting('group_code', newCode_());
  return { group_code: ctx.db.setting('group_code') };
}

function invite_(ctx) {
  teacher_(ctx);
  const { query } = ctx.check({ query: QUERY_LANG_ });
  return { text: inviteMessage_(ctx.db.setting('group_code'), ctx.db.setting('app_link'), query.lang) };
}

function students_(ctx) {
  teacher_(ctx);
  const joined = {};
  ctx.db.t('checkins').rows.forEach((c) => {
    if (c.phase === 'before') joined[c.user_id] = (joined[c.user_id] || 0) + 1;
  });
  const rows = ctx.db.t('users').rows
    .filter((u) => u.role === 'student')
    .sort((a, b) => toPlace_(b) - toPlace_(a) || b.created_at - a.created_at || a.id - b.id); // those to place first
  return { students: rows.map((u) => Object.assign(userJson_(u), { joined: joined[u.id] || 0, intake: intakeOf_(ctx, u) })) };
}

/** What changes in a student's row when their status becomes `status`: nothing when it is that already. */
function statusCells_(ctx, student, status) {
  return student.status === status ? {} : { status: status, status_since: ctx.now };
}

/** Deactivates a student (`rejected`), or takes a deactivated one back into their batch; placing a new student is
 * placeInBatch_. */
function setStatus_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_USER_, body: BODY_.status });
  const student = studentRow_(ctx, path.user_id);
  if (body.status === 'approved' && !student.batch) throw new HttpError_(400, 'needs_batch');
  ctx.db.t('users').update(student, statusCells_(ctx, student, body.status));
  return { ok: true };
}

/** Places a student in an open batch: a new one, in the batch they asked for or another ("Approve into a batch"), or
 * one moving. Each is logged in batch_changes, with the teacher's note. What the student asked for is answered by it,
 * and forgotten. */
function placeInBatch_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_USER_, body: BODY_.place });
  const student = studentRow_(ctx, path.user_id);
  openBatch_(ctx, body.batch);
  const changes = ctx.db.t('batch_changes');
  changes.insert([{ id: changes.nextId(), student_id: student.id, from: student.batch || null, to: body.batch,
    note: body.note === null ? null : body.note.trim() || null, created_at: ctx.now }]);
  ctx.db.t('users').update(student, Object.assign({ batch: body.batch, batch_since: ctx.now, preferred_batch: null },
    statusCells_(ctx, student, 'approved')));
  return { ok: true, student: userJson_(student) };
}

/** A new temporary password for a student who forgot theirs, for the teacher to pass on however the class keeps in
 * touch; the student can change it from the Me tab. Signs the student out everywhere. A copy of the request (the
 * teacher's second confirm, or a retry, with the same request id) gets the same password, even arriving together. */
function resetPassword_(ctx) {
  teacher_(ctx);
  const { path } = ctx.check({ path: PATH_USER_ });
  const password = newCode_(8);
  const pwHash = hashPassword_(password);
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this request that had the lock first
    if (kept) return kept;
    const users = ctx.db.t('users');
    const student = studentRow_(ctx, path.user_id);
    users.update(student, { pw_hash: pwHash });
    const tokens = ctx.db.t('tokens');
    tokens.remove(tokens.rows.filter((r) => r.user_id === student.id));
    ctx.db.changedCache = true;
    return keepAnswer_(ctx.request, { password: password });
  });
}

/** How the last two weeks went: each class, and the mood before and after (`mood_change_14d`; `mood_change`, of every class
 * so far, is for an app that shows that one); how many students were in class each day in India (`days`, the oldest first,
 * those with no class too); each answer with strain or pain, after class or on one's own (`strains`, the newest first); and
 * what students wrote about the app. */
function insights_(ctx) {
  teacher_(ctx);
  const { query } = ctx.check({ query: QUERY_LANG_ });
  const batches = batches_(ctx);
  const now = ctx.now;
  const checkins = ctx.db.t('checkins').rows;
  const bySession = {};
  checkins.forEach((c) => {
    (bySession[c.session_id] || (bySession[c.session_id] = [])).push(c);
  });
  const mean = (values) => (values.length ? values.reduce((a, b) => a + b, 0) / values.length : null);
  const classes = ctx.db.t('class_sessions').rows;
  const sessions = classes
    .filter((s) => s.starts_at >= now - 14 * DAY_MS_ && s.starts_at <= now)
    .sort((a, b) => b.starts_at - a.starts_at)
    .map((s) => {
      const list = bySession[s.id] || [];
      const before = list.filter((c) => c.phase === 'before');
      const moods = (rows) => rows.map((c) => c.mood).filter((m) => m !== null); // one who came with no mood before has none
      return { id: s.id, starts_at: isoTime_(s.starts_at), class: batchJson_(batches[s.batch], s.batch, query.lang).name, joined: before.length,
        mood_before: mean(moods(before)), mood_after: mean(moods(list.filter((c) => c.phase === 'after'))) };
    });
  const came = {}; // by day, the students in class
  classes.filter((s) => s.starts_at <= now).forEach((s) => {
    const day = istDay_(s.starts_at);
    (bySession[s.id] || []).filter((c) => c.phase === 'before').forEach((c) => (came[day] || (came[day] = new Set())).add(c.user_id));
  });
  const days = Array.from({ length: 14 }, (_, i) => istDay_(now) - 13 + i)
    .map((day) => ({ date: istDate_(istMidnight_(day)), joined: came[day] ? came[day].size : 0 }));
  const [change, pairs] = moodChange_(checkins);
  const recent = new Set(sessions.map((s) => s.id));
  const [change14, pairs14] = moodChange_(checkins.filter((c) => recent.has(c.session_id)));
  const users = ctx.db.t('users').rows;
  const count = (status) => users.filter((u) => u.role === 'student' && u.status === status).length;
  const names = {};
  users.forEach((u) => {
    names[u.id] = u.name;
  });
  const known = (r) => Object.prototype.hasOwnProperty.call(names, r.user_id);
  const strains = ctx.db.t('practice').rows
    .filter((p) => p.pain === 1 && p.created_at >= now - 14 * DAY_MS_ && known(p))
    .sort((a, b) => b.created_at - a.created_at || b.id - a.id)
    .map((p) => ({ student_id: p.user_id, name: names[p.user_id], item: p.item, at: isoTime_(p.created_at), note: p.note }));
  const feedback = ctx.db.t('feedback').rows
    .filter(known)
    .sort((a, b) => b.created_at - a.created_at || a.id - b.id) // equal times in the order written
    .slice(0, 20)
    .map((f) => ({ screen: f.screen, text: f.text, created_at: isoTime_(f.created_at), name: names[f.user_id] }));
  return {
    students: { approved: count('approved') },
    mood_change: change,
    mood_pairs: pairs,
    mood_change_14d: change14,
    mood_pairs_14d: pairs14,
    sessions: sessions,
    days: days,
    strains: strains,
    feedback: feedback,
  };
}

/** The notes students chose to share, newest first (the last 50). */
function sharedNotes_(ctx) {
  teacher_(ctx);
  const names = {};
  ctx.db.t('users').rows.forEach((u) => {
    names[u.id] = u.name;
  });
  const all = ctx.db.t('shared_notes').rows
    .filter((n) => Object.prototype.hasOwnProperty.call(names, n.user_id))
    .sort((a, b) => b.created_at - a.created_at || b.id - a.id);
  // The newest 50 to read; the count is of them all.
  const shared = all.slice(0, 50)
    .map((n) => ({ id: n.id, user_id: n.user_id, student_id: n.user_id, name: names[n.user_id], text: n.text, created_at: isoTime_(n.created_at) }));
  return { shared: shared, count: all.length };
}
