// A hanging cloth: points joined by threads, pinned along the top, moved by gravity, wind and fingers
// (Verlet integration). The same maths as ui/Cloth.kt. z points out of the screen; units are seconds
// and a blanket 320 wide, which the stage scales to the real one.
const NX = 13, NY = 14, N = NX * NY, FINE = 2, DRAG = .982;
export const MX = (NX - 1) * FINE, MY = (NY - 1) * FINE, DT = 1 / 60, WIDTH = 320;
const clamp = (v, lo, hi) => Math.min(hi, Math.max(lo, v));
const cubic = (p, q, r, s, a) => q + .5 * a * (r - p + a * (2 * p - 5 * q + 4 * r - s + a * (3 * (q - r) + s - p)));

export class Cloth {
  constructor(h) {
    this.w = WIDTH;
    this.h = h;
    for (const k of ["x", "y", "z", "ox", "oy", "oz"]) this[k] = new Float32Array(N);
    this.dx = this.w / (NX - 1);
    this.dy = h / (NY - 1);
    this.diagonal = Math.hypot(this.dx, this.dy);
    this.t = 0;
    this.topSpeed = 0;
    this.top = -h - 40;
    this.mesh = new Float32Array((MX + 1) * (MY + 1) * 2);
    this.depth = new Float32Array((MX + 1) * (MY + 1));
    this.shade = new Float32Array((MX + 1) * (MY + 1));
    for (let j = 0; j < NY; j++) for (let i = 0; i < NX; i++) {
      const k = j * NX + i;
      this.x[k] = this.ox[k] = this.pinX(i);
      this.y[k] = this.oy[k] = this.top + j * this.dy;
      this.z[k] = this.oz[k] = this.pinZ(i);
    }
    this.project();
  }

  // Pinned a little narrower than it is, so the slack falls into folds.
  pinX(i) { return this.w / 2 + (i / (NX - 1) - .5) * this.w * .925; }
  pinZ(i) { return Math.sin(i * 1.5 + .6) * 13; }

  step(target, wind) {
    const { x, y, z, ox, oy, oz } = this, T2 = DT * DT;
    this.t += DT;
    this.topSpeed += ((target - this.top) * 70 - this.topSpeed * 13) * DT;
    this.top += this.topSpeed * DT;
    for (let j = 1; j < NY; j++) for (let i = 0; i < NX; i++) {
      const k = j * NX + i, u = i / (NX - 1), v = j / (NY - 1);
      const vx = (x[k] - ox[k]) * DRAG, vy = (y[k] - oy[k]) * DRAG, vz = (z[k] - oz[k]) * DRAG;
      ox[k] = x[k]; oy[k] = y[k]; oz[k] = z[k];
      const gust = .6 * Math.sin(this.t * 1.15 + u * 3.2 + v * 1.6) + .4 * Math.sin(this.t * 2.4 - u * 5.5 + v * 3);
      x[k] += vx + gust * wind * 70 * v * T2;
      y[k] += vy + 1500 * T2;
      z[k] += vz + (gust * 420 * wind * v - z[k] * 4) * T2;
    }
    for (let round = 0; round < 7; round++) {
      for (let j = 0; j < NY; j++) for (let i = 0; i < NX; i++) {
        const k = j * NX + i;
        if (i + 1 < NX) this.pull(k, k + 1, this.dx, 1);
        if (j + 1 < NY) this.pull(k, k + NX, this.dy, 1);
        if (i + 1 < NX && j + 1 < NY) this.pull(k, k + NX + 1, this.diagonal, .25);
      }
      for (let i = 0; i < NX; i++) { x[i] = this.pinX(i); y[i] = this.top; z[i] = this.pinZ(i); }
    }
  }

  pull(a, b, rest, stiff) {
    const { x, y, z } = this;
    const ex = x[b] - x[a], ey = y[b] - y[a], ez = z[b] - z[a];
    const d = Math.max(.001, Math.sqrt(ex * ex + ey * ey + ez * ez)), f = (d - rest) / d * .5 * stiff;
    x[a] += ex * f; y[a] += ey * f; z[a] += ez * f;
    x[b] -= ex * f; y[b] -= ey * f; z[b] -= ez * f;
  }

  /** A breath of wind from behind, strongest at the hem. */
  gust(power) {
    for (let j = 1; j < NY; j++) for (let i = 0; i < NX; i++)
      this.oz[j * NX + i] -= power * j / NY * (.6 + .4 * Math.sin(i * .9 + this.t));
  }

  /** A finger at (px, py) that moved by (mx, my). */
  touch(px, py, mx, my, push = 2.6) {
    for (let k = NX; k < N; k++) {
      const near = 1 - Math.hypot(this.x[k] - px, this.y[k] - py) / 85;
      if (near > 0) {
        this.ox[k] -= mx * near * .35;
        this.oy[k] -= my * near * .2;
        this.oz[k] += push * near;
      }
    }
  }

  /** Smooths the points into the finer drawing mesh and lights it from the upper left. */
  project() {
    const { mesh, depth, shade, w } = this;
    for (let n = 0; n <= MY; n++) for (let m = 0; m <= MX; m++) {
      const k = n * (MX + 1) + m;
      const px = this.smooth(this.x, m, n), py = this.smooth(this.y, m, n), pz = this.smooth(this.z, m, n);
      mesh[2 * k] = w / 2 + (px - w / 2) * (1 + pz / 900);
      mesh[2 * k + 1] = py + pz * .1;
      depth[k] = pz;
    }
    for (let n = 0; n <= MY; n++) for (let m = 0; m <= MX; m++) {
      const l = n * (MX + 1) + Math.max(0, m - 1), r = n * (MX + 1) + Math.min(MX, m + 1);
      const a = Math.max(0, n - 1) * (MX + 1) + m, b = Math.min(MY, n + 1) * (MX + 1) + m;
      const sx = (depth[r] - depth[l]) / Math.max(1, mesh[2 * r] - mesh[2 * l]);
      const sy = (depth[b] - depth[a]) / Math.max(1, mesh[2 * b + 1] - mesh[2 * a + 1]);
      shade[n * (MX + 1) + m] = clamp(.12 + .98 * (.42 * sx + .3 * sy + .86) / Math.sqrt(1 + sx * sx + sy * sy), .3, 1);
    }
  }

  smooth(f, m, n) {
    const i = Math.floor(m / FINE), j = Math.floor(n / FINE), a = (m % FINE) / FINE, b = (n % FINE) / FINE;
    const at = (ii, jj) => f[clamp(jj, 0, NY - 1) * NX + clamp(ii, 0, NX - 1)];
    const row = jj => a === 0 ? at(i, jj) : cubic(at(i - 1, jj), at(i, jj), at(i + 1, jj), at(i + 2, jj), a);
    return b === 0 ? row(j) : cubic(row(j - 1), row(j), row(j + 1), row(j + 2), b);
  }

  /** Where a spot on the fabric is now; u and v run 0 to 1. */
  at(u, v) {
    const m = clamp(u, 0, 1) * MX, n = clamp(v, 0, 1) * MY;
    const i = Math.min(MX - 1, Math.floor(m)), j = Math.min(MY - 1, Math.floor(n));
    const get = c => {
      const p = (a, b) => this.mesh[2 * (b * (MX + 1) + a) + c];
      const up = p(i, j) + (p(i + 1, j) - p(i, j)) * (m - i);
      const down = p(i, j + 1) + (p(i + 1, j + 1) - p(i, j + 1)) * (m - i);
      return up + (down - up) * (n - j);
    };
    return [get(0), get(1)];
  }
}
