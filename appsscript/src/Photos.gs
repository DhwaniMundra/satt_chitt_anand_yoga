// ---------- Photos: a student's own picture, given to that student and the teacher alone ----------
// A small square JPEG, as base64 in a cell of the hidden photos tab: never a file in Drive, nor an address anyone could
// open. With a photo in every row the tab is far heavier than the others, so only the routes here read it; the other
// answers say that there is a photo by its moment (`photo_at`, kept in the users tab), and the app asks for the ones it
// has not kept yet.

const JPEG_ = /^\/9j\/[A-Za-z0-9+/]+={0,2}$/; // base64 of a file that begins as every JPEG does, FF D8 FF

/** The student's photo, set or (null) removed. */
function savePhoto_(ctx) {
  const user = currentUser_(ctx);
  if (user.role !== 'student') throw new HttpError_(403, 'students_only');
  const { body } = ctx.check({ body: BODY_.photo });
  const jpeg = body.jpeg;
  if (jpeg !== null && (jpeg.length % 4 !== 0 || !JPEG_.test(jpeg))) throw new HttpError_(400, 'bad_photo');
  const before = photoOf_(ctx, user);
  const photo = { user_id: user.id, jpeg: jpeg, updated_at: ctx.now };
  if (jpeg === null) {
    if (before) ctx.db.t('photos').remove([before]);
  } else if (before) ctx.db.t('photos').update(before, photo);
  else ctx.db.t('photos').insert([photo]);
  ctx.db.t('users').update(user, { photo_at: jpeg === null ? null : ctx.now });
  return { photo_at: userJson_(user).photo_at };
}

function myPhoto_(ctx) {
  const photo = photoOf_(ctx, currentUser_(ctx));
  return photo ? { jpeg: photo.jpeg, photo_at: isoTime_(photo.updated_at) } : { jpeg: null, photo_at: null };
}

/** The photos of the students asked for ("3,8"), for the teacher; one without a photo is left out. */
function studentPhotos_(ctx) {
  teacher_(ctx);
  const { query } = ctx.check({ query: { ids: F_.str(REQUIRED_) } });
  const ids = query.ids.split(',').map(Number);
  return { photos: ctx.db.rows('photos').filter((p) => ids.indexOf(p.user_id) >= 0)
    .map((p) => ({ user_id: p.user_id, jpeg: p.jpeg, photo_at: isoTime_(p.updated_at) })) };
}

function photoOf_(ctx, user) {
  return ctx.db.rows('photos').filter((p) => p.user_id === user.id)[0];
}
