package com.example.raat

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * The demo, played by the app's real client code against the real backend code over HTTP:
 * one phone reports, the first volunteer ignores it, the second accepts, the reporter is told.
 *
 * Needs the local server, and is skipped without it:
 *   cd backend && RAAT_SPEED=0.1 .venv/bin/python -m local.server
 */
@RunWith(RobolectricTestRunner::class)
class DemoStoryTest {
    private val url = "http://localhost:8787"
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun serverIsUp() = runCatching {
        (URL("$url/duty").openConnection() as HttpURLConnection).run { connectTimeout = 500; responseCode == 401 }
    }.getOrDefault(false)

    private fun until(what: String, seconds: Int = 40, done: () -> Boolean) {
        val end = System.currentTimeMillis() + seconds * 1000
        while (!done()) {
            check(System.currentTimeMillis() < end) { "timed out waiting for $what" }
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            Thread.sleep(50)
        }
    }

    private fun phone(name: String, north: Double): Repo {
        val repo = Repo(app, url, "$name-${System.nanoTime()}")
        // Each run gets its own spot, so an earlier run's open reports can't be matched.
        repo.locator.place.value = Place(SPOT + north, 77.2, 10, "Gate 2")
        return repo
    }

    private fun volunteer(name: String, north: Double) = phone(name, north).also {
        it.join(name, "raat2026", 2)
        until("$name to join") { it.state.value.isVolunteer && !it.state.value.busy }
        it.setDuty(true, 2)
        until("$name on duty") { it.state.value.duty.onDuty && !it.state.value.busy }
    }

    @Test fun demo() {
        assumeTrue("local server is not running", serverIsUp())
        val asha = volunteer("Asha", 0.003)
        val imran = volunteer("Imran", 0.008)
        val me = phone("me", 0.0)
        me.sendText("An old man is shivering near the gate")
        until("the report to be sent") { me.state.value.report != null }

        until("Asha to be asked") { asha.state.value.duty.offer != null }
        assertTrue(asha.state.value.duty.offer!!.distanceM in 300..360)
        until("Imran to be asked") { imran.state.value.duty.offer != null } // Asha never answers

        imran.accept()
        until("Imran to get the job") { imran.state.value.duty.job != null && !imran.state.value.busy }
        until("the reporter to hear") { me.state.value.report?.status == "CLAIMED" }
        assertEquals("Imran", me.state.value.report!!.volunteerName)
        until("Asha's request to clear") { asha.state.value.duty.offer == null }

        imran.arrived()
        until("arrival") { me.state.value.report?.status == "ARRIVED" }
        until("Imran idle") { !imran.state.value.busy }
        imran.resolve("SHELTER", 4)
        until("the end") { me.state.value.report?.finished == true }
        assertEquals("SHELTER", me.state.value.report!!.outcome)
        until("Imran free again") { imran.state.value.duty.job == null && !imran.state.value.busy }
        assertEquals(1, imran.state.value.duty.blankets)
        assertTrue(!me.needsWatching)
    }

    @Test fun emergencyAndWrongInvite() {
        assumeTrue("local server is not running", serverIsUp())
        val me = phone("me", 0.2)
        me.sendText("वो बेहोश है, साँस नहीं ले रहा")
        until("the emergency") { me.state.value.report?.emergency == true }
        assertEquals("EMERGENCY", me.state.value.report!!.status)
        me.join("X", "WRONG", 1)
        until("the refusal") { me.state.value.notice == Notice.BAD_INVITE }
        assertTrue(!me.state.value.isVolunteer)
    }

    @Test fun unreachableServerKeepsTheReport() {
        val me = Repo(app, "http://localhost:1", "offline")
        me.locator.place.value = Place(28.0, 77.0, 10)
        me.sendText("someone is cold")
        until("the failure") { me.state.value.draft is Draft.Failed }
        assertEquals(Draft.Failed(Fail.NETWORK), me.state.value.draft)
        assertNull(me.state.value.report)
        me.retry()
        assertEquals(Draft.Sending, me.state.value.draft)
    }

    private companion object {
        val SPOT = 20.0 + (System.currentTimeMillis() % 100_000) / 20_000.0
    }
}
