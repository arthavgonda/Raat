package com.example.raat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.raat.Draft
import com.example.raat.Fail
import com.example.raat.LocalStrings
import com.example.raat.Place
import com.example.raat.Recorder
import com.example.raat.ReportView
import com.example.raat.headline
import com.example.raat.minutesLeft
import com.example.raat.shownPhone
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Siren
import com.example.raat.ui.theme.Wool
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

interface ReportActions : ChatActions {
    fun speak() {}
    fun finishSpeaking() {}
    fun cancelSpeaking() {}
    fun sendText(text: String) {}
    fun retry() {}
    fun discard() {}
    fun turnOnLocation() {}
    fun call112() {}
    fun volunteerToo() {}
    fun newReport() {}
    fun setCallback(phone: String) {}
}

/** Short screens, where the ball has to give up some room. */
@Composable
private fun compact() = LocalConfiguration.current.screenHeightDp < 700

@Composable
private fun ballSize() = if (compact()) 88.dp else 124.dp

@Composable
fun AskScreen(
    place: Place?, locationOn: Boolean, micDenied: Boolean, typing: Boolean, setTyping: (Boolean) -> Unit, go: ReportActions,
    /** Under a map, where the title takes one line. */
    small: Boolean = false,
) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    var text by rememberSaveable { mutableStateOf("") }
    Page(bottom = {
        if (typing) {
            MainButton(s.send, { go.sendText(text) }, enabled = text.isNotBlank())
            LinkButton(s.cancel, { setTyping(false) })
        } else {
            // The one thing to do, across the whole width; typing is the second way.
            MainButton(s.tapToSpeak, go::speak, Modifier.heightIn(min = 76.dp), icon = Glyph.Mic)
            QuietButton(s.typeInstead, { setTyping(true) }, Modifier.fillMaxWidth(), icon = Glyph.Keyboard)
            StitchRule()
            EmergencyBar(go::call112)
        }
    }) {
        Rising(if (compact() || small) s.askTitle.replace('\n', ' ') else s.askTitle, if (compact() || small) type.headlineMedium else type.displaySmall)
        if (!typing && !compact()) Text(s.askBody, color = Lichen, style = type.bodyLarge)
        LocationLine(place, locationOn, go::turnOnLocation)
        if (typing) OutlinedTextField(
            text, { text = it.take(600) }, Modifier.fillMaxWidth().heightIn(min = 150.dp),
            placeholder = { Text(s.typeHint, color = Lichen, style = type.bodyLarge) }, shape = RoundedCornerShape(20.dp),
            textStyle = type.bodyLarge,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Rani, unfocusedBorderColor = Seam, cursorColor = Rani),
        )
        if (micDenied && !typing) Text(s.micNeeded, color = Haldi, style = type.bodyMedium)
    }
}

@Composable
private fun LocationLine(place: Place?, on: Boolean, turnOn: () -> Unit) {
    val s = LocalStrings.current
    Row(Modifier.heightIn(min = 32.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(Glyph.Pin, null, Modifier.size(20.dp), if (place != null) Rani else Lichen)
        Text(
            when {
                place != null -> listOf(place.label, s.accurateTo(place.accuracy)).filter { it.isNotEmpty() }.joinToString(", ")
                on -> s.locating
                else -> s.locationOff
            },
            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
        )
        if (place == null && !on) QuietButton(s.turnOn, turnOn)
    }
}

@Composable
fun ListeningScreen(d: Draft.Recording, go: ReportActions) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val left = (Recorder.MAX_SECONDS - d.seconds).toInt().coerceAtLeast(0)
    // Beside the title, or on short screens beside the ball, where the yarn can't cross it.
    val timer = @Composable { Rolling(left, type.displaySmall, color = if (left <= 5) Haldi else Rani) }
    Page(bottom = {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (compact()) timer()
                Text(s.sendNow, style = type.headlineMedium)
                LinkButton(s.cancel, go::cancelSpeaking)
            }
            YarnBall(ballSize(), icon = Glyph.Stop, label = s.sendNow, spin = .35f + 1.6f * d.level, tied = true, onClick = go::finishSpeaking)
        }
    }) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Rising(s.listening, type.displaySmall)
            if (!compact()) timer()
        }
        s.sayThis.forEachIndexed { i, q -> Appear(i) { Text(q, style = type.titleLarge) } }
    }
}

/** Fades and settles into place, each [turn] a beat after the last. */
@Composable
fun Appear(turn: Int, content: @Composable () -> Unit) {
    val calm = LocalCalm.current
    val a = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) {
        delay(180L + turn * 90L)
        a.animateTo(1f, spring(.8f, 180f))
    }
    androidx.compose.foundation.layout.Box(Modifier.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationX = (1 - a.value) * 28.dp.toPx() }) { content() }
}

@Composable
fun SendingScreen() {
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        YarnBall(148.dp, spin = 2.2f)
        Spacer(Modifier.height(28.dp))
        Rising(s.sending, MaterialTheme.typography.displaySmall)
        Note(s.sendingBody)
    }
}

@Composable
fun FailedScreen(why: Fail, go: ReportActions) {
    val s = LocalStrings.current
    val retryable = why == Fail.NETWORK || why == Fail.LOCATION
    Page(bottom = {
        if (why == Fail.LOCATION) QuietButton(s.turnOn, go::turnOnLocation, Modifier.fillMaxWidth(), icon = Glyph.Pin)
        MainButton(s.retry, if (retryable) go::retry else go::discard)
        if (retryable) LinkButton(s.cancel, go::discard, Modifier.align(Alignment.CenterHorizontally))
        StitchRule()
        EmergencyBar(go::call112)
    }) {
        Rising(
            when (why) {
                Fail.LOCATION -> s.failLocation
                Fail.NETWORK -> s.failNetwork
                Fail.LIMIT -> s.failLimit
                Fail.BUSY -> s.failBusy
                Fail.MIC -> s.failMic
            },
            MaterialTheme.typography.headlineMedium, Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

fun isEmergency(r: ReportView) = r.emergency && (r.status == "EMERGENCY" || r.merged && !r.finished)

@Composable
fun TrackScreen(r: ReportView, go: ReportActions, busy: Boolean = false, badPhone: Boolean = false, unread: Int = 0) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val clock = LocalNow.current
    var now by remember { mutableLongStateOf(clock()) }
    LaunchedEffect(r) { while (true) { now = clock(); delay(5_000) } }
    val (title, body) = headline(r, s, now) ?: return
    val minutes = if (r.status == "CLAIMED") minutesLeft(r, now) else 0
    Page(bottom = {
        if (r.finished) MainButton(s.newReport, go::newReport) else Note(s.keepWatching)
        if (r.status != "RESOLVED") {
            StitchRule()
            EmergencyBar(go::call112)
        }
    }) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp)) {
            if (minutes >= 1) Amount(minutes, s.minutes)
            Rising(title, type.displaySmall)
            if (minutes < 1) Text(body, color = Lichen, style = type.bodyLarge)
        }
        if (r.merged) Text(s.mergedNote, color = Haldi, style = type.bodyMedium)
        ChatButton(r.chat, false, unread, go)
        if (!isEmergency(r)) Understood(r)
        YarnTimeline(r)
        // Asked after sending, never before: nothing stands between seeing someone and reporting them.
        if (!r.finished) {
            StitchRule()
            CallbackPart(r.callbackPhone, busy, badPhone, go::setCallback)
        }
    }
}

/** The reporter may leave a number, for the one volunteer who goes, until it is over. */
@Composable
private fun ColumnScope.CallbackPart(saved: String, busy: Boolean, bad: Boolean, set: (String) -> Unit) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    if (saved.isNotEmpty()) {
        Text(s.cbShared(shownPhone(saved)), style = type.bodyLarge)
        Note(s.cbWho)
        LinkButton(s.cbTakeBack, { set("") }, enabled = !busy)
        return
    }
    var phone by rememberSaveable { mutableStateOf("") }
    Text(s.cbAsk, style = type.titleMedium)
    PhoneField(s.yourPhone, phone, if (bad) s.badPhone else s.cbWho, bad) { phone = it }
    QuietButton(s.cbShare, { set(phone) }, Modifier.fillMaxWidth(), !busy && phone.count(Char::isDigit) >= 10, icon = Glyph.Call)
}

/** One big number and its unit, on one baseline. */
@Composable
fun Amount(n: Int, unit: String, after: String = "") = Row {
    val type = MaterialTheme.typography
    Rolling(n, type.displayLarge, Modifier.alignByBaseline(), color = Rani)
    Text(unit, Modifier.alignByBaseline().padding(start = 8.dp), color = Rani, style = type.headlineMedium)
    if (after.isNotEmpty()) Text(after, Modifier.alignByBaseline().padding(start = 18.dp), color = Lichen, style = type.headlineMedium)
}

/** What has happened so far, strung on one length of yarn. The newest knot is still being tied. */
@Composable
private fun YarnTimeline(r: ReportView) {
    val s = LocalStrings.current
    val calm = LocalCalm.current
    val clock = remember { SimpleDateFormat("h:mm", Locale.ENGLISH) }
    // The same step twice running is told once.
    val all = r.timeline.mapNotNull { e -> s.step(e)?.let { e to it } }
    val steps = all.filterIndexed { i, (_, text) -> i == 0 || all[i - 1].second != text }
    val beat by rememberInfiniteTransition(label = "knot").animateFloat(0f, 1f, infiniteRepeatable(tween(950), RepeatMode.Reverse), label = "knot")
    // Steps already there appear one after another; a new one appears at once.
    val shown = remember { intArrayOf(0) }
    SideEffect { shown[0] = steps.size }
    Column(Modifier.padding(top = 8.dp)) {
        steps.forEachIndexed { i, (e, text) ->
            key(i, e.at) {
                val last = i == steps.lastIndex
                val drawn = remember { Animatable(if (calm) 1f else 0f) }
                val first = remember { shown[0] == 0 }
                val turn = remember { i - shown[0] }
                LaunchedEffect(Unit) {
                    delay((if (first) 250L else 0L) + turn * 130L)
                    drawn.animateTo(1f, spring(.7f, 130f))
                }
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        val x0 = 13.dp.toPx()
                        val knot = 12.dp.toPx()
                        if (!last) {
                            // Whole waves per row, so one row's yarn meets the next.
                            val waves = max(1, (size.height / 26.dp.toPx()).roundToInt())
                            val p = Path().apply {
                                moveTo(x0, knot)
                                for (n in 1..24) {
                                    val f = n / 24f
                                    if (f <= drawn.value) lineTo(x0 + 3.5f.dp.toPx() * sin(f * waves * 6.2832f), knot + size.height * f)
                                }
                            }
                            drawPath(p, Rani, style = Stroke(3.4f.dp.toPx(), cap = StrokeCap.Round))
                        }
                        val grow = drawn.value
                        if (last && !r.finished) drawCircle(Rani.copy(alpha = .3f * (1 - beat)), (7 + 6 * beat).dp.toPx() * grow, Offset(x0, knot))
                        drawCircle(Rani, 7.dp.toPx() * grow, Offset(x0, knot))
                        if (last) drawCircle(Wool, 3.dp.toPx() * grow, Offset(x0, knot))
                    }.padding(start = 35.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    val tint = if (last) Wool else Lichen
                    Text(
                        text, Modifier.weight(1f).graphicsLayer { alpha = drawn.value.coerceIn(0f, 1f); translationX = (1 - drawn.value) * 20.dp.toPx() },
                        color = tint, style = if (last) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    )
                    Text(clock.format(Date(e.at * 1000)), Modifier.graphicsLayer { alpha = drawn.value.coerceIn(0f, 1f) }, color = Lichen, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** Everything soft is gone: one colour, one number to call. */
@Composable
fun EmergencyScreen(r: ReportView, busy: Boolean, go: ReportActions) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    Page(bottom = {
        MainButton(s.call112, go::call112, Modifier.heightIn(min = 84.dp), icon = Glyph.Call, color = Color.White, onColor = Siren)
        if (r.status == "EMERGENCY") MainButton(s.emVolunteer, go::volunteerToo, enabled = !busy, color = DeepSiren, onColor = Color.White)
        LinkText(s.newReport, go::newReport)
    }) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(6.dp)) {
            Rising(s.emTitle, type.displaySmall, color = Color.White)
            // On a short screen the address to read out comes first.
            if (!compact()) Text(s.emBody, color = Color.White, style = type.bodyLarge)
        }
        Spacer(Modifier.height(6.dp))
        Text(s.emTell, color = Color.White, style = type.bodyMedium)
        if (r.place.isNotBlank()) Text(r.place, color = Color.White, style = type.headlineMedium)
        Text("%.5f, %.5f".format(Locale.ENGLISH, r.lat, r.lng), color = Color.White, style = type.titleMedium)
        Spacer(Modifier.height(6.dp))
        s.emSteps.forEachIndexed { i, step ->
            Appear(i + 2) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                    Text("${i + 1}", Modifier.width(22.dp), color = Color.White, style = type.headlineMedium)
                    Text(step, Modifier.padding(top = 4.dp), color = Color.White, style = type.titleMedium)
                }
            }
        }
        if (compact()) Text(s.emBody, color = Color.White, style = type.bodyLarge)
        if (r.status != "EMERGENCY") headline(r, s, LocalNow.current())?.let { Text("${it.first}. ${it.second}", color = Color.White, style = type.titleMedium) }
    }
}

private val DeepSiren = Color(0xFF9E120B)

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.LinkText(text: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}
