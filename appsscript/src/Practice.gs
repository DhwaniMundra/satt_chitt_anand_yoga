// ---------- Practice: the curriculum, each class's plan, how each item went, and each student's history ----------
// The curriculum lives in three tabs (library, curricula, curriculum_items), so the owner can change it in the Sheet.
// The teacher gives each student a tag, their level (a key of the curricula tab), and the student follows its sequence
// in whichever class they come to; for one class the teacher may choose one sequence for everyone, and change it into a
// list of that class's own, also while the class runs. Students react to its items after class, one tap each, and
// practise on their own with a stopwatch; the teacher reads each student's history per item and can write feedback on
// an item, which the student sees with it.

const MAX_HOLD_S_ = 3600; // the app's stopwatch stops at an hour

/** The library tab by key. */
function library_(ctx) {
  const library = Object.create(null); // by key alone: a key in an address finds nothing else in it
  ctx.db.t('library').rows.forEach((r) => {
    if (r.key) library[r.key] = r;
  });
  return library;
}

/** The curriculum as the Sheet holds it: the library by key, the curricula in tab order, each one's items in order. */
function curriculum_(ctx) {
  const library = library_(ctx);
  const items = {};
  ctx.db.t('curriculum_items').rows
    .filter((r) => r.curriculum && library[r.item])
    .sort((a, b) => a.position - b.position)
    .forEach((r) => {
      (items[r.curriculum] || (items[r.curriculum] = [])).push(r);
    });
  return { library: library, curricula: ctx.db.t('curricula').rows.filter((r) => r.key), items: items };
}

/** The keys of the curricula tab, in its order. */
function curriculumKeys_(ctx) {
  return ctx.db.t('curricula').rows.filter((r) => r.key).map((r) => r.key);
}

/** Each class's curriculum by its id. For `student`, what they follow in it: in a class that has begun, the sequence of
 * its start (sequencesThen_), so a tag given while it runs or after it changes nothing in what they are asked about it;
 * in a class to come, the one its own list came from (listFrom_), else the class's own, when the teacher chose one for
 * it, else the one of the student's tag, else the batch's, when the batches tab gives it one, else the first in the
 * curricula tab. Without a student, the class's as the teacher's day shows it: the same with no tag. */
function sessionCurricula_(ctx, student) {
  const keys = curriculumKeys_(ctx);
  const known = (key) => Boolean(key) && keys.indexOf(key) >= 0;
  const tag = student && known(student.tag) ? student.tag : null;
  const then = student ? sequencesThen_(ctx, student) : () => null;
  const batches = batches_(ctx);
  const out = {};
  ctx.db.t('class_sessions').rows.forEach((r) => {
    const batch = batches[r.batch];
    out[r.id] = (r.starts_at <= ctx.now && then(r)) || listFrom_(r, keys) || (known(r.curriculum) && r.curriculum) || tag ||
      (batch && known(batch.curriculum) && batch.curriculum) || keys[0] || null;
  });
  return out;
}

/** The curriculum a class's own list came from, one of `keys`, as the list says at its start ("from intermediate, …"), or
 * null. The row's own `curriculum` stays what the teacher had chosen before, so the class goes back to that. */
function listFrom_(row, keys) {
  const m = /^\s*from\s+([^,;:\r\n]+)/i.exec(row.sequence || '');
  const key = m && m[1].trim().toLowerCase();
  return key && keys.indexOf(key) >= 0 ? key : null;
}

/** The sequence a student followed in a class that has begun, by the class's row, as far as the Sheet says: the class's
 * own; else the one of the tag they had as it began (`tag` since `tag_since`, else tagsBefore_); else the batch's, when
 * it has one; else the first, for a student who had no tag then; else null, not known: a tag dated after the class,
 * with nothing kept of what came before it (one typed in the Sheet, say). */
function sequencesThen_(ctx, student) {
  const keys = curriculumKeys_(ctx);
  const known = (key) => Boolean(key) && keys.indexOf(key) >= 0;
  const batches = batches_(ctx);
  const before = tagsBefore_(student);
  return (session) => {
    const chosen = listFrom_(session, keys) || (known(session.curriculum) && session.curriculum);
    if (chosen) return chosen;
    const earlier = before.filter((b) => b.until > session.starts_at)[0];
    const later = !earlier && known(student.tag) && student.tag_since !== null && student.tag_since > session.starts_at;
    const tag = earlier ? earlier.tag : later ? null : student.tag;
    if (known(tag)) return tag;
    const batch = batches[session.batch];
    if (batch && known(batch.curriculum)) return batch.curriculum;
    return later ? null : keys[0] || null;
  };
}

const NO_TAG_ = 'none'; // in tags_before, a time with no tag

/** The tags a student had before the one they have, the oldest first, each with the moment it ended: the `tags_before`
 * cell as setTag_ writes it, "none until 2026-12-23T02:35:00Z, beginner until …". What cannot be read of it is passed
 * over. */
function tagsBefore_(student) {
  return String(student.tags_before || '').split(',').map((entry) => {
    const m = /^\s*(\S.*?)\s+until\s+(\S+)\s*$/.exec(entry);
    return m && !isNaN(Date.parse(m[2])) ? { tag: m[1] === NO_TAG_ ? null : m[1], until: Date.parse(m[2]) } : null;
  }).filter((b) => b).sort((a, b) => a.until - b.until);
}

/** The sequence the teacher chose for this one class, for everyone in it; null when each student follows their tag. */
function ownCurriculum_(ctx, row) {
  return row.curriculum && curriculumKeys_(ctx).indexOf(row.curriculum) >= 0 ? row.curriculum : null;
}

/** The library and the curricula in the student's language (the Devanagari names serve Hindi and Marathi). An item's
 * dose is always a whole number, rounded down (2.5 is 2), 0 when its cell holds none (the app then shows the unit or
 * the cue alone); a count that is not whole comes as written in dose_label too ("2.5"). An item has its body parts,
 * benefits and cautions once the teacher has confirmed them, never before; one the teacher deleted is in the library alone,
 * marked `hidden`, for its name in past practice. */
function curricula_(ctx) {
  currentUser_(ctx);
  const { query } = ctx.check({ query: QUERY_LANG_ });
  const local = (row, col) => localText_(row, col, query.lang);
  const c = curriculum_(ctx);
  return {
    library: Object.keys(c.library).map((key) => {
      const r = c.library[key];
      const item = { key: r.key, type: r.type, level: r.level, sanskrit: r.sanskrit || r.name, name: r.name, english: r.english,
        aliases: r.aliases.split(',').map((a) => a.trim()).filter((a) => a) };
      if (r.info_at !== null) {
        const info = itemInfo_(r);
        INFO_.forEach((list) => {
          item[list] = infoIn_(info[list], query.lang);
        });
      }
      if (r.hidden) item.hidden = true;
      return item;
    }),
    curricula: c.curricula.map((r) => ({
      key: r.key, name: local(r, 'name'), level: r.level, about: local(r, 'about'),
      items: (c.items[r.key] || []).filter((i) => !c.library[i.item].hidden).map((i) => planItem_(i, query.lang)),
    })),
  };
}

/** A column of a curriculum tab in `lang`, in English where the tab has no other. */
function localText_(row, col, lang) {
  return (lang === 'en' ? row[col] : row[col + '_' + lang]) || row[col];
}

/** An item of a sequence for the app, from its row of curriculum_items. */
function planItem_(i, lang) {
  const item = { item: i.item, dose: Math.floor(i.dose || 0), unit: i.unit, cue: localText_(i, 'cue', lang) };
  if (i.dose !== null && !Number.isInteger(i.dose)) item.dose_label = String(i.dose); // "2.5"
  return item;
}

/** A name as it is compared: capitals, accents and the dot under a Devanagari letter aside ("Vajrāsana" is "vajrasana",
 * "ताड़ासन" is "ताडासन"), and an underscore a space. */
function foldName_(name) {
  return String(name).normalize('NFD').replace(/[\u0300-\u036f\u093c]/g, '').toLowerCase().replace(/[\s_]+/g, ' ').trim();
}

/** A class's own list, from the `sequence` cell of its row: the poses in order, commas or new lines between them, each
 * by its key in the library or any of its names, and how much: "vajrasana 5 breaths, Shavasana 5 minutes". The teacher
 * writes it from the app (setSequence_) and the owner may correct it in the Sheet. The longest name the library has
 * wins, and of two numbers in a row the last is the amount ("Warrior 2 5 breaths" is 5 breaths). A pose with no amount
 * has its usual one, and every pose its usual cue, as the curriculum the list came from gives them, else the first that
 * has the pose. An entry that names nothing in the library is passed over, as "from intermediate" (listFrom_) is here, and
 * in a class still to come a pose the teacher has since deleted.
 * Null for a class that has no list, or nothing left of it: it then follows its curriculum. */
function ownSequence_(ctx, row, lang) {
  if (!row.sequence) return null;
  const c = curriculum_(ctx);
  const byName = Object.create(null); // names alone: no word an owner types finds anything else in it
  Object.keys(c.library).forEach((key) => {
    const r = c.library[key];
    r.aliases.split(',').concat([r.english, r.sanskrit, r.name]).map(foldName_).filter((n) => n).forEach((n) => {
      byName[n] = key;
    });
  });
  Object.keys(c.library).forEach((key) => {
    byName[foldName_(key)] = key; // a key means its own pose, whatever another is also called
  });
  const keys = c.curricula.map((r) => r.key);
  const lists = [listFrom_(row, keys) || row.curriculum].concat(keys).map((key) => c.items[key] || []);
  const usual = (item) => lists.reduce((all, list) => all.concat(list), []).filter((i) => i.item === item)[0] ||
    { item: item, dose: null, unit: '', cue: '' };
  const items = latinDigits_(row.sequence).split(/[,;\r\n]/).map((typed) => {
    const entry = typed.trim();
    // The name ends with the entry or before a number in it: the longest one the library has.
    const ends = [entry.length].concat(Array.from(entry.matchAll(/\s\d/g)).map((m) => m.index).reverse());
    const named = ends.map((end) => ({ key: byName[foldName_(entry.slice(0, end).replace(/[\s:–-]+$/, ''))], rest: entry.slice(end) })).filter((n) => n.key)[0];
    if (!named || (c.library[named.key].hidden && row.starts_at > ctx.now)) return null;
    const amount = /^(?:[\s\d.]*\s)?(\d+(?:\.\d+)?)\s*(\D[\s\S]*)?$/.exec(named.rest); // the last of the numbers after the name
    const item = usual(named.key);
    return amount ? Object.assign({}, item, { dose: Number(amount[1]), unit: amount[2] || item.unit }) : item;
  }).filter((i) => i);
  return items.length ? items.map((i) => planItem_(i, lang)) : null;
}

/** The class's own list, for everyone in it whatever their tags: a curriculum the teacher started from, changed for this
 * class alone, before it, while it runs or after it, until its after-class answers close. The answers already given stay
 * as they are, those on a pose taken out too. What the list is made of is read before the lock, as the class may be
 * sending its answers; under it, only the tab it writes, read there for the first time. */
function setSequence_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_SESSION_, body: BODY_.sequence });
  if (curriculumKeys_(ctx).indexOf(body.curriculum) < 0) throw new HttpError_(400, 'no_curriculum');
  if (!body.items.length) throw new HttpError_(400, 'empty_sequence');
  const library = library_(ctx);
  const entries = body.items.map((i) => {
    if (!library[i.item]) throw new HttpError_(400, 'unknown_item');
    const dose = countOf_(i.dose);
    return dose === null ? i.item : [i.item, dose, i.unit.replace(/[,;\s]+/g, ' ').trim()].join(' ').trim();
  });
  const list = ['from ' + body.curriculum].concat(entries).join(', ');
  return ctx.lock(() => {
    const row = sessionRow_(ctx, path.session_id);
    if (ctx.now > afterCloses_(row)) throw new HttpError_(400, 'sequence_closed');
    ctx.db.t('class_sessions').update(row, { sequence: list, updated_at: ctx.now });
    return { ok: true };
  }, true);
}

/** One sequence for everyone in one class, whatever their tags; null puts the class back to each student's tag. Either
 * takes the place of a list of the class's own. */
function setCurriculum_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_SESSION_, body: BODY_.curriculum });
  const row = sessionRow_(ctx, path.session_id);
  if (body.curriculum !== null && curriculumKeys_(ctx).indexOf(body.curriculum) < 0) throw new HttpError_(400, 'no_curriculum');
  const changes = { curriculum: body.curriculum, updated_at: ctx.now };
  if (row.sequence) changes.sequence = null;
  ctx.db.t('class_sessions').update(row, changes);
  return { ok: true, curriculum: body.curriculum };
}

/** The teacher's tag for a student, their level: a key of the curricula tab, whose sequence the student then follows
 * in class, or null to remove it. Kept with the moment it was given (`tag_since`), and the one it replaces with the
 * moment that ended (`tags_before`), for the classes that began before; giving the same tag again changes nothing. */
function setTag_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_USER_, body: BODY_.tag });
  const student = studentRow_(ctx, path.user_id);
  if (body.tag !== null && curriculumKeys_(ctx).indexOf(body.tag) < 0) throw new HttpError_(400, 'no_tag');
  if ((student.tag || null) !== body.tag) {
    const ended = (student.tag || NO_TAG_) + ' until ' + isoTime_(ctx.now);
    ctx.db.t('users').update(student, { tag: body.tag, tag_since: body.tag === null ? null : ctx.now,
      tags_before: student.tags_before ? student.tags_before + ', ' + ended : ended });
  }
  return { ok: true, student: userJson_(student) };
}

/** After class, how each item went for this student. Open while answersOpen_, to one who checked in or whose class it
 * is ([ownClasses_]); a second send replaces the first. Entries with no reaction, no pain and no note
 * are not kept.
 *
 * `seen` names the items whose earlier answers the student's form showed: one of those left out is taken back. An answer
 * the form never showed (given on the student's other phone, say) stays; answered here as well, it keeps what was not
 * said here, its strain above all. An app that sends no `seen` replaces them all. An answer keeps the moment it was
 * first given (`created_at`), a strain the moment it was first marked.
 *
 * Who is asking, the class, whose class it is and the library are read before the lock, as a class sends this all at
 * once; under it, only the tabs it writes, read there for the first time: the check-ins (whether the student checked
 * in) and the practice entries. */
function sessionPractice_(ctx) {
  const user = currentUser_(ctx);
  const { path, body } = ctx.check({ path: PATH_SESSION_, body: BODY_.practice });
  if (user.status !== 'approved') throw new HttpError_(403, 'pending');
  const row = sessionRow_(ctx, path.session_id);
  if (!answersOpen_(row, ctx.now)) throw new HttpError_(400, 'checkin_closed');
  const own = ownClasses_(ctx, user)(row);
  const library = library_(ctx);
  const coming = cameRow_(ctx, user, row);
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this send, with its request id, that had the lock first
    if (kept) return kept;
    const checkins = ctx.db.t('checkins');
    const joined = checkins.rows.some((c) => c.user_id === user.id && c.session_id === row.id && c.phase === 'before');
    if (!(joined || own)) throw new HttpError_(400, 'checkin_closed');
    const said = saidEntries_(body.entries, library);
    // Saying how it went records coming to the class, with no mood before, for one who did not check in.
    if (!joined && said.length) checkins.insert([coming]);
    const table = ctx.db.t('practice');
    const earlier = table.rows.filter((r) => r.user_id === user.id && r.session_id === row.id);
    const shown = (r) => body.seen === null || body.seen.some((s) => s.item === r.item);
    const entries = said.map((e) => {
      const before = earlier.filter((r) => r.item === e.item)[0];
      const more = before && !shown(before) ? before : { reaction: null, pain: 0, note: null };
      const pain = e.pain === 1 || more.pain === 1 ? 1 : 0;
      const marked = pain === 1 && !(before && before.pain === 1); // a strain not marked until now
      return { user_id: user.id, session_id: row.id, item: e.item, reaction: e.reaction === null ? more.reaction : e.reaction, pain: pain,
        note: e.note || more.note, created_at: before && !marked ? before.created_at : ctx.now, item_name: library[e.item].name,
        week: mondayOf_(row.starts_at) };
    });
    table.remove(earlier.filter((r) => shown(r) || said.some((e) => e.item === r.item)));
    let id = table.nextId();
    table.insert(entries.map((e) => Object.assign({ id: id++ }, e)));
    return keepAnswer_(ctx.request, { ok: true, saved: said.length });
  }, true);
}

/** Practice on the student's own: each item with the stopwatch's seconds (an hour at most: a longer hold is kept as
 * an hour), how it went, strain or pain and a note. It ended at the phone's `ended_at` (soloEnd_) and began `minutes`
 * before. Items with nothing timed or said are not kept. Who is asking and the library are read before the lock;
 * under it, only the two tabs it writes, read there for the first time. A send with a request id is written once
 * however late it comes again: the row keeps the id, and a repeat gets the first answer from it. */
function soloPractice_(ctx) {
  const user = member_(ctx);
  const { body } = ctx.check({ body: BODY_.solo });
  const library = library_(ctx);
  const said = saidEntries_(body.entries, library);
  if (!said.length) throw new HttpError_(400, 'nothing_said');
  const ended = soloEnd_(body.ended_at, ctx.now);
  const started = ended - body.minutes * 60000;
  const requestId = ctx.request.requestId || null;
  return ctx.lock(() => {
    const kept = replayed_(ctx.request); // a copy of this send, with its request id, that had the lock first
    if (kept) return kept;
    const solo = ctx.db.t('solo_sessions');
    const table = ctx.db.t('practice');
    const before = requestId && solo.rows.filter((r) => r.user_id === user.id && r.request_id === requestId)[0];
    if (before) {
      return keepAnswer_(ctx.request, { ok: true, id: before.id, saved: table.rows.filter((r) => r.solo_id === before.id).length });
    }
    const row = solo.insert([{ id: solo.nextId(), user_id: user.id, started_at: started, ended_at: ended, request_id: requestId }])[0];
    let id = table.nextId();
    table.insert(said.map((e) => ({ id: id++, user_id: user.id, solo_id: row.id, item: e.item, hold_s: Math.min(e.hold_s || 0, MAX_HOLD_S_) || null,
      reaction: e.reaction, pain: e.pain, note: e.note, created_at: ctx.now, item_name: library[e.item].name, week: mondayOf_(started) })));
    return keepAnswer_(ctx.request, { ok: true, id: row.id, saved: said.length });
  }, true);
}

const SOLO_SKEW_MS_ = 5 * 60000; // how far ahead of the server's clock a phone's may run
const SOLO_LATE_MS_ = 3 * DAY_MS_; // how late a practice may still come with the phone's time

/** When a practice on one's own ended: the phone's time for it (it may have waited days for a connection), when that is
 * a time, not later than now but for a phone's clock running a little ahead, nor older than three days; else now. */
function soloEnd_(endedAt, now) {
  const at = endedAt === null ? NaN : Date.parse(endedAt);
  if (isNaN(at) || at > now + SOLO_SKEW_MS_ || at < now - SOLO_LATE_MS_) return now;
  return Math.min(at, now);
}

/** The entries worth keeping, one per item (the last wins), notes trimmed: those with a reaction, strain or pain, a
 * note or a timed hold. An item outside the library is 400 unknown_item. */
function saidEntries_(entries, library) {
  const byItem = {};
  entries.forEach((e) => {
    if (!library[e.item]) throw new HttpError_(400, 'unknown_item');
    byItem[e.item] = e;
  });
  return Object.keys(byItem).map((k) => byItem[k])
    .map((e) => Object.assign({}, e, { note: e.note === null ? null : e.note.trim() || null }))
    .filter((e) => e.reaction !== null || e.pain === 1 || e.note !== null || Boolean(e.hold_s));
}

/** The Monday (midnight in India) of the week a moment falls in. */
function mondayOf_(ms) {
  const day = istDay_(ms);
  return istMidnight_(day - ((day + 3) % 7));
}

/** How a class went, item by item, for the teacher: the reactions counted (still learning, with effort, steady, at
 * ease), items with strain or pain first, each with who and what they wrote, then the other notes. One whose row the
 * owner deleted is named "A former student", in `lang`. Its items are those of the class's own list, when it has one
 * (`own_sequence`); else of the sequences it covers (`curricula`): the one the teacher chose for it; else those the
 * students who came (checked in, or said how it went) followed in it, in the curricula tab's order; then any other item
 * someone answered, such as a pose taken out of the class after they did; an item the teacher has deleted is there only
 * when someone answered it. Of those who came (`joined`), `came_later` is how
 * many said so only after the class had ended. `curriculum` is the first of them, for an app
 * that shows only one. */
function classReview_(ctx) {
  teacher_(ctx);
  const { path, query } = ctx.check({ path: PATH_SESSION_, query: QUERY_LANG_ });
  const row = sessionRow_(ctx, path.session_id);
  const names = {};
  ctx.db.t('users').rows.forEach((u) => {
    names[u.id] = u.name;
  });
  const nameOf = (id) => names[id] || pick_(TEXT_.former_student, query.lang);
  const plan = sessionCurricula_(ctx)[row.id];
  const entries = ctx.db.t('practice').rows.filter((r) => r.session_id === row.id).sort((a, b) => a.id - b.id);
  const came = ctx.db.t('checkins').rows.filter((c) => c.session_id === row.id && c.phase === 'before');
  const own = ownSequence_(ctx, row, query.lang);
  const theirs = {};
  if (!own && !ownCurriculum_(ctx, row)) {
    const present = {};
    came.forEach((c) => {
      present[c.user_id] = true;
    });
    entries.forEach((e) => {
      present[e.user_id] = true;
    });
    ctx.db.t('users').rows.filter((u) => present[u.id] === true).forEach((u) => {
      theirs[sessionCurricula_(ctx, u)[row.id]] = true;
    });
  }
  const covered = curriculumKeys_(ctx).filter((key) => theirs[key]);
  if (!covered.length && plan) covered.push(plan);
  const { library, items: sequences } = curriculum_(ctx);
  const gone = (item) => library[item].hidden && !entries.some((e) => e.item === item);
  const order = [];
  (own ? [own] : covered.map((key) => sequences[key] || [])).forEach((list) => {
    list.forEach((i) => {
      if (order.indexOf(i.item) < 0 && !gone(i.item)) order.push(i.item);
    });
  });
  entries.forEach((e) => {
    if (order.indexOf(e.item) < 0) order.push(e.item);
  });
  const items = order.map((item) => {
    const mine = entries.filter((e) => e.item === item);
    return {
      item: item,
      reactions: [1, 2, 3, 4].map((n) => mine.filter((e) => e.reaction === n).length),
      pain: mine.filter((e) => e.pain === 1).map((e) => ({ name: nameOf(e.user_id), note: e.note })),
      notes: mine.filter((e) => e.pain !== 1 && e.note).map((e) => ({ name: nameOf(e.user_id), text: e.note })),
    };
  });
  const answered = {};
  entries.forEach((e) => {
    answered[e.user_id] = true;
  });
  return {
    id: row.id,
    starts_at: isoTime_(row.starts_at),
    curriculum: covered.length ? covered[0] : plan,
    curricula: covered,
    own_sequence: own !== null,
    joined: came.length,
    came_later: came.filter((c) => c.created_at > endOf_(row)).length,
    answered: Object.keys(answered).length,
    items: items.filter((i) => i.pain.length).concat(items.filter((i) => !i.pain.length)),
  };
}

// ---------- each student's history per item, and the teacher's feedback on it ----------

/** How one student's practice of one item has gone, worked out in code from its rows: the times in class and on their
 * own, the reaction trend (the first reactions against the latest, up to three of each), the holds timed on their own,
 * strain or pain, the teacher's latest feedback, the student's notes, and every entry and piece of feedback, newest
 * first. [when] gives a row's moment: its class's start, or its solo session's. */
function itemProgress_(item, rows, feedback, when) {
  const entries = rows
    .map((r) => ({ at: when(r), solo: r.solo_id !== null, hold: r.hold_s, reaction: r.reaction, pain: r.pain === 1, note: r.note }))
    .filter((e) => e.at !== null)
    .sort((a, b) => a.at - b.at);
  const holds = entries.filter((e) => e.hold).map((e) => e.hold);
  const said = feedback.slice().sort((a, b) => a.created_at - b.created_at || a.id - b.id);
  const reactions = entries.filter((e) => e.reaction !== null).map((e) => e.reaction);
  const k = Math.min(3, Math.floor(reactions.length / 2));
  const pains = entries.filter((e) => e.pain);
  const latest = said[said.length - 1];
  return {
    item: item,
    in_class: entries.filter((e) => !e.solo).length,
    solo: entries.filter((e) => e.solo).length,
    first: entries.length ? istDate_(entries[0].at) : null,
    last: entries.length ? istDate_(entries[entries.length - 1].at) : null,
    reaction_trend: k ? { early_average: average1_(reactions.slice(0, k)), recent_average: average1_(reactions.slice(-k)), each: k } : null,
    holds: holds.length ? { recent_seconds: holds[holds.length - 1], longest_seconds: Math.max.apply(null, holds) } : null,
    strain_or_pain: { times: pains.length, last: pains.length ? istDate_(pains[pains.length - 1].at) : null },
    teacher_said: latest ? { date: istDate_(latest.created_at), text: latest.text } : null,
    your_notes: entries.filter((e) => e.note).slice(-5).map((e) => ({ date: istDate_(e.at), text: e.note })),
    entries: entries.slice().reverse().map((e) => ({ date: istDate_(e.at), at: isoTime_(e.at), kind: e.solo ? 'solo' : 'class', hold_s: e.hold,
      reaction: e.reaction, pain: e.pain ? 1 : 0, note: e.note })),
    feedback: said.slice().reverse().map((f) => ({ date: istDate_(f.created_at), at: isoTime_(f.created_at), text: f.text })),
  };
}

/** Each item one student has practised or had feedback on: {item: progress}. */
function progressByItem_(ctx, userId) {
  const rows = {};
  const feedback = {};
  ctx.db.t('practice').rows.forEach((r) => {
    if (r.user_id === userId) (rows[r.item] || (rows[r.item] = [])).push(r);
  });
  ctx.db.t('asana_feedback').rows.forEach((f) => {
    if (f.student_id === userId) (feedback[f.item] || (feedback[f.item] = [])).push(f);
  });
  const sessions = sessionsById_(ctx);
  const solos = {};
  ctx.db.t('solo_sessions').rows.forEach((s) => {
    if (s.user_id === userId) solos[s.id] = s;
  });
  const when = (r) => {
    const at = r.solo_id !== null ? solos[r.solo_id] && solos[r.solo_id].started_at : sessions[r.session_id] && sessions[r.session_id].starts_at;
    return at === undefined ? null : at;
  };
  const out = {};
  Object.keys(rows).concat(Object.keys(feedback)).forEach((item) => {
    if (!out[item]) out[item] = itemProgress_(item, rows[item] || [], feedback[item] || [], when);
  });
  return out;
}

/** For the Practice tab: each item with its counts and trend. What needs attention comes first: items with strain or
 * pain, then those the teacher wrote on (the latest first), then the rest, the most practised first. */
function itemList_(ctx, userId) {
  const all = progressByItem_(ctx, userId);
  return {
    items: Object.keys(all).map((item) => {
      const p = all[item];
      return { item: item, in_class: p.in_class, solo: p.solo, last: p.last, reaction_trend: p.reaction_trend,
        pain_times: p.strain_or_pain.times, teacher_said: p.teacher_said ? p.teacher_said.date : null };
    }).sort((a, b) => (b.pain_times > 0) - (a.pain_times > 0) || (b.teacher_said || '').localeCompare(a.teacher_said || '') ||
      b.in_class + b.solo - a.in_class - a.solo || a.item.localeCompare(b.item)),
  };
}

function oneItem_(ctx, userId, item) {
  return progressByItem_(ctx, userId)[item] || itemProgress_(item, [], [], () => null);
}

/** The student the teacher asks about, or 404 no_student (also when two rows share the id: userById_). */
function studentRow_(ctx, id) {
  const student = userById_(ctx.db.t('users').rows, id);
  if (!student || student.role !== 'student') throw new HttpError_(404, 'no_student');
  return student;
}

function myItems_(ctx) {
  return itemList_(ctx, member_(ctx).id);
}

function myItem_(ctx) {
  const user = member_(ctx);
  const { path } = ctx.check({ path: PATH_ITEM_ });
  return oneItem_(ctx, user.id, path.item);
}

function studentItems_(ctx) {
  teacher_(ctx);
  const { path } = ctx.check({ path: PATH_USER_ });
  return itemList_(ctx, studentRow_(ctx, path.user_id).id);
}

function studentItem_(ctx) {
  teacher_(ctx);
  const { path } = ctx.check({ path: Object.assign({}, PATH_USER_, PATH_ITEM_) });
  return oneItem_(ctx, studentRow_(ctx, path.user_id).id, path.item);
}

/** The teacher's word to one student about one item; the student sees it with that item's history. */
function itemFeedback_(ctx) {
  teacher_(ctx);
  const { path, body } = ctx.check({ path: PATH_USER_, body: BODY_.itemFeedback });
  const student = studentRow_(ctx, path.user_id);
  if (!curriculum_(ctx).library[body.item]) throw new HttpError_(400, 'unknown_item');
  const table = ctx.db.t('asana_feedback');
  const row = table.insert([{ id: table.nextId(), student_id: student.id, item: body.item, text: body.text.trim(), created_at: ctx.now }])[0];
  return { ok: true, id: row.id };
}
