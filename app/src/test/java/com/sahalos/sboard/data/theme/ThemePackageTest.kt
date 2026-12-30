package com.sahalos.sboard.data.theme

import com.sahalos.sboard.model.SboardTheme
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
    fun roundTrip_cyberMechaPreservesShapeAccentAndStripe() {
        val theme = SboardTheme.CyberMecha
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(theme = theme, author = "Sboard", icons = emptyMap())
        )
        assertEquals(theme, decoded.manifest.theme)
        assertEquals("clipped", decoded.manifest.theme.keyShape)
        assertEquals(7, decoded.manifest.theme.keyClipSizeDp)
        assertEquals(listOf("w", "a", "s", "d"), decoded.manifest.theme.accentKeyLabels)
        assertEquals("hazard", decoded.manifest.theme.topStripeStyle)
        assertTrue(decoded.manifest.theme.highlightMiddleSuggestion)
        assertTrue(decoded.icons.isEmpty())
    }

    @Test
    fun decode_oldThemeWithoutNewFieldsUsesOldDefaults() {
        // Berkas formatVersion 1 dari sebelum v1.0.53: tanpa field bentuk/aksen/stripe.
        val decoded = ThemePackageCodec.decode(
            zipOf("theme.json" to manifestJson().toByteArray(Charsets.UTF_8))
        )
        val theme = decoded.manifest.theme
        assertEquals("rounded", theme.keyShape)
        assertEquals(0, theme.keyClipSizeDp)
        assertTrue(theme.accentKeyLabels.isEmpty())
        assertEquals(0L, theme.accentKeyTextColor)
        assertEquals(0L, theme.actionKeyColor)
        assertEquals("", theme.topStripeStyle)
        assertEquals(0, theme.topStripeHeightDp)
        assertEquals(false, theme.highlightMiddleSuggestion)
    }

    @Test
    fun decode_unknownKeyShapeIsRejected() {
        val json = """
            {
              "formatVersion": 1,
              "author": "",
              "theme": {"id": "tema_uji", "name": "Tema Uji", "keyShape": "segitiga"}
            }
        """.trimIndent()
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.decode(zipOf("theme.json" to json.toByteArray(Charsets.UTF_8)))
        }
    }

    @Test
    fun galleryFile_cyberMechaInDocsDecodesToBuiltInTheme() {
        // Berkas siap unduh untuk galeri web harus valid menurut logika
        // import aplikasi sendiri, bukan sekadar zip asal.
        val candidates = listOf(
            java.io.File("../docs/themes/Cyber-Mecha.sboardtheme"),
            java.io.File("docs/themes/Cyber-Mecha.sboardtheme")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("docs/themes/Cyber-Mecha.sboardtheme tidak ditemukan")
        val decoded = ThemePackageCodec.decode(file.readBytes())
        assertEquals(SboardTheme.CyberMecha, decoded.manifest.theme)
        assertEquals("Sboard", decoded.manifest.author)
        assertTrue(decoded.icons.isEmpty())
    }

    @Test
    fun suggestedFileName_usesThemeNameAndExtension() {
        assertEquals(
            "Cuaca-3D.sboardtheme",
            ThemePackageCodec.suggestedFileName(SboardTheme.Cuaca3D)
        )
        assertEquals(
            "Cyber-Mecha.sboardtheme",
            ThemePackageCodec.suggestedFileName(SboardTheme.CyberMecha)
        )
    }

    @Test
    fun decode_zipSlipEntryIsRejected() {
        val bytes = zipOf(
            "theme.json" to manifestJson().toByteArray(Charsets.UTF_8),
            "../evil.webp" to fakeWebp("evil")
        )
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.decode(bytes)
        }
    }

    @Test
    fun decode_unknownFormatVersionIsRejected() {
        val bytes = zipOf(
            "theme.json" to manifestJson(formatVersion = 99).toByteArray(Charsets.UTF_8)
        )
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.decode(bytes)
        }
    }

    @Test
    fun decode_brokenJsonIsRejected() {
        val bytes = zipOf(
            "theme.json" to "{ini bukan json".toByteArray(Charsets.UTF_8)
        )
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.decode(bytes)
        }
    }

    @Test
    fun decode_oversizedPackageIsRejected() {
        val bytes = ByteArray(ThemePackageCodec.MAX_PACKAGE_BYTES + 1)
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.decode(bytes)
        }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.readPackageBytes(ByteArrayInputStream(bytes))
        }
    }

    @Test
    fun decode_unknownFieldsAreIgnored() {
        val json = """
            {
              "formatVersion": 1,
              "author": "Penguji",
              "futureField": {"apa": "saja"},
              "theme": {
                "id": "tema_uji",
                "name": "Tema Uji",
                "futureThemeField": 123
              }
            }
        """.trimIndent()
        val decoded = ThemePackageCodec.decode(
            zipOf("theme.json" to json.toByteArray(Charsets.UTF_8))
        )
        assertEquals("tema_uji", decoded.manifest.theme.id)
        assertEquals("Tema Uji", decoded.manifest.theme.name)
        assertEquals("Penguji", decoded.manifest.author)
    }

    @Test
    fun decode_missingReferencedIconIsRejected() {
        val theme = SboardTheme.Cuaca3D
        val icons = theme.keyIconMap.values.toSet()
            .drop(1)
            .associateWith { ThemeIconData("png", fakePng(it)) }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(theme, icons = icons)
        }
    }

    @Test
    fun validateIconDimensions_rejectsTooLarge() {
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.validateIconDimensions("ikon", 513, 10)
        }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.validateIconDimensions("ikon", 0, 10)
        }
    }

    private fun manifestJson(formatVersion: Int = 1): String = """
        {
          "formatVersion": $formatVersion,
          "author": "",
          "theme": {
            "id": "oled_black",
            "name": "OLED Black"
          }
        }
    """.trimIndent()

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun fakeWebp(seed: String): ByteArray =
        "RIFF".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0, 0, 0, 0) +
            "WEBP".toByteArray(Charsets.US_ASCII) +
            seed.toByteArray(Charsets.UTF_8)

    private fun fakePng(seed: String): ByteArray {
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        return signature + seed.toByteArray(Charsets.UTF_8)
    }
}
