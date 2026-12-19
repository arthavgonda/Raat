package com.example.raat

import org.json.JSONArray
import org.json.JSONObject

enum class Lang { HI, EN }

data class Step(val at: Long, val code: String, val name: String, val n: Int = 1)

data class ReportView(
    val id: String,
    val status: String,
    val emergency: Boolean = false,
    val merged: Boolean = false,
    val place: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val heard: String = "",
    val volunteerName: String = "",
    val etaMin: Int? = null,
    val claimedAt: Long? = null,
    val outcome: String = "",
    /** Blankets the volunteer handed out there, more than one when they found others too. */
    val blanketsGiven: Int = 0,
    val timeline: List<Step> = emptyList(),
    val pollAfter: Int = 4,
    /** What the words were understood to say; null until the report has been read. */
    val said: Said? = null,
    /** The reporter's own number, if they left it for the volunteer who goes. */
    val callbackPhone: String = "",
    val urgency: String = "",
    /** "agent" when the AI read the report, "rules" when the rules did. */
    val triagedBy: String = "",
    /** Spoken, so Amazon Transcribe heard it; otherwise typed. */
    val spoken: Boolean = false,
    /** With the volunteer on the way, once one has said yes. */
    val chat: Chat? = null,
) {
    val finished get() = status == "RESOLVED" || status == "UNFILLED"
    /** An NGO may ask volunteers again about someone nobody went to, so look again for a few hours. */
    val settled get() = status == "RESOLVED" ||
        (status == "UNFILLED" && System.currentTimeMillis() / 1000 - (timeline.firstOrNull()?.at ?: 0) > 3 * 3600)
}

/** A round of asking, as the reporter sees it: how many, how many still deciding, never who or where. */
data class Offer(
    val id: String,
    val urgency: String,
    val place: String,
    val summaryEn: String,
    val summaryHi: String,
    val people: Int,
    val etaMin: Int?,
    val distanceM: Int,
    val offerSeconds: Int,
    /** Device clock, so the countdown stays right between polls. */
    val expiresAt: Long,
    val said: Said = Said(people),
    /** Roughly where, for the map: the exact spot comes with the job, once they say yes. */
    val area: Area? = null,
    /** Blankets to bring to another volunteer, who found more people; 0 on an ordinary request. */
    val bring: Int = 0,
)

data class Area(val lat: Double, val lng: Double, val radiusM: Int)

/** How many, and in what state, as the reporter said it. tags are codes; Strings names them. */
data class Said(val people: Int = 1, val peopleSaid: Boolean = true, val tags: List<String> = emptyList())

data class Shelter(
    val name: String,
    val nameHi: String,
    val phone: String,
    val lat: Double,
    val lng: Double,
    val ageMin: Int,
    val distanceM: Int,
)

data class Job(
    val id: String,
    val status: String,
    val urgency: String,
    val lat: Double,
    val lng: Double,
    val place: String,
    val people: Int,
    val reports: Int,
    val maybeDuplicate: Boolean,
    val summaryEn: String,
    val summaryHi: String,
    val shelter: Shelter?,
    val audioUrl: String?,
    val said: Said = Said(people),
    /** Numbers the people who reported it left, so the volunteer can call if they can't find the person. */
    val callbackPhones: List<String> = emptyList(),
    /** The streets from where they said yes, from Amazon Location, as [lng, lat]. Empty: a straight line. */
    val route: List<List<Double>> = emptyList(),
    /** With whoever reported the person. */
    val chat: Chat? = null,
    /** Blankets to bring to another volunteer; 0 on an ordinary job. */
    val bring: Int = 0,
    /** This volunteer's own call for more blankets here, and who is bringing them. */
    val moreBlankets: MoreBlankets? = null,
)

data class MoreBlankets(val count: Int, val status: String, val volunteerName: String, val etaMin: Int?, val given: Int) {
    val open get() = status != "RESOLVED" && status != "UNFILLED"
}

/** One message: [who] is "volunteer" or "reporter"; [photo] a link that works for an hour. */
data class ChatMessage(val id: String, val mine: Boolean, val who: String, val text: String, val photo: String?, val at: Long)

/** The anonymous chat between the volunteer on the job and whoever reported the person. No numbers. */
data class Chat(val open: Boolean, val volunteer: String, val messages: List<ChatMessage>) {
    /** Messages from the other side newer than [seen]. */
    fun unread(seen: String?) = messages.count { !it.mine && it.id > (seen ?: "") }
}

fun parseChat(o: JSONObject?) = o?.let {
    val a = it.optJSONArray("messages")
    Chat(it.optBoolean("open"), it.str("volunteer"), List(a?.length() ?: 0) { i ->
        val m = a!!.getJSONObject(i)
        ChatMessage(m.str("id"), m.optBoolean("mine"), m.str("who"), m.str("text"), m.str("photo").ifEmpty { null }, m.optLong("at"))
    })
}

data class Duty(
    val onDuty: Boolean = false,
    val blankets: Int = 1,
    val name: String = "",
    val offer: Offer? = null,
    val job: Job? = null,
    val pollAfter: Int = 10,
    /** How far away they may be asked, drawn as a circle on the duty map. */
    val reachKm: Int = 15,
)

data class Place(val lat: Double, val lng: Double, val accuracy: Int, val label: String = "")

private fun JSONObject.str(key: String) = if (isNull(key)) "" else optString(key)
private fun JSONObject.intOrNull(key: String) = if (isNull(key)) null else optInt(key)
private fun JSONObject.obj(key: String) = if (isNull(key)) null else optJSONObject(key)
private fun <T> JSONArray?.map(f: (JSONObject) -> T): List<T> =
    if (this == null) emptyList() else List(length()) { f(getJSONObject(it)) }

private fun JSONObject.said() = Said(
    optInt("people", 1), optBoolean("peopleSaid", true),
    optJSONArray("tags")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty(),
)

fun parseReport(o: JSONObject, now: Long = System.currentTimeMillis()) = ReportView(
    id = o.str("id"),
    status = o.str("status"),
    emergency = o.optBoolean("emergency"),
    merged = o.optBoolean("merged"),
    place = o.str("place"),
    lat = o.optDouble("lat", 0.0),
    lng = o.optDouble("lng", 0.0),
    heard = o.str("heard"),
    volunteerName = o.str("volunteerName"),
    etaMin = o.intOrNull("etaMin"),
    claimedAt = if (o.isNull("claimedAt")) null else o.optLong("claimedAt"),
    outcome = o.str("outcome"),
    blanketsGiven = o.optInt("blanketsGiven"),
    timeline = o.optJSONArray("timeline").map { Step(it.optLong("t"), it.str("code"), it.str("name"), it.optInt("n", 1)) },
    pollAfter = o.optInt("pollAfter", 4),
    said = if (o.has("tags")) o.said() else null,
    callbackPhone = o.str("callbackPhone"),
    urgency = o.str("urgency"),
    triagedBy = o.str("triagedBy"),
    spoken = o.optBoolean("spoken"),
    chat = parseChat(o.optJSONObject("chat")),
)

fun parseJob(o: JSONObject) = Job(
    id = o.str("id"),
    status = o.str("status"),
    urgency = o.str("urgency"),
    lat = o.optDouble("lat"),
    lng = o.optDouble("lng"),
    place = o.str("place"),
    people = o.optInt("people", 1),
    reports = o.optInt("reports", 1),
    maybeDuplicate = o.optBoolean("maybeDuplicate"),
    summaryEn = o.str("summaryEn"),
    summaryHi = o.str("summaryHi"),
    shelter = o.obj("shelter")?.let {
        Shelter(
            it.str("name"), it.str("nameHi"), it.str("phone"), it.optDouble("lat"), it.optDouble("lng"),
            it.optInt("ageMin"), it.optInt("distanceM"),
        )
    },
    audioUrl = o.str("audioUrl").ifEmpty { null },
    said = o.said(),
    callbackPhones = o.optJSONArray("callbackPhones")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty(),
    route = o.optJSONArray("route")?.let { a ->
        List(a.length()) { i -> a.optJSONArray(i)?.let { p -> listOf(p.optDouble(0), p.optDouble(1)) } }.filterNotNull()
    }.orEmpty(),
    chat = parseChat(o.optJSONObject("chat")),
    bring = o.optInt("bring"),
    moreBlankets = o.obj("moreBlankets")?.let {
        MoreBlankets(it.optInt("count", 1), it.str("status"), it.str("volunteerName"), it.intOrNull("etaMin"), it.optInt("given"))
    },
)

/** A number as the server keeps it, the way people write it: 98111 22333, or +91 98111 22333. */
fun shownPhone(n: String) = when {
    n.length == 10 -> "${n.take(5)} ${n.drop(5)}"
    n.length == 12 && n.startsWith("91") -> "+91 ${n.substring(2, 7)} ${n.drop(7)}"
    n.length > 10 -> "+$n"
    else -> n
}

/** For the dialler: a long number already has its country code. */
fun dialPhone(n: String) = if (n.length > 10) "+$n" else n

/** For WhatsApp, which needs the country code: ten digits are an Indian number. */
fun whatsappPhone(n: String) = if (n.length == 10) "91$n" else n

fun parseDuty(o: JSONObject, now: Long) = Duty(
    onDuty = o.optBoolean("onDuty"),
    blankets = o.optInt("blankets"),
    name = o.str("name"),
    offer = o.obj("offer")?.let {
        Offer(
            id = it.str("id"), urgency = it.str("urgency"), place = it.str("place"),
            summaryEn = it.str("summaryEn"), summaryHi = it.str("summaryHi"),
            people = it.optInt("people", 1), etaMin = it.intOrNull("etaMin"),
            distanceM = it.optInt("distanceM"), offerSeconds = it.optInt("offerSeconds", 60),
            expiresAt = now + it.optLong("secondsLeft") * 1000,
            said = it.said(),
            area = it.obj("area")?.let { a -> Area(a.optDouble("lat"), a.optDouble("lng"), a.optInt("radiusM", 450)) },
            bring = it.optInt("bring"),
        )
    },
    job = o.obj("job")?.let(::parseJob),
    pollAfter = o.optInt("pollAfter", 10),
    reachKm = o.optInt("reachKm", 15),
)
