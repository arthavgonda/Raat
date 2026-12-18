// What a blanket looks like and how it is knitted, one stitch at a time. The same rules as ui/Knit.kt.
export const C = {
  pine: "#0B3A2E", fir: "#124B3C", wool: "#F6EEDF", rani: "#FF86B4", kohl: "#33071C",
  madder: "#8C1D3F", tangerine: "#FF7136", sky: "#8CCFEA", haldi: "#F9C846",
};
/** Rows of the blanket that a full-length recording fills. */
export const WEAVE_ROWS = 33;
const COLS = 42, BAND = 11;
/** The first band is the same in every blanket, so one can turn into another without starting over. */
export const HEM = BAND, ROWS = HEM + WEAVE_ROWS;
const STITCHES = ROWS * COLS, TASSELS = COLS / 2;
const BANDS = [
  { ground: C.rani, figure: C.madder, heart: C.wool, repeat: 14 },
  { ground: C.wool, figure: C.tangerine, heart: C.pine, repeat: 7 },
  { ground: C.sky, figure: C.madder, heart: C.haldi, repeat: 14 },
  { ground: C.tangerine, figure: C.wool, heart: C.madder, repeat: 6 },
];
const STRIPES = [C.madder, C.haldi, C.wool, C.pine];

/** A list of numbers, one per row: how wide that row's motif is. A voice gives one such list. */
export class Pattern {
  constructor(widths) { this.widths = widths; }

  color(row, col) {
    const band = Math.floor(row / BAND), inBand = row % BAND;
    if (inBand >= BAND - 2) return STRIPES[(band + inBand) % STRIPES.length];
    const w = BANDS[band % BANDS.length];
    const off = Math.abs(col % w.repeat - (w.repeat - 1) / 2) / (w.repeat / 2), width = this.widths[row] ?? .5;
    return off < width - .55 ? w.heart : off < width ? w.figure : w.ground;
  }

  /** Rows at the top that are the same in [other]. */
  shared(other) {
    const n = this.widths.findIndex((v, i) => v !== other.widths[i]);
    return n < 0 ? this.widths.length : n;
  }
}

const rows = (n, f) => Array.from({ length: n }, (_, i) => f(i));

/** The house blanket: diamonds, then hourglasses. */
export const House = new Pattern(rows(ROWS, i => {
  const r = Math.abs(i % BAND - 4) / 4;
  return Math.floor(i / BAND) % 2 === 0 ? 1.05 - r * .95 : .15 + r * .8;
}));
const below = list => new Pattern([...House.widths.slice(0, HEM), ...list.slice(0, WEAVE_ROWS)]);

/** What was said, then the same again backwards, until the blanket is full. */
export function fromVoice(voice) {
  if (!voice.length) return House;
  const span = 2 * voice.length;
  return below(rows(WEAVE_ROWS, n => { const i = n % span; return voice[i < voice.length ? i : span - 1 - i]; }));
}

/** Kotlin's own random numbers, so one report has the same blanket on a phone and in a browser. */
function kotlinRandom(text) {
  let seed = 0;
  for (let i = 0; i < text.length; i++) seed = Math.imul(seed, 31) + text.charCodeAt(i) | 0;
  let x = seed, y = seed >> 31, z = 0, w = 0, v = ~seed, add = (seed << 10) ^ ((seed >> 31) >>> 4);
  const next = () => {
    let t = x;
    t ^= t >>> 2;
    x = y; y = z; z = w; w = v;
    t = (t ^ (t << 1)) ^ v ^ (v << 4);
    v = t;
    add = add + 362437 | 0;
    return t + add | 0;
  };
  for (let i = 0; i < 64; i++) next();
  return bits => next() >>> (32 - bits);
}

const known = new Map();
/** The same id always gives the same blanket: one motif per band, chosen by chance. */
export function fromId(id) {
  if (known.has(id)) return known.get(id);
  const bits = kotlinRandom(id);
  const p = below(rows(WEAVE_ROWS / BAND, () => {
    const size = .55 + .5 * (bits(24) / (1 << 24)), shape = bits(2);
    return rows(BAND, r => {
      const out = Math.abs(r - 4) / 4;
      if (shape === 0) return size * (1.05 - out * .95);
      if (shape === 1) return .12 + size * out;
      if (shape === 2) return out < .3 ? size : out < .8 ? size * .5 : .12;
      return r % 4 < 2 ? size : size * .3;
    });
  }).flat());
  known.set(id, p);
  return p;
}

const dark = (hex, by) => "rgb(" + [1, 3, 5].map(i => Math.round(parseInt(hex.slice(i, i + 2), 16) * (1 - by))).join(",") + ")";

/** Draws a pattern into a canvas one stitch at a time, forwards or unravelling. */
export class Knit {
  constructor(cell) {
    this.cell = cell;
    this.tall = Math.floor(cell * .8);
    this.lap = Math.floor(this.tall * .6);
    this.fringe = cell * 3;
    this.body = this.tall * ROWS + this.lap;
    this.canvas = document.createElement("canvas");
    this.canvas.width = cell * COLS;
    this.canvas.height = this.body + this.fringe;
    this.on = this.canvas.getContext("2d");
    this.ratio = this.canvas.height / this.canvas.width;
    this.sprites = new Map();
    this.done = 0;
    this.pattern = House;
    this.changed = true;
  }

  /** Shows the first [count] rows of [p]. The fringe is tied on when the last row is finished. */
  show(p, count) {
    if (p !== this.pattern) {
      // Rows already knitted keep their colour, so only a truly new pattern restarts.
      const same = p.shared(this.pattern) * COLS >= Math.min(this.done, STITCHES);
      this.pattern = p;
      if (!same) {
        this.done = 0;
        this.on.clearRect(0, 0, this.canvas.width, this.canvas.height);
        this.changed = true;
      }
    }
    const goal = Math.min(STITCHES + TASSELS, Math.max(0, Math.floor(count * COLS)));
    if (goal !== this.done) this.changed = true;
    while (this.done < goal) this.add(this.done++);
    while (this.done > goal) this.remove(--this.done);
  }

  add(n) {
    if (n >= STITCHES) return this.tassel(n - STITCHES);
    const [r, c] = place(n), color = this.pattern.color(r, c);
    if (!this.sprites.has(color)) this.sprites.set(color, this.sprite(color));
    this.on.drawImage(this.sprites.get(color), c * this.cell, r * this.tall);
  }

  remove(n) {
    if (n >= STITCHES) return this.on.clearRect((n - STITCHES) * 2 * this.cell, this.body, 2 * this.cell, this.fringe);
    const [r, c] = place(n);
    this.on.clearRect(c * this.cell, r * this.tall + this.lap, this.cell, this.tall);
  }

  tassel(i) {
    const { on, cell } = this, x = (i * 2 + 1) * cell;
    on.lineWidth = cell * .42;
    on.lineCap = "round";
    for (const s of [-1, 0, 1]) {
      on.strokeStyle = dark(i % 2 ? C.wool : C.rani, .1 * Math.abs(s));
      on.beginPath();
      on.moveTo(x, this.body - this.lap * .6);
      on.lineTo(x + s * cell * .5, this.body + this.fringe * (.82 - .1 * Math.abs(s)));
      on.stroke();
    }
  }

  /** One knitted V: two fat leaning threads over a darker gap. */
  sprite(color) {
    const b = document.createElement("canvas"), w = this.cell, h = this.tall;
    b.width = w;
    b.height = h + this.lap;
    const on = b.getContext("2d");
    on.fillStyle = dark(color, .38);
    on.fillRect(0, h * .25, w, h * .77);
    for (const side of [0, 1]) {
      const x = f => side ? w - f * w : f * w;
      on.beginPath();
      on.moveTo(x(.06), h * .1);
      on.bezierCurveTo(x(.2), -h * .06, x(.47), h * .34, x(.485), h * .62);
      on.bezierCurveTo(x(.5), h * 1.1, x(.5), h * 1.5, x(.4), h * 1.42);
      on.bezierCurveTo(x(.24), h * 1.24, x(.03), h * 1.06, x(.02), h * .74);
      on.closePath();
      on.fillStyle = dark(color, side ? .09 : 0);
      on.fill();
    }
    return b;
  }

  /** Where the yarn leaves the fabric, as fractions of its width and height. */
  needle() {
    const [r, c] = place(Math.min(STITCHES - 1, Math.max(0, this.done)));
    return [(c + .5) / COLS, (r + 1) * this.tall / this.canvas.height];
  }

  get complete() { return this.done >= STITCHES; }
}
Knit.COLS = COLS;

/** Back and forth, as a hand knits. */
function place(n) {
  const r = Math.floor(n / COLS), c = n % COLS;
  return [r, r % 2 ? COLS - 1 - c : c];
}
