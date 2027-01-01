// ---------- Validate: request checks ----------
//
// A failed check is a 422 whose detail is a list of problems, [{"type", "loc", "msg", "input"}]; the app names the
// field from `loc`. The other errors carry a code it translates. Text is not coerced: a number where text is expected
// is an error. Integers may come as "3". Lengths are counted in code points, as the app counts them; they differ
// from JavaScript's length only for characters outside the BMP, such as an emoji, which is one code point.

const LANGS_ = ['en', 'hi', 'mr'];
const DAYS_ = ['mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun'];

const F_ = {
  str: (opts) => Object.assign({ type: 'str' }, opts || {}),
  int: (opts) => Object.assign({ type: 'int' }, opts || {}),
  oneOf: (values, opts) => Object.assign({ type: 'enum', values: values }, opts || {}),
  /** A list of objects, each checked against `fields`. */
  list: (fields, opts) => Object.assign({ type: 'list', fields: fields }, opts || {}),
  /** A list of plain values, each checked as `item`. */
  listOf: (item, opts) => Object.assign({ type: 'list', item: item }, opts || {}),
};
const REQUIRED_ = { required: true };
const ITEM_TYPES_ = ['asana', 'pranayama', 'meditation'];

const BODY_ = {
  signup: {
    name: F_.str({ required: true, min: 1, max: 80 }),
    phone: F_.str(REQUIRED_),
    password: F_.str({ required: true, min: 6, max: 200 }),
    role: F_.oneOf(['student', 'teacher'], { def: 'student' }),
    code: F_.str({ def: '' }),
    lang: F_.oneOf(LANGS_, { def: 'en' }),
    // The batch a student asks for; the teacher confirms it or chooses another. An app that does not ask sends none.
    preferred_batch: F_.str({ nullable: true, def: null, max: 40 }),
  },
  login: { phone: F_.str(REQUIRED_), password: F_.str(REQUIRED_) },
  password: { current_password: F_.str(REQUIRED_), new_password: F_.str({ required: true, min: 6, max: 200 }) },
  me: {
    name: F_.str({ min: 1, max: 80, nullable: true, def: null }),
    lang: F_.oneOf(LANGS_, { nullable: true, def: null }),
    preferred_batch: F_.str({ min: 1, max: 40, nullable: true, def: null }),
  },
  checkin: { phase: F_.oneOf(['before', 'after'], REQUIRED_), mood: F_.int({ required: true, ge: 1, le: 5 }) },
  came: { came: F_.oneOf([true, false], REQUIRED_) },
  feedback: { screen: F_.str({ required: true, max: 40 }), text: F_.str({ required: true, min: 1, max: 2000 }) },
  // A new batch: its days ("tue"), its start in India ("07:00") and its classes' length.
  batch: {
    name: F_.str({ required: true, min: 1, max: 80 }),
    days: F_.listOf(F_.oneOf(DAYS_), { required: true, min: 1, max: 7 }),
    time: F_.str({ required: true, min: 1, max: 5 }),
    duration_min: F_.int({ required: true, ge: 10, le: 180 }),
    meet_link: F_.str({ nullable: true, def: null, max: 500 }),
  },
  // What is left out stays as it is; an empty or null link removes the batch's everyday link.
  batchChanges: {
    name: F_.str({ nullable: true, def: null, min: 1, max: 80 }),
    days: F_.listOf(F_.oneOf(DAYS_), { nullable: true, def: null, min: 1, max: 7 }),
    time: F_.str({ nullable: true, def: null, min: 1, max: 5 }),
    duration_min: F_.int({ nullable: true, def: null, ge: 10, le: 180 }),
    meet_link: F_.str({ nullable: true, max: 500 }),
  },
  // Where each student of a batch about to be deleted goes.
  batchMoves: {
    moves: F_.list({ student_id: F_.int(REQUIRED_), to: F_.str({ required: true, min: 1, max: 40 }) }, { def: [], max: 500 }),
  },
  // A class's own link.
  link: { meet_link: F_.str({ required: true, nullable: true, max: 500 }) },
  // Left out, the group link stays as it is; empty or null removes it.
  settings: { group_link: F_.str({ nullable: true, max: 500 }) },
  place: { batch: F_.str({ required: true, min: 1, max: 40 }), note: F_.str({ nullable: true, def: null, max: 600 }) },
  // Every answer is optional: a student gives what they wish, when they wish.
  intake: {
    age: F_.int({ nullable: true, def: null, ge: 5, le: 100 }),
    height_cm: F_.int({ nullable: true, def: null, ge: 80, le: 230 }),
    weight_kg: F_.int({ nullable: true, def: null, ge: 15, le: 250 }),
    food: F_.oneOf(['vegetarian', 'eggetarian', 'non_vegetarian', 'vegan'], { nullable: true, def: null }),
    meals: F_.str({ nullable: true, def: null, max: 600 }),
    pain: F_.str({ nullable: true, def: null, max: 100 }),
    pain_note: F_.str({ nullable: true, def: null, max: 600 }),
    ratings: F_.list({
      item: F_.str({ required: true, min: 1, max: 40 }),
      reaction: F_.int({ nullable: true, def: null, ge: 1, le: 4 }),
      pain: F_.int({ def: 0, ge: 0, le: 1 }),
    }, { def: [], max: 20 }),
  },
  // A JPEG in base64; null removes the photo. A cell of the Sheet holds 50,000 characters.
  photo: { jpeg: F_.str({ required: true, nullable: true, max: 48000 }) },
  status: { status: F_.oneOf(['approved', 'rejected'], REQUIRED_) },
  shared: { text: F_.str({ required: true, min: 1, max: 1000 }) },
  // A class's own sequence, for everyone in it; null puts the class back to each student's tag.
  curriculum: { curriculum: F_.str({ required: true, nullable: true, min: 1, max: 40 }) },
  // A class's own list of poses, in order, and the curriculum it came from. `dose` is a number as text ("2.5"), null for
  // the pose's usual one.
  sequence: {
    curriculum: F_.str({ required: true, min: 1, max: 40 }),
    items: F_.list({
      item: F_.str({ required: true, min: 1, max: 40 }),
      dose: F_.str({ nullable: true, def: null, max: 8 }),
      unit: F_.str({ def: '', max: 40 }),
    }, { required: true, max: 40 }),
  },
  // A student's tag, a key of the curricula; null removes it.
  tag: { tag: F_.str({ required: true, nullable: true, min: 1, max: 40 }) },
  // A class's own start in India ("18:30"), on its own date, and its length: 10 minutes (after class opens as it
  // starts) to 3 hours.
  time: { time: F_.str({ required: true, min: 1, max: 5 }), duration_min: F_.int({ required: true, ge: 10, le: 180 }) },
  // A clip about to be uploaded: the library item it shows and the file's size, 20 MB at most (20 seconds at 720p
  // are 6 to 8 MB).
  clip: { item: F_.str({ required: true, min: 1, max: 40 }), bytes: F_.int({ required: true, ge: 1, le: 20 * 1024 * 1024 }) },
  // A new item of the library.
  item: {
    type: F_.oneOf(ITEM_TYPES_, REQUIRED_),
    name: F_.str({ required: true, min: 1, max: 80 }),
    english: F_.str({ def: '', max: 80 }),
    sanskrit: F_.str({ def: '', max: 80 }),
    body_parts: entriesField_([]),
    benefits: entriesField_([]),
    cautions: entriesField_([]),
  },
  // What is left out stays as it is.
  itemChanges: {
    type: F_.oneOf(ITEM_TYPES_, { nullable: true, def: null }),
    name: F_.str({ nullable: true, def: null, min: 1, max: 80 }),
    english: F_.str({ nullable: true, def: null, max: 80 }),
    sanskrit: F_.str({ nullable: true, def: null, max: 80 }),
    body_parts: entriesField_(null),
    benefits: entriesField_(null),
    cautions: entriesField_(null),
  },
  itemFeedback: { item: F_.str({ required: true, min: 1, max: 40 }), text: F_.str({ required: true, min: 1, max: 1000 }) },
  practice: {
    entries: F_.list({
      item: F_.str({ required: true, min: 1, max: 40 }),
      reaction: F_.int({ nullable: true, def: null, ge: 1, le: 4 }),
      pain: F_.int({ def: 0, ge: 0, le: 1 }),
      note: F_.str({ nullable: true, def: null, max: 1000 }),
    }, { required: true, max: 60 }),
    // The items whose earlier answers the form showed; null from an app that does not say.
    seen: F_.list({ item: F_.str({ required: true, min: 1, max: 40 }) }, { nullable: true, def: null, max: 60 }),
  },
  solo: {
    minutes: F_.int({ required: true, ge: 0, le: 240 }),
    // When the practice ended, by the phone's clock (ISO 8601): a send that waited for a connection keeps its day.
    ended_at: F_.str({ nullable: true, def: null, max: 40 }),
    entries: F_.list({
      item: F_.str({ required: true, min: 1, max: 40 }),
      hold_s: F_.int({ nullable: true, def: null, ge: 0 }), // the stopwatch's seconds; over an hour is kept as an hour
      reaction: F_.int({ nullable: true, def: null, ge: 1, le: 4 }),
      pain: F_.int({ def: 0, ge: 0, le: 1 }),
      note: F_.str({ nullable: true, def: null, max: 1000 }),
    }, { required: true, max: 60 }),
  },
};

const QUERY_LANG_ = { lang: F_.oneOf(LANGS_, { def: 'en' }) };
// A 422 names the parameter, so they carry their names.
const PATH_SESSION_ = { session_id: F_.int(REQUIRED_) };
const PATH_USER_ = { user_id: F_.int(REQUIRED_) };
const PATH_KEY_ = { key: F_.str({ required: true, min: 1, max: 40 }) };
const PATH_CLIP_ = { clip_id: F_.int(REQUIRED_) };
const PATH_ITEM_ = { item: F_.str({ required: true, min: 1, max: 40 }) };

/** One of the lists of an item of the library (its benefits, say), as typed in one language; `def` when it is left out. */
function entriesField_(def) {
  return F_.listOf(F_.str({ max: 200 }), { nullable: def === null, def: def, max: 12 });
}

function validateBody_(fields, body, errors) {
  if (body === null || body === undefined) {
    errors.push({ type: 'missing', loc: ['body'], msg: 'Field required', input: null });
    return null;
  }
  if (typeof body !== 'object' || Array.isArray(body)) {
    errors.push({ type: 'model_attributes_type', loc: ['body'], msg: 'Input should be a valid dictionary or object to extract fields from', input: body });
    return null;
  }
  return validateFields_(fields, body, ['body'], errors);
}

function validateFields_(fields, source, loc, errors) {
  const out = {};
  Object.keys(fields).forEach((name) => {
    const field = fields[name];
    const where = loc.concat([name]);
    const has = source && Object.prototype.hasOwnProperty.call(source, name) && source[name] !== undefined;
    if (!has) {
      if (field.required) errors.push({ type: 'missing', loc: where, msg: 'Field required', input: source || null });
      else out[name] = field.def;
      return;
    }
    const value = source[name];
    if (value === null && field.nullable) {
      out[name] = null;
      return;
    }
    if (field.type === 'list') {
      out[name] = validateList_(field, value, where, errors);
      return;
    }
    const fromQuery = loc[0] !== 'body'; // query and path values arrive as text
    const result = coerce_(field, value, fromQuery);
    if (result.error) errors.push(Object.assign({ loc: where, input: value }, result.error));
    else out[name] = result.value;
  });
  return out;
}

function validateList_(field, value, loc, errors) {
  if (!Array.isArray(value)) {
    errors.push({ type: 'list_type', loc: loc, msg: 'Input should be a valid list', input: value });
    return null;
  }
  if (field.max !== undefined && value.length > field.max) {
    errors.push({ type: 'too_long', loc: loc, msg: 'List should have at most ' + plural_(field.max, 'item'), input: value, ctx: { max_length: field.max } });
    return null;
  }
  if (field.min !== undefined && value.length < field.min) {
    errors.push({ type: 'too_short', loc: loc, msg: 'List should have at least ' + plural_(field.min, 'item'), input: value, ctx: { min_length: field.min } });
    return null;
  }
  return value.map((item, i) => {
    if (field.item) {
      const result = coerce_(field.item, item, false);
      if (result.error) errors.push(Object.assign({ loc: loc.concat([i]), input: item }, result.error));
      return result.value;
    }
    if (item === null || typeof item !== 'object' || Array.isArray(item)) {
      errors.push({ type: 'model_type', loc: loc.concat([i]), msg: 'Input should be an object', input: item });
      return null;
    }
    return validateFields_(field.fields, item, loc.concat([i]), errors);
  });
}

function coerce_(field, value, fromText) {
  if (field.type === 'str') {
    if (typeof value !== 'string') return { error: { type: 'string_type', msg: 'Input should be a valid string' } };
    const length = Array.from(value).length;
    if (field.min !== undefined && length < field.min) {
      return { error: { type: 'string_too_short', msg: 'String should have at least ' + plural_(field.min, 'character'), ctx: { min_length: field.min } } };
    }
    if (field.max !== undefined && length > field.max) {
      return { error: { type: 'string_too_long', msg: 'String should have at most ' + plural_(field.max, 'character'), ctx: { max_length: field.max } } };
    }
    return { value: value };
  }
  if (field.type === 'enum') {
    if (field.values.indexOf(value) < 0) {
      const names = field.values.map((v) => "'" + v + "'");
      const msg = 'Input should be ' + (names.length > 1 ? names.slice(0, -1).join(', ') + ' or ' + names[names.length - 1] : names[0]);
      return { error: { type: 'literal_error', msg: msg, ctx: { expected: names.join(', ') } } };
    }
    return { value: value };
  }
  if (field.type === 'int') {
    let number;
    if (typeof value === 'number') {
      if (!isFinite(value)) return { error: { type: 'int_type', msg: 'Input should be a finite number' } };
      if (Math.floor(value) !== value) return { error: { type: 'int_from_float', msg: 'Input should be a valid integer, got a number with a fractional part' } };
      number = value;
    } else if (typeof value === 'boolean' && !fromText) {
      number = value ? 1 : 0;
    } else if (typeof value === 'string' && /^\s*[+-]?\d+\s*$/.test(value)) {
      number = parseInt(value, 10);
    } else if (typeof value === 'string') {
      return { error: { type: 'int_parsing', msg: 'Input should be a valid integer, unable to parse string as an integer' } };
    } else {
      return { error: { type: 'int_type', msg: 'Input should be a valid integer' } };
    }
    if (field.ge !== undefined && number < field.ge) {
      return { error: { type: 'greater_than_equal', msg: 'Input should be greater than or equal to ' + field.ge, ctx: { ge: field.ge } } };
    }
    if (field.le !== undefined && number > field.le) {
      return { error: { type: 'less_than_equal', msg: 'Input should be less than or equal to ' + field.le, ctx: { le: field.le } } };
    }
    return { value: number };
  }
  throw new Error('unknown field type ' + field.type);
}

function plural_(n, word) {
  return n + ' ' + word + (n === 1 ? '' : 's');
}
