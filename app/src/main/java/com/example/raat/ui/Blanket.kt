package com.example.raat.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.YarnRani as Rani
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/** The time, so previews and tests can set it. */
val LocalNow = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }

/** True when the phone asks for no animation: everything is shown already finished. */
val LocalCalm = staticCompositionLocalOf { false }

/** Lets the yarn ball on a screen tell the blanket behind it where the yarn ends. */
@Stable
class Loom {
    var ball by mutableStateOf(Offset.Unspecified)
        private set
    private var owner: Any? = null

    fun tie(who: Any, at: Offset) { owner = who; ball = at }

    /** A ball leaving the screen must not cut the yarn of the one that replaced it. */
    fun untie(who: Any) { if (owner === who) { owner = null; ball = Offset.Unspecified } }
}

val LocalLoom = staticCompositionLocalOf { Loom() }

/**
 * What the one blanket is doing. It is never swapped between screens: it drops, grows, unravels and
 * is whisked away, and the cloth reacts to each move.
 */
class Scene(
    val pattern: Pattern,
    /** Rows knitted at a given time. */
    val rows: (Long) -> Float = { Pattern.ROWS + 1f },
    /** How much of the finished blanket is on screen; 0 takes it away. */
    val visible: Float = 1f,
    /** How much of its height the text below must keep clear of. */
    val space: Float = visible,
    /** 0 is raw wool, 1 is dyed. */
    val dye: Float = 1f,
    val wind: Float = 1f,
    /** How hard the yarn to the ball shakes, 0 to 1. */
    val voice: Float = 0f,
    /** Yarn trailing from the needle while someone is being asked. */
    val knitting: Boolean = false,
)

/** Sizes shared by the blanket and the text under it. */
class BlanketSize(val width: Dp, val height: Dp)

@Composable
fun BlanketHost(scene: Scene, change: Any, content: @Composable BoxWithConstraintsScope.(BlanketSize) -> Unit) {
    val loom = remember { Loom() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current.density
        val knit = remember(maxWidth, maxHeight, density) {
            // Short screens get a narrower blanket, so it still hangs whole.
            val width = min(maxWidth.value * .86f, maxHeight.value * if (maxHeight < 660.dp) .3f else .38f)
            Knit((width * density / Pattern.COLS).toInt().coerceAtLeast(4))
        }
        val size = remember(knit) { (knit.bitmap.width / density).let { BlanketSize(it.dp, (it * knit.ratio).dp) } }
        val cloth = remember(knit) { Cloth(size.width.value, size.height.value) }
        val left = (maxWidth.value - size.width.value) / 2

        CompositionLocalProvider(LocalLoom provides loom) {
            Blanket(scene, change, knit, cloth, left, loom)
            content(size)
        }
    }
}

@Composable
private fun Blanket(scene: Scene, change: Any, knit: Knit, cloth: Cloth, left: Float, loom: Loom) {
    val now by rememberUpdatedState(scene)
    val clock = LocalNow.current
    val calm = LocalCalm.current
    val density = LocalDensity.current.density
    var frame by remember { mutableIntStateOf(0) }
    val live = remember(knit) { Live(scene, clock()) }

    LaunchedEffect(cloth, calm) {
        // A settled cloth from the start, when motion is unwelcome.
        if (calm) {
            var hung = Float.NaN
            while (true) {
                live.jump(now, clock())
                val top = now.top(cloth.h)
                if (top != hung) repeat(240) { cloth.step(top, 0f) }
                hung = top
                cloth.project(); frame++
                delay(250)
            }
        }
        var last = 0L
        var owed = 0f
        while (true) {
            val still = !now.knitting && now.voice == 0f && !loom.ball.isSpecified
            // Pulled up out of sight behind the map: nothing to draw, so leave the phone to the map.
            val away = now.visible <= 0f && cloth.top <= -cloth.h && !loom.ball.isSpecified
            if (away || still && live.quiet > REST && abs(now.rows(clock()) - live.rows) < .2f) {
                // Nobody is touching it and nothing is happening: hang still and let the phone rest.
                delay(200)
                last = 0L
                continue
            }
            withFrameNanos { at ->
                val passed = if (last == 0L) 0f else min((at - last) / 1e9f, .05f)
                last = at
                owed += passed
                live.quiet += passed
                live.move(now, clock(), passed, hidden = cloth.top <= -cloth.h)
                // The breeze dies down before the cloth stops, so it never freezes mid-swing.
                val breeze = if (still) ((REST - live.quiet) / 8f).coerceIn(0f, 1f) else 1f
                while (owed >= Cloth.DT) {
                    cloth.step(now.top(cloth.h), now.wind * breeze)
                    owed -= Cloth.DT
                }
                cloth.project()
                frame++
            }
        }
    }
    LaunchedEffect(change) {
        live.quiet = 0f
        cloth.gust(2.2f)
    }

    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val shadow = remember {
        Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(0xFF041A13.toInt(), PorterDuff.Mode.SRC_IN)
            alpha = 120
        }
    }
    val points = remember(cloth) { FloatArray(cloth.mesh.size) }
    Canvas(
        Modifier.fillMaxSize().pointerInput(cloth) {
            awaitPointerEventScope {
                // Watches without consuming, so buttons and scrolling are unaffected.
                while (true) for (p in awaitPointerEvent(PointerEventPass.Initial).changes) if (p.pressed) {
                    val d = p.positionChange() / density
                    live.quiet = 0f
                    cloth.touch(p.position.x / density - left, p.position.y / density, d.x, d.y)
                }
            }
        },
    ) {
        frame
        knit.show(live.pattern, live.rows)
        if (cloth.top <= -cloth.h) return@Canvas
        for (i in points.indices step 2) {
            points[i] = (cloth.mesh[i] + left) * density
            points[i + 1] = cloth.mesh[i + 1] * density
        }
        drawIntoCanvas {
            it.save()
            it.translate(5.dp.toPx(), 9.dp.toPx())
            it.nativeCanvas.drawBitmapMesh(knit.bitmap, Cloth.MX, Cloth.MY, points, 0, null, 0, shadow)
            it.restore()
        }
        paint.colorFilter = if (live.dye > .995f) null else ColorMatrixColorFilter(rawWool(live.dye))
        drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(knit.bitmap, Cloth.MX, Cloth.MY, points, 0, cloth.shade, 0, paint) }
        if (!knit.complete) yarn(scene, knit, cloth, left, loom.ball, live.voice, clock())
    }
}

private fun Scene.top(height: Float) = if (visible <= 0f) -height - 60f else (visible - 1f) * height - 6f

/** Seconds of quiet before the cloth comes to rest. */
private const val REST = 40f

/** The values that ease towards whatever the scene asks for. */
private class Live(scene: Scene, at: Long) {
    var pattern = scene.pattern
        private set
    var rows = scene.rows(at)
    var dye = scene.dye
    var voice = 0f

    /** Seconds since anything happened. */
    var quiet = 0f

    fun jump(s: Scene, at: Long) {
        pattern = s.pattern; rows = s.rows(at); dye = s.dye; voice = s.voice
    }

    fun move(s: Scene, at: Long, dt: Float, hidden: Boolean) {
        // A different blanket: pull this one out as far as the two are alike, then knit on from there.
        val alike = if (s.pattern === pattern) Pattern.ROWS else pattern.shared(s.pattern)
        if (hidden || alike == Pattern.ROWS || rows <= alike) {
            pattern = s.pattern
            val gap = s.rows(at) - rows
            // Quick to catch up, never instant: you see every row being made.
            rows += sign(gap) * min(abs(gap), (abs(gap) * 5f + 1.5f).coerceAtMost(46f) * dt)
        } else rows = maxOf(alike.toFloat(), rows - 70f * dt)
        dye += (s.dye - dye) * min(1f, dt * 2.2f)
        voice += (s.voice - voice) * min(1f, dt * 14f)
    }
}

/** Undyed wool: the pattern stays readable, the colour is gone. */
private fun rawWool(dye: Float) = ColorMatrix().apply {
    setSaturation(dye)
    val lift = (1 - dye) * 42f
    val keep = 1 - (1 - dye) * .28f
    postConcat(ColorMatrix(floatArrayOf(keep, 0f, 0f, 0f, lift * 1.1f, 0f, keep, 0f, 0f, lift, 0f, 0f, keep, 0f, lift * .8f, 0f, 0f, 0f, 1f, 0f)))
}

private fun DrawScope.yarn(scene: Scene, knit: Knit, cloth: Cloth, left: Float, ball: Offset, voice: Float, at: Long) {
    val (u, v) = knit.needle()
    val (cx, cy) = cloth.at(u, v)
    val from = Offset((cx + left) * density, cy * density)
    val to = when {
        ball.isSpecified -> ball
        scene.knitting -> Offset(size.width + 12.dp.toPx(), from.y + 70.dp.toPx())
        else -> return
    }
    val t = (at % 100_000) / 1000f
    val sag = 46.dp.toPx()
    val reach = ((to.y - from.y) / 170.dp.toPx()).coerceIn(1f, 5f)
    val path = Path().apply {
        moveTo(from.x, from.y)
        val steps = 60
        for (i in 1..steps) {
            val s = i / steps.toFloat()
            // Crosses over in the gap under the blanket, then falls beside the text, shivering with the voice.
            val over = min(1f, s * reach)
            val ease = over * over * (3 - 2 * over)
            val shake = sin(s * 3.1416f) * (voice * 15.dp.toPx() * sin(s * 34f - t * 42f) + 5.dp.toPx() * sin(s * 7f + t * 2f))
            lineTo(
                from.x + (to.x - from.x) * ease + shake,
                from.y + (to.y - from.y) * s + sin(s * 3.1416f) * sag * .5f,
            )
        }
    }
    drawPath(path, Kohl.copy(alpha = .35f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, Rani, style = Stroke(3.6f.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(Rani, 4.5f.dp.toPx(), from)
}

@Composable
fun phoneIsCalm(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
