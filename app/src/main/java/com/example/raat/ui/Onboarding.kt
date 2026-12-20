package com.example.raat.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieClipSpec
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieAnimatable
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.raat.EmailAsk
import com.example.raat.LocalStrings
import com.example.raat.ONBOARDING_VERSION
import com.example.raat.PermText
import com.example.raat.R
import com.example.raat.State
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Moss
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.Pine
import com.example.raat.ui.theme.OnRani
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Wool

/** What a volunteer may still have to give, in the order the introduction asks for it. */
enum class Need { EMAIL, TRAVEL, PERMISSIONS, HOW }

enum class Perm { LOCATION, MIC, NOTIFY }

/**
 * Whether this phone lets Raat find the person, hear them and ring them. [answers] counts the times
 * Android's dialog (or settings) gave an answer, so a page knows its question was answered while it showed.
 */
data class Perms(
    val location: Boolean = true, val notify: Boolean = true, val mic: Boolean = true,
    val answers: Map<Perm, Int> = emptyMap(),
    /** A pop-up the app itself opened: on launch, on tapping to speak, after a report. [askingSince] as [since] below. */
    val asking: Perm? = null, val askingSince: Int = 0,
) {
    fun on(p: Perm) = when (p) {
        Perm.LOCATION -> location
        Perm.MIC -> mic
        Perm.NOTIFY -> notify
    }
}

val State.joined get() = isVolunteer || pending.isNotEmpty()

/**
 * Checked again on every launch, so an update that adds a question asks it of people who joined
 * before. Travel is needed for dispatch; permissions and how requests work are asked once per version.
 */
fun needs(s: State, p: Perms) = buildList {
    if (s.needsEmail) add(Need.EMAIL)  // when the server says so
    if (s.travel.isEmpty()) add(Need.TRAVEL)
    if (!p.location || !p.notify) add(Need.PERMISSIONS)
    if (s.onboarded < ONBOARDING_VERSION) add(Need.HOW)
}

/** Someone who joined on an older version, with something missing: a pop-up, not the whole introduction. */
fun popUpDue(s: State, p: Perms): Boolean {
    if (!s.joined || s.setup || !(s.known || s.needsEmail)) return false
    val n = needs(s, p)
    return Need.EMAIL in n || Need.TRAVEL in n || s.onboarded < ONBOARDING_VERSION && n.isNotEmpty()
}

private val TRAVEL = listOf("foot", "cycle", "bike", "car")

private fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(addPathNodes(path), fill = SolidColor(Color.White)).build()

private val Walk = icon("walk", "M13.5,5.5c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM9.8,8.9L7,23h2.1l1.8,-8 2.1,2v6h2v-7.5l-2.1,-2 0.6,-3C14.8,12 16.8,13 19,13v-2c-1.9,0 -3.5,-1 -4.3,-2.4l-1,-1.6c-0.4,-0.6 -1,-1 -1.7,-1 -0.3,0 -0.5,0.1 -0.8,0.1L6,8.3V13h2V9.6l1.8,-0.7")
private val Cycle = icon("cycle", "M15.5,5.5c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM5,12c-2.8,0 -5,2.2 -5,5s2.2,5 5,5 5,-2.2 5,-5 -2.2,-5 -5,-5zM5,20.5c-1.9,0 -3.5,-1.6 -3.5,-3.5s1.6,-3.5 3.5,-3.5 3.5,1.6 3.5,3.5 -1.6,3.5 -3.5,3.5zM10.8,10.5l2.4,-2.4 0.8,0.8c1.3,1.3 3,2.1 5.1,2.1V9c-1.5,0 -2.7,-0.6 -3.6,-1.5l-1.9,-1.9c-0.5,-0.4 -1,-0.6 -1.6,-0.6s-1.1,0.2 -1.4,0.6L7.8,8.4c-0.4,0.4 -0.6,0.9 -0.6,1.4 0,0.6 0.2,1.1 0.6,1.4L11,14v5h2v-6.2l-2.2,-2.3zM19,12c-2.8,0 -5,2.2 -5,5s2.2,5 5,5 5,-2.2 5,-5 -2.2,-5 -5,-5zM19,20.5c-1.9,0 -3.5,-1.6 -3.5,-3.5s1.6,-3.5 3.5,-3.5 3.5,1.6 3.5,3.5 -1.6,3.5 -3.5,3.5z")
private val Scooter = icon("scooter", "M20,11c-0.18,0 -0.36,0.03 -0.53,0.05L17.41,9H20V6l-3.72,1.86L13.41,5H9v2h3.59l2,2H11l-4,2L5,9H0v2h4c-2.21,0 -4,1.79 -4,4c0,2.21 1.79,4 4,4c2.21,0 4,-1.79 4,-4l2,2h3l3.49,-6.1l1.01,1.01C16.59,12.64 16,13.75 16,15c0,2.21 1.79,4 4,4c2.21,0 4,-1.79 4,-4C24,12.79 22.21,11 20,11zM4,17c-1.1,0 -2,-0.9 -2,-2c0,-1.1 0.9,-2 2,-2c1.1,0 2,0.9 2,2C6,16.1 5.1,17 4,17zM20,17c-1.1,0 -2,-0.9 -2,-2c0,-1.1 0.9,-2 2,-2s2,0.9 2,2C22,16.1 21.1,17 20,17z")
private val Car = icon("car", "M18.92,6.01C18.72,5.42 18.16,5 17.5,5h-11c-0.66,0 -1.21,0.42 -1.42,1.01L3,12v8c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-1h12v1c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-8l-2.08,-5.99zM6.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,13 6.5,13s1.5,0.67 1.5,1.5S7.33,16 6.5,16zM17.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5s0.67,-1.5 1.5,-1.5 1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5zM5,11l1.5,-4.5h11L19,11H5z")
private val Bell = icon("bell", "M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.89,2 2,2zM18,16v-5c0,-3.07 -1.64,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.63,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2z")
internal val Check = icon("check", "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z")
internal val modeIcon = mapOf("foot" to Walk, "cycle" to Cycle, "bike" to Scooter, "car" to Car)

/**
 * A scene drawn for Raat. Plays its intro once and then loops, or plays once and holds. With
 * animations turned off on the phone it shows one still frame, the end of the story.
 */
@Composable
fun Lottie(@RawRes res: Int, size: Dp, modifier: Modifier = Modifier, intro: String? = null, loop: String? = null, once: String? = null) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(res))
    val anim = rememberLottieAnimatable()
    val calm = LocalCalm.current
    // A new part (asking, then yes or no) starts from its own first frame.
    LaunchedEffect(composition, calm, intro, loop, once) {
        val c = composition ?: return@LaunchedEffect
        if (calm) {
            val m = (intro ?: once)?.let(c::getMarker)
            anim.snapTo(c, if (m == null) 0f else c.getProgressForFrame(m.startFrame + m.durationFrames))
            return@LaunchedEffect
        }
        if (intro != null) anim.animate(c, clipSpec = LottieClipSpec.Marker(intro))
        if (once != null) anim.animate(c, clipSpec = LottieClipSpec.Marker(once))
        else anim.animate(c, clipSpec = loop?.let { LottieClipSpec.Marker(it) }, iterations = LottieConstants.IterateForever)
    }
    Box(modifier.size(size).clearAndSetSemantics {}) { LottieAnimation(composition, { anim.progress }, Modifier.fillMaxSize()) }
}

private val scene = mapOf(Perm.LOCATION to R.raw.location, Perm.MIC to R.raw.voice, Perm.NOTIFY to R.raw.notify)

/**
 * A permission, asked in Raat's words first. [since] is the count of answers when it opened, so an earlier
 * no does not show as this one's. [then] runs when it closes, with whether it was allowed.
 */
class PermAsk(val p: Perm, val text: PermText, val since: Int, val then: (Boolean) -> Unit = {})

/**
 * Asks for [Perm] with the pop-up, then carries on with [then]. Already allowed: no pop-up, it carries on at once,
 * so the introduction only ever stops for what is missing.
 */
val LocalAskPerm = staticCompositionLocalOf<(Perm, PermText, (Boolean) -> Unit) -> Unit> { { _, _, then -> then(true) } }

/**
 * Raat's pop-up before Android's dialog. It rises from the bottom over a dimmed screen and its scene loops
 * while it asks. Only Allow brings up Android's dialog; once that answers, the scene plays yes or no. Yes
 * closes by itself; a no is never a dead end, and says the way around it.
 */
@Composable
fun PermissionPopup(ask: PermAsk?, perms: Perms, allow: (Perm) -> Unit, close: (PermAsk, Boolean) -> Unit) {
    // Kept while it slides away, so its words do not vanish before it does.
    var last by remember { mutableStateOf(ask) }
    if (ask != null) last = ask
    AnimatedVisibility(ask != null, enter = fadeIn(tween(240)), exit = fadeOut(tween(220, 60))) {
        val a = last ?: return@AnimatedVisibility
        key(a) { PopupSheet(a, perms, allow, close) }
    }
}

@Composable
private fun AnimatedVisibilityScope.PopupSheet(a: PermAsk, perms: Perms, allow: (Perm) -> Unit, close: (PermAsk, Boolean) -> Unit) {
    val s = LocalStrings.current
    val on = perms.on(a.p)
    val state = when {
        on -> "yes"
        (perms.answers[a.p] ?: 0) > a.since -> "no"
        else -> "ask"
    }
    val (title, body) = when (state) {
        "yes" -> a.text.yes to a.text.yesWhy
        "no" -> a.text.no to a.text.noWhy
        else -> a.text.ask to a.text.askWhy
    }
    // Allowed: the tick plays, and the pop-up goes by itself.
    LaunchedEffect(state) { if (state == "yes") { delay(1700); close(a, true) } }
    BackHandler { close(a, on) }
    Box(
        Modifier.fillMaxSize().background(Kohl.copy(alpha = .66f)).stopsTaps { if (state != "yes") close(a, on) },
        Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .animateEnterExit(enter = slideInVertically(spring(.78f, 260f)) { it }, exit = slideOutVertically(tween(260)) { it })
                .fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Pine).knitted()
                .stitched(Rani, 30.dp, 6.dp).stopsTaps()
                .navigationBarsPadding().semantics { paneTitle = title }
                .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 12.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(44.dp, 5.dp).clip(CircleShape).background(Seam))
            Lottie(
                scene.getValue(a.p), 184.dp,
                Modifier.align(Alignment.CenterHorizontally)
                    .animateEnterExit(enter = scaleIn(spring(.5f, 220f), initialScale = .55f) + fadeIn(tween(200, 120))),
                loop = "ask".takeIf { state == "ask" }, once = state.takeIf { it != "ask" },
            )
            AnimatedContent(title to body, label = "answer", transitionSpec = { fadeIn(tween(260, 120)) togetherWith fadeOut(tween(120)) }) { (t, b) ->
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
                    Rising(t, MaterialTheme.typography.headlineMedium)
                    Text(b, color = Lichen, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(6.dp))
            AnimatedContent(state, label = "buttons", transitionSpec = { fadeIn(tween(220, 160)) togetherWith fadeOut(tween(100)) }) { now ->
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                    when (now) {
                        "ask" -> {
                            MainButton(s.permAllow, { allow(a.p) })
                            LinkButton(s.notNow, { close(a, false) }, Modifier.align(Alignment.CenterHorizontally))
                        }
                        "yes" -> MainButton(s.done, { close(a, true) })
                        else -> {
                            MainButton(s.permGoOn, { close(a, false) })
                            LinkButton(s.tryAgain, { allow(a.p) }, Modifier.align(Alignment.CenterHorizontally))
                        }
                    }
                }
            }
        }
    }
}

/** The pages of the first open, before it splits into reporting and volunteering. */
const val FIRST_WELCOME = 0
const val FIRST_CHOICE = 1

/**
 * The first time the app opens: what Raat is, then which way in. Location is asked in a pop-up on the
 * way from the first page to the second, and the microphone on the way to reporting, each only if the
 * phone has not already allowed it. Volunteering goes to the volunteer introduction. Emergency help is
 * on every page, so someone with an emergency is never held up.
 */
@Composable
fun FirstRun(page: Int, setPage: (Int) -> Unit, go: Actions, volunteer: () -> Unit) {
    val s = LocalStrings.current
    val askPerm = LocalAskPerm.current
    BackHandler(page > FIRST_WELCOME) { setPage(FIRST_WELCOME) }
    Column(Modifier.fillMaxSize()) {
        if (page > FIRST_WELCOME) BackBar { setPage(FIRST_WELCOME) }
        AnimatedContent(
            page, Modifier.weight(1f), label = "first",
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(320)) { it / 5 * dir } + fadeIn(tween(240, 80))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 6 * dir } + fadeOut(tween(120)))
            },
        ) { at ->
            when (at) {
                FIRST_WELCOME -> Page(bottom = {
                    MainButton(s.obStart, { askPerm(Perm.LOCATION, s.pLocation) { setPage(FIRST_CHOICE) } })
                    EmergencyBar(go::call112)
                }) {
                    Lottie(R.raw.welcome, 200.dp, Modifier.align(Alignment.CenterHorizontally), intro = "intro", loop = "loop")
                    Rising(s.firstTitle, MaterialTheme.typography.displaySmall)
                    Text(s.firstBody, color = Lichen, style = MaterialTheme.typography.bodyLarge)
                }
                else -> Page(bottom = {
                    MainButton(s.firstReport, { askPerm(Perm.MIC, s.pMic) { go.welcomed(false) } })
                    QuietButton(s.firstVolunteer, volunteer, Modifier.fillMaxWidth())
                    EmergencyBar(go::call112)
                }) {
                    Lottie(R.raw.welcome, 160.dp, Modifier.align(Alignment.CenterHorizontally), loop = "loop")
                    Rising(s.choiceTitle, MaterialTheme.typography.displaySmall)
                    Text(s.firstBody, color = Lichen, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Back, on its own: the first-open pages branch, so there is no count to show. */
@Composable
private fun BackBar(back: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 2.dp)) { RoundButton(Glyph.Back, LocalStrings.current.back, true, back) }

/** The volunteer introduction, always these four steps, so the count never changes under them. */
private const val AFTER_DETAILS = 5  // where a step is its place in STEPS, times ten
private val STEPS = listOf("DETAILS", Need.TRAVEL.name, Need.PERMISSIONS.name, Need.HOW.name)

/**
 * The volunteer introduction: details, how they travel, permissions, how a request works. Joining
 * happens on the details page, so a wrong code is caught there; if the app closes after it, the
 * pop-up asks for the rest. Back goes one step back; on the first step it leaves for reporting.
 */
@Composable
fun SetupScreen(
    s: State, perms: Perms, busy: Boolean, badInvite: Boolean, badPhone: Boolean, go: VolunteerActions, exit: () -> Unit,
) {
    val str = LocalStrings.current
    val askPerm = LocalAskPerm.current
    val joined = s.joined
    var page by rememberSaveable { mutableIntStateOf(0) }
    // With both already allowed, the permissions step has nothing to ask and is stepped over both ways.
    val allowed = perms.location && perms.notify
    val permsAt = STEPS.indexOf(Need.PERMISSIONS.name)
    fun back() { page = if (page == permsAt + 1 && allowed) permsAt - 1 else page - 1 }
    fun text(p: Perm) = if (p == Perm.LOCATION) str.pLocationDuty else str.pNotify
    // On joining, the first step that still needs an answer.
    LaunchedEffect(joined) {
        if (joined && page == 0) page = when {
            s.travel.isEmpty() -> 1
            !perms.location || !perms.notify -> 2
            else -> 3
        }
    }
    LaunchedEffect(page) { if (page >= STEPS.size) go.finishSetup() }
    BackHandler(page in 1 until STEPS.size) { back() }
    val at = page.coerceAtMost(STEPS.lastIndex)
    // Each step keeps what was typed or picked when they come back to it.
    val kept = rememberSaveableStateHolder()
    // Joining waits for their email: a page between the details and the next step, if the server asks.
    val email = s.emailAsk == EmailAsk.JOIN
    Column(Modifier.fillMaxSize()) {
        StepBar(at, STEPS.size) {
            if (email) leaveEmail(s, go) else if (page == 0) exit() else back()
        }
        AnimatedContent(
            if (email) AFTER_DETAILS else at * 10, Modifier.weight(1f), label = "setup",
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(320)) { it / 5 * dir } + fadeIn(tween(240, 80))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 6 * dir } + fadeOut(tween(120)))
            },
        ) { step ->
            kept.SaveableStateProvider(step) {
                if (step == AFTER_DETAILS) EmailPage(s, go) else when (STEPS[step / 10]) {
                    // Already joined and back here to fix something: joining again updates it.
                    "DETAILS" -> JoinScreen(busy, badInvite, badPhone, go, s.joinCode, s.joinOrg) { n, c, b, p -> go.join(n, c, b, p); if (joined) page = 1 }
                    Need.TRAVEL.name -> Page(bottom = {
                        MainButton(str.obNext, { page = if (allowed) permsAt + 1 else permsAt }, enabled = s.travel.isNotEmpty() && !busy)
                    }) {
                        Lottie(R.raw.coming, 160.dp, Modifier.align(Alignment.CenterHorizontally))
                        TravelPart(s.travel, busy, go::setTravel, big = true)
                    }
                    Need.PERMISSIONS.name -> {
                        // As the step opens, a pop-up for each one still off, one after the other. The rows say
                        // where each stands, and one still off can be asked again from its row.
                        val now by rememberUpdatedState(perms)
                        var asked by rememberSaveable { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            if (asked) return@LaunchedEffect
                            asked = true
                            fun next(left: List<Perm>) {
                                val p = left.firstOrNull { !now.on(it) } ?: return
                                askPerm(p, text(p)) { next(left.drop(left.indexOf(p) + 1)) }
                            }
                            delay(350)
                            next(listOf(Perm.LOCATION, Perm.NOTIFY))
                        }
                        Page(bottom = { MainButton(str.obNext, { page++ }) }) {
                            Lottie(R.raw.permissions, 160.dp, Modifier.align(Alignment.CenterHorizontally))
                            PermissionsPart(perms, onlyMissing = false, big = true) { p -> askPerm(p, text(p)) {} }
                        }
                    }
                    else -> Page(bottom = { MainButton(str.obFinish, { page++ }) }) {
                        Lottie(R.raw.searching, 160.dp, Modifier.align(Alignment.CenterHorizontally))
                        HowPart(big = true)
                    }
                }
            }
        }
    }
}

/** Back, and where in the introduction they are: one stitch per step. */
@Composable
private fun StepBar(at: Int, total: Int, back: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 2.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        RoundButton(Glyph.Back, LocalStrings.current.back, true, back)
        Dots(at, total, Modifier.weight(1f))
    }
}

@Composable
private fun Dots(at: Int, total: Int, modifier: Modifier = Modifier) {
    val label = LocalStrings.current.obStep(at + 1, total)
    Row(modifier.padding(vertical = 6.dp).semantics { contentDescription = label }, Arrangement.spacedBy(6.dp)) {
        repeat(total) {
            val fill by animateColorAsState(if (it <= at) Rani else Seam, tween(280), label = "step")
            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(fill))
        }
    }
}

@Composable
internal fun Choice(text: String, on: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, pick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.squash(source).embroidered(if (on) Rani else Moss, 18.dp, edge(if (on) Rani else Moss), if (on) OnRani.copy(alpha = .45f) else null)
            .selectable(on, interactionSource = source, indication = null, role = Role.RadioButton, onClick = pick)
            .heightIn(min = if (icon != null) 92.dp else 56.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(30.dp), if (on) OnRani else Rani)
        Text(text, color = if (on) OnRani else Wool, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    }
}

/** Saved as soon as it is picked: nothing is lost if they close the app on the next page. */
@Composable
private fun ColumnScope.TravelPart(travel: String, busy: Boolean, pick: (String) -> Unit, big: Boolean) {
    val s = LocalStrings.current
    if (big) Rising(s.travelTitle, MaterialTheme.typography.displaySmall)
    else Text(s.travelTitle, style = MaterialTheme.typography.titleLarge)
    Text(s.travelBody, color = Lichen, style = if (big) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
    for (row in TRAVEL.chunked(2)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        for (m in row) Choice(s.travelModes.getValue(m), travel == m, Modifier.weight(1f), modeIcon.getValue(m)) { if (!busy) pick(m) }
    }
    if (travel.isNotEmpty()) Note(s.travelReach(travel))
}

@Composable
private fun ColumnScope.PermissionsPart(perms: Perms, onlyMissing: Boolean, big: Boolean, ask: (Perm) -> Unit) {
    val s = LocalStrings.current
    if (big) {
        Rising(s.permsTitle, MaterialTheme.typography.displaySmall)
        Text(s.permsBody, color = Lichen, style = MaterialTheme.typography.bodyLarge)
    }
    // Each row still off asks again, through the pop-up.
    if (!onlyMissing || !perms.location) PermissionRow(Glyph.Pin, s.permLocation, s.permLocationWhy, perms.location) { ask(Perm.LOCATION) }
    if (!onlyMissing || !perms.notify) PermissionRow(Bell, s.permNotify, s.permNotifyWhy, perms.notify) { ask(Perm.NOTIFY) }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, why: String, on: Boolean, allow: (() -> Unit)?) {
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Fir).padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(26.dp), Rani)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(why, color = Lichen, style = MaterialTheme.typography.bodyMedium)
        }
        if (on) Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Icon(Check, null, Modifier.size(20.dp), Lichen)
            Text(s.permOn, color = Lichen, style = MaterialTheme.typography.labelLarge)
        } else if (allow != null) {
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier.squash(source).clip(RoundedCornerShape(14.dp)).background(Rani)
                    .clickable(source, null, role = Role.Button, onClick = allow).heightIn(min = 48.dp).widthIn(min = 72.dp)
                    .padding(horizontal = 14.dp),
                Alignment.Center,
            ) { Text(s.permAllow, color = OnRani, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun ColumnScope.HowPart(big: Boolean) {
    val s = LocalStrings.current
    if (big) Rising(s.howTitle, MaterialTheme.typography.displaySmall)
    else Text(s.howTitle, style = MaterialTheme.typography.titleLarge)
    s.howSteps.forEachIndexed { i, line ->
        val last = i == s.howSteps.lastIndex
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.spacedBy(12.dp), Alignment.Top) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(if (last) Haldi else Fir), Alignment.Center) {
                if (last) Icon(Glyph.Call, null, Modifier.size(16.dp), Kohl)
                else Text("${i + 1}", color = Rani, style = MaterialTheme.typography.labelLarge)
            }
            Text(line, Modifier.weight(1f).padding(top = 3.dp), color = if (last) Haldi else Wool,
                style = if (big) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * For volunteers who joined on an older version: only what this version needs and they lack,
 * over the duty screen. Never over a request or a job.
 */
@Composable
fun NewStepsSheet(s: State, perms: Perms, busy: Boolean, go: VolunteerActions, later: () -> Unit) {
    val str = LocalStrings.current
    val asking = remember { needs(s, perms) }
    val form = rememberEmailForm()
    BackHandler(onBack = later)
    Box(
        Modifier.fillMaxSize().background(Kohl.copy(alpha = .72f))
            .stopsTaps().statusBarsPadding().padding(top = 28.dp),
        Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Pine).knitted()
                .stitched(Rani, 28.dp, 6.dp).navigationBarsPadding().semantics { paneTitle = str.upTitle }
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp),
        ) {
          // The buttons stay in reach however much there is to read above them.
          Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
            Text(str.upTitle, style = MaterialTheme.typography.headlineSmall)
            if (Need.EMAIL in asking || Need.TRAVEL in asking) {
                Note(str.upBody)
                Spacer(Modifier.height(2.dp))
            }
            if (Need.EMAIL in asking) EmailPart(s, form, go, big = false)
            if (Need.TRAVEL in asking) {
                if (Need.EMAIL in asking) StitchRule()
                TravelPart(s.travel, busy, go::setTravel, big = false)
            }
            if (Need.PERMISSIONS in asking) {
                StitchRule()
                val askPerm = LocalAskPerm.current
                PermissionsPart(perms, onlyMissing = true, big = false) { p -> askPerm(p, if (p == Perm.LOCATION) str.pLocationDuty else str.pNotify) {} }
            }
            if (Need.HOW in asking) {
                StitchRule()
                HowPart(big = false)
            }
          }
            // The email first; then there is something to be done with.
            if (Need.EMAIL in asking && s.needsEmail) EmailButton(s, form, go)
            else MainButton(str.done, go::finishSetup, enabled = !busy && (Need.TRAVEL !in asking || s.travel.isNotEmpty()))
            LinkButton(str.upLater, later, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}
