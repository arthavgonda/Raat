package com.example.raat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.raat.Duty
import com.example.raat.Job
import com.example.raat.Lang
import com.example.raat.LocalLang
import com.example.raat.LocalStrings
import com.example.raat.MoreBlankets
import com.example.raat.Offer
import com.example.raat.R
import com.example.raat.dialPhone
import com.example.raat.shownPhone
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.Madder
import com.example.raat.ui.theme.OnRani
import com.example.raat.ui.theme.Pine
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Sun
import com.example.raat.ui.theme.Wool
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

interface VolunteerActions : ChatActions {
    /** The NGO sign-up, or its dashboard once there is one, on a page inside the app. */
    fun openNgo(on: Boolean) {}
    fun ngoRegistered(name: String) {}
    fun join(name: String, code: String, blankets: Int, phone: String) {}
    /** The email confirmed with a code: see EmailCode.kt. */
    fun sendCode(address: String, again: Boolean = false) {}
    fun checkCode(code: String) {}
    fun otherEmail() {}
    fun dropEmail() {}
    fun forgetMe() {}
    fun setTravel(mode: String) {}
    fun finishSetup() {}
    fun allowLocation() {}
    fun allowNotify() {}
    fun otherCode() {}
    fun setBlankets(n: Int) {}
    fun setDuty(on: Boolean) {}
    fun accept() {}
    fun decline() {}
    fun play(url: String) {}
    fun navigate(lat: Double, lng: Double) {}
    fun dial(phone: String) {}
    fun arrived() {}
    fun shelterFull() {}
    fun resolve(outcome: String, bedsLeft: Int?, given: Int? = null) {}
    fun moreBlankets(count: Int) {}
    fun release() {}
    fun call112() {}
    fun whatsapp(phone: String) {}
}

@Composable
fun JoinScreen(
    busy: Boolean, badInvite: Boolean, badPhone: Boolean, go: VolunteerActions,
    /** From an NGO's join link: its code, and its name once known. */
    linkCode: String = "", linkOrg: String = "",
    join: (name: String, code: String, blankets: Int, phone: String) -> Unit = go::join,
) {
    val s = LocalStrings.current
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf(linkCode) }
    var phone by rememberSaveable { mutableStateOf("") }
    var blankets by rememberSaveable { mutableIntStateOf(1) }
    // Asked first: with an NGO, its code; on their own, they can help at once.
    var inNgo by rememberSaveable { mutableStateOf(if (badInvite || linkCode.isNotEmpty()) true else null as Boolean?) }
    // A link tapped while the page is open fills it in.
    LaunchedEffect(linkCode) { if (linkCode.isNotEmpty()) { code = linkCode; inNgo = true } }
    Page(bottom = {
        if (inNgo != null) MainButton(
            s.join, { join(name, if (inNgo == true) code else "", blankets, phone) },
            enabled = !busy && name.isNotBlank() && phone.count(Char::isDigit) >= 10 && (inNgo == false || code.isNotBlank()),
        )
    }) {
        // From a join link: whom they are joining, and what happens next.
        val org = linkOrg.takeIf { linkCode.isNotEmpty() && code == linkCode && it.isNotEmpty() }
        Rising(org?.let(s.joinWith) ?: s.joinTitle, MaterialTheme.typography.displaySmall)
        Text(org?.let(s.joinOrgBody) ?: s.joinBody, color = Lichen, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text(s.inNgo, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            Choice(s.inNgoYes, inNgo == true, Modifier.weight(1f)) { inNgo = true }
            Choice(s.inNgoNo, inNgo == false, Modifier.weight(1f)) { inNgo = false }
        }
        if (inNgo == true) Field(s.inviteCode, code, KeyboardCapitalization.Characters, if (badInvite) s.badInvite else s.inviteHelp, badInvite) { code = it.take(40) }
        if (inNgo == false) Note(s.onOwn)
        if (inNgo != null) {
            Field(s.yourName, name, KeyboardCapitalization.Words) { name = it.take(40) }
            PhoneField(s.yourPhone, phone, if (badPhone) s.badPhone else s.phoneHelp, badPhone) { phone = it }
            Blankets(blankets) { blankets = it }
        }
        // NGOs register and run their dashboard on a page inside the app.
        LinkButton(s.registerNgo, { go.openNgo(true) })
    }
}

/** Joined an NGO; its coordinator has not said yes yet. */
@Composable
fun PendingScreen(org: String, go: VolunteerActions) {
    val s = LocalStrings.current
    Page(bottom = { LinkButton(s.otherCode, go::otherCode, Modifier.align(Alignment.CenterHorizontally)) }) {
        // Knitting while they wait.
        Lottie(R.raw.waiting, 170.dp, Modifier.align(Alignment.CenterHorizontally))
        Rising(s.pendingTitle(org), MaterialTheme.typography.displaySmall)
        Text(s.pendingBody, color = Lichen, style = MaterialTheme.typography.bodyLarge)
        Note(s.pendingLeave)
    }
}

@Composable
internal fun Field(
    label: String, value: String, caps: KeyboardCapitalization, help: String? = null, error: Boolean = false,
    keys: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit,
) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), label = { Text(label, style = MaterialTheme.typography.bodyMedium) }, singleLine = true, isError = error,
    supportingText = help?.let { { Text(it, style = MaterialTheme.typography.labelSmall, color = if (error) Haldi else Lichen) } },
    textStyle = MaterialTheme.typography.titleLarge, shape = RoundedCornerShape(18.dp),
    keyboardOptions = KeyboardOptions(capitalization = caps, autoCorrectEnabled = false, keyboardType = keys),
    colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Rani, unfocusedBorderColor = Seam, focusedLabelColor = Rani, unfocusedLabelColor = Lichen,
        cursorColor = Rani, errorBorderColor = Haldi, errorLabelColor = Haldi, errorCursorColor = Haldi,
    ),
)

/** Digits, spaces, + and -; the server keeps the digits. */
@Composable
internal fun PhoneField(label: String, value: String, help: String, error: Boolean, onChange: (String) -> Unit) =
    Field(label, value, KeyboardCapitalization.None, help, error, KeyboardType.Phone) {
        onChange(it.filter { c -> c.isDigit() || c in " +-" }.take(16))
    }

@Composable
private fun Blankets(n: Int, onChange: ((Int) -> Unit)?) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(s.blanketsYouHave, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (onChange != null) Stepper(n, 0..50, onChange) else Rolling(n, MaterialTheme.typography.displaySmall, color = Rani)
    }
}

@Composable
private fun Stepper(n: Int, range: IntRange, onChange: (Int) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Glyph.Minus, "−1", n > range.first) { onChange(n - 1) }
        Box(Modifier.widthIn(min = 64.dp), Alignment.Center) { Rolling(n, MaterialTheme.typography.displaySmall, color = Rani) }
        RoundButton(Glyph.Plus, "+1", n < range.last) { onChange(n + 1) }
    }

@Composable
internal fun RoundButton(icon: ImageVector, label: String, enabled: Boolean, color: Color = Wool, tint: Color = Pine, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    // A sweater's button. On a stepper the - and + are the thread, through two or four buttonholes.
    val holes = when (icon) { Glyph.Plus -> 4; Glyph.Minus -> 2; else -> 0 }
    Box(
        Modifier.squash(source).size(52.dp).alpha(if (enabled) 1f else .5f).sweaterButton(color, holes)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        Alignment.Center,
    ) { if (holes == 0) Icon(icon, null, Modifier.size(24.dp), tint) }
}

/** Something that can be done about a person or a place: [word] under its button, [about] it for a screen reader. */
private class Tool(val icon: ImageVector, val word: String, val about: String = word, val enabled: Boolean = true, val unread: Int = 0, val go: () -> Unit)

/** Sweater buttons in a row, a word under each. The first is the one most wanted, in pink. */
@Composable
private fun Tools(list: List<Tool>) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceEvenly) {
    list.forEachIndexed { i, t ->
        Column(Modifier.weight(1f).widthIn(max = 92.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
            Box {
                RoundButton(t.icon, t.about, t.enabled, if (i == 0) Rani else Wool, if (i == 0) OnRani else Pine, t.go)
                if (t.unread > 0) Text(
                    "${t.unread}", Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).sizeIn(minWidth = 22.dp).clip(CircleShape).background(Rani).padding(horizontal = 6.dp),
                    color = OnRani, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                )
            }
            // The button itself says it to a screen reader.
            Text(t.word, Modifier.clearAndSetSemantics {}, textAlign = TextAlign.Center, maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
fun DutyScreen(d: Duty, busy: Boolean, go: VolunteerActions, org: String = "") {
    val s = LocalStrings.current
    Page(bottom = {
        if (d.onDuty) QuietButton(s.endDuty, { go.setDuty(false) }, Modifier.fillMaxWidth(), !busy)
        else {
            if (d.blankets == 0) Text(s.noBlankets, color = Haldi, style = MaterialTheme.typography.bodyMedium)
            MainButton(s.goOnDuty, { go.setDuty(true) }, enabled = !busy && d.blankets > 0)
        }
    }) {
        Rising(if (d.onDuty) s.onDuty else s.offDuty, MaterialTheme.typography.displaySmall)
        if (d.onDuty) Text(s.onDutyBody, color = Lichen, style = MaterialTheme.typography.bodyLarge)
        if (org.isNotEmpty()) Note(s.dutySeen(org))
        StitchRule()
        Blankets(d.blankets, if (d.onDuty) null else go::setBlankets)
    }
}

@Composable
fun OfferScreen(o: Offer, busy: Boolean, go: VolunteerActions, tied: Boolean = true) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val clock = LocalNow.current
    val haptic = LocalHapticFeedback.current
    var now by remember { mutableLongStateOf(clock()) }
    LaunchedEffect(o.id) {
        while (true) {
            now = clock()
            delay(100)
        }
    }
    val left = ((o.expiresAt - now).coerceAtLeast(0) / 1000).toInt()
    LaunchedEffect(left) { if (left in 1..5) haptic.performHapticFeedback(HapticFeedbackType.ToggleOn) }
    // Swiped left, it is ignored, like "Can't go": the request slides away and they are not asked again.
    val slide = remember(o.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val swipe = Modifier
        .graphicsLayer { translationX = slide.value; alpha = (1f + slide.value / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f) }
        .pointerInput(o.id, busy) {
            if (busy) return@pointerInput
            val far = minOf(140.dp.toPx(), size.width * .3f)
            detectHorizontalDragGestures(
                onDragEnd = {
                    scope.launch {
                        if (slide.value < -far) {
                            slide.animateTo(-size.width * 1.1f, tween(220))
                            go.decline()
                        } else slide.animateTo(0f, spring())
                    }
                },
                onDragCancel = { scope.launch { slide.animateTo(0f, spring()) } },
            ) { change, dx ->
                change.consume()
                scope.launch { slide.snapTo((slide.value + dx).coerceAtMost(0f)) }
            }
        }
    Page(modifier = swipe, bottom = {
        MainButton(s.accept, {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            go.accept()
        }, Modifier.heightIn(min = 84.dp).runningOut((o.expiresAt - now) / (o.offerSeconds * 1000f), if (left <= 10) Madder else Kohl),
            enabled = !busy && left > 0)
        LinkButton(s.decline, go::decline, Modifier.align(Alignment.CenterHorizontally), enabled = !busy)
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag(o.urgency)
                Rising(s.offerTitle, type.displaySmall)
            }
            // The yarn pulled out of the blanket winds up here while the seconds run down.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                YarnBall(80.dp, spin = .9f, tied = tied)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Rolling(left, type.headlineMedium, color = if (left <= 10) Haldi else Wool)
                    Text(s.seconds, Modifier.padding(start = 5.dp), color = Lichen, style = type.bodyMedium)
                }
            }
        }
        val summary = if (LocalLang.current == Lang.HI) o.summaryHi else o.summaryEn
        Text(summary, style = type.titleLarge)
        Facts(o.said, o.urgency, ask = o.bring == 0)
        placeBeyond(summary, o.place)?.let { Note(it) }
        if (o.etaMin != null) Amount(o.etaMin, s.minutes, s.away(null, o.distanceM))
        else Text(s.away(null, o.distanceM), color = Rani, style = type.displaySmall)
    }
}

/** Where they are, unless the sentence about them says so already. */
private fun placeBeyond(summary: String, place: String) = place.takeIf { it.isNotBlank() && it !in summary }

@Composable
private fun Tag(urgency: String) {
    if (urgency != "critical" && urgency != "high") return
    val color = if (urgency == "critical") Sun else Rani
    Text(
        LocalStrings.current.urgency(urgency),
        Modifier.clip(RoundedCornerShape(8.dp)).background(color).padding(horizontal = 10.dp, vertical = 2.dp),
        color = if (color == Rani) OnRani else Kohl, style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
fun JobScreen(j: Job, busy: Boolean, playing: Boolean, go: VolunteerActions, unread: Int = 0, carried: Int = 1) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val hindi = LocalLang.current == Lang.HI
    var askBeds by rememberSaveable(j.id) { mutableStateOf(false) }
    // Blankets handed out: as many as were needed, or as they found people, within what they carry.
    var given by rememberSaveable(j.id) { mutableIntStateOf(maxOf(1, minOf(if (j.bring > 0) j.bring else j.people, carried.coerceAtLeast(1)))) }
    val here = j.status == "ARRIVED"
    if (askBeds) return BedsLeft(busy) { go.resolve("SHELTER", it, given) }
    Page(bottom = {
        if (!here) {
            MainButton(s.arrived, go::arrived, enabled = !busy)
            LinkButton(s.cantMakeIt, go::release, Modifier.align(Alignment.CenterHorizontally), enabled = !busy)
        }
        EmergencyBar(go::call112)
    }) {
        Column {
            if (!here) Tag(j.urgency)
            Rising(if (here) s.howDidItGo else if (j.bring > 0) s.bringTitle(j.bring) else s.jobTitle, type.displaySmall)
        }
        if (here) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(s.blanketsGiven, Modifier.weight(1f), style = type.titleLarge)
                Stepper(given, 1..50) { given = it }
            }
            MainButton(s.outBlanket, { go.resolve("BLANKET", null, given) }, enabled = !busy)
            if (j.shelter != null) QuietButton(s.outShelter, { askBeds = true }, Modifier.fillMaxWidth(), !busy)
            QuietButton(s.outRefused, { go.resolve("REFUSED", null) }, Modifier.fillMaxWidth(), !busy)
            QuietButton(s.outNotFound, { go.resolve("NOT_FOUND", null) }, Modifier.fillMaxWidth(), !busy)
            StitchRule()
            if (j.bring == 0) MoreBlanketsPart(j.moreBlankets, busy, go::moreBlankets)
        }
        val summary = if (hindi) j.summaryHi else j.summaryEn
        Text(summary, style = type.titleLarge)
        Tools(buildList {
            add(Tool(Glyph.Route, s.doMaps) { go.navigate(j.lat, j.lng) })
            if (j.chat != null && (j.chat.open || j.chat.messages.isNotEmpty())) add(Tool(Glyph.Chat, s.doMessage, unread = unread) { go.openChat(true) })
            // Only the volunteer on the job sees the number, and only until it is over.
            for (n in j.callbackPhones) {
                add(Tool(Glyph.Call, s.doCall, "${s.doCall}: ${shownPhone(n)}") { go.dial(dialPhone(n)) })
                add(Tool(Glyph.WhatsApp, s.whatsapp, "${s.whatsapp}: ${shownPhone(n)}") { go.whatsapp(n) })
            }
            j.audioUrl?.let { add(Tool(if (playing) Glyph.Stop else Glyph.Play, if (playing) s.stopRecording else s.playRecording) { go.play(it) }) }
        })
        Facts(j.said, j.urgency, ask = j.bring == 0)
        listOfNotNull(placeBeyond(summary, j.place), if (j.reports > 1) s.alsoReported(j.reports) else null).takeIf { it.isNotEmpty() }?.let { Note(it.joinToString(", ")) }
        if (j.maybeDuplicate) Text(s.maybeDuplicate, color = Haldi, style = type.bodyMedium)
        if (j.bring > 0) return@Page
        val sh = j.shelter
        if (sh == null) {
            if (here) Note(s.noShelter)
            return@Page
        }
        val name = if (hindi) sh.nameHi else sh.name
        // On the way, only that there is a bed; its buttons once they are with the person.
        if (!here) return@Page Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyph.Bed, null, Modifier.size(20.dp), Haldi)
            Note(s.bedAt(name, s.away(null, sh.distanceM)))
        }
        StitchRule()
        Column {
            Text(name, style = type.titleLarge)
            Note("${s.shelterHeld}, ${s.away(null, sh.distanceM)}")
            Text(s.bedsAge(sh.ageMin), color = if (sh.ageMin < 180) Lichen else Haldi, style = type.bodyMedium)
        }
        Tools(buildList {
            add(Tool(Glyph.Route, s.doMaps) { go.navigate(sh.lat, sh.lng) })
            if (sh.phone.isNotBlank()) add(Tool(Glyph.Call, s.doCall, "${s.doCall}: ${sh.phone}") { go.dial(sh.phone) })
            add(Tool(Glyph.Close, s.shelterFull, enabled = !busy) { go.shelterFull() })
        })
    }
}

/**
 * Short of blankets, having found more people: ask volunteers nearby to bring some. Then who is bringing
 * them, as the person who reported sees their volunteer.
 */
@Composable
private fun ColumnScope.MoreBlanketsPart(m: MoreBlankets?, busy: Boolean, ask: (Int) -> Unit) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    var open by rememberSaveable { mutableStateOf(false) }
    var count by rememberSaveable { mutableIntStateOf(2) }
    if (m != null) {
        Text(
            when (m.status) {
                "CLAIMED" -> s.moreComing(m.volunteerName, m.count)
                "ARRIVED" -> s.moreHere(m.volunteerName)
                "RESOLVED" -> s.moreDone(m.volunteerName, if (m.given > 0) m.given else m.count)
                "UNFILLED" -> s.moreNobody
                else -> s.moreFinding(m.count)
            },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = type.titleMedium,
        )
        if (m.status == "CLAIMED" && m.etaMin != null) Note(s.mapComing(m.etaMin))
        if (m.open) return
    }
    if (!open) return QuietButton(s.moreAsk, { open = true }, Modifier.fillMaxWidth(), !busy, icon = Glyph.Plus)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(s.moreHowMany, Modifier.weight(1f), style = type.titleMedium)
        Stepper(count, 1..20) { count = it }
    }
    MainButton(s.moreSend, { open = false; ask(count) }, enabled = !busy)
    LinkButton(s.cancel, { open = false }, Modifier.align(Alignment.CenterHorizontally))
}

@Composable
private fun BedsLeft(busy: Boolean, finish: (Int?) -> Unit) {
    val s = LocalStrings.current
    var n by rememberSaveable { mutableIntStateOf(5) }
    Page(bottom = {
        MainButton(s.done, { finish(n) }, enabled = !busy)
        LinkButton(s.skip, { finish(null) }, Modifier.align(Alignment.CenterHorizontally), enabled = !busy)
    }) {
        Rising(s.bedsLeft, MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(20.dp))
        Stepper(n, 0..500) { n = it }
    }
}
