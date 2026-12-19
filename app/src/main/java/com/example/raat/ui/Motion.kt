package com.example.raat.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Madder
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Wool
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** A heading whose words come up one after another, like rows being cast on. Read out as one line. */
@Composable
fun Rising(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Wool) {
    val calm = LocalCalm.current
    val gap = with(LocalDensity.current) { (style.fontSize * .24f).toDp() }
    Column(modifier.clearAndSetSemantics { this.text = AnnotatedString(text.replace('\n', ' ')); heading() }) {
        var n = 0
        for (line in text.split('\n')) FlowRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (word in line.split(' ')) {
                val turn = n++
                key(text, turn) {
                    val up = remember { Animatable(if (calm) 1f else 0f) }
                    LaunchedEffect(Unit) {
                        delay(60L + turn * 55L)
                        up.animateTo(1f, spring(.68f, 240f))
                    }
                    Box(Modifier.clipToBounds()) {
                        Text(
                            word, style = style, color = color,
                            modifier = Modifier.graphicsLayer {
                                translationY = (1 - up.value) * size.height
                                rotationZ = (1 - up.value) * 7f
                                transformOrigin = TransformOrigin(0f, 1f)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Digits that roll like a counter when they change. */
@Composable
fun Rolling(number: Int, style: TextStyle, modifier: Modifier = Modifier, color: Color = Wool) =
    Row(modifier.clearAndSetSemantics { text = AnnotatedString("$number") }) {
        val digits = "$number"
        digits.forEachIndexed { i, digit ->
            key(digits.length - i) {
                AnimatedContent(digit, label = "digit", transitionSpec = {
                    val up = targetState < initialState
                    (slideInVertically(spring(.75f, 320f)) { if (up) it else -it } + fadeIn(tween(120))) togetherWith
                        (slideOutVertically(tween(180)) { if (up) -it else it } + fadeOut(tween(140))) using SizeTransform(clip = true)
                }) { Text("$it", style = style.copy(fontFeatureSettings = "tnum"), color = color) }
            }
        }
    }

/** Gives under a finger and springs back, with a tick you can feel through a glove. */
@Composable
fun Modifier.squash(source: MutableInteractionSource): Modifier {
    val down by source.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(down) { if (down) haptic.performHapticFeedback(HapticFeedbackType.ContextClick) }
    val s by animateFloatAsState(if (down) .95f else 1f, spring(.45f, 700f), label = "press")
    return graphicsLayer { scaleX = s; scaleY = s }
}

/**
 * A patch embroidered onto the blanket: satin threads slanting across it, a middle padded up a little,
 * a thick border of short stitches all the way round as on a sewn-on badge, and a running stitch
 * inside that when [stitch] is given. Drawn once per size; pressing only scales it.
 */
fun Modifier.embroidered(fill: Color, radius: Dp, edge: Color, stitch: Color? = null) = drawWithCache {
    val w = size.width
    val h = size.height
    val r = minOf(radius.toPx(), h / 2, w / 2)
    val band = 2.8f.dp.toPx()
    val whole = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
    // The border: short threads across a line just inside the edge, each leaning a little, like overlocking.
    val line = Path().apply { addRoundRect(RoundRect(band + 1, band + 1, w - band - 1, h - band - 1, CornerRadius((r - band - 1).coerceAtLeast(0f)))) }
    val measure = PathMeasure().apply { setPath(line, false) }
    val border = Path()
    val step = 2.2f.dp.toPx()
    var d = 0f
    while (d < measure.length) {
        val p = measure.getPosition(d)
        val t = measure.getTangent(d)
        val ax = -t.y + t.x * .38f
        val ay = t.x + t.y * .38f
        border.moveTo(p.x - ax * band, p.y - ay * band)
        border.lineTo(p.x + ax * band, p.y + ay * band)
        d += step
    }
    // The fill: satin stitches, long threads laid side by side on a slant.
    val threads = Path()
    val gap = 3.2f.dp.toPx()
    var x = -h
    while (x < w) {
        threads.moveTo(x, h)
        threads.lineTo(x + h * .62f, 0f)
        x += gap
    }
    val thread = 1.1f.dp.toPx()
    val borderThread = 1.25f.dp.toPx()
    val shade = Brush.verticalGradient(0f to Color.White.copy(alpha = .11f), .42f to Color.Transparent, 1f to Color.Black.copy(alpha = .2f))
    val lift = Path().apply { addRoundRect(RoundRect(0f, 1.6f.dp.toPx(), w, h + 1.6f.dp.toPx(), CornerRadius(r))) }
    val i = band * 2 + 3.dp.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.5f.dp.toPx()))
    onDrawBehind {
        drawPath(lift, Color.Black.copy(alpha = .28f))  // stands a thread's width proud of the cloth
        drawPath(whole, fill)
        clipPath(whole) {
            drawPath(threads, Color.White.copy(alpha = .1f), style = Stroke(thread))
            drawRect(shade)
        }
        drawPath(border, edge, style = Stroke(borderThread, cap = StrokeCap.Round))
        if (stitch != null && h > i * 2.6f) drawRoundRect(
            stitch, Offset(i, i), Size(w - 2 * i, h - 2 * i), CornerRadius((r - i).coerceAtLeast(2f)),
            Stroke(1.5f.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash),
        )
    }
}

/** A running stitch just inside the edge, as on a patch sewn to cloth. */
fun Modifier.stitched(color: Color, radius: Dp, inset: Dp = 5.dp) = drawBehind {
    val i = inset.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.5f.dp.toPx()))
    drawRoundRect(
        color, Offset(i, i), Size(size.width - 2 * i, size.height - 2 * i), CornerRadius(radius.toPx() - i),
        Stroke(1.6f.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash),
    )
}

/** The ball the blanket is knitted from. It is the microphone, the stop button and the wait. */
@Composable
fun YarnBall(
    size: Dp, modifier: Modifier = Modifier, icon: ImageVector? = null, label: String = "",
    spin: Float = 0f, tied: Boolean = false, onClick: (() -> Unit)? = null,
) {
    val calm = LocalCalm.current
    val loom = LocalLoom.current
    val source = remember { MutableInteractionSource() }
    var turn by remember { mutableFloatStateOf(0f) }
    val speed by animateFloatAsState(spin, tween(500), label = "spin")
    if (!calm) LaunchedEffect(spin > 0f) {
        var last = 0L
        while (spin > 0f || speed > .01f) withFrameNanos {
            if (last != 0L) turn += speed * 150f * (it - last) / 1e9f
            last = it
        }
    }
    if (tied) DisposableEffect(loom) { onDispose { loom.untie(source) } }
    Box(
        modifier.size(size)
            .onGloballyPositioned { if (tied) loom.tie(source, it.positionInRoot() + Offset(it.size.width * .5f, it.size.height * .1f)) }
            .then(
                if (onClick == null) Modifier
                else Modifier.squash(source).clickable(source, null, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
            ),
        Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            val ball = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
            clipPath(ball) {
                drawRect(Madder)
                // Three windings at different angles; each covers part of the one below.
                for ((k, lean) in listOf(18f, 78f, 142f).withIndex()) rotate(lean + turn * (if (k == 1) -.7f else 1f)) {
                    val half = if (k == 0) r * 1.1f else r * .5f
                    val mid = center.y + if (k == 0) 0f else r * (if (k == 1) .34f else -.3f)
                    val n = (half * 2 / (r * .17f)).roundToInt()
                    for (i in 0..n) {
                        val y = mid - half + i * r * .17f
                        val bow = (y - center.y) * .55f + r * .16f
                        val p = Path().apply {
                            moveTo(center.x - r * 1.05f, y)
                            quadraticTo(center.x, y + bow, center.x + r * 1.05f, y)
                        }
                        drawPath(p, Madder, style = Stroke(r * .175f))
                        drawPath(p, Rani, style = Stroke(r * .118f))
                    }
                }
                drawCircle(Brush.radialGradient(.55f to Color.Transparent, 1f to Kohl.copy(alpha = .55f), center = center - Offset(r * .25f, r * .3f), radius = r * 1.35f), r)
            }
            if (icon != null) drawCircle(Kohl, r * .5f)
        }
        if (icon != null) Icon(icon, null, Modifier.size(size * .3f), Wool)
    }
}
