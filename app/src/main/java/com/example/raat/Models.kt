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
    val timeline: List<Step> = emptyList(),
    val pollAfter: Int = 4,
    /** What the words were understood to say; null until the report has been read. */
    val said: Said? = null,
) {
    val finished get() = status == "RESOLVED" || status == "UNFILLED"
    /** An NGO may ask volunteers again about someone nobody went to, so look again for a few hours. */
    val settled get() = status == "RESOLVED" ||
        (status == "UNFILLED" && System.currentTimeMillis() / 1000 - (timeline.firstOrNull()?.at ?: 0) > 3 * 3600)
}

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
    /** How many nearby were asked at once, this volunteer included. */
    val askedTogether: Int = 1,
    val said: Said = Said(people),
)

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
)

data class Duty(
    val onDuty: Boolean = false,
    val blankets: Int = 1,
    val name: String = "",
    val offer: Offer? = null,
    val job: Job? = null,
    val pollAfter: Int = 10,
    /** "taken": this volunteer was asked with others, and one of them is going. */
    val notice: String = "",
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

fun parseReport(o: JSONObject) = ReportView(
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
    timeline = o.optJSONArray("timeline").map { Step(it.optLong("t"), it.str("code"), it.str("name"), it.optInt("n", 1)) },
    pollAfter = o.optInt("pollAfter", 4),
    said = if (o.has("tags")) o.said() else null,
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
)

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
            askedTogether = it.optInt("askedTogether", 1),
            expiresAt = now + it.optLong("secondsLeft") * 1000,
            said = it.said(),
        )
    },
    job = o.obj("job")?.let(::parseJob),
    pollAfter = o.optInt("pollAfter", 10),
    notice = o.str("notice"),
)
