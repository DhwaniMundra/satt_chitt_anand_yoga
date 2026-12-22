// ---------- Intake: a student's answers about themselves, for the teacher ----------
// Age, height, weight, food habits, pain or conditions, and a self-assessment of a few asanas (in content/studio.json).
// Every answer is optional: to sign up a student gives a name, a number and the batch they prefer, and the rest when
// they wish. Health data: only the student and the teacher read it, its tabs are hidden, and the Dashboard shows it
// only as counts.

const PAIN_AREAS_ = ['knee', 'back', 'neck', 'shoulder', 'hip', 'other'];

/** A student's intake for the app, each answer null where they gave none, with the tag it points to; null before they
 * send any. */
function intakeOf_(ctx, user) {
  const row = ctx.db.t('intake').rows.filter((r) => r.user_id === user.id)[0];
  if (!row) return null;
  const ratings = ctx.db.t('intake_ratings').rows.filter((r) => r.user_id === user.id)
    .map((r) => ({ item: r.item, reaction: r.reaction, pain: r.pain }));
  const pain = painAreas_(row.pain);
  return {
    age: row.age, height_cm: row.height_cm, weight_kg: row.weight_kg, food: row.food || null, meals: row.meals, pain: pain,
    pain_note: row.pain_note, ratings: ratings, updated_at: isoTime_(row.updated_at),
    suggested_batch: suggestedBatch_(ctx, user, pain, ratings), suggested_tag: suggestedTag_(ctx, pain, ratings),
  };
}

function painAreas_(text) {
  return String(text || '').split(',').map((a) => a.trim().toLowerCase()).filter((a) => a);
}

/** The level the answers point to: any pain, pain_management; four or more poses of the self-assessment steady or at
 * ease, intermediate; else beginner. Never advanced, which is the teacher's call. */
function levelOf_(pain, ratings) {
  const easy = ratings.filter((r) => r.reaction !== null && r.reaction >= 3).length;
  return pain.length || ratings.some((r) => r.pain === 1) ? 'pain_management' : easy >= 4 ? 'intermediate' : 'beginner';
}

/** The tag the answers point to, for the teacher to give or not: their level (levelOf_), when the curricula tab has a
 * sequence of that name; null when they said nothing of pain or of the poses, which is no ground for one. */
function suggestedTag_(ctx, pain, ratings) {
  if (!pain.length && !ratings.length) return null;
  const level = levelOf_(pain, ratings);
  return curriculumKeys_(ctx).indexOf(level) >= 0 ? level : null;
}

/** For the apps before v1.1, which preselect it when the teacher places a student: on a Sheet that still has the level
 * batches, the one the answers point to (levelOf_), as before; else the batch the student asked for; else the first
 * open one. */
function suggestedBatch_(ctx, user, pain, ratings) {
  const batches = batches_(ctx);
  const open = (key) => Boolean(key) && Boolean(batches[key]) && batches[key].open;
  const level = levelOf_(pain, ratings);
  return open(level) ? level : open(user.preferred_batch) ? user.preferred_batch : openBatches_(batches)[0] || null;
}

function myIntake_(ctx) {
  return { intake: intakeOf_(ctx, currentUser_(ctx)) };
}

/** A student's intake, whenever they wish, waiting to be placed or not, each answer given or left out; a second send
 * replaces the first, so the app sends what stands, not what changed. Only its writes
 * hold the lock: the two intake tabs, read there for the first time in the request, the student's row changed in
 * place and their self-assessment rows written over in place (emptied when there are fewer, added at the end when
 * there are more), a handful of calls with no row deleted, so a class sending theirs at once is not kept waiting. */
function saveIntake_(ctx) {
  const user = currentUser_(ctx);
  if (user.role !== 'student') throw new HttpError_(403, 'students_only');
  const { body } = ctx.check({ body: BODY_.intake });
  const pain = painAreas_(body.pain);
  if (pain.some((a) => PAIN_AREAS_.indexOf(a) < 0)) throw new HttpError_(400, 'bad_pain_area');
  const asked = STUDIO.intake.assessment.map((a) => a.item);
  const byItem = {};
  (body.ratings || []).forEach((r) => {
    if (asked.indexOf(r.item) < 0) throw new HttpError_(400, 'unknown_item');
    byItem[r.item] = r;
  });
  const trimmed = (text) => (text === null ? null : text.trim() || null);
  const values = { age: body.age, height_cm: body.height_cm, weight_kg: body.weight_kg, food: body.food, meals: trimmed(body.meals),
    pain: pain.join(', ') || null, pain_note: trimmed(body.pain_note), updated_at: ctx.now };
  const said = Object.keys(byItem).map((k) => byItem[k]).filter((r) => r.reaction !== null || r.pain === 1)
    .map((r) => ({ user_id: user.id, item: r.item, reaction: r.reaction, pain: r.pain }));
  ctx.lock(() => {
    const table = ctx.db.t('intake');
    const row = table.rows.filter((r) => r.user_id === user.id)[0];
    if (row) table.update(row, values);
    else table.insert([Object.assign({ user_id: user.id }, values)]);
    const ratings = ctx.db.t('intake_ratings');
    const before = ratings.rows.filter((r) => r.user_id === user.id);
    ratings.rewrite(before.map((r, i) => [r, said[i] || null]));
    ratings.insert(said.slice(before.length));
  }, true);
  return { intake: intakeOf_(ctx, user) };
}
