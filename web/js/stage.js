// The one blanket behind every screen, and the yarn that runs from it to a ball. It is never swapped
// between screens: it drops, grows, unravels and is whisked away. The same behaviour as ui/Blanket.kt.
import { Cloth, DT, MX, MY, WIDTH } from "./cloth.js";
import { C, House, Knit, ROWS } from "./knit.js";

const REST = 40; // seconds of quiet before the cloth stops, to save battery
const calm = matchMedia("(prefers-reduced-motion: reduce)");
export const isCalm = () => calm.matches;
const ease = (from, to, by) => from + (to - from) * Math.min(1, by);

const VERTEX = `attribute vec2 at; attribute vec2 uv; attribute float light; uniform vec2 size, shift;
varying vec2 v; varying float l;
void main() { v = uv; l = light; vec2 p = (at + shift) / size * 2. - 1.; gl_Position = vec4(p.x, -p.y, 0, 1); }`;
const PIXEL = `precision mediump float; uniform sampler2D wool; uniform float dye, shadow; varying vec2 v; varying float l;
void main() {
  vec4 c = texture2D(wool, v);
  if (shadow > 0.) { gl_FragColor = vec4(.016, .102, .075, 1.) * c.a * shadow; return; }
  vec3 raw = mix(vec3(dot(c.rgb, vec3(.213, .715, .072))), c.rgb, dye);
  raw = raw * (1. - (1. - dye) * .28) + c.a * (1. - dye) * .165 * vec3(1.1, 1., .8);
  gl_FragColor = vec4(raw * l, c.a);
}`;

export class Stage {
  constructor(cloth, yarn) {
    this.glass = cloth;
    this.sheet = yarn;
    this.ink = yarn.getContext("2d");
    this.scene = { pattern: House, rows: () => ROWS + 1, visible: 1, dye: 1, wind: 1, voice: 0, knitting: false };
    this.now = { pattern: House, rows: 0, dye: 1, voice: 0 };
    this.quiet = 0;
    this.ball = null; // the element the yarn is tied to
    this.setUp();
    this.measure();
    addEventListener("resize", () => { this.measure(); this.wake(); });
    cloth.addEventListener("webglcontextlost", e => e.preventDefault());
    cloth.addEventListener("webglcontextrestored", () => { this.setUp(); this.knit.changed = true; this.wake(); });
    let last = null;
    addEventListener("pointermove", e => {
      const p = [(e.clientX - this.left) / this.scale, e.clientY / this.scale];
      // Fingers push; a mouse only brushes past.
      if (last) this.cloth.touch(...p, p[0] - last[0], p[1] - last[1], e.buttons || e.pointerType === "touch" ? 2.6 : .7);
      last = p;
      if (p[1] < this.cloth.h + 60) this.wake();
    }, { passive: true });
    addEventListener("pointerup", () => { last = null; });
    addEventListener("pointercancel", () => { last = null; });
    document.addEventListener("visibilitychange", () => this.wake());
    requestAnimationFrame(t => this.frame(t));
  }

  setUp() {
    const gl = this.gl = this.glass.getContext("webgl", { premultipliedAlpha: true, antialias: true });
    if (!gl) return;
    const make = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); return s; };
    const p = gl.createProgram();
    gl.attachShader(p, make(gl.VERTEX_SHADER, VERTEX));
    gl.attachShader(p, make(gl.FRAGMENT_SHADER, PIXEL));
    gl.linkProgram(p);
    gl.useProgram(p);
    this.put = Object.fromEntries(["size", "shift", "dye", "shadow"].map(n => [n, gl.getUniformLocation(p, n)]));
    const list = [], uv = new Float32Array((MX + 1) * (MY + 1) * 2);
    for (let n = 0; n <= MY; n++) for (let m = 0; m <= MX; m++) {
      const k = n * (MX + 1) + m;
      uv.set([m / MX, n / MY], 2 * k);
      if (n < MY && m < MX) list.push(k, k + 1, k + MX + 1, k + 1, k + MX + 2, k + MX + 1);
    }
    this.count = list.length;
    const feed = (name, size, data) => {
      const buffer = gl.createBuffer(), where = gl.getAttribLocation(p, name);
      gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
      if (data) gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
      gl.enableVertexAttribArray(where);
      gl.vertexAttribPointer(where, size, gl.FLOAT, false, 0, 0);
      return buffer;
    };
    feed("uv", 2, uv);
    this.points = feed("at", 2);
    this.lights = feed("light", 1);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(list), gl.STATIC_DRAW);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    for (const side of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, side, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  }

  /** Beside the text on a wide window, above it on a phone. */
  measure() {
    const w = innerWidth, h = innerHeight, dpr = Math.min(2.5, devicePixelRatio || 1);
    this.wide = w >= 900 && h >= 520;
    const width = this.wide ? Math.min(w * .44, h) : Math.min(w * .86, h * (h < 660 ? .3 : .38));
    const cell = Math.max(4, Math.floor(width * dpr / Knit.COLS));
    if (cell !== this.knit?.cell) {
      this.knit = new Knit(cell);
      const before = this.cloth;
      this.cloth = new Cloth(WIDTH * this.knit.ratio);
      if (before && before.top > -before.h) for (let i = 0; i < 90; i++) this.cloth.step(this.target(), .3);
    }
    this.width = cell * Knit.COLS / dpr;
    this.height = this.width * this.knit.ratio;
    this.scale = this.width / WIDTH;
    this.left = this.wide ? w * .27 - this.width / 2 : (w - this.width) / 2;
    for (const c of [this.glass, this.sheet]) {
      if (c.width !== Math.round(w * dpr) || c.height !== Math.round(h * dpr)) {
        c.width = Math.round(w * dpr);
        c.height = Math.round(h * dpr);
      }
    }
    this.dpr = dpr;
  }

  /** How much of the finished blanket is on screen. Beside the text there is room for all of it. */
  show(scene) {
    this.scene = { rows: () => ROWS + 1, visible: 1, dye: 1, wind: 1, voice: 0, knitting: false, ...scene };
    if (this.wide && this.scene.visible > 0) this.scene.visible = 1;
  }

  target() { return this.scene.visible <= 0 ? -this.cloth.h - 60 : (this.scene.visible - 1) * this.cloth.h - 6; }
  wake() { this.quiet = 0; }
  stir() { this.wake(); this.cloth.gust(2.2); }

  frame(t) {
    requestAnimationFrame(next => this.frame(next));
    const { scene: s, now, cloth } = this, clock = Date.now();
    const passed = Math.min(.05, (t - (this.last ?? t)) / 1000);
    this.last = t;
    if (calm.matches) {
      Object.assign(now, { pattern: s.pattern, rows: s.rows(clock), dye: s.dye, voice: 0 });
      const top = this.target();
      if (top !== this.hung) for (let i = 0; i < 240; i++) cloth.step(top, 0);
      else if (t - (this.drawn ?? 0) < 250) return;
      this.hung = top;
    } else {
      const still = !s.knitting && !s.voice && !this.ball;
      if (still && this.quiet > REST && Math.abs(s.rows(clock) - now.rows) < .2) return;
      this.quiet += passed;
      this.move(passed, clock);
      const breeze = still ? Math.min(1, Math.max(0, (REST - this.quiet) / 8)) : 1;
      for (this.owed = (this.owed ?? 0) + passed; this.owed >= DT; this.owed -= DT) cloth.step(this.target(), s.wind * breeze);
    }
    this.drawn = t;
    cloth.project();
    this.draw(clock);
  }

  move(dt, clock) {
    const { scene: s, now } = this;
    const alike = s.pattern === now.pattern ? ROWS : now.pattern.shared(s.pattern);
    if (this.cloth.top <= -this.cloth.h || alike === ROWS || now.rows <= alike) {
      now.pattern = s.pattern;
      const gap = s.rows(clock) - now.rows;
      // Quick to catch up, never instant: you see every row being made.
      now.rows += Math.sign(gap) * Math.min(Math.abs(gap), Math.min(46, Math.abs(gap) * 5 + 1.5) * dt);
    } else now.rows = Math.max(alike, now.rows - 70 * dt);
    now.dye = ease(now.dye, s.dye, dt * 2.2);
    now.voice = ease(now.voice, s.voice, dt * 14);
  }

  draw(clock) {
    const { gl, knit, cloth, now, scale, left, ink, dpr } = this;
    knit.show(now.pattern, now.rows);
    ink.setTransform(1, 0, 0, 1, 0, 0);
    ink.clearRect(0, 0, this.sheet.width, this.sheet.height);
    ink.setTransform(dpr, 0, 0, dpr, 0, 0);
    const gone = cloth.top <= -cloth.h;
    if (gl && !gl.isContextLost()) {
      gl.viewport(0, 0, this.glass.width, this.glass.height);
      gl.clearColor(0, 0, 0, 0);
      gl.clear(gl.COLOR_BUFFER_BIT);
      if (!gone) {
        if (knit.changed) gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, knit.canvas);
        knit.changed = false;
        const at = cloth.mesh.map((v, i) => v * scale + (i % 2 ? 0 : left));
        gl.bindBuffer(gl.ARRAY_BUFFER, this.points);
        gl.bufferData(gl.ARRAY_BUFFER, at, gl.DYNAMIC_DRAW);
        gl.bindBuffer(gl.ARRAY_BUFFER, this.lights);
        gl.bufferData(gl.ARRAY_BUFFER, cloth.shade, gl.DYNAMIC_DRAW);
        gl.uniform2f(this.put.size, innerWidth, innerHeight);
        gl.uniform1f(this.put.dye, now.dye);
        for (const [x, y, shadow] of [[5 * scale, 9 * scale, .47], [0, 0, 0]]) {
          gl.uniform2f(this.put.shift, x, y);
          gl.uniform1f(this.put.shadow, shadow);
          gl.drawElements(gl.TRIANGLES, this.count, gl.UNSIGNED_SHORT, 0);
        }
      }
    } else if (!gone) ink.drawImage(knit.canvas, left, cloth.top * scale, this.width, this.height); // no graphics chip: hangs flat
    if (!gone && !knit.complete) this.yarn(clock);
  }

  yarn(clock) {
    const { ink, cloth, scale } = this;
    const [cx, cy] = cloth.at(...this.knit.needle());
    const x0 = cx * scale + this.left, y0 = cy * scale;
    let x1, y1;
    if (this.ball?.isConnected) {
      const r = this.ball.getBoundingClientRect();
      [x1, y1] = this.wide ? [r.left + r.width * .08, r.top + r.height / 2] : [r.left + r.width / 2, r.top + r.height * .1];
    } else if (this.scene.knitting) {
      x1 = this.wide ? x0 + 60 : innerWidth + 12; y1 = this.wide ? innerHeight + 12 : y0 + 70;
    } else return;
    const t = (clock % 100000) / 1000, reach = this.wide ? 1 : Math.min(5, Math.max(1, (y1 - y0) / 170));
    const p = new Path2D();
    p.moveTo(x0, y0);
    for (let i = 1; i <= 60; i++) {
      const s = i / 60, over = Math.min(1, s * reach), smooth = over * over * (3 - 2 * over), belly = Math.sin(s * Math.PI);
      // Crosses in the gap under the blanket, then falls beside the text, shivering with the voice.
      const shake = belly * (this.now.voice * 15 * Math.sin(s * 34 - t * 42) + 5 * Math.sin(s * 7 + t * 2));
      p.lineTo(x0 + (x1 - x0) * smooth + shake, y0 + (y1 - y0) * s + belly * (this.wide ? 70 : 23));
    }
    ink.lineCap = "round";
    for (const [color, width] of [["rgba(51,7,28,.35)", 6], [C.rani, 3.6]]) {
      ink.strokeStyle = color;
      ink.lineWidth = width;
      ink.stroke(p);
    }
    ink.fillStyle = C.rani;
    ink.beginPath();
    ink.arc(x0, y0, 4.5, 0, 7);
    ink.fill();
  }
}

/** The ball the blanket is knitted from. It is the microphone, the stop button and the wait. */
export function yarnBall(size, plain) {
  const canvas = document.createElement("canvas"), on = canvas.getContext("2d"), dpr = Math.min(2.5, devicePixelRatio || 1);
  canvas.width = canvas.height = size * dpr;
  canvas.style.width = canvas.style.height = size + "px";
  canvas.setAttribute("aria-hidden", "true");
  let turn = 0, speed = 0, last = null;
  const ball = { canvas, spin: 0 };
  const draw = () => {
    const r = size / 2;
    on.setTransform(dpr, 0, 0, dpr, 0, 0);
    on.clearRect(0, 0, size, size);
    on.save();
    on.beginPath();
    on.arc(r, r, r, 0, 7);
    on.clip();
    on.fillStyle = C.madder;
    on.fillRect(0, 0, size, size);
    // Three windings at different angles; each covers part of the one below.
    [18, 78, 142].forEach((lean, k) => {
      on.save();
      on.translate(r, r);
      on.rotate((lean + turn * (k === 1 ? -.7 : 1)) * Math.PI / 180);
      const half = k ? r * .5 : r * 1.1, mid = k ? r * (k === 1 ? .34 : -.3) : 0, n = Math.round(half * 2 / (r * .17));
      for (let i = 0; i <= n; i++) {
        const y = mid - half + i * r * .17, p = new Path2D();
        p.moveTo(-r * 1.05, y);
        p.quadraticCurveTo(0, y + y * .55 + r * .16, r * 1.05, y);
        on.strokeStyle = C.madder; on.lineWidth = r * .175; on.stroke(p);
        on.strokeStyle = C.rani; on.lineWidth = r * .118; on.stroke(p);
      }
      on.restore();
    });
    const g = on.createRadialGradient(r * .75, r * .7, r * .74, r * .75, r * .7, r * 1.35);
    g.addColorStop(0, "rgba(51,7,28,0)");
    g.addColorStop(1, "rgba(51,7,28,.55)");
    on.fillStyle = g;
    on.fillRect(0, 0, size, size);
    on.restore();
    if (!plain) { on.fillStyle = C.kohl; on.beginPath(); on.arc(r, r, r * .5, 0, 7); on.fill(); }
  };
  draw();
  let seen = false;
  requestAnimationFrame(function roll(t) {
    if (canvas.isConnected) seen = true; else if (seen) return;
    const dt = last === null ? 0 : Math.min(.05, (t - last) / 1000);
    last = t;
    speed = ease(speed, calm.matches ? 0 : ball.spin, dt * 5);
    if (speed > .01) { turn += speed * 150 * dt; draw(); }
    requestAnimationFrame(roll);
  });
  return ball;
}
