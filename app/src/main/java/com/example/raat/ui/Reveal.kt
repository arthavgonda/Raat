package com.example.raat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.raat.LocalStrings
import com.example.raat.ReportView
import com.example.raat.Wave
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Wool
import kotlinx.coroutines.delay

/**
 * Pressed onto the cloth, [turn] beats after the first: it lands big and settles, with a tick you can feel.
 * Only when [live], that is, when it arrives while the screen is open; otherwise it is simply there.
 */
@Composable
fun Stamp(turn: Int, live: Boolean, heavy: Boolean = false, content: @Composable () -> Unit) {
    val calm = LocalCalm.current
    val haptic = LocalHapticFeedback.current
    val a = remember { Animatable(if (live && !calm) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (a.value >= 1f) return@LaunchedEffect
        delay(turn * 230L)
        haptic.performHapticFeedback(if (heavy) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        a.animateTo(1f, spring(.48f, 420f))
    }
    Box(Modifier.graphicsLayer {
        val v = a.value
        alpha = (v * 3f).coerceIn(0f, 1f)
        val grow = if (heavy) 1.9f else 1.45f
        scaleX = grow - (grow - 1f) * v
        scaleY = scaleX
    }) { content() }
}

/**
 * A line around the button that runs out with the time left to answer, [left] from 1 to 0: it starts at
 * the top middle and goes clockwise, and shrinks back towards where it started.
 */
fun Modifier.runningOut(left: Float, color: Color) = drawWithContent {
    drawContent()
    if (left <= 0f) return@drawWithContent
    val sw = 5.dp.toPx()
    val i = sw / 2 + 2.dp.toPx()
    val r = 20.dp.toPx() - i
    val w = size.width
    val h = size.height
    val edge = Path().apply {
        moveTo(w / 2, i)
        lineTo(w - i - r, i)
        arcTo(Rect(w - i - 2 * r, i, w - i, i + 2 * r), -90f, 90f, false)
        lineTo(w - i, h - i - r)
        arcTo(Rect(w - i - 2 * r, h - i - 2 * r, w - i, h - i), 0f, 90f, false)
        lineTo(i + r, h - i)
        arcTo(Rect(i, h - i - 2 * r, i + 2 * r, h - i), 90f, 90f, false)
        lineTo(i, i + r)
        arcTo(Rect(i, i, i + 2 * r, i + 2 * r), 180f, 90f, false)
        lineTo(w / 2, i)
    }
    val measure = PathMeasure().apply { setPath(edge, false) }
    val part = Path()
    measure.getSegment(0f, measure.length * left.coerceIn(0f, 1f), part, true)
    drawPath(part, color, style = Stroke(sw, cap = StrokeCap.Round))
}

/** Typed out a letter at a time when [live]; the rest of the line keeps its place, so nothing jumps. */
@Composable
fun Typed(text: String, live: Boolean, style: TextStyle, color: Color = Wool, modifier: Modifier = Modifier, done: () -> Unit = {}) {
    val calm = LocalCalm.current
    var shown by remember(text) { mutableIntStateOf(if (live && !calm) 0 else text.length) }
    LaunchedEffect(text) {
        while (shown < text.length) {
            delay(if (text[shown] == ' ') 14 else 26)
            shown++
        }
        done()
    }
    Text(
        buildAnnotatedString {
            append(text.take(shown))
            withStyle(SpanStyle(color = Color.Transparent)) { append(text.drop(shown)) }
        },
        modifier, color = color, style = style,
    )
}

/**
 * What Raat made of the report, read out on screen as it happens: the words it heard, typed out, then
 * each thing it found stamped on, then how urgent it is, and who did the reading.
 */
@Composable
fun Understood(r: ReportView) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    // Animated only if it arrives while we watch.
    val heardLive = remember(r.id) { r.heard.isBlank() }
    val saidLive = remember(r.id) { r.said == null }
    var typed by remember(r.id) { mutableIntStateOf(if (heardLive) 0 else 1) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Fir).knitted().stitched(Seam, 18.dp).padding(horizontal = 18.dp, vertical = 16.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.understood.uppercase(), Modifier.weight(1f), color = Lichen, style = type.labelMedium)
            val said = r.said
            if (said != null && r.urgency.isNotBlank() && (typed > 0 || r.heard.isBlank())) {
                val ink = if (r.urgency == "critical") Haldi else if (r.urgency == "high") Rani else Wool
                Stamp(turn = chipCount(r) + 1, live = saidLive, heavy = true) {
                    Text(
                        s.urgency(r.urgency).uppercase(),
                        Modifier.graphicsLayer { rotationZ = -7f }.drawBehind {
                            val w = 2.2.dp.toPx()
                            drawRoundRect(ink, Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
                                androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()), style = Stroke(w))
                        }.padding(horizontal = 10.dp, vertical = 3.dp),
                        color = ink, style = type.titleMedium,
                    )
                }
            }
        }
        if (r.heard.isBlank()) Reading(s.reading)
        else Typed("“${r.heard}”", heardLive, type.titleLarge) { typed = 1 }
        val said = r.said
        if (said != null && (typed > 0 || r.heard.isBlank())) {
            Facts(said, ask = false, live = saidLive)
            Text(
                listOfNotNull(s.heardBy.takeIf { r.spoken }, if (r.triagedBy == "agent") s.byAgent else if (r.triagedBy == "rules") s.byRules else null)
                    .joinToString("  ·  "),
                color = Lichen, style = type.labelSmall,
            )
        } else if (r.heard.isNotBlank() && typed > 0) Reading(s.reading)
    }
}

private fun chipCount(r: ReportView) = (r.said?.tags?.size ?: 0) + 1

/** A line of yarn being pulled through, while the words are read. */
@Composable
private fun Reading(text: String) {
    val beat by rememberInfiniteTransition(label = "reading").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "reading")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Lichen, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.size(10.dp))
        Box(Modifier.weight(1f).size(height = 8.dp, width = 1.dp).drawBehind {
            val y = size.height / 2
            drawLine(Seam, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
            val x = size.width * beat
            drawLine(Rani, Offset((x - size.width * .3f).coerceAtLeast(0f), y), Offset(x, y), 3.dp.toPx(), StrokeCap.Round)
        })
    }
}

/**
 * The volunteers being asked right now, as balls of yarn racing a clock: each ring runs down with the
 * time they have; a no fades out; the one who says yes lights up. Never who they are or where.
 */
@Composable
fun Race(r: ReportView) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val clock = LocalNow.current
    // Kept after the round ends, so the one who said yes lights up among those asked with them.
    val kept = remember(r.id) { arrayOfNulls<Wave>(1) }
    r.wave?.let { kept[0] = it }
    val yes = r.status == "CLAIMED"
    val w = r.wave ?: kept[0]?.takeIf { yes }
    if (r.status != "OFFERED" && !yes || r.status == "OFFERED" && w == null) return
    var now by remember { mutableLongStateOf(clock()) }
    LaunchedEffect(w, yes) { while (!yes) { now = clock(); delay(100) } }
    val count = (w?.size ?: 1).coerceIn(1, 5)
    val left = if (w == null || yes) 0f else ((w.endsAt - now).coerceAtLeast(0) / (w.seconds * 1000f)).coerceIn(0f, 1f)
    val glow by rememberInfiniteTransition(label = "yes").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "yes")
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        repeat(count) { i ->
            val winner = yes && i == 0
            val out = if (yes) !winner else i >= (w?.waiting ?: 0)
            val gone by animateFloatAsState(if (out) 1f else 0f, tween(700), label = "no")
            val lit by animateFloatAsState(if (winner) 1f else 0f, spring(.5f, 200f), label = "lit")
            Box(
                Modifier.size(58.dp).drawBehind {
                    val sw = 4.dp.toPx()
                    val box = Size(size.width - sw, size.height - sw)
                    if (lit > 0f) drawCircle(Haldi.copy(alpha = .4f * (1 - glow) * lit), size.width / 2 * (1f + .5f * glow))
                    drawArc(Seam.copy(alpha = 1 - .6f * gone), 0f, 360f, false, Offset(sw / 2, sw / 2), box, style = Stroke(sw))
                    val sweep = if (winner) 360f * lit else if (out) 0f else 360f * left
                    val ink = if (winner) Haldi else if (left < .25f) Haldi else Rani
                    drawArc(ink, -90f, -sweep, false, Offset(sw / 2, sw / 2), box, style = Stroke(sw, cap = StrokeCap.Round))
                },
                Alignment.Center,
            ) {
                YarnBall(
                    40.dp,
                    Modifier.graphicsLayer {
                        alpha = 1f - .75f * gone
                        scaleX = 1f - .35f * gone + .12f * lit
                        scaleY = scaleX
                    },
                    spin = if (out) 0f else if (winner) 1.6f else .7f,
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            if (yes) Text(s.saidYes(r.volunteerName.ifBlank { "?" }), color = Haldi, style = type.titleMedium)
            else if (w != null) {
                Text(s.deciding(w.waiting, w.size - w.waiting), color = Wool, style = type.titleMedium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Rolling(((w.endsAt - now).coerceAtLeast(0) / 1000).toInt(), type.headlineMedium, color = if (left < .25f) Haldi else Rani)
                    Text(s.seconds, Modifier.padding(start = 5.dp, bottom = 4.dp), color = Lichen, style = type.bodyMedium)
                }
            }
        }
    }
}
