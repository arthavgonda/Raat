package com.example.raat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Answers the app's calls the way a test tells it to. */
class FakeServer : AutoCloseable {
    private val socket = ServerSocket(0)
    val url = "http://127.0.0.1:${socket.localPort}"
    val asked: MutableList<String> = java.util.Collections.synchronizedList(ArrayList<String>())
    @Volatile var answer: (String, JSONObject) -> Pair<Int, String> = { _, _ -> 200 to "{}" }

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) runCatching {
                socket.accept().use { s ->
                    val input = s.getInputStream().bufferedReader()
                    val (method, path) = input.readLine().split(" ")
                    var length = 0
                    while (true) {
                        val line = input.readLine()
                        if (line.isNullOrEmpty()) break
                        if (line.startsWith("Content-Length:", true)) length = line.substringAfter(":").trim().toInt()
                    }
                    val body = CharArray(length).also { var at = 0; while (at < length) at += input.read(it, at, length - at) }
                    val (status, text) = if (path == "/devices") 200 to """{"token":"d.s"}""" else {
                        asked += "$method $path"
                        answer(path, if (length > 0) JSONObject(String(body)) else JSONObject())
                    }
                    s.getOutputStream().write("HTTP/1.1 $status X\r\nContent-Length: ${text.toByteArray().size}\r\nConnection: close\r\n\r\n$text".toByteArray())
                }
            }
        }
    }

    override fun close() = socket.close()
}

/** The app's side of confirming an email: what was refused for want of one is done once it is. */
@RunWith(RobolectricTestRunner::class)
class EmailCodeTest {
    private val server = FakeServer()
    private val asked by server::asked
    private var answer by server::answer

    private fun open() = Repo(ApplicationProvider.getApplicationContext<Context>(), server.url, "email-test")
    private var repo = open()
    private val now get() = repo.state.value

    @After fun close() = server.close()

    private fun settle(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 5000
        while (!check()) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (System.currentTimeMillis() > end) throw AssertionError("gave up waiting for $what: $now")
            Thread.sleep(10)
        }
    }

    private fun me(role: String, vararg more: Pair<String, Any>) =
        200 to JSONObject(mapOf("role" to role, "name" to "Asha", "org" to "", "travel" to "", "email" to "a•••a@x.org", "needsEmail" to false) + more).toString()

    /** Refuses to let them join until the right code has come. */
    private fun asks(after: () -> Pair<Int, String>) {
        var ok = false
        answer = { path, body ->
            when (path) {
                "/volunteers" -> if (ok) 200 to """{"status":"volunteer","org":"Raat"}""" else 403 to """{"error":"email_needed"}"""
                "/email" -> if ("@" in body.getString("email")) 200 to "{}" else 400 to """{"error":"bad_email"}"""
                "/email/check" -> if (body.getString("code") == "123456" && body.getString("email") == "asha@x.org") { ok = true; after() } else 400 to """{"error":"bad_code"}"""
                "/duty" -> 200 to """{"onDuty":false,"name":"Asha","blankets":2,"pollAfter":10}"""
                else -> 200 to "{}"
            }
        }
    }

    @Test fun joiningCarriesOnOnceTheCodeIsRight() {
        asks { me("reporter") }
        repo.join("Asha", "", 2, "9876543210")
        settle("the email page") { now.emailAsk == EmailAsk.JOIN && !now.busy }
        assertFalse(now.isVolunteer)
        repo.sendCode(" asha@x.org ")
        settle("the code to be sent") { now.codeTo == "asha@x.org" && !now.busy }
        repo.checkCode("111111")
        settle("the wrong code") { now.notice == Notice.BAD_CODE && !now.busy }
        assertEquals("still on the code page", "asha@x.org", now.codeTo)
        repo.checkCode("123456")
        settle("joining") { now.isVolunteer && !now.busy }
        assertEquals(listOf("POST /volunteers", "POST /email", "POST /email/check", "POST /email/check", "POST /volunteers"), asked.take(5))
        assertTrue(now.setup && now.emailAsk == null && now.codeTo.isEmpty())
    }

    /** Back to an address whose code still stands: the server sends nothing, and says how long until it may. */
    @Test fun goingBackToTheSameAddressAsksForNothingNew() {
        val sent = mutableListOf<JSONObject>()
        answer = { path, body ->
            when (path) {
                "/volunteers" -> 403 to """{"error":"email_needed"}"""
                "/email" -> { sent += body; 200 to """{"ok":true,"wait":${if (sent.size == 1) 60 else 20}}""" }
                else -> 200 to "{}"
            }
        }
        repo.join("Asha Kumari", "", 2, "9876543210")
        settle("the email page") { now.emailAsk == EmailAsk.JOIN && !now.busy }
        repo.sendCode("asha@x.org")
        settle("the code to be sent") { now.codeTo.isNotEmpty() && !now.busy }
        repo.otherEmail()
        repo.sendCode("asha@x.org")
        settle("the code page again") { now.codeTo.isNotEmpty() && !now.busy }
        assertEquals("the wait carries on", 40.0, (System.currentTimeMillis() - now.codeAt) / 1000.0, 5.0)
        repo.sendCode("asha@x.org", again = true)
        settle("another") { sent.size == 3 && !now.busy }
        assertEquals(listOf(false, false, true), sent.map { it.getBoolean("again") })
        assertEquals(setOf("Asha Kumari"), sent.map { it.getString("name") }.toSet())
        assertTrue(sent.all { it.getString("lang") in listOf("hi", "en") })
    }

    @Test fun onANewPhoneTheirOldPlaceIsBackAndNothingIsJoinedTwice() {
        asks { me("volunteer", "org" to "Goonj Dehradun", "travel" to "cycle") }
        repo.join("Asha", "", 2, "9876543210")
        settle("the email page") { now.emailAsk == EmailAsk.JOIN && !now.busy }
        repo.sendCode("asha@x.org")
        settle("the code to be sent") { now.codeTo.isNotEmpty() && !now.busy }
        repo.checkCode("123456")
        settle("their old place") { now.isVolunteer && !now.busy }
        assertEquals(1, asked.count { it == "POST /volunteers" })
        assertEquals(listOf("Goonj Dehradun", "cycle", "Asha"), listOf(now.memberOrg, now.travel, now.duty.name))
        assertTrue(now.setup)
    }

    /** One bad moment of network when the app opens must not hide the pop-up for the whole visit. */
    @Test fun anOlderVolunteerIsAskedEvenIfTheFirstCallFails() {
        answer = { path, _ -> if (path == "/volunteers") 200 to """{"status":"volunteer","org":"Raat"}""" else 200 to "{}" }
        repo.join("Asha", "", 2, "9876543210")
        settle("joining") { now.isVolunteer && !now.busy }
        var calls = 0
        answer = { path, _ ->
            when (path) {
                "/me" -> if (calls++ == 0) 500 to "{}" else me("volunteer", "needsEmail" to true)
                "/duty" -> 200 to """{"onDuty":false,"name":"Asha","blankets":2,"pollAfter":10,"needsEmail":true}"""
                else -> 200 to "{}"
            }
        }
        repo = open()
        assertFalse(now.known)
        repo.resume()
        settle("being asked") { now.known && now.needsEmail }
        assertEquals(2, calls)
    }

    @Test fun deletingEverythingLeavesNothingHere() {
        asks { me("reporter") }
        answer = { path, _ -> if (path == "/volunteers") 200 to """{"status":"volunteer","org":"Raat"}""" else 200 to "{}" }
        repo.join("Asha", "", 2, "9876543210")
        settle("joining") { now.isVolunteer && !now.busy }
        repo.forgetMe()
        settle("forgetting") { !now.isVolunteer && !now.busy }
        assertEquals(Notice.FORGOTTEN, now.notice)
        assertTrue(now.duty.name.isEmpty() && now.travel.isEmpty() && "POST /me/delete" in asked)
    }
}
