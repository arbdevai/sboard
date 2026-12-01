package com.sahalos.sboard.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Transisi state sign-in (v1.0.39): sukses / gagal / batal harus selalu
 * menghasilkan status yang terlihat — tidak ada lagi jalur bisu.
 */
class SyncSignInStateTest {

    @Test
    fun started_setsSigningInAndClearsError() {
        val state = SyncUiState(signInError = "lama", signedIn = false)
            .withSignInStarted()
        assertTrue(state.signingIn)
        assertNull(state.signInError)
        assertFalse(state.signedIn)
    }

    @Test
    fun success_setsSignedInEmailAndTime() {
        val state = SyncUiState(signingIn = true, signInError = "lama")
            .withSignInSuccess("sahal@test.id", 1_700_000_000_000L)
        assertFalse(state.signingIn)
        assertTrue(state.signedIn)
        assertEquals("sahal@test.id", state.email)
        assertEquals(1_700_000_000_000L, state.lastSignInAt)
        assertNull(state.signInError)
    }

    @Test
    fun error_setsErrorAndStopsSigningIn() {
        val state = SyncUiState(signingIn = true, signedIn = false)
            .withSignInError("Sign-in dibatalkan.")
        assertFalse(state.signingIn)
        assertFalse(state.signedIn)
        assertEquals("Sign-in dibatalkan.", state.signInError)
    }

    @Test
    fun signedOut_resetsToSignedOutState() {
        val state = SyncUiState(
            signedIn = true,
            email = "sahal@test.id",
            signingIn = false,
            signInError = "x",
            lastSignInAt = 123L
        ).withSignedOut(true)
        assertFalse(state.signedIn)
        assertNull(state.email)
        assertFalse(state.signingIn)
        assertNull(state.signInError)
        assertEquals(0L, state.lastSignInAt)
        assertTrue(state.syncEnabled)
    }
}
