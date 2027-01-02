// The dev backend's Google Drive: the fake of appsscript/test/drive.mjs over HTTP, so a clip can be uploaded from the
// app, streamed and downloaded on the emulator with no Google account. PUT /upload/drive/v3/files is the upload address
// and GET /download the public download, with the status codes and headers Google sends. Google's addresses in the
// backend's answers are rewritten to this server's (localAddresses). Files are kept in <data file>.drive/.
//
// POST /dev/drive sets the network, and answers with what the files have cost since the last call:
//   {"kbps": 800}                                uploads and downloads at that speed; 0 for full speed
//   {"drop": "upload", "after_kb": 700}          the next upload breaks after that much ("download" likewise; "times": 2
//                                                for the next two)
//   {"pages": 2}                                 the next two downloads get a web page instead, with status 200: our guess
//                                                at how Drive says a file was downloaded too often that day
//   {"delay_ms": 900}                            each answer waits that long first, as Google's first byte does
//   answer: {"uploads": [...], "downloads": [{"range", "status", "sent", "broken"}], "sent": <bytes served in all>}
import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const GOOGLE = ['https://www.googleapis.com/', 'https://drive.usercontent.google.com/'];
const TICK_MS = 50;

export class DriveServer {
  constructor(drive, dir) {
    Object.assign(this, { drive, dir, kbps: 0, delayMs: 0, pages: 0, drops: [], log: { uploads: [], downloads: [] } });
    if (!existsSync(dir)) return;
    readdirSync(dir).filter((name) => name.endsWith('.json')).forEach((name) => {
      const file = JSON.parse(readFileSync(join(dir, name), 'utf8'));
      drive.add({ ...file, bytes: readFileSync(join(dir, file.id + '.bin')) });
    });
  }

  save() {
    mkdirSync(this.dir, { recursive: true });
    for (const { bytes, ...file } of this.drive.files.values()) {
      writeFileSync(join(this.dir, file.id + '.json'), JSON.stringify(file));
      if (!existsSync(join(this.dir, file.id + '.bin'))) writeFileSync(join(this.dir, file.id + '.bin'), bytes);
    }
  }

  /** The backend's answer with Google's addresses as this server's, as the phone reached it. */
  localAddresses(reply, host) {
    return GOOGLE.reduce((text, address) => text.replaceAll(address, 'http://' + host + '/'), reply);
  }

  control(text) {
    const asked = JSON.parse(text || '{}');
    if ('kbps' in asked) this.kbps = asked.kbps;
    if ('delay_ms' in asked) this.delayMs = asked.delay_ms;
    if ('pages' in asked) this.pages = asked.pages;
    if (asked.drop) this.drops.push({ on: asked.drop, after: asked.after_kb * 1024, times: asked.times || 1 });
    const { log } = this;
    this.log = { uploads: [], downloads: [] };
    return JSON.stringify({ ...log, sent: log.downloads.reduce((sum, d) => sum + d.sent, 0) });
  }

  /** Answers a request to one of the two addresses; false for any other. */
  serve(req, res, url) {
    const upload = req.method === 'PUT' && url.pathname === '/upload/drive/v3/files';
    if (!upload && !(req.method === 'GET' && url.pathname === '/download')) return false;
    setTimeout(() => (upload ? this.upload(req, res, url) : this.download(req, res, url)), this.delayMs);
    return true;
  }

  drop(on) {
    const drop = this.drops.find((d) => d.on === on && d.times > 0);
    if (drop) drop.times -= 1;
    return drop ? drop.after : Infinity;
  }

  upload(req, res, url) {
    const range = req.headers['content-range'];
    const entry = { range: range || null, received: 0, status: null };
    this.log.uploads.push(entry);
    const reply = ({ status, headers, body }) => {
      entry.status = status;
      console.log('drive: upload ' + (range || 'from the start') + ' -> ' + status);
      this.save();
      res.writeHead(status, headers).end(body);
    };
    const { answer, session } = this.drive.put(url.searchParams.get('upload_id'), range);
    if (answer) {
      req.resume();
      return req.on('end', () => reply(answer));
    }
    const after = this.drop('upload');
    const began = Date.now();
    let done = false;
    const cut = () => {
      if (done) return;
      done = true;
      this.drive.cut(session);
      console.log('drive: upload broken, ' + session.length + ' bytes kept');
      req.socket.destroy();
    };
    req.on('data', (chunk) => {
      if (done) return;
      this.drive.append(session, chunk);
      entry.received += chunk.length;
      if (entry.received >= after) return cut();
      const ahead = this.kbps ? (entry.received * 8) / this.kbps - (Date.now() - began) : 0;
      if (ahead > TICK_MS) {
        req.pause();
        setTimeout(() => req.resume(), ahead);
      }
    });
    req.on('close', () => !req.complete && cut());
    req.on('end', () => {
      if (done) return;
      done = true;
      reply(this.drive.end(session));
    });
  }

  download(req, res, url) {
    const answer = this.pages > 0
      ? { status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8' }, body: '<html><body>Too many users have viewed or downloaded this file recently</body></html>' }
      : this.drive.download('https://drive.usercontent.google.com' + url.pathname + url.search, req.headers.range);
    if (this.pages > 0) this.pages -= 1;
    const entry = { range: req.headers.range || null, status: answer.status, sent: 0, broken: false };
    this.log.downloads.push(entry);
    console.log('drive: download ' + (req.headers.range || 'whole') + ' -> ' + answer.status);
    res.writeHead(answer.status, answer.headers);
    const body = Buffer.from(answer.body);
    const after = this.drop('download');
    const step = this.kbps ? Math.max(1, Math.round((this.kbps * TICK_MS) / 8)) : 256 * 1024;
    const next = () => {
      if (res.destroyed) return;
      if (entry.sent >= after) {
        entry.broken = true;
        return req.socket.destroy();
      }
      const chunk = body.subarray(entry.sent, entry.sent + step);
      entry.sent += chunk.length;
      if (entry.sent >= body.length) return res.end(chunk);
      if (this.kbps) {
        res.write(chunk);
        setTimeout(next, TICK_MS);
      } else if (res.write(chunk)) setImmediate(next);
      else res.once('drain', next);
    };
    next();
  }
}
