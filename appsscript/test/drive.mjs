// A stand-in for the parts of Google Drive the clips use, with no Google account: the API calls the script makes
// (UrlFetchApp), the upload address the phone sends the file to, and the public download address the player reads.
// scripts/dev_drive.mjs serves the last two over HTTP for the app.
//
// Seen at Google on 1 January 2027, by requests without an account, and answered the same here:
//   download, a Range        206, accept-ranges: bytes, content-type: application/octet-stream, content-disposition:
//                            attachment, cache-control: private, max-age=0, content-range
//   download, past the end   416, an HTML page
//   download, no such file   404, an HTML page
//   upload, no such session  404, "Not Found"
//   API call, no token       401
// From Google's guide to uploads: 200 with the file's JSON once it is whole; 308 with a Range of what has arrived, or
// without one when nothing has; a status query is an empty PUT with "Content-Range: bytes */<size>". Our guesses: a
// broken upload keeps whole blocks of 256 KB, a PUT that leaves a gap is a 400, and a file not shared by link is a 404.
import { randomBytes } from 'node:crypto';

export const BLOCK = 256 * 1024;
const FILES = 'https://www.googleapis.com/drive/v3/files';
const UPLOAD = 'https://www.googleapis.com/upload/drive/v3/files';
const DOWNLOAD = 'https://drive.usercontent.google.com/download';
const LINK_ID = 'anyoneWithLink';

const id = (n) => randomBytes(n).toString('base64url');
const json = (status, body, headers = {}) => ({ status, headers: { 'Content-Type': 'application/json; charset=UTF-8', ...headers }, body: JSON.stringify(body) });
const page = (status) => ({ status, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-cache, no-store, max-age=0, must-revalidate' },
  body: '<html><body>Google Drive: ' + status + '</body></html>' });
const refused = (status, reason) => json(status, { error: { code: status, message: reason, errors: [{ domain: 'global', reason }] } });

export class FakeDrive {
  constructor() {
    this.token = 'ya29.' + id(30); // the script's own; no answer to a phone may carry it
    this.files = new Map(); // id -> {id, name, mimeType, parents, bytes, trashed, permissions}
    this.sessions = new Map(); // upload_id -> {file, size, received: [Buffer], length}
    this.calls = []; // each API call, "post /files" and so on
    this.failures = []; // [pattern, status, reason] of API calls to refuse, each once
  }

  // ---------- the API, as UrlFetchApp calls it ----------

  fetch(url, { method = 'get', headers = {}, payload } = {}) {
    const answer = this.api(method.toLowerCase(), new URL(url), headers, payload ? JSON.parse(payload) : {});
    return { getResponseCode: () => answer.status, getContentText: () => answer.body || '', getHeaders: () => answer.headers };
  }

  api(method, url, headers, body) {
    const path = (url.origin + url.pathname).replace(UPLOAD, '/upload').replace(FILES, '/files');
    const call = method + ' ' + path;
    this.calls.push(call);
    if (headers.Authorization !== 'Bearer ' + this.token) return refused(401, 'required');
    const failure = this.failures.findIndex(([pattern]) => pattern.test(call));
    if (failure >= 0) return refused(...this.failures.splice(failure, 1)[0].slice(1));
    if (call === 'get /files/generateIds') return json(200, { ids: [id(24)] });
    if (call === 'post /upload' && url.searchParams.get('uploadType') === 'resumable') {
      const session = id(40);
      this.sessions.set(session, { file: body, size: Number(headers['X-Upload-Content-Length']), received: [], length: 0 });
      return { status: 200, headers: { Location: UPLOAD + '?uploadType=resumable&upload_id=' + session }, body: '' };
    }
    if (call === 'post /files') return json(200, { id: this.add({ id: id(24), ...body }).id });
    const [, fileId, rest] = /^\/files\/([^/]+)(\/.*)?$/.exec(path) || [];
    const file = this.files.get(fileId);
    if (!file) return refused(404, 'notFound');
    if (method === 'get' && !rest) {
      const all = { id: file.id, name: file.name, mimeType: file.mimeType, trashed: file.trashed, size: String(file.bytes.length) };
      return json(200, Object.fromEntries((url.searchParams.get('fields') || 'id,name,mimeType').split(',').map((f) => [f, all[f]])));
    }
    if (method === 'patch' && !rest) return json(200, { id: Object.assign(file, body).id });
    if (method === 'post' && rest === '/permissions') {
      file.permissions = [{ id: LINK_ID, ...body }];
      return json(200, { id: LINK_ID });
    }
    if (method === 'delete' && rest === '/permissions/' + LINK_ID && file.permissions.length) {
      file.permissions = [];
      return { status: 204, headers: {}, body: '' };
    }
    return refused(404, 'notFound');
  }

  add(file) {
    this.files.set(file.id, { trashed: false, permissions: [], bytes: Buffer.alloc(0), ...file });
    return this.files.get(file.id);
  }

  // ---------- the upload address: no token, the session is the permission ----------

  /** A PUT as its headers arrive: {answer} at once, or {session} to append() the body's chunks to and then end(). */
  put(sessionId, contentRange) {
    const session = this.sessions.get(sessionId);
    if (!session) return { answer: { status: 404, headers: { 'Content-Type': 'text/plain; charset=utf-8' }, body: 'Not Found' } };
    if (/^bytes \*\//.test(contentRange || '')) return { answer: this.end(session) };
    const from = contentRange ? Number(/^bytes (\d+)-/.exec(contentRange)[1]) : 0;
    if (from !== session.length) return { answer: refused(400, 'badRequest') };
    return { session };
  }

  append(session, chunk) {
    session.received.push(chunk);
    session.length += chunk.length;
  }

  /** The connection broke: whole blocks stay. */
  cut(session) {
    const kept = Buffer.concat(session.received).subarray(0, Math.floor(session.length / BLOCK) * BLOCK);
    Object.assign(session, { received: [kept], length: kept.length });
  }

  /** What the upload answers as it stands. */
  end(session) {
    if (session.length > session.size) return refused(400, 'badRequest');
    if (session.length < session.size) {
      return { status: 308, headers: { 'Content-Length': 0, ...(session.length && { Range: 'bytes=0-' + (session.length - 1) }) }, body: '' };
    }
    const file = this.files.get(session.file.id) || this.add({ ...session.file, bytes: Buffer.concat(session.received) });
    return json(200, { kind: 'drive#file', id: file.id, name: file.name, mimeType: file.mimeType });
  }

  /** A whole PUT at once, for the tests. */
  upload(uploadUrl, bytes, contentRange) {
    const { answer, session } = this.put(new URL(uploadUrl).searchParams.get('upload_id'), contentRange);
    if (answer) return answer;
    this.append(session, bytes);
    return this.end(session);
  }

  // ---------- the download address: anyone with the link ----------

  /** The public download of a file, whole or a Range: {status, headers, body}. A file in the trash is still served
   * while its link is open, as Drive does. */
  download(url, range) {
    const file = url.startsWith(DOWNLOAD) && this.files.get(new URL(url).searchParams.get('id'));
    if (!file || !file.permissions.some((p) => p.type === 'anyone')) return page(404);
    const size = file.bytes.length;
    const headers = { 'Content-Type': 'application/octet-stream', 'Content-Disposition': 'attachment; filename="' + file.name + '"',
      'Accept-Ranges': 'bytes', 'Cache-Control': 'private, max-age=0', 'X-Content-Type-Options': 'nosniff' };
    const asked = /^bytes=(\d+)-(\d*)$/.exec(range || '');
    if (!asked) return { status: 200, headers: { ...headers, 'Content-Length': size }, body: file.bytes };
    const from = Number(asked[1]);
    const to = Math.min(asked[2] ? Number(asked[2]) : size - 1, size - 1);
    if (from >= size) return page(416);
    return { status: 206, headers: { ...headers, 'Content-Length': to - from + 1, 'Content-Range': 'bytes ' + from + '-' + to + '/' + size },
      body: file.bytes.subarray(from, to + 1) };
  }
}
