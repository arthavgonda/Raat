package com.example.raat

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.raat.ui.Actions
import com.example.raat.ui.LocalCalm
import com.example.raat.ui.Perm
import com.example.raat.ui.Perms
import com.example.raat.ui.RaatScreen
import com.example.raat.ui.theme.RaatTheme
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Confirming an email by hand: the real screens, typed and tapped, over the app's real networking. */
@RunWith(RobolectricTestRunner::class)
class EmailScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val server = FakeServer()
    private val t = English
    private val e = English.email
    private lateinit var repo: Repo
    private val now get() = repo.state.value

    /** What the server knows: whether they volunteer, how they travel, and whether the email is confirmed. */
    @Volatile private var volunteer = false
    @Volatile private var confirmed = false
    @Volatile private var travel = ""
    @Volatile private var onDuty = false

    private fun start(store: String, perms: Perms = Perms()) {
        server.answer = { path, body ->
            val needed = 403 to """{"error":"email_needed"}"""
            fun me() = 200 to JSONObject(mapOf("role" to if (volunteer) "volunteer" else "reporter", "name" to "Asha", "org" to "", "travel" to travel,
                "email" to if (confirmed) "a•••a@x.org" else "", "needsEmail" to (volunteer && !confirmed))).toString()
            when (path) {
                "/volunteers" -> if (confirmed) { volunteer = true; 200 to """{"status":"volunteer","org":"Raat"}""" } else needed
                "/email" -> 200 to "{}"
                "/email/check" -> if (body.getString("code") == "123456") { confirmed = true; me() } else 400 to """{"error":"bad_code"}"""
                "/me" -> me()
                "/profile" -> { travel = body.optString("travel"); me() }
                "/duty" -> if (body.optBoolean("onDuty") && !confirmed) needed else {
                    if (body.has("onDuty")) onDuty = body.getBoolean("onDuty")
                    200 to """{"onDuty":$onDuty,"name":"Asha","blankets":2,"pollAfter":10,"needsEmail":${!confirmed}}"""
                }
                else -> 200 to "{}"
            }
        }
        repo = Repo(ApplicationProvider.getApplicationContext<Context>(), server.url, store)
        repo.setLang(Lang.EN)
        repo.welcome()
        val go = object : Actions {
            override fun join(name: String, code: String, blankets: Int, phone: String) { repo.join(name, code, blankets, phone) }
            override fun sendCode(address: String, again: Boolean) { repo.sendCode(address, again) }
            override fun checkCode(code: String) { repo.checkCode(code) }
            override fun otherEmail() = repo.otherEmail()
            override fun dropEmail() = repo.dropEmail()
            override fun forgetMe() { repo.forgetMe() }
            override fun setTravel(mode: String) { repo.setTravel(mode) }
            override fun finishSetup() = repo.finishSetup()
            override fun setDuty(on: Boolean) { repo.setDuty(on, 2) }
        }
        rule.setContent {
            val state by repo.state.collectAsState()
            var side by remember { mutableStateOf(true) }
            RaatTheme {
                CompositionLocalProvider(LocalCalm provides true) {
                    RaatScreen(state, null, true, false, false, side, { side = it }, go, perms, maps = false)
                }
            }
        }
    }

    @After fun close() = server.close()

    private fun until(what: String, check: () -> Boolean) = try {
        rule.waitUntil(8000) { rule.waitForIdle(); check() }
    } catch (x: Throwable) {
        throw AssertionError("gave up waiting for $what: $now", x)
    }
    private fun sees(text: String) = until("\"$text\"") { rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    private fun gone(text: String) = until("\"$text\" to go") { rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty() }
    private fun type(label: String, text: String) = rule.onNode(hasText(label) and hasSetTextAction()).performTextInput(text)

    @Test fun signingUpGoesThroughTheCodeAndOn() {
        start("screens-join")
        sees(t.inNgo)
        rule.onNodeWithText(t.inNgoNo).performScrollTo().performClick()
        type(t.yourName, "Asha")
        type(t.yourPhone, "9876543210")
        rule.onNodeWithText(t.join).performClick()
        sees(e.title)
        rule.onNodeWithText(e.send).assertIsNotEnabled()
        // Back to the details and here again: what was typed is still there.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        gone(e.title)
        rule.onNodeWithText("Asha").assertExists()
        rule.onNodeWithText(t.join).performClick()
        sees(e.title)
        type(e.yours, "asha@x.org")
        rule.onNodeWithText(e.send).performClick()
        sees(e.codeTitle)
        type(e.codeLabel, "111111") // sends itself at the sixth figure
        sees(e.badCode)
        assertTrue(!now.isVolunteer)
        rule.onNode(hasText(e.codeLabel) and hasSetTextAction()).performTextReplacement("123456")
        sees(t.travelTitle)
        assertTrue(now.isVolunteer && volunteer)
        assertEquals(listOf("POST /volunteers", "POST /volunteers", "POST /email", "POST /email/check", "POST /email/check", "POST /volunteers"),
            server.asked.filter { "volunteers" in it || "email" in it })
    }

    @Test fun whoeverJoinedBeforeGetsThePopUpAndCanPutItOff() {
        // Joined on an older version, with nothing asked.
        server.answer = { _, _ -> 200 to """{"status":"volunteer","org":"Raat"}""" }
        val old = Repo(ApplicationProvider.getApplicationContext<Context>(), server.url, "screens-old")
        old.join("Asha", "", 2, "9876543210")
        val end = System.currentTimeMillis() + 5000
        while (!old.state.value.isVolunteer && System.currentTimeMillis() < end) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(10) }
        assertTrue(old.state.value.isVolunteer)
        old.finishSetup()
        volunteer = true; travel = "cycle"

        // A phone that knows where it is: the desert west of Jaisalmer.
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION)
        val gps = app.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        shadowOf(gps).setProviderEnabled("gps", true)
        val here = android.location.Location("gps").apply { latitude = 26.829; longitude = 70.509; accuracy = 10f; time = System.currentTimeMillis(); elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos() }

        start("screens-old")
        repo.resume()
        sees(e.title)
        rule.onNodeWithText(t.upLater).performClick()
        gone(e.title)
        // Going on duty asks again, and carries on by itself once the code is right.
        rule.onNodeWithText(t.goOnDuty).performClick()
        shadowOf(gps).simulateLocation(here)
        sees(e.title)
        type(e.yours, "asha@x.org")
        rule.onNodeWithText(e.send).performClick()
        sees(e.codeTitle)
        type(e.codeLabel, "123456")
        until("being on duty") { onDuty && now.duty.onDuty }
        gone(e.codeTitle)
        assertEquals("a•••a@x.org", now.email)
        // Their details, in the profile: deleting asks once more.
        rule.onNodeWithContentDescription(t.profile).performClick()
        sees("a•••a@x.org")
        rule.onNodeWithText(e.forget).performScrollTo().performClick()
        assertTrue("POST /me/delete" !in server.asked)
        sees(e.sure)
        rule.onNodeWithText(e.sure).performClick()
        sees(e.forgotten)
        assertTrue("POST /me/delete" in server.asked && !now.isVolunteer && now.email.isEmpty())
    }

    /** A screen reader goes through a sheet as these tests do; a title it could not read would close the app. */
    @Test fun aScreenReaderCanReadThePermissionPopUp() {
        start("screens-perm", Perms(location = false, asking = Perm.LOCATION))
        sees(t.pLocation.ask)
        rule.onNodeWithText(t.notNow).assertExists()
    }
}
