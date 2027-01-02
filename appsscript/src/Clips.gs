// ---------- Clips: the teacher's short teaching clips, kept in the studio's Google Drive ----------
//
// The video itself never passes through this script. startClip_ opens a resumable upload at Google with the script's own
// permission and gives the phone only that upload's address, which takes one file of the announced size and nothing
// else; the phone sends the bytes straight to Google. finishClip_ looks the file up, lets anyone with its link read it,
// and makes it the item's clip. Students' phones then play the link, which GET /clips gives to members only.
//
// The script's OAuth token opens the studio's Sheet as well, so it goes in a header to Google and nowhere else: never in
// an answer, a log or an address.
//
// A file in Drive's trash can still be opened by whoever has its link until Drive deletes it, so a clip that is replaced
// or removed has its link closed first and is then put in the trash, where the owner can find it for 30 days.
//
// A clip's row in the clips tab is `uploading`, then `live`, then `closing` (no longer shown, its file still to be taken
// away) and `removed`. A file Drive would not take away stays `closing` and is tried again at the next change.

const DRIVE_FILES_ = 'https://www.googleapis.com/drive/v3/files';
const DRIVE_UPLOAD_ = 'https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable';
const CLIP_LINK_ = 'https://drive.usercontent.google.com/download?export=download&confirm=t&id=';
const CLIP_TYPE_ = 'video/mp4';
const CLIPS_FOLDER_ = 'Satt Chitt Anand clips';
const CLIPS_FOLDER_KEY_ = 'clips_folder'; // in the script properties: the folder's id in Drive

/** The clips to show, one per item of the library at most, for members. */
function clips_(ctx) {
  member_(ctx);
  return { clips: ctx.db.rows('clips').filter((c) => c.state === 'live').map(clipJson_) };
}

/** Opens an upload for an item's clip: `upload_url` is where the phone PUTs the file, good for a week. */
function startClip_(ctx) {
  teacher_(ctx);
  const { body } = ctx.check({ body: BODY_.clip });
  const item = library_(ctx)[body.item];
  if (!item || item.hidden) throw new HttpError_(400, 'unknown_item');
  const folder = clipsFolder_();
  // The id is Google's, asked for first, so the file is known here even when the phone never hears that it arrived.
  const fileId = drive_('get', DRIVE_FILES_ + '/generateIds?count=1&space=drive').json.ids[0];
  const opened = drive_('post', DRIVE_UPLOAD_,
    { id: fileId, name: item.name + ' ' + istDate_(ctx.now) + '.mp4', mimeType: CLIP_TYPE_, parents: [folder] },
    { 'X-Upload-Content-Type': CLIP_TYPE_, 'X-Upload-Content-Length': String(body.bytes) });
  return ctx.lock(() => {
    const clips = ctx.db.t('clips');
    const row = clips.insert([{ id: clips.nextId(), item: body.item, state: 'uploading', file_id: fileId, bytes: body.bytes, created_at: ctx.now }])[0];
    return { id: row.id, upload_url: opened.headers.location };
  });
}

/** The file has arrived: shares it by link and makes it the item's clip, in place of the one before. Asked again, it
 * answers as it did. One removed since, or whose item was deleted since, is not shown; when that happened while this was at
 * Google, its link is closed again. */
function finishClip_(ctx) {
  teacher_(ctx);
  const { path } = ctx.check({ path: PATH_CLIP_ });
  const clip = clipRow_(ctx, path.clip_id);
  if (clip.state === 'live') return { clip: clipJson_(clip) };
  if (clip.state !== 'uploading' || isDeleted_(ctx, clip.item)) throw new HttpError_(404, 'no_clip');
  const file = drive_('get', DRIVE_FILES_ + '/' + clip.file_id + '?fields=size,mimeType,trashed', null, null, [404]);
  const arrived = file.status === 200 && !file.json.trashed && Number(file.json.size) === clip.bytes && file.json.mimeType === CLIP_TYPE_;
  if (!arrived) throw new HttpError_(409, 'clip_not_arrived');
  const link = drive_('post', DRIVE_FILES_ + '/' + clip.file_id + '/permissions?fields=id',
    { type: 'anyone', role: 'reader', allowFileDiscovery: false }).json.id;
  const shown = ctx.lock(() => {
    const row = clipRow_(ctx, path.clip_id);
    if (row.state === 'live') return clipJson_(row); // another copy of this request was first
    const wanted = row.state === 'uploading' && !isDeleted_(ctx, row.item);
    if (wanted) takeOffClip_(ctx, row.item);
    ctx.db.t('clips').update(row, { state: wanted ? 'live' : 'closing', link_id: link, changed_at: ctx.now });
    return wanted ? clipJson_(row) : null;
  });
  closeClips_(ctx);
  if (!shown) throw new HttpError_(404, 'no_clip');
  return { clip: shown };
}

/** Takes a clip off the item: no phone is given it from now on, and its link stops working. */
function removeClip_(ctx) {
  teacher_(ctx);
  const { path } = ctx.check({ path: PATH_CLIP_ });
  ctx.lock(() => {
    const row = clipRow_(ctx, path.clip_id);
    if (row.state === 'live') ctx.db.t('clips').update(row, { state: 'closing', changed_at: ctx.now });
  });
  closeClips_(ctx);
  return { ok: true };
}

/** Whether the teacher has deleted this item of the library (deleteItem_). */
function isDeleted_(ctx, item) {
  const row = library_(ctx)[item];
  return Boolean(row && row.hidden);
}

/** Under the lock: no phone is given the item's clip from now on, if it has one. closeClips_ then closes its link. */
function takeOffClip_(ctx, item) {
  ctx.db.rows('clips').filter((c) => c.item === item && c.state === 'live')
    .forEach((c) => ctx.db.t('clips').update(c, { state: 'closing', changed_at: ctx.now }));
}

function clipJson_(clip) {
  return { id: clip.id, item: clip.item, url: CLIP_LINK_ + clip.file_id, bytes: clip.bytes, updated_at: isoTime_(clip.changed_at) };
}

function clipRow_(ctx, id) {
  const row = ctx.db.rows('clips').filter((c) => c.id === id)[0];
  if (!row) throw new HttpError_(404, 'no_clip');
  return row;
}

/** Closes the link of each `closing` clip and puts its file in the trash, outside the lock, as Google takes its time. A
 * file that is gone already counts as done; any other failure is logged and left for the next change. */
function closeClips_(ctx) {
  ctx.db.rows('clips').filter((c) => c.state === 'closing').forEach((clip) => {
    const file = DRIVE_FILES_ + '/' + clip.file_id;
    try {
      drive_('delete', file + '/permissions/' + clip.link_id, null, null, [404]);
      drive_('patch', file, { trashed: true }, null, [404]);
    } catch (err) {
      return;
    }
    ctx.lock(() => ctx.db.t('clips').update(clipRow_(ctx, clip.id), { state: 'removed' }));
  });
}

/** The id of the folder the clips go in, made by the script on first use, and again if the owner has deleted it. */
function clipsFolder_() {
  const props = PropertiesService.getScriptProperties();
  const id = props.getProperty(CLIPS_FOLDER_KEY_);
  if (id) {
    const folder = drive_('get', DRIVE_FILES_ + '/' + id + '?fields=trashed', null, null, [404]);
    if (folder.status === 200 && !folder.json.trashed) return id;
  }
  const made = drive_('post', DRIVE_FILES_ + '?fields=id', { name: CLIPS_FOLDER_, mimeType: 'application/vnd.google-apps.folder' }).json.id;
  props.setProperty(CLIPS_FOLDER_KEY_, made);
  return made;
}

/** One call to the Drive API with the script's own permission: {status, json, headers by lower-case name}. A status other
 * than 2xx and those in `allowed` is an error the app words: drive_full, or drive_failed with the reason in the
 * execution log. */
function drive_(method, url, body, headers, allowed) {
  const options = { method: method, muteHttpExceptions: true, headers: Object.assign({ Authorization: 'Bearer ' + ScriptApp.getOAuthToken() }, headers) };
  if (body) Object.assign(options, { contentType: 'application/json; charset=UTF-8', payload: JSON.stringify(body) });
  const response = UrlFetchApp.fetch(url, options);
  const status = response.getResponseCode();
  const text = response.getContentText();
  if ((status < 200 || status > 299) && (allowed || []).indexOf(status) < 0) {
    console.error('Drive %s %s: %s %s', method, url.split('?')[0], status, text.slice(0, 500));
    throw new HttpError_(502, text.indexOf('storageQuotaExceeded') >= 0 ? 'drive_full' : 'drive_failed');
  }
  const named = {};
  const given = response.getHeaders();
  Object.keys(given).forEach((name) => {
    named[name.toLowerCase()] = given[name];
  });
  return { status: status, json: status < 300 && text ? JSON.parse(text) : null, headers: named };
}
