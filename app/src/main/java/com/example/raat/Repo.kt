package com.example.raat

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job as CoroutineJob
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

enum class Fail { LOCATION, NETWORK, LIMIT, BUSY, MIC }
enum class Notice { TAKEN, EXPIRED, BAD_INVITE, BAD_PHONE, ALREADY_VOLUNTEER, REMOVED, OFFLINE, NEED_LOCATION, CHAT_CLOSED, BAD_PHOTO, RUNS_NGO,
    BAD_EMAIL, BAD_CODE, OLD_CODE, TOO_MANY_CODES, TOO_MANY_TRIES, NO_CODES, MOVED, FORGOTTEN }

/** What the server refused until their email is confirmed with a code, done once it is. */
enum class EmailAsk { JOIN, DUTY }

sealed interface Draft {
    data object None : Draft
    /** [weave] is how loud each stretch of speech was, one number per row of the blanket on screen. */
    data class Recording(val seconds: Float, val level: Float, val weave: List<Float>) : Draft
    data object Sending : Draft
    data class Failed(val why: Fail) : Draft
}

data class State(
    val lang: Lang = Lang.HI,
    val draft: Draft = Draft.None,
    val report: ReportView? = null,
    val isVolunteer: Boolean = false,
    /** The NGO this phone joined, until its coordinator approves them. */
    val pending: String = "",
    /** The NGO a volunteer belongs to, to say who can see them while on duty. */
    val memberOrg: String = "",
    val duty: Duty = Duty(),
    val busy: Boolean = false,
    val notice: Notice? = null,
    /** The last report's voice, as rows of a blanket. */
    val weave: List<Float> = emptyList(),
    /** How this volunteer gets around: foot, cycle, bike or car. Empty if never asked. */
    val travel: String = "",
    /** The last version of the volunteer introduction this phone went through, in full or as a pop-up. */
    val onboarded: Int = 0,
    /** Joined just now, from the introduction: its remaining steps follow as pages, not a pop-up. */
    val setup: Boolean = false,
    /** The server has said who this phone is since it opened, so nothing is asked twice. */
    val known: Boolean = false,
    /** Has seen the first screen, which asks whether they are reporting someone or volunteering. */
    val welcomed: Boolean = true,
    /** The chat with the other side is on screen. */
    val chatOpen: Boolean = false,
    /** The newest message read in each chat, by [chatKey]. */
    val chatSeen: Map<String, String> = emptyMap(),
    /** Photos chosen for the chat, as content URIs, waiting for Send. Four at most. */
    val chatPicked: List<String> = emptyList(),
    /** "light", "dark", or "" for whatever the phone is set to. */
    val look: String = "",
    /** The NGO this phone registered and runs, from its page inside the app. */
    val ngo: String = "",
    /** That page is open: the NGO's sign-up, or its dashboard. */
    val ngoOpen: Boolean = false,
    /** Opened from an NGO's join link: its code, and its name once looked up. */
    val joinCode: String = "", val joinOrg: String = "",
    /** The server asks for an email confirmed with a code before they go on; and the one confirmed, masked. */
    val needsEmail: Boolean = false, val email: String = "",
    /** What is waiting for it; where the code was sent, empty until it was; and when. */
    val emailAsk: EmailAsk? = null, val emailName: String = "", val codeTo: String = "", val codeAt: Long = 0,
    /** Opened from a coordinator's link: passed on to the NGO page, which signs them in. */
    val coordLink: String = "",
)

/** Which chat: this phone's job, or its report. */
fun chatKey(job: Boolean, id: String) = (if (job) "job:" else "report:") + id

/**
 * Raise this when the introduction gains a step. Volunteers who joined on an older version are
 * then asked only for what they are missing, in a pop-up, instead of going through it all again.
 */
const val ONBOARDING_VERSION = 2

/** Rows of the blanket that a full-length recording fills. */
const val WEAVE_ROWS = 33

/** One per process, shared by the screen and the background service. */
class Repo(private val context: Context, baseUrl: String = BuildConfig.API_URL, store: String = "raat") {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences(store, Context.MODE_PRIVATE)
    private val api = Api(baseUrl) { prefs.getString("token", null) }
    private val registering = Mutex()
    private val recorder = Recorder(context)
    private val notifier = Notifier(context)
    val locator = Locator(context, scope)

    val state = MutableStateFlow(
        State(
            lang = if (prefs.getString("lang", "HI") == "EN") Lang.EN else Lang.HI,
            isVolunteer = prefs.getBoolean("volunteer", false),
            pending = prefs.getString("pending", "")!!,
            memberOrg = prefs.getString("memberOrg", "")!!,
            report = prefs.getString("report", null)?.let { ReportView(it, "RECEIVED") },
            weave = prefs.getString("weave", "")!!.split(",").mapNotNull { it.toFloatOrNull() },
            travel = prefs.getString("travel", "")!!,
            look = prefs.getString("look", "")!!,
            ngo = prefs.getString("ngo", "")!!,
            onboarded = prefs.getInt("onboarded", 0),
            // Anyone who has used the app before is past the first screen.
            welcomed = prefs.getBoolean("welcomed", false) || prefs.contains("token") || prefs.contains("volunteer"),
            chatSeen = prefs.getString("chatSeen", "")!!.split(";").mapNotNull { e ->
                e.split("=").takeIf { it.size == 2 }?.let { it[0] to it[1] }
            }.toMap(),
        ),
    )
    var visible = false

    private class Pending(val id: String, val text: String?, val seconds: Int?)

    private var pending: Pending? = null
    private var recording: CoroutineJob? = null
    private var watching: CoroutineJob? = null
    private var sentFrom: Place? = null

    /** Bumped by every action, so a poll that started earlier cannot undo it. */
    private var revision = 0

    fun setLang(lang: Lang) {
        prefs.edit().putString("lang", lang.name).apply()
        state.update { it.copy(lang = lang) }
        notifier.createChannels(stringsFor(lang))
    }

    fun dismissNotice() = state.update { it.copy(notice = null) }
    fun say(n: Notice) = state.update { it.copy(notice = n) }

    // ---------------------------------------------------------- network ---

    private suspend fun <T> authed(block: suspend () -> T): T {
        register()
        return try {
            block()
        } catch (e: ApiError) {
            if (e.status != 401) throw e
            // The server no longer knows this phone. Start again as a new one.
            prefs.edit().remove("token").remove("volunteer").remove("pending").apply()
            state.update { it.copy(isVolunteer = false, pending = "", duty = Duty()) }
            register()
            block()
        }
    }

    private suspend fun register() = registering.withLock {
        if (prefs.getString("token", null) == null) {
            prefs.edit().putString("token", api.post("/devices").getString("token")).apply()
        }
    }

    /** What was refused until their email is confirmed, to carry on with afterwards. */
    private var refused: (suspend () -> Unit)? = null

    /** [ask]: for what the server may refuse until then. */
    private fun act(ask: EmailAsk? = null, name: String = "", block: suspend () -> Unit) = scope.launch {
        if (state.value.busy) return@launch
        revision++
        state.update { it.copy(busy = true, notice = null) }
        try {
            authed(block)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            if (e.code == "email_needed" && ask != null) {
                refused = block
                state.update { it.copy(needsEmail = true, emailAsk = ask, emailName = name) }
                return@launch
            }
            val notice = when (e.code) {
                "bad_email" -> Notice.BAD_EMAIL
                "bad_code" -> Notice.BAD_CODE
                "old_code" -> Notice.OLD_CODE
                "too_many_codes" -> Notice.TOO_MANY_CODES
                "too_many_tries" -> Notice.TOO_MANY_TRIES
                "no_codes_today" -> Notice.NO_CODES
                "taken" -> Notice.TAKEN
                "expired", "not_yours" -> Notice.EXPIRED
                "bad_invite" -> Notice.BAD_INVITE
                "bad_phone" -> Notice.BAD_PHONE
                "already_volunteer" -> Notice.ALREADY_VOLUNTEER
                "chat_closed" -> Notice.CHAT_CLOSED
                "bad_photo" -> Notice.BAD_PHOTO
                else -> Notice.OFFLINE
            }
            state.update { it.copy(notice = notice, duty = it.duty.copy(offer = null)) }
        } catch (e: IOException) {
            state.update { it.copy(notice = Notice.OFFLINE) }
        } finally {
            revision++
            state.update { it.copy(busy = false) }
        }
        watch()
    }

    // ----------------------------------------------------------- report ---

    fun startRecording() {
        if (state.value.draft is Draft.Recording) return
        try {
            recorder.start()
        } catch (e: Exception) {
            state.update { it.copy(draft = Draft.Failed(Fail.MIC)) }
            return
        }
        recording = scope.launch {
            val weave = ArrayList<Float>()
            var loudest = .5f
            val begun = System.currentTimeMillis()
            while (true) {
                val seconds = (System.currentTimeMillis() - begun) / 1000f
                if (seconds >= Recorder.MAX_SECONDS) break
                val level = recorder.level()
                loudest = maxOf(loudest * .9f, level)
                if (weave.size <= seconds * WEAVE_ROWS / Recorder.MAX_SECONDS) weave += .12f + .95f * loudest
                state.update { it.copy(draft = Draft.Recording(seconds, level, weave.toList()), weave = weave.toList()) }
                delay(70)
            }
            recording = null
            finishRecording()
        }
    }

    fun finishRecording() {
        recording?.cancel()
        recording = null
        val seconds = recorder.stop()
        if (seconds == null) state.update { it.copy(draft = Draft.Failed(Fail.MIC)) }
        else submit(Pending(UUID.randomUUID().toString(), null, seconds))
    }

    fun cancelRecording() {
        recording?.cancel()
        recording = null
        recorder.stop()
        recorder.file.delete()
        state.update { it.copy(draft = Draft.None) }
    }

    fun sendText(text: String) {
        state.update { it.copy(weave = emptyList()) }
        submit(Pending(UUID.randomUUID().toString(), text.trim(), null))
    }

    fun retry() = pending?.let(::submit) ?: state.update { it.copy(draft = Draft.None) }

    fun discardDraft() {
        pending = null
        state.update { it.copy(draft = Draft.None) }
    }

    private fun submit(p: Pending) {
        pending = p
        state.update { it.copy(draft = Draft.Sending) }
        scope.launch {
            val why = send(p)
            if (why != null) state.update { it.copy(draft = Draft.Failed(why)) }
        }
    }

    private suspend fun send(p: Pending): Fail? {
        locator.start()
        val at = withTimeoutOrNull(20_000) { locator.place.filterNotNull().first() } ?: return Fail.LOCATION
        val audio = p.seconds?.let {
            withContext(Dispatchers.IO) { Base64.encodeToString(recorder.file.readBytes(), Base64.NO_WRAP) }
        }
        repeat(3) { attempt ->
            try {
                // Same id every time, so a lost reply can't create a second report.
                authed {
                    api.post(
                        "/reports", "id" to p.id, "text" to p.text, "audio" to audio,
                        "audioSeconds" to p.seconds, "lat" to at.lat, "lng" to at.lng,
                        "accuracy" to at.accuracy, "place" to at.label,
                    )
                }
                pending = null
                recorder.file.delete()
                prefs.edit().putString("report", p.id).putString("weave", state.value.weave.joinToString(",")).apply()
                revision++
                state.update {
                    it.copy(draft = Draft.None, report = ReportView(p.id, "RECEIVED", place = at.label, lat = at.lat, lng = at.lng))
                }
                watch()
                return null
            } catch (e: ApiError) {
                return when (e.code) {
                    "daily_limit" -> Fail.LIMIT
                    "busy" -> Fail.BUSY
                    "bad_audio", "empty" -> Fail.MIC
                    else -> Fail.NETWORK
                }
            } catch (e: IOException) {
                delay(1_500L * (attempt + 1))
            }
        }
        return Fail.NETWORK
    }

    fun sendVolunteerToo() = act {
        val id = state.value.report?.id ?: return@act
        setReport(parseReport(api.post("/reports/$id/volunteer")))
    }

    /** The reporter's number for the volunteer who goes, or empty to take it back. */
    fun setCallback(phone: String) = act {
        val id = state.value.report?.id ?: return@act
        setReport(parseReport(api.post("/reports/$id/phone", "phone" to phone.trim())))
    }

    fun clearReport() {
        revision++
        prefs.edit().remove("report").apply()
        state.update { it.copy(report = null) }
    }

    private fun setReport(new: ReportView) {
        val old = state.value.report
        state.update { it.copy(report = new) }
        if (!visible && old != null && old.status != new.status) notifier.report(new, stringsFor(state.value.lang))
        else news(old?.chat, new.chat)?.let { notifier.chat(it, new.chat!!.volunteer, stringsFor(state.value.lang)) }
    }

    // ------------------------------------------------------------- chat ---

    fun openChat(on: Boolean) = state.update { it.copy(chatOpen = on, notice = null) }

    /** Remembers the newest message read in a chat, so its button counts only what is new. */
    fun sawChat(key: String, id: String) {
        if (state.value.chatSeen[key] == id) return
        // A phone is in one report and one job at a time: a few are plenty to keep.
        val kept = (state.value.chatSeen - key + (key to id)).entries.toList().takeLast(4).associate { it.key to it.value }
        prefs.edit().putString("chatSeen", kept.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
        state.update { it.copy(chatSeen = kept) }
    }

    /** Adds photos chosen in the picker to those waiting for Send, up to four. */
    fun pickChat(uris: List<String>) = state.update { it.copy(chatPicked = (it.chatPicked + uris).distinct().take(4)) }
    fun unpickChat(uri: String) = state.update { it.copy(chatPicked = it.chatPicked - uri) }

    /**
     * Words, and the photos waiting, to the other side of the job or the report: one message a photo, each
     * made small first, the words going with the first.
     */
    fun sendChat(job: Boolean, text: String) = act {
        val uris = state.value.chatPicked
        state.update { it.copy(chatPicked = emptyList()) }
        val photos = withContext(Dispatchers.Default) { uris.mapNotNull { smallJpeg(context, Uri.parse(it)) } }
        if (photos.size < uris.size) state.update { it.copy(notice = Notice.BAD_PHOTO) }
        if (photos.isEmpty() && text.isBlank()) return@act
        val bodies = if (photos.isEmpty()) listOf(text to null) else photos.mapIndexed { i, p -> (if (i == 0) text else "") to p }
        for ((words, photo) in bodies) {
            if (job) {
                val id = state.value.duty.job?.id ?: return@act
                setJob(api.post("/jobs/$id/chat", "text" to words, "photo" to photo).getJSONObject("job").let(::parseJob))
            } else {
                val id = state.value.report?.id ?: return@act
                setReport(parseReport(api.post("/reports/$id/chat", "text" to words, "photo" to photo)))
            }
        }
    }

    fun openNgo(on: Boolean) = state.update { it.copy(ngoOpen = on, coordLink = if (on) it.coordLink else "") }

    /** A join link: the join page opens with its code, and says which NGO it is once that is known. */
    fun openJoin(code: String) {
        val c = code.trim().uppercase().filter { it.isLetterOrDigit() || it == '-' }.take(40)
        if (c.isEmpty()) return
        state.update { it.copy(joinCode = c, joinOrg = "", pending = if (it.isVolunteer) it.pending else "") }
        scope.launch {
            val name = runCatching { authed { api.get("/orgs/$c") }.optString("name") }.getOrNull()
            // A code that no NGO has: the page asks for one, as if there were no link.
            state.update { if (it.joinCode != c) it else if (name.isNullOrEmpty()) it.copy(joinCode = "") else it.copy(joinOrg = name) }
        }
    }

    /** A coordinator's link: their dashboard, inside the app. */
    fun openCoord(link: String) = state.update { it.copy(coordLink = link.take(200), ngoOpen = true) }

    /** The page inside the app says which NGO this phone now runs. */
    fun ngoRegistered(name: String) {
        if (name == state.value.ngo) return
        if (name.isBlank()) {  // its coordinator deleted their details
            prefs.edit().remove("ngo").apply()
            return state.update { it.copy(ngo = "", ngoOpen = false) }
        }
        prefs.edit().putString("ngo", name).apply()
        state.update { it.copy(ngo = name) }
        // Running an NGO takes this phone off duty: its volunteers are asked, and the coordinator watches the dashboard.
        if (state.value.duty.onDuty) setDuty(false, state.value.duty.blankets)
    }

    /** "light", "dark", or "" to follow the phone. */
    fun setLook(look: String) {
        prefs.edit().putString("look", look).apply()
        state.update { it.copy(look = look) }
    }

    /** A message from the other side that came while the app was closed, to tell them about. */
    private fun news(old: Chat?, new: Chat?): ChatMessage? {
        if (visible || old == null || new == null) return null
        val known = old.messages.mapTo(HashSet()) { it.id }
        return new.messages.lastOrNull { !it.mine && it.id !in known }
    }

    // ------------------------------------------------------- volunteering ---

    fun join(name: String, code: String, blankets: Int, phone: String = "") = act(EmailAsk.JOIN, name.trim()) {
        val travel = state.value.travel
        val r = api.post("/volunteers", "name" to name.trim(), "inviteCode" to code.trim(), "blankets" to blankets,
            "phone" to phone.trim(), *(if (travel.isEmpty()) arrayOf() else arrayOf("travel" to travel)))
        val duty = Duty(name = name.trim(), blankets = blankets)
        // The rest of the introduction carries on as pages.
        prefs.edit().putBoolean("welcomed", true).apply()
        if (r.optString("status") == "pending") {
            val org = r.optString("org")
            prefs.edit().putString("pending", org).apply()
            state.update { it.copy(pending = org, duty = duty, setup = true, known = true, welcomed = true) }
            watch()
        } else {
            prefs.edit().putBoolean("volunteer", true).remove("pending").apply()
            state.update { it.copy(isVolunteer = true, pending = "", duty = duty, setup = true, known = true, welcomed = true) }
        }
    }

    /** Saved on the server, where dispatch uses it for how far to ask them and when they would arrive. */
    fun setTravel(mode: String) = act {
        api.post("/profile", "travel" to mode)
        prefs.edit().putString("travel", mode).apply()
        state.update { it.copy(travel = mode) }
    }

    /** Past the first screen, to report or to volunteer. */
    fun welcome() {
        prefs.edit().putBoolean("welcomed", true).apply()
        state.update { it.copy(welcomed = true) }
    }

    /** The introduction, or the pop-up standing in for its new steps, is over. */
    fun finishSetup() {
        prefs.edit().putInt("onboarded", ONBOARDING_VERSION).apply()
        state.update { it.copy(onboarded = ONBOARDING_VERSION, setup = false) }
    }

    /** Joined one NGO and would rather use another code. */
    fun otherCode() = state.update { it.copy(pending = "", joinCode = "", joinOrg = "") }

    /** Approval and removal happen on the coordinator's phone; this is how this one finds out. */
    private suspend fun whoAmI() = knownAs(authed { api.get("/me") })

    private fun knownAs(me: JSONObject) {
        val volunteer = me.optString("role") == "volunteer"
        val pending = if (me.optString("role") == "pending") me.optString("org") else ""
        val org = if (volunteer) me.optString("org") else ""
        // Chosen on another device, or on the web, counts too.
        val travel = me.optString("travel").ifEmpty { state.value.travel }
        prefs.edit().putBoolean("volunteer", volunteer).putString("pending", pending).putString("memberOrg", org)
            .putString("travel", travel).apply()
        val removed = state.value.isVolunteer && !volunteer
        state.update {
            it.copy(isVolunteer = volunteer, pending = pending, memberOrg = org, travel = travel, known = true,
                duty = if (removed) Duty() else if (it.duty.name.isEmpty()) it.duty.copy(name = me.optString("name")) else it.duty,
                needsEmail = me.optBoolean("needsEmail"), email = me.optString("email"),
                notice = if (!removed) it.notice else if (me.optBoolean("moved")) Notice.MOVED else Notice.REMOVED)
        }
    }

    // ----------------------------------------------------------- email ---

    /** One already sent to this address still stands, so going back to it sends nothing; only [again] asks for another. */
    fun sendCode(address: String, again: Boolean = false) = act {
        val s = state.value
        val r = api.post("/email", "email" to address.trim(), "name" to s.emailName.ifEmpty { s.duty.name }, "lang" to s.lang.name.lowercase(), "again" to again)
        state.update { it.copy(codeTo = address.trim(), codeAt = System.currentTimeMillis() - (60 - r.optInt("wait", 60)) * 1000L) }
    }

    fun otherEmail() = state.update { it.copy(codeTo = "", notice = null) }

    /** Not now: back to what they were doing before. */
    fun dropEmail() {
        refused = null
        state.update { it.copy(emailAsk = null, codeTo = "", notice = null) }
    }

    /** Right: whatever was waiting for it carries on. On a new phone they may have their old place back already. */
    fun checkCode(code: String) = act {
        val was = state.value
        knownAs(api.post("/email/check", "email" to was.codeTo, "code" to code, "for" to "volunteer"))
        val next = refused
        refused = null
        try {
            if (was.emailAsk == EmailAsk.JOIN && state.value.run { isVolunteer || pending.isNotEmpty() }) {
                prefs.edit().putBoolean("welcomed", true).apply()
                state.update { it.copy(setup = true, welcomed = true) }
            } else next?.invoke()
        } finally {
            state.update { it.copy(emailAsk = null, codeTo = "", codeAt = 0) }
        }
    }

    /** Name, number, email, place with an NGO: gone from the server and from here. Their reports stay theirs to follow. */
    fun forgetMe() = act {
        api.post("/me/delete")
        locator.stop()
        prefs.edit().remove("volunteer").remove("pending").remove("memberOrg").remove("travel").remove("onboarded").apply()
        state.update {
            it.copy(isVolunteer = false, pending = "", memberOrg = "", travel = "", onboarded = 0, setup = false, duty = Duty(),
                needsEmail = false, email = "", joinCode = "", joinOrg = "", notice = Notice.FORGOTTEN)
        }
    }

    fun setDuty(on: Boolean, blankets: Int) = act(EmailAsk.DUTY) {
        if (!on) {
            api.post("/duty", "onDuty" to false)
            state.update { it.copy(duty = it.duty.copy(onDuty = false, offer = null)) }
            locator.stop()
            return@act
        }
        // An NGO's coordinator follows the night on the dashboard; requests go to its volunteers, not to them.
        if (state.value.ngo.isNotEmpty()) {
            state.update { it.copy(notice = Notice.RUNS_NGO) }
            return@act
        }
        locator.start()
        val at = withTimeoutOrNull(15_000) { locator.place.filterNotNull().first() }
        if (at == null) {
            state.update { it.copy(notice = Notice.NEED_LOCATION) }
            return@act
        }
        api.post("/duty", "onDuty" to true, "lat" to at.lat, "lng" to at.lng, "blankets" to blankets)
        sentFrom = at
        state.update { it.copy(duty = it.duty.copy(onDuty = true, blankets = blankets)) }
    }

    fun setBlankets(n: Int) = state.update { it.copy(duty = it.duty.copy(blankets = n.coerceIn(0, 50))) }

    fun accept() = act {
        val id = state.value.duty.offer?.id ?: return@act
        setJob(api.post("/jobs/$id/accept").getJSONObject("job").let(::parseJob))
    }

    fun decline() = act {
        val id = state.value.duty.offer?.id ?: return@act
        api.post("/jobs/$id/decline")
        setDutyState(state.value.duty.copy(offer = null))
    }

    fun arrived() = jobAction("arrived")
    fun shelterFull() = jobAction("shelter-full")

    private fun jobAction(name: String) = act {
        val id = state.value.duty.job?.id ?: return@act
        setJob(api.post("/jobs/$id/$name").getJSONObject("job").let(::parseJob))
    }

    /** given: blankets handed out there, more than one when they found others in the cold too. */
    fun resolve(outcome: String, bedsLeft: Int?, given: Int? = null) = act {
        val duty = state.value.duty
        val id = duty.job?.id ?: return@act
        api.post("/jobs/$id/resolve", "outcome" to outcome, "bedsLeft" to bedsLeft, "given" to given)
        val used = given ?: if (outcome == "BLANKET" || outcome == "SHELTER") 1 else 0
        setDutyState(duty.copy(job = null, blankets = (duty.blankets - used).coerceAtLeast(0)))
    }

    /** Short of blankets: volunteers nearby who carry some are asked to bring [count], and NGOs around see it. */
    fun moreBlankets(count: Int) = act {
        val id = state.value.duty.job?.id ?: return@act
        setJob(api.post("/jobs/$id/more-blankets", "count" to count).getJSONObject("job").let(::parseJob))
    }

    fun release() = act {
        val id = state.value.duty.job?.id ?: return@act
        api.post("/jobs/$id/release")
        setDutyState(state.value.duty.copy(job = null))
    }

    private fun setJob(job: Job) = setDutyState(state.value.duty.copy(offer = null, job = job))

    private fun setDutyState(new: Duty) {
        val old = state.value.duty.offer
        val oldJob = state.value.duty.job
        state.update { it.copy(duty = new) }
        if (oldJob?.id == new.job?.id) news(oldJob?.chat, new.job?.chat)?.let { notifier.chat(it, "", stringsFor(state.value.lang)) }
        when {
            new.offer == null -> notifier.cancelOffer()
            new.offer.id != old?.id -> notifier.offer(new.offer, state.value.lang)
        }
    }

    // ---------------------------------------------------------- watching ---

    val needsWatching: Boolean
        get() = state.value.let {
            it.report?.finished == false || (it.isVolunteer && (it.duty.onDuty || it.duty.job != null)) || it.pending.isNotEmpty()
        }

    /** Polls while there is something to wait for, and keeps the process alive meanwhile. */
    fun watch() {
        if (!needsWatching) return
        WatchService.start(context, onDuty = state.value.duty.onDuty && locator.allowed())
        if (watching?.isActive == true) return
        watching = scope.launch {
            while (needsWatching) {
                val wait = poll()
                delay(wait * 1000L)
            }
        }
    }

    /** On opening the app: pick up whatever was going on before. */
    fun resume() {
        scope.launch {
            if (state.value.isVolunteer || state.value.pending.isNotEmpty()) runCatching { whoAmI() }
            if (state.value.report != null || state.value.isVolunteer) poll()
            watch()
        }
    }

    private suspend fun poll(): Int {
        val at = revision
        val waits = mutableListOf<Int>()
        try {
            state.value.report?.takeIf { !it.settled }?.let { r ->
                try {
                    val v = parseReport(authed { api.get("/reports/${r.id}") })
                    if (at == revision) setReport(v)
                    waits += v.pollAfter
                } catch (e: ApiError) {
                    if (e.status == 404 && at == revision) clearReport()
                }
            }
            // Waiting to be approved, or the server could not be asked when the app opened.
            if (state.value.run { pending.isNotEmpty() || isVolunteer && !known }) {
                whoAmI()
                waits += if (state.value.isVolunteer) 1 else 20
            }
            if (state.value.isVolunteer) {
                movedFarEnough()?.let {
                    authed { api.post("/duty", "onDuty" to true, "lat" to it.lat, "lng" to it.lng) }
                    sentFrom = it
                }
                val json = authed { api.get("/duty") }
                val d = parseDuty(json, System.currentTimeMillis())
                state.update { it.copy(needsEmail = json.optBoolean("needsEmail")) }
                // While off duty the stepper on screen is ahead of the server.
                if (at == revision) setDutyState(
                    if (d.onDuty || d.job != null) d else d.copy(blankets = state.value.duty.blankets),
                )
                waits += d.pollAfter
            }
            if (state.value.notice == Notice.OFFLINE) dismissNotice()
        } catch (e: IOException) {
            state.update { it.copy(notice = Notice.OFFLINE) }
            return 8
        } catch (e: ApiError) {
            if (e.code == "not_a_volunteer") runCatching { whoAmI() }  // the NGO removed them
            if (e.code == "email_needed") state.update { it.copy(needsEmail = true, duty = it.duty.copy(onDuty = false)) }
            return 15
        }
        return waits.filter { it > 0 }.minOrNull() ?: 10
    }

    private fun movedFarEnough(): Place? {
        if (!state.value.duty.onDuty) return null
        val now = locator.place.value ?: return null
        val last = sentFrom ?: return now
        val out = FloatArray(1)
        android.location.Location.distanceBetween(last.lat, last.lng, now.lat, now.lng, out)
        return now.takeIf { out[0] > 300 }
    }
}
