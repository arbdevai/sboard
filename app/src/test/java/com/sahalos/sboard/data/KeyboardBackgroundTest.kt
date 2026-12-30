package com.sahalos.sboard.data

import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardBackgroundTest {

    @Test
    fun defaults_matchApprovedMockup() {
        val settings = KeyboardBackgroundSettings()
        assertEquals(false, settings.hasImage)
        assertEquals(90, settings.imageOpacityPercent)
        assertEquals(45, settings.keyTransparencyPercent)
        assertEquals(20, settings.dimPercent)
        assertEquals(KeyboardBackgroundFit.FILL, settings.fit)
        assertEquals(0.90f, settings.imageAlpha, 0.0001f)
        assertEquals(0.20f, settings.dimAlpha, 0.0001f)
        assertEquals(0.55f, settings.keyAlphaMultiplier, 0.0001f)
    }

    @Test
    fun sanitized_clampsEverySliderToItsRange() {
        val settings = KeyboardBackgroundSettings(
            imageOpacityPercent = 500,
            keyTransparencyPercent = -20,
            dimPercent = 99
        ).sanitized()

        assertEquals(100, settings.imageOpacityPercent)
        assertEquals(0, settings.keyTransparencyPercent)
        assertEquals(70, settings.dimPercent)
        assertEquals(1f, settings.keyAlphaMultiplier, 0.0001f)
    }

    @Test
    fun keyAlphaMultiplier_isOneMinusTransparency() {
        assertEquals(1f, keyAlphaMultiplier(0), 0.0001f)
        assertEquals(0.55f, keyAlphaMultiplier(45), 0.0001f)
        assertEquals(0.10f, keyAlphaMultiplier(90), 0.0001f)
        // Di luar rentang slider tetap dijepit, tidak pernah negatif.
        assertEquals(0.10f, keyAlphaMultiplier(100), 0.0001f)
        assertEquals(1f, keyAlphaMultiplier(-10), 0.0001f)
    }

    @Test
    fun multiplyArgbAlpha_preservesRgbAndScalesAlpha() {
        assertEquals(0xFF336699L, multiplyArgbAlpha(0xFF336699L, 1f))
        assertEquals(0x80336699L, multiplyArgbAlpha(0xFF336699L, 0.5f))
        assertEquals(0x00336699L, multiplyArgbAlpha(0xFF336699L, 0f))
        // Alpha yang sudah transparan dari tema ikut dikalikan.
        assertEquals(0x40336699L, multiplyArgbAlpha(0x80336699L, 0.5f))
    }

    @Test
    fun sampleSize_boundsLargeImagesWithoutZeroingSmallSide() {
        assertEquals(1, keyboardBackgroundSampleSize(1200, 700, 1600))
        assertEquals(4, keyboardBackgroundSampleSize(4000, 3000, 1600))
        assertEquals(2, keyboardBackgroundSampleSize(3200, 100, 1600))
        assertEquals(8, keyboardBackgroundSampleSize(10000, 10, 1600))
        assertEquals(1, keyboardBackgroundSampleSize(0, 0, 1600))
    }

    @Test
    fun fitStorage_roundTripsAndDefaultsToFill() {
        assertEquals(
            KeyboardBackgroundFit.FILL,
            KeyboardBackgroundFit.fromStorage("fill")
        )
        assertEquals(
            KeyboardBackgroundFit.FIT,
            KeyboardBackgroundFit.fromStorage("fit")
        )
        assertEquals(
            KeyboardBackgroundFit.FILL,
            KeyboardBackgroundFit.fromStorage("tidak-dikenal")
        )
        assertEquals(
            KeyboardBackgroundFit.FILL,
            KeyboardBackgroundFit.fromStorage(null)
        )
    }

    @Test
    fun exifOrientation_mapsRotationAndFlip() {
        assertEquals(
            KeyboardBackgroundOrientationTransform(),
            keyboardBackgroundOrientationTransform(ExifInterface.ORIENTATION_NORMAL)
        )
        assertEquals(
            KeyboardBackgroundOrientationTransform(rotationDegrees = 90f),
            keyboardBackgroundOrientationTransform(ExifInterface.ORIENTATION_ROTATE_90)
        )
        assertEquals(
            KeyboardBackgroundOrientationTransform(rotationDegrees = 270f),
            keyboardBackgroundOrientationTransform(ExifInterface.ORIENTATION_ROTATE_270)
        )
        assertEquals(
            KeyboardBackgroundOrientationTransform(flipHorizontal = true),
            keyboardBackgroundOrientationTransform(ExifInterface.ORIENTATION_FLIP_HORIZONTAL)
        )
        assertEquals(
            KeyboardBackgroundOrientationTransform(
                rotationDegrees = 90f,
                flipHorizontal = true
            ),
            keyboardBackgroundOrientationTransform(ExifInterface.ORIENTATION_TRANSPOSE)
        )
    }
}
