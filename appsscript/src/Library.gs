// ---------- Library: the teacher's own poses, and what each one is good for ----------
// An item of the library tab has three lists for people to read: the body parts it works on, its benefits and its
// cautions. Drafts of them come with this code (POSE_INFO, from content/pose_info.json) for the teacher to check. Only the
// teacher sees a draft, or a list saved on an item not confirmed yet; students are given an item's lists once the teacher
// has confirmed it (`info_at`), so no list of the library reaches them unread.
//
// A list is kept one entry a line, in a column for each language. What the teacher types is in one language: it empties
// the other two, which then show it as typed, so the languages never say different things. A list saved empty is "-", so
// the draft does not come back in its place.
//
// A deleted item is hidden, not removed: it leaves the sequences and the classes to come, and its row stays, for its name
// in past practice.

const INFO_ = ['body_parts', 'benefits', 'cautions'];
const NO_ENTRIES_ = '-';

/** The library tab's column for one of INFO_ in `lang`: `benefits`, `benefits_hi`, `benefits_mr`. */
function infoColumn_(list, lang) {
  return lang === 'en' ? list : list + '_' + lang;
}

/** An item's three lists, each by language, as its row holds them; while it is not confirmed, the draft of one the row
 * says nothing of. */
function itemInfo_(row) {
  const draft = row.info_at === null ? POSE_INFO.items[row.key] : null;
  const out = {};
  INFO_.forEach((list) => {
    const saved = LANGS_.some((lang) => row[infoColumn_(list, lang)]);
    out[list] = {};
    LANGS_.forEach((lang) => {
      const lines = row[infoColumn_(list, lang)].split('\n').map((line) => line.trim()).filter((line) => line && line !== NO_ENTRIES_);
      out[list][lang] = saved || !draft ? lines : (draft[list] || {})[lang] || [];
    });
  });
  return out;
}

/** A list in `lang`; typed in another language alone, as typed. */
function infoIn_(texts, lang) {
  return [lang].concat(LANGS_).map((l) => texts[l]).filter((entries) => entries.length)[0] || [];
}

/** The cells of one list: `texts` by language, one left out emptied. */
function infoCells_(list, texts) {
  const cells = {};
  LANGS_.forEach((lang) => {
    cells[infoColumn_(list, lang)] = (texts[lang] || []).join('\n');
  });
  if (LANGS_.every((lang) => !cells[infoColumn_(list, lang)])) cells[list] = NO_ENTRIES_;
  return cells;
}

/** The entries of a list as sent, each on one line, without the empty ones. */
function typedEntries_(entries) {
  return entries.map((entry) => entry.replace(/\s+/g, ' ').trim()).filter((entry) => entry);
}

/** An item for the teacher, its lists as they are or as the draft has them, and the curricula whose sequence has it. */
function teacherItem_(ctx, row, lang) {
  const info = itemInfo_(row);
  const out = { key: row.key, type: row.type, level: row.level, sanskrit: row.sanskrit, name: row.name, english: row.english };
  INFO_.forEach((list) => {
    out[list] = infoIn_(info[list], lang);
  });
  const places = ctx.db.t('curriculum_items').rows.filter((i) => i.item === row.key).map((i) => i.curriculum);
  return Object.assign(out, { confirmed: row.info_at !== null, used_in: curriculumKeys_(ctx).filter((key) => places.indexOf(key) >= 0) });
}

function teacherLibrary_(ctx) {
  teacher_(ctx);
  const { query } = ctx.check({ query: QUERY_LANG_ });
  return { items: ctx.db.t('library').rows.filter((r) => r.key && !r.hidden).map((r) => teacherItem_(ctx, r, query.lang)) };
}

/** The item with this key that the teacher has not deleted, or 404 no_item. */
function itemRow_(ctx, key) {
  const row = library_(ctx)[key];
  if (!row || row.hidden) throw new HttpError_(404, 'no_item');
  return row;
}

/** A new item. The lists sent with it are the teacher's own words, so one that has any is confirmed from the start. */
function createItem_(ctx) {
  teacher_(ctx);
  const { query, body } = ctx.check({ query: QUERY_LANG_, body: BODY_.item });
  const cells = { type: body.type, level: 1, name: typedName_(body.name), english: body.english.trim(), sanskrit: body.sanskrit.trim(), hidden: null };
  const typed = INFO_.filter((list) => typedEntries_(body[list]).length);
  INFO_.forEach((list) => Object.assign(cells, typed.length ? infoCells_(list, { [query.lang]: typedEntries_(body[list]) }) : {}));
  const table = ctx.db.t('library');
  const row = sameRow_(table.rows, cells) || table.insert([Object.assign({ key: newItemKey_(cells, table.rows),
    source: 'Added by the teacher in the app', info_at: typed.length ? ctx.now : null }, cells)])[0];
  return { item: teacherItem_(ctx, row, query.lang) };
}

/** A key of the item's own, from its name ("Ashtanga Namaskara" is ashtanga_namaskara), or its type for a name with no
 * Latin letters. One already taken, by a deleted item too, gets "_x2": in a class's own list (ownSequence_) a number that
 * stands alone after a name is an amount. */
function newItemKey_(item, rows) {
  const base = foldName_(item.name).replace(/[^a-z0-9]+/g, '_').replace(/^_+|_+$/g, '').slice(0, 30) || item.type;
  let key = base;
  for (let n = 2; rows.some((r) => r.key === key); n++) key = base + '_x' + n;
  return key;
}

/** Changes an item: what is left out stays. A list changed on a confirmed item is the students' at once; on any other it
 * waits for the teacher to confirm the item (confirmItem_). One sent back as it was shown, in one language, leaves the
 * others. */
function updateItem_(ctx) {
  teacher_(ctx);
  const { path, query, body } = ctx.check({ path: PATH_KEY_, query: QUERY_LANG_, body: BODY_.itemChanges });
  const row = itemRow_(ctx, path.key);
  const info = itemInfo_(row);
  const cells = {};
  if (body.type !== null) cells.type = body.type;
  if (body.name !== null) cells.name = typedName_(body.name);
  if (body.english !== null) cells.english = body.english.trim();
  if (body.sanskrit !== null) cells.sanskrit = body.sanskrit.trim();
  INFO_.filter((list) => body[list] !== null).forEach((list) => {
    const entries = typedEntries_(body[list]);
    if (entries.join('\n') !== infoIn_(info[list], query.lang).join('\n')) Object.assign(cells, infoCells_(list, { [query.lang]: entries }));
  });
  ctx.db.t('library').update(row, cells);
  return { item: teacherItem_(ctx, row, query.lang) };
}

/** The teacher has read the item's three lists: they are written as they stand, saved or draft, in every language, and
 * students see them from now. */
function confirmItem_(ctx) {
  teacher_(ctx);
  const { path, query } = ctx.check({ path: PATH_KEY_, query: QUERY_LANG_ });
  const row = itemRow_(ctx, path.key);
  if (row.info_at === null) {
    const info = itemInfo_(row);
    ctx.db.t('library').update(row, INFO_.reduce((cells, list) => Object.assign(cells, infoCells_(list, info[list])), { info_at: ctx.now }));
  }
  return { item: teacherItem_(ctx, row, query.lang) };
}

/** Deletes an item, and takes its clip off the app as removeClip_ does: the lock first, then Google. Deleting it again
 * changes nothing. */
function deleteItem_(ctx) {
  teacher_(ctx);
  const { path } = ctx.check({ path: PATH_KEY_ });
  ctx.lock(() => {
    const row = library_(ctx)[path.key];
    if (!row) throw new HttpError_(404, 'no_item');
    if (!row.hidden) ctx.db.t('library').update(row, { hidden: 1 });
    takeOffClip_(ctx, path.key);
  });
  closeClips_(ctx);
  return { ok: true };
}
