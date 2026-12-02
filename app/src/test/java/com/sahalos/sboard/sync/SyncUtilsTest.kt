package com.sahalos.sboard.sync

import com.google.firebase.database.DatabaseError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncUtilsTest {

    @Test
    fun inviteCode_isEightCharsFromAlphabet() {
        repeat(20) {
            val code = SyncUtils.generateInviteCode()
            assertEquals(SyncUtils.INVITE_CODE_LENGTH, code.length)
            code.forEach { char ->
                assertTrue(SyncUtils.INVITE_CODE_ALPHABET.contains(char))
            }
        }
    }

    @Test
    fun inviteCode_isRandom() {
        val codes = (1..20).map { SyncUtils.generateInviteCode() }.toSet()
        assertTrue(codes.size > 15)
    }

    @Test
    fun inviteCode_hasNoAmbiguousChars() {
        repeat(50) {
            val code = SyncUtils.generateInviteCode()
            assertFalse(code.contains('0'))
            assertFalse(code.contains('O'))
            assertFalse(code.contains('1'))
            assertFalse(code.contains('I'))
            assertFalse(code.contains('L'))
        }
    }

    @Test
    fun isInviteUsable_valid() {
        val now = 1_000_000L
        assertTrue(SyncUtils.isInviteUsable(now + 3_600_000L, false, now))
    }

    @Test
    fun isInviteUsable_used_isNotUsable() {
        val now = 1_000_000L
        assertFalse(SyncUtils.isInviteUsable(now + 3_600_000L, true, now))
    }

    @Test
    fun isInviteUsable_expired_isNotUsable() {
        val now = 1_000_000L
        assertFalse(SyncUtils.isInviteUsable(now - 1L, false, now))
        assertFalse(SyncUtils.isInviteUsable(now, false, now))
    }

    @Test
    fun isClipExpired_boundary() {
        val now = 10_000_000L
        assertFalse(SyncUtils.isClipExpired(now - SyncUtils.CLIP_TTL_MS + 1_000L, now))
        assertTrue(SyncUtils.isClipExpired(now - SyncUtils.CLIP_TTL_MS - 1_000L, now))
    }

    @Test
    fun personalRoomId_prefix() {
        assertEquals("personal_uid123", SyncUtils.personalRoomId("uid123"))
    }

    @Test
    fun signInErrorMessage_developerError() {
        val message = SyncUtils.signInErrorMessage(10, "Developer error")
        assertTrue(message.contains("kode 10"))
        assertTrue(message.contains("SHA-1"))
    }

    @Test
    fun signInErrorMessage_cancelled() {
        assertEquals("Sign-in dibatalkan.", SyncUtils.signInErrorMessage(12501, null))
    }

    @Test
    fun signInErrorMessage_failed() {
        assertTrue(SyncUtils.signInErrorMessage(12500, null).contains("kode 12500"))
    }

    @Test
    fun signInErrorMessage_noConnection() {
        assertTrue(SyncUtils.signInErrorMessage(7, null).contains("koneksi"))
    }

    @Test
    fun signInErrorMessage_unknownCodeIncludesDetail() {
        val message = SyncUtils.signInErrorMessage(99, "aneh")
        assertTrue(message.contains("kode 99"))
        assertTrue(message.contains("aneh"))
    }

    @Test
    fun signInErrorMessage_unknownCodeNoDetail() {
        assertEquals("Sign-in gagal (kode 99).", SyncUtils.signInErrorMessage(99, null))
    }

    // v1.0.40 bag. 2: Intent hasil SELALU diproses apa pun resultCode-nya —
    // error asli (ApiException) hanya bisa dibaca dari Intent. Hanya
    // CANCELED tanpa data yang disimpulkan "dibatalkan".
    @Test
    fun resolveSignInAction_okWithData_processesData() {
        assertEquals(
            SyncUtils.SignInResultAction.PROCESS_DATA,
            SyncUtils.resolveSignInAction(SyncUtils.ACTIVITY_RESULT_OK, true)
        )
    }

    @Test
    fun resolveSignInAction_cancelledWithData_processesData() {
        assertEquals(
            SyncUtils.SignInResultAction.PROCESS_DATA,
            SyncUtils.resolveSignInAction(SyncUtils.ACTIVITY_RESULT_CANCELED, true)
        )
    }

    @Test
    fun resolveSignInAction_cancelledWithoutData_isUserCancelled() {
        assertEquals(
            SyncUtils.SignInResultAction.USER_CANCELLED,
            SyncUtils.resolveSignInAction(SyncUtils.ACTIVITY_RESULT_CANCELED, false)
        )
    }

    @Test
    fun resolveSignInAction_okWithoutData_isFailed() {
        assertEquals(
            SyncUtils.SignInResultAction.FAILED,
            SyncUtils.resolveSignInAction(SyncUtils.ACTIVITY_RESULT_OK, false)
        )
    }

    @Test
    fun resolveSignInAction_otherCodeWithoutData_isFailed() {
        assertEquals(
            SyncUtils.SignInResultAction.FAILED,
            SyncUtils.resolveSignInAction(2, false)
        )
    }

    @Test
    fun resolveSignInAction_otherCodeWithData_processesData() {
        assertEquals(
            SyncUtils.SignInResultAction.PROCESS_DATA,
            SyncUtils.resolveSignInAction(2, true)
        )
    }

    // v1.0.46: keputusan fallback pembuatan room — tulis meta ditolak bila
    // owner sudah ada, dan hanya PERMISSION_DENIED yang boleh dilanjutkan ke
    // update members/keys/mapping. Konstanta SDK diakses di sini hanya sebagai
    // literal int (compile-time constant) sehingga tes tetap jalan di JVM.
    // Batasan: alur Firebase-nya sendiri (callback setValue -> helper) tidak
    // bisa diuji tanpa emulator; yang diuji adalah fungsi keputusannya.
    @Test
    fun isPermissionDeniedCode_matchesSdkConstant() {
        assertEquals(DatabaseError.PERMISSION_DENIED, SyncUtils.RTDB_PERMISSION_DENIED_CODE)
        assertTrue(SyncUtils.isPermissionDeniedCode(DatabaseError.PERMISSION_DENIED))
    }

    @Test
    fun isPermissionDeniedCode_rejectsOtherCodes() {
        assertFalse(SyncUtils.isPermissionDeniedCode(DatabaseError.OPERATION_FAILED))
        assertFalse(SyncUtils.isPermissionDeniedCode(DatabaseError.DISCONNECTED))
        assertFalse(SyncUtils.isPermissionDeniedCode(DatabaseError.UNAVAILABLE))
        assertFalse(SyncUtils.isPermissionDeniedCode(DatabaseError.UNKNOWN_ERROR))
        assertFalse(SyncUtils.isPermissionDeniedCode(0))
    }
}
