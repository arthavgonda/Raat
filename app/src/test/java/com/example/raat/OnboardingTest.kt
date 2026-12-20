package com.example.raat

import com.example.raat.ui.Need
import com.example.raat.ui.Perms
import com.example.raat.ui.needs
import com.example.raat.ui.popUpDue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Who gets the whole introduction, who gets a pop-up, and what the pop-up asks. */
class OnboardingTest {
    private val all = Perms()
    private val older = State(isVolunteer = true, known = true) // joined before travel was asked

    @Test fun reportersAreNeverAsked() {
        assertFalse(popUpDue(State(known = true), Perms(location = false, notify = false)))
    }

    @Test fun anOlderVolunteerIsAskedOnlyWhatIsMissing() {
        assertTrue(popUpDue(older, all))
        assertEquals(listOf(Need.TRAVEL, Need.HOW), needs(older, all))
        assertEquals(listOf(Need.TRAVEL, Need.PERMISSIONS, Need.HOW), needs(older, Perms(notify = false)))
        assertEquals(listOf(Need.HOW), needs(older.copy(travel = "car"), all)) // chosen on the web already
    }

    @Test fun waitingForApprovalCountsAsJoined() {
        assertTrue(popUpDue(State(pending = "Goonj Dehradun", known = true), all))
    }

    @Test fun onceDoneOnlyTravelBringsItBack() {
        val done = older.copy(travel = "foot", onboarded = ONBOARDING_VERSION)
        assertFalse(popUpDue(done, all))
        assertFalse(popUpDue(done, Perms(notify = false))) // turned down: not asked again until a new version
        assertTrue(popUpDue(done.copy(travel = ""), all))  // put off with "Later": asked next launch
    }

    @Test fun notDuringTheIntroductionNorBeforeTheServerHasAnswered() {
        assertFalse(popUpDue(older.copy(setup = true), all))
        assertFalse(popUpDue(older.copy(known = false), all))
    }

    @Test fun anEmailIsAskedWhenTheServerSaysSo() {
        val done = older.copy(travel = "foot", onboarded = ONBOARDING_VERSION)
        assertTrue(popUpDue(done.copy(needsEmail = true), all))
        assertEquals(listOf(Need.EMAIL), needs(done.copy(needsEmail = true), all)) // nothing they have done already
        assertEquals(listOf(Need.EMAIL, Need.TRAVEL, Need.HOW), needs(older.copy(needsEmail = true), all))
        assertTrue(popUpDue(done.copy(needsEmail = true, known = false), all)) // the duty poll said it first
        assertFalse(popUpDue(State(known = true, needsEmail = true), all))     // reporters are never asked
    }
}
