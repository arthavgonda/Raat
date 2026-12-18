package com.example.raat.ui

import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A hanging cloth: points joined by threads, pinned along the top, moved by gravity, wind and
 * fingers (Verlet integration). Units are dp, seconds. z points out of the screen.
 */
class Cloth(val w: Float, val h: Float) {
    private val x = FloatArray(N)
    private val y = FloatArray(N)
    private val z = FloatArray(N)
    private val ox = FloatArray(N)
    private val oy = FloatArray(N)
    private val oz = FloatArray(N)
    private val dx = w / (NX - 1)
    private val dy = h / (NY - 1)
    private var t = 0f
    private var topSpeed = 0f

    /** Where the pinned edge is; moving it makes the cloth swing. */
    var top = -h - 40f
        private set

    /** Mesh for drawing: x, y pairs in dp, and a brightness for each point. */
    val mesh = FloatArray((MX + 1) * (MY + 1) * 2)
    private val depth = FloatArray((MX + 1) * (MY + 1))
    val shade = IntArray((MX + 1) * (MY + 1))

    init {
        for (j in 0 until NY) for (i in 0 until NX) {
            val k = j * NX + i
            x[k] = pinX(i); y[k] = top + j * dy; z[k] = pinZ(i)
            ox[k] = x[k]; oy[k] = y[k]; oz[k] = z[k]
        }
        project()
    }

    // Pinned a little narrower than it is, so the slack falls into folds.
    private fun pinX(i: Int) = w / 2 + (i / (NX - 1f) - .5f) * w * .925f
    private fun pinZ(i: Int) = sin(i * 1.5f + .6f) * 13f

    fun step(target: Float, wind: Float) {
        t += DT
        topSpeed += ((target - top) * 70f - topSpeed * 13f) * DT
        top += topSpeed * DT
        val g = 1500f * DT * DT
        for (j in 1 until NY) for (i in 0 until NX) {
            val k = j * NX + i
            val u = i / (NX - 1f)
            val v = j / (NY - 1f)
            val vx = (x[k] - ox[k]) * DRAG
            val vy = (y[k] - oy[k]) * DRAG
            val vz = (z[k] - oz[k]) * DRAG
            ox[k] = x[k]; oy[k] = y[k]; oz[k] = z[k]
            val gust = .6f * sin(t * 1.15f + u * 3.2f + v * 1.6f) + .4f * sin(t * 2.4f - u * 5.5f + v * 3f)
            x[k] += vx + gust * wind * 70f * v * DT * DT
            y[k] += vy + g
            z[k] += vz + (gust * 420f * wind * v - z[k] * 4f) * DT * DT
        }
        repeat(7) {
            for (j in 0 until NY) for (i in 0 until NX) {
                val k = j * NX + i
                if (i + 1 < NX) pull(k, k + 1, dx)
                if (j + 1 < NY) pull(k, k + NX, dy)
                if (i + 1 < NX && j + 1 < NY) pull(k, k + NX + 1, sqrt(dx * dx + dy * dy), .25f)
            }
            for (i in 0 until NX) { x[i] = pinX(i); y[i] = top; z[i] = pinZ(i) }
        }
    }

    private fun pull(a: Int, b: Int, rest: Float, stiff: Float = 1f) {
        val ex = x[b] - x[a]
        val ey = y[b] - y[a]
        val ez = z[b] - z[a]
        val d = max(.001f, sqrt(ex * ex + ey * ey + ez * ez))
        val f = (d - rest) / d * .5f * stiff
        x[a] += ex * f; y[a] += ey * f; z[a] += ez * f
        x[b] -= ex * f; y[b] -= ey * f; z[b] -= ez * f
    }

    /** A breath of wind from behind, strongest at the hem. */
    fun gust(power: Float) {
        for (j in 1 until NY) for (i in 0 until NX) oz[j * NX + i] -= power * j / NY * (.6f + .4f * sin(i * .9f + t))
    }

    /** A finger at ([px], [py]) that moved by ([mx], [my]). */
    fun touch(px: Float, py: Float, mx: Float, my: Float) {
        for (k in NX until N) {
            val ex = x[k] - px
            val ey = y[k] - py
            val near = 1f - sqrt(ex * ex + ey * ey) / 85f
            if (near > 0) {
                ox[k] -= mx * near * .35f
                oy[k] -= my * near * .2f
                oz[k] += 2.6f * near
            }
        }
    }

    /** Smooths the points into the finer drawing mesh and lights it from the upper left. */
    fun project() {
        for (n in 0..MY) for (m in 0..MX) {
            val k = n * (MX + 1) + m
            val px = smooth(x, m, n)
            val py = smooth(y, m, n)
            val pz = smooth(z, m, n)
            val near = 1f + pz / 900f
            mesh[2 * k] = w / 2 + (px - w / 2) * near
            mesh[2 * k + 1] = py + pz * .1f
            depth[k] = pz
        }
        for (n in 0..MY) for (m in 0..MX) {
            val l = n * (MX + 1) + max(0, m - 1)
            val r = n * (MX + 1) + minOf(MX, m + 1)
            val a = max(0, n - 1) * (MX + 1) + m
            val b = minOf(MY, n + 1) * (MX + 1) + m
            val sx = (depth[r] - depth[l]) / max(1f, mesh[2 * r] - mesh[2 * l])
            val sy = (depth[b] - depth[a]) / max(1f, mesh[2 * b + 1] - mesh[2 * a + 1])
            val light = (.42f * sx + .3f * sy + .86f) / sqrt(1f + sx * sx + sy * sy)
            val c = (255 * (.12f + .98f * light).coerceIn(.3f, 1f)).toInt()
            shade[n * (MX + 1) + m] = (0xFF shl 24) or (c shl 16) or (c shl 8) or c
        }
    }

    private fun smooth(f: FloatArray, m: Int, n: Int): Float {
        val i = m / FINE
        val j = n / FINE
        val a = (m % FINE) / FINE.toFloat()
        val b = (n % FINE) / FINE.toFloat()
        fun at(ii: Int, jj: Int) = f[jj.coerceIn(0, NY - 1) * NX + ii.coerceIn(0, NX - 1)]
        fun row(jj: Int) = if (a == 0f) at(i, jj) else cubic(at(i - 1, jj), at(i, jj), at(i + 1, jj), at(i + 2, jj), a)
        return if (b == 0f) row(j) else cubic(row(j - 1), row(j), row(j + 1), row(j + 2), b)
    }

    private fun cubic(p: Float, q: Float, r: Float, s: Float, a: Float) =
        q + .5f * a * (r - p + a * (2 * p - 5 * q + 4 * r - s + a * (3 * (q - r) + s - p)))

    /** Where a spot on the fabric is on screen; [u] and [v] run 0 to 1. */
    fun at(u: Float, v: Float): Pair<Float, Float> {
        val m = (u.coerceIn(0f, 1f) * MX)
        val n = (v.coerceIn(0f, 1f) * MY)
        val i = m.toInt().coerceAtMost(MX - 1)
        val j = n.toInt().coerceAtMost(MY - 1)
        fun get(c: Int): Float {
            fun p(a: Int, b: Int) = mesh[2 * (b * (MX + 1) + a) + c]
            val up = p(i, j) + (p(i + 1, j) - p(i, j)) * (m - i)
            val down = p(i, j + 1) + (p(i + 1, j + 1) - p(i, j + 1)) * (m - i)
            return up + (down - up) * (n - j)
        }
        return get(0) to get(1)
    }

    companion object {
        private const val NX = 13
        private const val NY = 14
        private const val N = NX * NY
        private const val FINE = 2
        const val MX = (NX - 1) * FINE
        const val MY = (NY - 1) * FINE
        const val DT = 1f / 60
        private const val DRAG = .982f
    }
}
