package com.sahalos.sboard.sync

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
}
