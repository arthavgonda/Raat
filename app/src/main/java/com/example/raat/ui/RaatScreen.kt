package com.example.raat.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.example.raat.Draft
import com.example.raat.Lang
import com.example.raat.LocalLang
import com.example.raat.LocalStrings
import com.example.raat.Notice
import com.example.raat.Place
import com.example.raat.Recorder
import com.example.raat.ReportView
import com.example.raat.State
import com.example.raat.WEAVE_ROWS
import com.example.raat.stringsFor
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.Pine
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Siren
import com.example.raat.ui.theme.Wool
import kotlin.math.exp

interface Actions : ReportActions, VolunteerActions {
    fun setLang(lang: Lang) {}
    fun welcomed(volunteer: Boolean) {}
    fun allowMic() {}
    fun dismissNotice() {}
    override fun call112() {}
}

private enum class At { FIRST, OFFER, LISTEN, SEND, SETUP, PENDING, JOB, DUTY, FAILED, EMERGENCY, TRACK, ASK }

private fun at(s: State, volunteering: Boolean) = when {
    // Recording and an incoming request take the whole screen: nothing else matters then.
    s.duty.offer != null -> At.OFFER
    s.draft is Draft.Recording -> At.LISTEN
    s.draft is Draft.Sending -> At.SEND
    // The first time the app opens, until they report or join. Volunteering from it goes to the
    // introduction, whose back arrow returns to the choice.
    !s.welcomed && !s.joined && s.report == null && s.draft == Draft.None && !volunteering -> At.FIRST
    // The introduction, until they have joined and been through what it still has to ask.
    volunteering && (!s.joined || s.setup) -> At.SETUP
    volunteering && !s.isVolunteer -> At.PENDING
    volunteering && s.duty.job != null -> At.JOB
    volunteering -> At.DUTY
    s.draft is Draft.Failed -> At.FAILED
    s.report != null -> if (isEmergency(s.report)) At.EMERGENCY else At.TRACK
    else -> At.ASK
}

private fun scene(at: At, s: State, typing: Boolean): Scene = when (at) {
    At.ASK -> Scene(Pattern.House, visible = if (typing) .34f else 1f)
    At.LISTEN -> (s.draft as Draft.Recording).let { d ->
        Scene(
            Pattern.of(d.weave), { Pattern.HEM + minOf(d.seconds * WEAVE_ROWS / Recorder.MAX_SECONDS, d.weave.size.toFloat()) },
            wind = .5f, voice = d.level,
        )
    }
    At.SEND, At.EMERGENCY -> Scene(Pattern.of(s.weave), visible = 0f)
    At.FAILED -> Scene(if (s.weave.isEmpty()) Pattern.House else Pattern.of(s.weave), visible = .62f, space = .68f)
    At.TRACK -> s.report!!.let { r ->
        val over = r.status == "ARRIVED" || r.status == "RESOLVED"
        Scene(
            if (s.weave.isEmpty()) Pattern.of(r.id) else Pattern.of(s.weave), { progress(r, it) * (Pattern.ROWS + 1) },
            space = if (over) 1f else .74f, knitting = !r.finished && r.status != "CLAIMED", wind = if (over) .7f else 1f,
        )
    }
    At.OFFER -> s.duty.offer!!.let { o ->
        Scene(Pattern.of(o.id), { (o.expiresAt - it).coerceAtLeast(0) / 1000f / o.offerSeconds * .74f * Pattern.ROWS }, space = .76f)
    }
    At.JOB -> Scene(Pattern.of(s.duty.job!!.id), visible = .36f)
    At.FIRST, At.SETUP, At.PENDING -> Scene(Pattern.House, visible = .36f)
    At.DUTY -> Scene(Pattern.House, dye = if (s.duty.onDuty) 1f else 0f, wind = if (s.duty.onDuty) 1f else .35f)
}

/** How much of the reporter's blanket is knitted. Creeps on while waiting; whole when help is there. */
private fun progress(r: ReportView, now: Long): Float {
    val asked = r.timeline.count { it.code == "OFFERED" }
    val base = when (r.status) {
        "RECEIVED" -> .29f
        "DISPATCHING" -> .36f
        "OFFERED" -> minOf(.44f + .06f * (asked - 1).coerceAtLeast(0), .58f)
        "CLAIMED" -> .72f
        "UNFILLED" -> return .5f
        else -> return 1f
    }
    if (r.status == "CLAIMED") return base
    val waited = (now / 1000f - (r.timeline.lastOrNull()?.at ?: (now / 1000))).coerceAtLeast(0f)
    return base + .08f * (1 - exp(-waited / 30f))
}

@Composable
fun RaatScreen(
    state: State, place: Place?, locationOn: Boolean, micDenied: Boolean, playing: Boolean,
    volunteering: Boolean, setVolunteering: (Boolean) -> Unit, go: Actions, perms: Perms = Perms(),
    /** Which first-open page to start on; only pictures of the screens start past the first. */
    startPage: Int = FIRST_WELCOME,
) = CompositionLocalProvider(LocalStrings provides stringsFor(state.lang), LocalLang provides state.lang) {
    val here = at(state, volunteering)
    // Put off with "Later": asked again next time the app opens, if something needed is still missing.
    var later by rememberSaveable { mutableStateOf(false) }
    var firstPage by rememberSaveable(startPage) { mutableIntStateOf(startPage) }
    val popUp = !later && (here == At.DUTY || here == At.PENDING) && popUpDue(state, perms)
    var typing by rememberSaveable { mutableStateOf(false) }
    val ground by animateColorAsState(if (here == At.EMERGENCY) Siren else Pine, tween(350), label = "ground")
    val scene = scene(here, state, typing)
    // Each step of a job or report stirs the cloth.
    val change = listOf(here, state.report?.status, state.duty.job?.status, state.duty.onDuty)
    Surface(color = ground, contentColor = Wool) { Box {
        BlanketHost(scene, change) { blanket ->
            val status = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
            val clear by animateDpAsState(max(64.dp, blanket.height * scene.space - status + 4.dp), spring(.82f, 170f), label = "clear")
            Column(Modifier.safeDrawingPadding().imePadding()) {
                // One switch to the other side, in place of tabs: the screen below gets the room.
                val switching = here != At.OFFER && here != At.LISTEN && here != At.SEND && here != At.EMERGENCY && here != At.FIRST
                Box(Modifier.height(clear)) { TopBar(state.lang, go::setLang, volunteering.takeIf { switching }) { setVolunteering(!volunteering) } }
                state.notice?.let { NoticeBar(it, go::dismissNotice) }
                AnimatedContent(
                    here to state, Modifier.weight(1f), contentKey = { it.first }, label = "screen",
                    transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(110)) using SizeTransform(clip = false) },
                ) { (screen, s) ->
                    when (screen) {
                        At.OFFER -> s.duty.offer?.let { OfferScreen(it, s.busy, go) }
                        At.LISTEN -> (s.draft as? Draft.Recording)?.let { ListeningScreen(it, go) }
                        At.SEND -> SendingScreen()
                        At.FIRST -> FirstRun(firstPage, { firstPage = it }, perms, go) { firstPage = FIRST_CHOICE; setVolunteering(true) }
                        At.SETUP -> SetupScreen(s, perms, s.busy, s.notice == Notice.BAD_INVITE, s.notice == Notice.BAD_PHONE, go) { setVolunteering(false) }
                        At.PENDING -> PendingScreen(s.pending, go)
                        At.JOB -> s.duty.job?.let { JobScreen(it, s.busy, playing, go) }
                        At.DUTY -> DutyScreen(s.duty, s.busy, go, s.memberOrg)
                        At.FAILED -> (s.draft as? Draft.Failed)?.let { FailedScreen(it.why, go) }
                        At.EMERGENCY -> s.report?.let { EmergencyScreen(it, s.busy, go) }
                        At.TRACK -> s.report?.let { TrackScreen(it, go, s.busy, s.notice == Notice.BAD_PHONE) }
                        At.ASK -> AskScreen(place, locationOn, micDenied, typing, { typing = it }, go)
                    }
                }
            }
        }
        AnimatedVisibility(popUp, enter = fadeIn(tween(200)) + slideInVertically(tween(360)) { it / 4 }, exit = fadeOut(tween(160))) {
            NewStepsSheet(state, perms, state.busy, go) { later = true; go.finishSetup() }
        }
    } }
}

/** Labels sewn onto the blanket: the name, a switch to the other side (when there is one), and the language. */
@Composable
private fun TopBar(lang: Lang, setLang: (Lang) -> Unit, volunteering: Boolean?, switch: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        val shape = RoundedCornerShape(14.dp)
        val s = LocalStrings.current
        Box(Modifier.clip(shape).background(Pine).stitched(Rani, 14.dp, 4.dp).heightIn(min = 48.dp).padding(horizontal = 18.dp), Alignment.Center) {
            Text(if (lang == Lang.HI) "रात" else "Raat", color = Wool, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.weight(1f))
        if (volunteering != null) Box(
            Modifier.clip(shape).background(Pine).stitched(Rani, 14.dp, 4.dp).clickable(role = Role.Button, onClick = switch)
                .heightIn(min = 48.dp).padding(horizontal = 16.dp),
            Alignment.Center,
        ) { Text(if (volunteering) s.tabReport else s.tabVolunteer, color = Wool, style = MaterialTheme.typography.titleMedium) }
        // Names the other language, in that language: one tap, and it can be found by someone who can't read this one.
        Box(
            Modifier.clip(shape).background(Wool).stitched(Pine.copy(alpha = .5f), 14.dp, 4.dp)
                .clickable(role = Role.Button) { setLang(if (lang == Lang.HI) Lang.EN else Lang.HI) }
                .heightIn(min = 48.dp).padding(horizontal = 18.dp),
            Alignment.Center,
        ) { Text(if (lang == Lang.HI) "English" else "हिंदी", color = Pine, style = MaterialTheme.typography.titleMedium) }
    }

@Composable
private fun NoticeBar(n: Notice, dismiss: () -> Unit) {
    val s = LocalStrings.current
    val text = when (n) {
        Notice.TAKEN -> s.taken
        Notice.EXPIRED -> s.expired
        Notice.OFFLINE -> s.offline
        Notice.NEED_LOCATION -> s.needLocation
        Notice.ALREADY_VOLUNTEER -> s.alreadyVolunteer
        Notice.REMOVED -> s.removed
        Notice.BAD_INVITE, Notice.BAD_PHONE -> return // shown beside the field instead
    }
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Haldi).clickable(onClick = dismiss).padding(horizontal = 16.dp, vertical = 12.dp),
        color = Kohl, style = MaterialTheme.typography.titleMedium,
    )
}
