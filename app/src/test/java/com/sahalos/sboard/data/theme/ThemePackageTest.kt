package com.sahalos.sboard.data.theme

import com.sahalos.sboard.model.SboardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePackageTest {

    @Test
    fun roundTrip_cuaca3dPreservesThemeAndIcons() {
        val theme = SboardTheme.Cuaca3D
        val icons = theme.keyIconMap.values.toSet().associateWith { assetName ->
            ThemeIconData(extension = "png", bytes = fakePng(assetName))
        }

        val encoded = ThemePackageCodec.encode(
            theme = theme,
            author = "Sboard",
            icons = icons
        )
        val decoded = ThemePackageCodec.decode(encoded)

        assertEquals(ThemePackageCodec.CURRENT_FORMAT_VERSION, decoded.manifest.formatVersion)
        assertEquals("Sboard", decoded.manifest.author)
        assertEquals(theme, decoded.manifest.theme)
        assertEquals(theme.keyIconMap, decoded.manifest.theme.keyIconMap)
        assertEquals(icons.keys, decoded.icons.keys)
        icons.forEach { (assetName, icon) ->
            assertEquals(icon, decoded.icons[assetName])
        }
    }

    @Test
    fun roundTrip_colorOnlyThemeHasNoIcons() {
        val encoded = ThemePackageCodec.encode(
            theme = SboardTheme.OledBlack,
            icons = emptyMap()
        )
        val decoded = ThemePackageCodec.decode(encoded)

        assertEquals(SboardTheme.OledBlack, decoded.manifest.theme)
        assertTrue(decoded.icons.isEmpty())
    }

    @Test
    fun suggestedFileName_usesThemeNameAndExtension() {
        assertEquals(
            "Cuaca-3D.sboard-theme",
            ThemePackageCodec.suggestedFileName(SboardTheme.Cuaca3D)
        )
    }

    private fun fakePng(seed: String): ByteArray {
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        return signature + seed.toByteArray(Charsets.UTF_8)
    }
}
