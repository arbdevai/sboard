package com.sahalos.sboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationStrengthTest {

    @Test
    fun default_isSedangSoNewUsersFeelIt() {
        assertEquals(VibrationStrength.SEDANG, VibrationStrength.DEFAULT)
        // Lebih terasa dari getar lama 18 ms, tetapi tidak berlebihan.
        assertTrue(VibrationStrength.durationMs(VibrationStrength.DEFAULT) > 18L)
        assertTrue(VibrationStrength.durationMs(VibrationStrength.DEFAULT) <= 30L)
    }

    @Test
    fun levels_increaseDurationAndAmplitude() {
        val durations = (0..2).map { VibrationStrength.durationMs(it) }
        val amplitudes = (0..2).map { VibrationStrength.amplitude(it) }
        assertEquals(listOf(12L, 25L, 40L), durations)
        assertEquals(listOf(80, 170, 255), amplitudes)
    }

    @Test
    fun sanitize_clampsOutOfRangeLevels() {
        assertEquals(VibrationStrength.LEMBUT, VibrationStrength.sanitize(-5))
        assertEquals(VibrationStrength.KUAT, VibrationStrength.sanitize(99))
        assertEquals(12L, VibrationStrength.durationMs(-1))
        assertEquals(255, VibrationStrength.amplitude(100))
    }

    @Test
    fun labels_matchLevels() {
        assertEquals(listOf("Lembut", "Sedang", "Kuat"), VibrationStrength.labels)
    }
}
