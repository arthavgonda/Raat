package com.example.raat

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.CompositionLocalProvider
import com.example.raat.ui.Actions
import com.example.raat.ui.LocalCalm
import com.example.raat.ui.LocalNow
import com.example.raat.ui.Perm
import com.example.raat.ui.Perms
import com.example.raat.ui.RaatScreen
import com.example.raat.ui.theme.RaatTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Draws every screen in both languages to app/build/screens, without a device. */
@RunWith(RobolectricTestRunner::class)
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val t0 = 1797446700L
    private val now = (t0 + 130) * 1000
    private fun steps(vararg codes: String) = codes.mapIndexed { i, c ->
        val (code, name) = (c.split(":") + "").let { it[0] to it[1] }
        // "OFFERED:3" is three volunteers asked at once; "ACCEPTED:Imran" names who.
        if (code == "OFFERED") Step(t0 + i * 45, code, "", name.toIntOrNull() ?: 1) else Step(t0 + i * 45, code, name)
    }

    private val voice = List(44) { .3f + .6f * kotlin.math.abs(kotlin.math.sin(it * .55f)) * (if (it % 13 > 9) .35f else 1f) }
    private val place = Place(28.6139, 77.2090, 12, "Gate 2, Rajiv Chowk")
    private val heard = "सड़क किनारे एक बुज़ुर्ग आदमी सो रहे हैं, बहुत ठिठुर रहे हैं, उनके पास कंबल नहीं है।"
    private val report = ReportView("r1", "OFFERED", place = place.label, lat = place.lat, lng = place.lng, heard = heard,
        said = Said(1, true, listOf("asleep", "elderly", "shivering", "no_blanket")), urgency = "high", triagedBy = "agent", spoken = true)
    private val offer = Offer("i1", "high", place.label, "Elderly man shivering on the footpath by gate 2, no blanket.",
        "गेट 2 के पास फुटपाथ पर बुज़ुर्ग ठिठुर रहे हैं, कंबल नहीं है।", 1, 6, 1400, 45, now + 28_000,
        said = Said(1, true, listOf("elderly", "shivering", "no_blanket")))
    private val job = Job("i1", "CLAIMED", "high", place.lat, place.lng, place.label, 1, 2, true, offer.summaryEn, offer.summaryHi,
        Shelter("Demo shelter B", "डेमो आश्रय B", "", 0.0, 0.0, 32, 1250), "http://x/a.m4a",
        said = Said(1, true, listOf("asleep", "elderly", "shivering", "no_blanket")), callbackPhones = listOf("919811122333"))
    private val vol = State(isVolunteer = true, duty = Duty(true, 3, "Imran"))
    private fun talk(volunteerSide: Boolean) = Chat(true, "Imran", listOf(
        ChatMessage("1", !volunteerSide, "reporter", "He is under the blue sheet by the bus stop, next to the chemist.", null, t0 + 300),
        ChatMessage("2", !volunteerSide, "reporter", "", "http://x/p.jpg", t0 + 320),
        ChatMessage("3", volunteerSide, "volunteer", "Got it, two minutes away.", null, t0 + 400),
    ))
    private val coming = report.copy(status = "CLAIMED", volunteerName = "Imran", etaMin = 8, claimedAt = t0 + 60,
        timeline = steps("RECEIVED", "LOOKING", "OFFERED", "NO_REPLY", "OFFERED", "ACCEPTED:Imran"), chat = talk(false))

    private val screens = mapOf(
        "00-first" to (State(welcomed = false) to false),
        "01-ask" to (State() to false),
        "02-listening" to (State(draft = Draft.Recording(16f, .7f, voice.take(18)), weave = voice.take(18)) to false),
        "03-failed" to (State(draft = Draft.Failed(Fail.NETWORK)) to false),
        "04-asking" to (State(report = report.copy(timeline = steps("RECEIVED", "LOOKING", "OFFERED:3", "NO_REPLY", "OFFERED:2"))) to false),
        "05-coming" to (State(report = coming) to false),
        "31-chat" to (State(report = coming, chatOpen = true) to false),
        "32-chat-volunteer" to (vol.copy(duty = vol.duty.copy(job = job.copy(chat = talk(true))), chatOpen = true) to true),
        "33-details-ask" to (State(onboarded = 2) to true),
        "36-chat-photos" to (State(report = coming, chatOpen = true, chatPicked = listOf("content://photos/1", "content://photos/2")) to false),
        "34-profile" to (State() to false),
        "35-profile-volunteer" to (vol.copy(memberOrg = "Goonj Dehradun", email = "i•••n@gmail.com") to true),
        "06-resolved" to (State(report = report.copy(status = "RESOLVED", outcome = "SHELTER", merged = true, timeline = steps("RECEIVED", "JOINED", "OFFERED", "ACCEPTED:Imran", "ARRIVED:Imran", "RESOLVED"))) to false),
        "06-shared" to (State(report = report.copy(callbackPhone = "9811122333", timeline = steps("RECEIVED", "LOOKING", "OFFERED:3"))) to false),
        "07-emergency" to (State(report = report.copy(status = "EMERGENCY", emergency = true, timeline = steps("RECEIVED", "EMERGENCY"))) to false),
        "09-off-duty" to (State(isVolunteer = true, duty = Duty(false, 2, "Imran")) to true),
        "10-on-duty" to (vol to true),
        "11-offer" to (vol.copy(duty = vol.duty.copy(offer = offer)) to true),
        "12-job" to (vol.copy(duty = vol.duty.copy(job = job.copy(chat = talk(true).copy(messages = talk(true).messages.take(2))))) to true),
        "13-arrived" to (vol.copy(duty = vol.duty.copy(job = job.copy(status = "ARRIVED"))) to true),
        "37-more-blankets" to (vol.copy(duty = vol.duty.copy(job = job.copy(status = "ARRIVED",
            moreBlankets = MoreBlankets(3, "CLAIMED", "Asha", 6, 0)))) to true),
        "38-bring" to (vol.copy(duty = vol.duty.copy(job = job.copy(bring = 3, shelter = null,
            summaryEn = "Imran needs 3 more blankets here, for people in the cold.", said = Said(3, true, listOf("no_blanket"))))) to true),
        "14-taken" to (vol.copy(notice = Notice.TAKEN) to true),
        "15-pending" to (State(pending = "Goonj Dehradun") to true),
        "16-removed" to (State(notice = Notice.REMOVED) to true),
        "39-email" to (State(onboarded = 2, needsEmail = true, emailAsk = EmailAsk.JOIN) to true),
        "16-moved" to (State(notice = Notice.MOVED) to true),
        "40-code" to (State(onboarded = 2, needsEmail = true, emailAsk = EmailAsk.JOIN, codeTo = "asha.k@gmail.com", notice = Notice.BAD_CODE) to true),
        "10-between" to (vol to true),
        "41-popup-email" to (State(isVolunteer = true, known = true, onboarded = 2, travel = "cycle", needsEmail = true, duty = Duty(false, 2, "Imran")) to true),
        "10-between-2" to (vol to true),
        "42-popup-code" to (State(isVolunteer = true, known = true, needsEmail = true, codeTo = "imran@gmail.com", duty = Duty(false, 2, "Imran")) to true),
        "43-popup-no-codes" to (State(isVolunteer = true, known = true, needsEmail = true, notice = Notice.NO_CODES, duty = Duty(false, 2, "Imran")) to true),
        "17-duty-ngo" to (State(isVolunteer = true, memberOrg = "Goonj Dehradun") to true),
        // The introduction's pages; each follows a screen of another kind so its page starts afresh.
        "18-details" to (State(onboarded = 2, notice = Notice.BAD_INVITE) to true),
        "19-popup" to (State(isVolunteer = true, known = true, duty = Duty(false, 2, "Imran")) to true),
        "20-travel" to (State(pending = "Goonj Dehradun", setup = true, known = true, travel = "") to true),
        "21-popup-travel" to (State(isVolunteer = true, known = true, onboarded = 2, duty = Duty(false, 2, "Imran")) to true),
        "22-permissions" to (State(isVolunteer = true, setup = true, travel = "cycle") to true),
        "22-permissions-yes" to (State(isVolunteer = true, setup = true, travel = "cycle") to true),
        "23-set" to (State(isVolunteer = true, known = true, onboarded = 2, travel = "cycle", duty = Duty(false, 2, "Imran")) to true),
        "24-how" to (State(isVolunteer = true, setup = true, travel = "cycle") to true),
        // The first-open pages, with the permission pop-up over them: asking, then refused, then allowed.
        "25-location" to (State(welcomed = false) to false),
        "26-location-no" to (State(welcomed = false) to false),
        "27-location-yes" to (State(welcomed = false) to false),
        "28-choice" to (State(welcomed = false) to false),
        "29-mic" to (State(welcomed = false) to false),
        "30-mic-no" to (State(welcomed = false) to false),
    )

    private val firstPage = mapOf("28-choice" to 1, "29-mic" to 1, "30-mic-no" to 1)

    /** What the phone allows, where it matters to the screen. */
    private val perms = mapOf(
        "19-popup" to Perms(notify = false), "22-permissions" to Perms(location = false, notify = false),
        "22-permissions-yes" to Perms(notify = false),
        // The pop-up before Android's dialog: asking, refused, allowed.
        "25-location" to Perms(location = false, asking = Perm.LOCATION),
        "26-location-no" to Perms(location = false, answers = mapOf(Perm.LOCATION to 1), asking = Perm.LOCATION),
        "27-location-yes" to Perms(answers = mapOf(Perm.LOCATION to 1), asking = Perm.LOCATION),
        "29-mic" to Perms(mic = false, asking = Perm.MIC), "30-mic-no" to Perms(mic = false, answers = mapOf(Perm.MIC to 1), asking = Perm.MIC),
    )

    private fun draw(folder: String, lang: Lang, calm: Boolean = false, light: Boolean = false) {
        val out = File("build/screens/$folder").apply { mkdirs() }
        val showing = androidx.compose.runtime.mutableStateOf(screens.keys.first())
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val (state, volunteering) = screens.getValue(showing.value)
            RaatTheme(dark = !light) {
                CompositionLocalProvider(LocalNow provides { now }, LocalCalm provides calm) {
                    RaatScreen(state.copy(lang = lang), place, true, false, false, volunteering, {}, object : Actions {},
                        perms[showing.value] ?: Perms(), firstPage[showing.value] ?: 0, profile = showing.value.startsWith("34") || showing.value.startsWith("35"))
                }
            }
        }
        for (name in screens.keys) {
            rule.runOnUiThread { showing.value = name }
            repeat(10) {
                rule.mainClock.advanceTimeBy(250)
                rule.waitForIdle()
                org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            }
            rule.runOnUiThread {
                val view = rule.activity.window.decorView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun english() = draw("en", Lang.EN)
    @Test fun hindi() = draw("hi", Lang.HI)
    @Test fun animationsOff() = draw("calm", Lang.EN, calm = true)
    @Test fun light() = draw("light", Lang.EN, light = true)

    /**
     * Films the demo at 25 frames a second, one phone per folder, to judge the motion without a device.
     * Slow, so it runs only with RAAT_FILM=1.
     */
    private fun film(folder: String, scenes: List<Triple<Float, Boolean, (Float) -> State>>) {
        org.junit.Assume.assumeTrue(System.getenv("RAAT_FILM") != null)
        val out = File("build/film/$folder").apply { deleteRecursively(); mkdirs() }
        var time = 0f
        val showing = androidx.compose.runtime.mutableStateOf(scenes[0].third(0f) to scenes[0].second)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            RaatTheme {
                CompositionLocalProvider(LocalNow provides { now + (time * 1000).toLong() }) {
                    RaatScreen(showing.value.first.copy(lang = Lang.EN), place, true, false, false, showing.value.second, {}, object : Actions {})
                }
            }
        }
        var frame = 0
        var begins = 0f
        for ((length, volunteering, state) in scenes) {
            while (time < begins + length) {
                rule.runOnUiThread { showing.value = state(time - begins) to volunteering }
                // A finger drawn across the blanket, early on.
                val x = (time - 1.2f) / .5f
                if (x in 0f..1f) {
                    val root = rule.activity.window.decorView
                    val act = if (x < .08f) 0 else if (x > .92f) 1 else 2
                    rule.runOnUiThread {
                        root.dispatchTouchEvent(android.view.MotionEvent.obtain(0, (time * 1000).toLong(), act, root.width * (.2f + .6f * x), root.height * .22f, 0))
                    }
                }
                rule.mainClock.advanceTimeBy(40)
                org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.MILLISECONDS)
                rule.runOnUiThread {
                    val view = rule.activity.window.decorView
                    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    File(out, "%04d.jpg".format(frame++)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                }
                time += .04f
            }
            begins += length
        }
    }

    private fun speech(t: Float) = (.45f + .45f * kotlin.math.sin(t * 7f) * kotlin.math.sin(t * 2.3f)).coerceIn(.05f, 1f)
    private val spoken = voice.take(8)
    private fun told(status: String, vararg codes: String) = { _: Float ->
        State(weave = spoken, report = report.copy(status = status, timeline = steps(*codes), volunteerName = "Imran", etaMin = 8, claimedAt = now / 1000 + 17, outcome = "BLANKET"))
    }

    @Test fun filmReporter() = film("reporter", listOf(
        Triple(3f, false) { _ -> State() },
        Triple(7f, false) { t -> voice.take((t * WEAVE_ROWS / 30).toInt() + 1).let { State(draft = Draft.Recording(t, speech(t), it), weave = it) } },
        Triple(1.6f, false) { _ -> State(draft = Draft.Sending, weave = spoken) },
        Triple(1.4f, false, told("DISPATCHING", "RECEIVED", "LOOKING")),
        Triple(3f, false, told("OFFERED", "RECEIVED", "LOOKING", "OFFERED")),
        Triple(4f, false, told("OFFERED", "RECEIVED", "LOOKING", "OFFERED", "NO_REPLY", "OFFERED")),
        Triple(3.4f, false, told("CLAIMED", "RECEIVED", "LOOKING", "OFFERED", "NO_REPLY", "OFFERED", "ACCEPTED:Imran")),
        Triple(2.6f, false, told("ARRIVED", "RECEIVED", "LOOKING", "OFFERED", "NO_REPLY", "OFFERED", "ACCEPTED:Imran", "ARRIVED:Imran")),
        Triple(4f, false, told("RESOLVED", "RECEIVED", "LOOKING", "OFFERED", "NO_REPLY", "OFFERED", "ACCEPTED:Imran", "ARRIVED:Imran", "RESOLVED")),
    ))

    @Test fun filmVolunteer() = film("volunteer", listOf(
        Triple(5f, true) { _ -> vol.copy(duty = vol.duty.copy(onDuty = false)) },
        Triple(11f, true) { _ -> vol },
        Triple(4f, true) { _ -> vol.copy(duty = vol.duty.copy(offer = offer.copy(expiresAt = now + 16_000 + 45_000))) },
        Triple(3.4f, true) { _ -> vol.copy(duty = vol.duty.copy(job = job)) },
        Triple(2.6f, true) { _ -> vol.copy(duty = vol.duty.copy(job = job.copy(status = "ARRIVED"))) },
        Triple(4f, true) { _ -> vol.copy(duty = vol.duty.copy(blankets = 2)) },
    ))

    /** A cheap phone with text turned up must still reach every button. */
    @Test @Config(qualifiers = "w320dp-h568dp-hdpi", fontScale = 1.3f)
    fun smallPhoneLargeText() = draw("small", Lang.HI)
}
