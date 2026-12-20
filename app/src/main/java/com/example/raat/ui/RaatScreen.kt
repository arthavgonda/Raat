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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import org.json.JSONArray
import org.json.JSONObject
import com.example.raat.Draft
import com.example.raat.EmailAsk
import com.example.raat.Lang
import com.example.raat.LocalLang
import com.example.raat.LocalStrings
import com.example.raat.Notice
import com.example.raat.PermText
import com.example.raat.Place
import com.example.raat.Recorder
import com.example.raat.ReportView
import com.example.raat.State
import com.example.raat.Strings
import com.example.raat.WEAVE_ROWS
import com.example.raat.chatKey
import com.example.raat.minutesLeft
import com.example.raat.stringsFor
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Sun
import com.example.raat.ui.theme.Look
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.Pine
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Siren
import com.example.raat.ui.theme.Wool
import kotlin.math.exp

interface Actions : ReportActions, VolunteerActions {
    fun setLang(lang: Lang) {}
    fun welcomed(volunteer: Boolean) {}
    fun allowMic() {}
    /** A pop-up the app opened itself ([Perms.asking]) has closed, allowed or not. */
    fun askedDone(p: Perm, allowed: Boolean) {}
    fun dismissNotice() {}
    /** "light", "dark", or "" to follow the phone. */
    fun setLook(look: String) {}
    override fun call112() {}
}

private enum class At { FIRST, OFFER, LISTEN, SEND, CHAT, SETUP, PENDING, JOB, DUTY, FAILED, EMERGENCY, TRACK, ASK }

/** The chat on the side this phone is looking at: its job's, or its report's. */
private fun chatFor(s: State, volunteering: Boolean) = if (volunteering) s.duty.job?.chat else s.report?.chat

private fun at(s: State, volunteering: Boolean) = when {
    // Recording and an incoming request take the whole screen: nothing else matters then.
    s.duty.offer != null -> At.OFFER
    s.draft is Draft.Recording -> At.LISTEN
    s.draft is Draft.Sending -> At.SEND
    s.chatOpen && chatFor(s, volunteering) != null -> At.CHAT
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
    At.CHAT -> Scene(Pattern.House, visible = 0f)
    At.DUTY -> Scene(Pattern.House, dye = if (s.duty.onDuty) 1f else 0f, wind = if (s.duty.onDuty) 1f else .35f)
}

/**
 * What the map shows on this screen, as web/map.html takes it, or null for the blanket. The same as the
 * web app's: the reporter sees where help comes and whether it is on its way, never the volunteer; a
 * volunteer sees how far they may be asked, then only roughly where, then the exact spot and the streets.
 */
private fun mapState(at: At, s: State, place: Place?, typing: Boolean, t: Strings, now: Long): JSONObject? {
    fun pt(lat: Double, lng: Double, label: String? = null) = JSONObject().put("lat", lat).put("lng", lng).apply { label?.let { put("label", it) } }
    val me = place?.let { pt(it.lat, it.lng, t.mapYou) }
    return when (at) {
        At.ASK -> if (place == null || typing) null else JSONObject().put("spot", pt(place.lat, place.lng, t.mapHere))
            .apply { if (place.accuracy > 30) put("area", pt(place.lat, place.lng).put("radiusM", place.accuracy)) }
        At.TRACK -> s.report?.let { r ->
            val asking = r.status == "RECEIVED" || r.status == "DISPATCHING" || r.status == "OFFERED"
            val n = if (r.status == "CLAIMED") minutesLeft(r, now) else 0
            val there = r.status == "ARRIVED" || r.status == "RESOLVED"
            val label = when {
                asking -> t.mapAsking
                n >= 1 -> t.mapComing(n)
                there -> t.mapThere
                else -> t.mapHere
            }
            // When help is there, warmth spreads from the spot.
            JSONObject().put("spot", pt(r.lat, r.lng, label).put("asking", asking))
                .putOpt("warm", if (there) pt(r.lat, r.lng) else null)
        }
        At.DUTY -> if (s.duty.onDuty && place != null) JSONObject().put("me", me).put("reach", pt(place.lat, place.lng).put("km", s.duty.reachKm)) else null
        At.OFFER -> s.duty.offer?.area?.let { a ->
            JSONObject().putOpt("me", me).put("area", pt(a.lat, a.lng, t.mapArea).put("radiusM", a.radiusM)).put("showLine", me != null)
        }
        At.JOB -> s.duty.job?.let { j ->
            val there = j.status == "ARRIVED"
            // The volunteer is the ball the route unrolls from.
            JSONObject().putOpt("me", me?.put("ball", true)).put("spot", pt(j.lat, j.lng, t.mapPerson))
                .putOpt("warm", if (there) pt(j.lat, j.lng) else null)
                .putOpt("shelter", j.shelter?.let { sh -> pt(sh.lat, sh.lng, if (s.lang == Lang.HI) sh.nameHi else sh.name) })
                .putOpt("route", j.route.takeIf { it.size > 1 }?.let { r -> JSONArray(r.map { JSONArray(it) }) })
                .put("showLine", me != null)
        }
        else -> null
    }
}

/** How much of the blanket comes down over the map when help is there. */
private const val LANDED = .7f

/** Two rows of knitted stitches along the top of the sheet over the map: the blanket, drawn over the city. */
private fun DrawScope.knitEdge() {
    val w = 16.dp.toPx()
    val h = 13.dp.toPx()
    val rx = 2.7.dp.toPx()
    val ry = 6.dp.toPx()
    listOf(Rani, Haldi).forEachIndexed { row, color ->
        val mid = 5.dp.toPx() + row * (h + 1.dp.toPx()) + h / 2
        var x = if (row == 0) 0f else w / 2
        while (x < size.width) {
            for ((cx, angle) in listOf(x + w * .3f to -30f, x + w * .7f to 30f)) {
                rotate(angle, Offset(cx, mid)) { drawOval(color, Offset(cx - rx, mid - ry), Size(rx * 2, ry * 2)) }
            }
            x += w
        }
    }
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
    /** Off only in pictures of the screens, which cannot draw a web page. */
    maps: Boolean = true,
    /** Opens with the profile showing: for the screen pictures. */
    profile: Boolean = false,
) = CompositionLocalProvider(LocalStrings provides stringsFor(state.lang), LocalLang provides state.lang) {
    val here = at(state, volunteering)
    // Put off with "Later": asked again next time the app opens, if something needed is still missing.
    var later by rememberSaveable { mutableStateOf(false) }
    var firstPage by rememberSaveable(startPage) { mutableIntStateOf(startPage) }
    // Going on duty without a confirmed email brings it back at once.
    val popUp = (!later || state.emailAsk == EmailAsk.DUTY) && (here == At.DUTY || here == At.PENDING) && popUpDue(state, perms)
    // The permission pop-up: one a page asked for, or one the app opened itself.
    var asked by remember { mutableStateOf<PermAsk?>(null) }
    val permsNow by rememberUpdatedState(perms)
    val askPerm = remember {
        { p: Perm, text: PermText, then: (Boolean) -> Unit ->
            if (permsNow.on(p)) then(true) else asked = PermAsk(p, text, permsNow.answers[p] ?: 0, then)
        }
    }
    val strings = stringsFor(state.lang)
    val ownAsk = perms.asking?.let { p ->
        remember(p, perms.askingSince, strings) {
            val text = when (p) { Perm.LOCATION -> strings.pLocation; Perm.MIC -> strings.pMic; Perm.NOTIFY -> strings.pNotifyReport }
            PermAsk(p, text, perms.askingSince) { go.askedDone(p, it) }
        }
    }
    var typing by rememberSaveable { mutableStateOf(false) }
    // A join link opens the volunteer side, on the join page with the NGO's code.
    LaunchedEffect(state.joinCode) { if (state.joinCode.isNotEmpty() && !state.isVolunteer) setVolunteering(true) }
    // Shut when its job or report is over, or something more pressing takes the screen.
    LaunchedEffect(state.chatOpen, here) { if (state.chatOpen && here != At.CHAT) go.openChat(false) }
    val ground by animateColorAsState(if (here == At.EMERGENCY) Siren else Pine, tween(350), label = "ground")
    // The map where the blanket would hang, on the screens where where matters. If it cannot be drawn,
    // the blanket comes back.
    var mapFailed by rememberSaveable { mutableStateOf(false) }
    val mapAt = if (maps && !mapFailed) mapState(here, state, place, typing, stringsFor(state.lang), LocalNow.current()) else null
    var mapUsed by rememberSaveable { mutableStateOf(false) }
    if (mapAt != null) mapUsed = true
    val mapped = mapAt != null
    // When help has reached the person, the blanket comes down over the city, above the spot.
    val landed = mapped && (here == At.TRACK && state.report?.status.let { it == "ARRIVED" || it == "RESOLVED" } ||
        here == At.JOB && state.duty.job?.status == "ARRIVED")
    val scene = scene(here, state, typing).let { if (mapped) Scene(it.pattern, it.rows, visible = if (landed) LANDED else 0f, space = 0f, wind = it.wind) else it }
    var blanketHeight by remember { mutableStateOf(0.dp) }
    // Each step of a job or report stirs the cloth.
    val change = listOf(here, state.report?.status, state.duty.job?.status, state.duty.onDuty)
    val status = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    // On the way, the buttons matter more than the sky over the city.
    val onWay = here == At.JOB && state.duty.job?.status != "ARRIVED"
    val mapHeight = (LocalConfiguration.current.screenHeightDp * if (onWay) .33f else if (LocalConfiguration.current.screenHeightDp < 700) .4f else .44f).dp + status
    var profileOpen by rememberSaveable(profile) { mutableStateOf(profile) }
    CompositionLocalProvider(LocalAskPerm provides askPerm) { Surface(color = ground, contentColor = Wool) { Box(Modifier.knitted()) {
        // Kept once loaded, and hidden off the map screens, so going back to one is instant.
        if (mapUsed) MapLayer(
            // A night map in the dark look, a day map in the light one.
            (mapAt ?: JSONObject()).put("light", !Look.dark).put("top", status.value + if (landed) blanketHeight.value * LANDED + 10 else 56f).put("bottom", 22).toString(), mapped,
            Modifier.fillMaxWidth().height(mapHeight),
        ) { mapFailed = true }
        BlanketHost(scene, change) { blanket ->
            SideEffect { blanketHeight = blanket.height }
            val clear by animateDpAsState(
                if (here == At.CHAT) 0.dp else if (mapped) mapHeight - status - 22.dp else max(64.dp, blanket.height * scene.space - status + 4.dp), spring(.82f, 170f), label = "clear",
            )
            Column(Modifier.safeDrawingPadding().imePadding()) {
                // Both sides named, the one you are on lit. Hidden while one thing needs all the attention.
                val switching = here != At.OFFER && here != At.LISTEN && here != At.SEND && here != At.EMERGENCY && here != At.FIRST && here != At.CHAT
                // The chat has a bar of its own, saying who it is with.
                if (here != At.CHAT) Box(Modifier.height(clear)) { TopBar(state.lang, go::setLang, initialOf(state), { profileOpen = true }.takeIf { switching }) }
                // Over the map's lower edge, like a sheet.
                Column(Modifier.weight(1f).then(if (mapped) Modifier.clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(ground).knitted()
                    .drawBehind { knitEdge() }.padding(top = 38.dp) else Modifier)) {
                state.notice?.let { NoticeBar(it, go::dismissNotice) }
                AnimatedContent(
                    here to state, Modifier.weight(1f), contentKey = { it.first }, label = "screen",
                    transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(110)) using SizeTransform(clip = false) },
                ) { (screen, s) ->
                    when (screen) {
                        At.OFFER -> s.duty.offer?.let { OfferScreen(it, s.busy, go, tied = !mapped) }
                        At.LISTEN -> (s.draft as? Draft.Recording)?.let { ListeningScreen(it, go) }
                        At.SEND -> SendingScreen()
                        At.FIRST -> FirstRun(firstPage, { firstPage = it }, go) { firstPage = FIRST_CHOICE; setVolunteering(true) }
                        At.SETUP -> SetupScreen(s, perms, s.busy, s.notice == Notice.BAD_INVITE, s.notice == Notice.BAD_PHONE, go) { setVolunteering(false) }
                        At.PENDING -> PendingScreen(s.pending, go)
                        At.CHAT -> chatFor(s, volunteering)?.let { c ->
                            val key = chatKey(volunteering, (if (volunteering) s.duty.job?.id else s.report?.id).orEmpty())
                            ChatScreen(c, volunteering, key, s.busy, s.chatPicked, go)
                        }
                        At.JOB -> s.duty.job?.let { JobScreen(it, s.busy, playing, go, it.chat?.unread(s.chatSeen[chatKey(true, it.id)]) ?: 0, s.duty.blankets) }
                        At.DUTY -> DutyScreen(s.duty, s.busy, go, s.memberOrg)
                        At.FAILED -> (s.draft as? Draft.Failed)?.let { FailedScreen(it.why, go) }
                        At.EMERGENCY -> s.report?.let { EmergencyScreen(it, s.busy, go) }
                        At.TRACK -> s.report?.let { TrackScreen(it, go, s.busy, s.notice == Notice.BAD_PHONE, it.chat?.unread(s.chatSeen[chatKey(false, it.id)]) ?: 0) }
                        At.ASK -> AskScreen(place, locationOn, micDenied, typing, { typing = it }, go, small = mapped)
                    }
                }
                }
            }
        }
        // Finished with a ribbed hem, as a sweater is, in the space the system's buttons sit over.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .height(maxOf(14.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())).ribbed(lerp(ground, Color.Black, .22f)))
        AnimatedVisibility(popUp, enter = fadeIn(tween(200)) + slideInVertically(tween(360)) { it / 4 }, exit = fadeOut(tween(160))) {
            NewStepsSheet(state, perms, state.busy, go) { later = true; go.dropEmail(); go.finishSetup() }
        }
        AnimatedVisibility(profileOpen, enter = fadeIn(tween(200)) + slideInVertically(tween(360)) { it / 4 }, exit = fadeOut(tween(160))) {
            ProfileSheet(state, volunteering, { profileOpen = false; setVolunteering(it) }, go::setLook, { go.openNgo(true) }, { profileOpen = false; setVolunteering(false); go.forgetMe() }) { profileOpen = false }
        }
        // Over everything but an incoming request, which always comes first.
        PermissionPopup((asked ?: ownAsk).takeIf { here != At.OFFER }, perms, { p ->
            when (p) { Perm.LOCATION -> go.allowLocation(); Perm.MIC -> go.allowMic(); Perm.NOTIFY -> go.allowNotify() }
        }) { a, ok -> if (asked === a) asked = null; a.then(ok) }
        if (state.ngoOpen && here != At.OFFER) NgoPage(state.lang, Look.dark, state.ngo, locationOn, state.coordLink, go::ngoRegistered) { go.openNgo(false) }
    } } }
}

/**
 * Labels sewn onto the blanket: the name, the language, and the profile, which is the way between
 * reporting and volunteering. No switch: most people only ever do one of them.
 */
@Composable
private fun TopBar(lang: Lang, setLang: (Lang) -> Unit, initial: String?, openProfile: (() -> Unit)?) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        val shape = RoundedCornerShape(14.dp)
        Box(Modifier.clip(shape).background(Pine).stitched(Rani, 14.dp, 4.dp).heightIn(min = 48.dp).padding(horizontal = 18.dp), Alignment.Center) {
            Text(if (lang == Lang.HI) "रात" else "Raat", color = Wool, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.weight(1f))
        // Names the other language, in that language: one tap, and it can be found by someone who can't read this one.
        Box(
            Modifier.clip(shape).background(Wool).stitched(Pine.copy(alpha = .5f), 14.dp, 4.dp)
                .clickable(role = Role.Button) { setLang(if (lang == Lang.HI) Lang.EN else Lang.HI) }
                .heightIn(min = 48.dp).padding(horizontal = 18.dp),
            Alignment.Center,
        ) { Text(if (lang == Lang.HI) "English" else "हिंदी", color = Pine, style = MaterialTheme.typography.titleMedium) }
        if (openProfile != null) ProfileButton(initial, openProfile)
    }

@Composable
private fun NoticeBar(n: Notice, dismiss: () -> Unit) {
    val s = LocalStrings.current
    val text = when (n) {
        Notice.TAKEN -> s.taken
        Notice.EXPIRED -> s.expired
        Notice.OFFLINE -> s.offline
        Notice.NEED_LOCATION -> s.needLocation
        Notice.RUNS_NGO -> s.runsNgo
        Notice.ALREADY_VOLUNTEER -> s.alreadyVolunteer
        Notice.REMOVED -> s.removed
        Notice.CHAT_CLOSED -> s.chatClosed
        Notice.BAD_PHOTO -> s.badPhoto
        Notice.MOVED -> s.email.moved
        Notice.FORGOTTEN -> s.email.forgotten
        Notice.BAD_INVITE, Notice.BAD_PHONE, Notice.BAD_EMAIL, Notice.BAD_CODE, Notice.OLD_CODE, Notice.TOO_MANY_CODES,
        Notice.TOO_MANY_TRIES, Notice.NO_CODES -> return // shown beside the field instead
    }
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Sun).clickable(onClick = dismiss).padding(horizontal = 16.dp, vertical = 12.dp),
        color = Kohl, style = MaterialTheme.typography.titleMedium,
    )
}
