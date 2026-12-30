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
        assertEquals("1.0.53", decoded.manifest.minAppVersion)
        assertTrue(decoded.icons.isEmpty())
    }

    @Test
    fun requiredMinAppVersion_computedFromFeaturesUsed() {
        // Tema polos tidak memaksa update: cukup versi pertama import/export.
        assertEquals("1.0.52", ThemePackageCodec.requiredMinAppVersion(SboardTheme.OledBlack))
        assertEquals("1.0.52", ThemePackageCodec.requiredMinAppVersion(SboardTheme.MaterialLight))
        // Ikon + gradasi + awan spasi sudah dikenal aplikasi 1.0.52.
        assertEquals("1.0.52", ThemePackageCodec.requiredMinAppVersion(SboardTheme.Cuaca3D))
        // Efek mecha baru dikenal 1.0.53.
        assertEquals("1.0.53", ThemePackageCodec.requiredMinAppVersion(SboardTheme.CyberMecha))
    }

    @Test
    fun encode_writesComputedMinAppVersionNotCurrentApp() {
        val plain = ThemePackageCodec.decode(
            ThemePackageCodec.encode(SboardTheme.OledBlack, icons = emptyMap())
        )
        assertEquals("1.0.52", plain.manifest.minAppVersion)
        val mecha = ThemePackageCodec.decode(
            ThemePackageCodec.encode(SboardTheme.CyberMecha, author = "Sboard", icons = emptyMap())
        )
        assertEquals("1.0.53", mecha.manifest.minAppVersion)
    }

    @Test
    fun compareVersions_semverNumeric() {
        assertTrue(ThemePackageCodec.compareVersions("1.0.53", "1.0.52") > 0)
        assertTrue(ThemePackageCodec.compareVersions("1.0.52", "1.0.53") < 0)
        assertEquals(0, ThemePackageCodec.compareVersions("1.0.53", "1.0.53"))
        assertTrue(ThemePackageCodec.compareVersions("1.1.0", "1.0.99") > 0)
        assertTrue(ThemePackageCodec.compareVersions("2.0.0", "1.9.9") > 0)
    }

    @Test
    fun needsNewerApp_declaredAndComputed() {
        // Berkas lama tanpa deklarasi: dinilai dari fiturnya, tidak diam-diam polos.
        val oldMechaJson = """
            {
              "formatVersion": 1,
              "author": "Sboard",
              "theme": {"id": "cyber_mecha", "name": "Cyber Mecha",
                        "keyShape": "clipped", "keyClipSizeDp": 7,
                        "accentKeyLabels": ["w", "a", "s", "d"]}
            }
        """.trimIndent()
        val oldMecha = ThemePackageCodec.decode(
            zipOf("theme.json" to oldMechaJson.toByteArray(Charsets.UTF_8))
        )
        assertEquals("", oldMecha.manifest.minAppVersion)
        assertEquals("1.0.53", ThemePackageCodec.effectiveMinAppVersion(oldMecha.manifest))
        assertTrue(ThemePackageCodec.needsNewerApp(oldMecha.manifest, "1.0.52"))
        assertTrue(!ThemePackageCodec.needsNewerApp(oldMecha.manifest, "1.0.53"))
        assertTrue(!ThemePackageCodec.needsNewerApp(oldMecha.manifest, "1.0.54"))

        // Berkas lama tema polos: tanpa peringatan palsu di aplikasi 1.0.52.
        val oldPlain = ThemePackageCodec.decode(
            zipOf("theme.json" to manifestJson().toByteArray(Charsets.UTF_8))
        )
        assertTrue(!ThemePackageCodec.needsNewerApp(oldPlain.manifest, "1.0.52"))

        // Deklarasi lebih tinggi dari hitungan fitur tetap dihormati.
        val futureJson = """
            {
              "formatVersion": 1,
              "author": "",
              "minAppVersion": "9.9.9",
              "theme": {"id": "tema_uji", "name": "Tema Uji"}
            }
        """.trimIndent()
        val future = ThemePackageCodec.decode(
            zipOf("theme.json" to futureJson.toByteArray(Charsets.UTF_8))
        )
        assertEquals("9.9.9", ThemePackageCodec.effectiveMinAppVersion(future.manifest))
        assertTrue(ThemePackageCodec.needsNewerApp(future.manifest, "1.0.54"))
    }

    @Test
    fun decode_invalidMinAppVersionIsRejected() {
        val json = """
            {
              "formatVersion": 1,
              "author": "",
              "minAppVersion": "besok",
              "theme": {"id": "tema_uji", "name": "Tema Uji"}
            }
        """.trimIndent()
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.decode(zipOf("theme.json" to json.toByteArray(Charsets.UTF_8)))
        }
    }

    @Test
    fun hybrid_dataOnlyThemeReferencingBuiltInIconsDecodesWithoutBundledIcons() {
        // Hybrid: berkas cukup data, ikon dirujuk dari aset bawaan APK.
        val encoded = ThemePackageCodec.encode(
            theme = SboardTheme.Cuaca3D,
            author = "Sboard",
            icons = emptyMap()
        )
        val decoded = ThemePackageCodec.decode(encoded)
        assertEquals(SboardTheme.Cuaca3D, decoded.manifest.theme)
        assertTrue(decoded.icons.isEmpty())
        assertEquals("1.0.52", decoded.manifest.minAppVersion)
    }

    @Test
    fun hybrid_unknownMissingIconIsStillRejected() {
        val theme = SboardTheme.OledBlack.copy(
            keyIconMap = mapOf("q" to "ikon_asing_xyz")
        )
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(theme, icons = emptyMap())
        }
    }

    @Test
    fun genericEffects_roundTripAndRequire1054() {
        val theme = SboardTheme.OledBlack.copy(
            id = "uji_generik",
            name = "Uji Generik",
            keyShape = "pill",
            keyBorderColor = 0xFF00FF9D,
            keyBorderWidthDp = 2,
            keyBorderGradientColors = listOf(0xFFFF2E97, 0xFF00CFFF),
            keyGlowColor = 0xFF7B61FF,
            keyGlowStrengthDp = 6,
            keyColorMap = mapOf("q" to 0xFF123456),
            keyTextColorMap = mapOf("q" to 0xFFFFFFFF),
            keyGradientMap = mapOf("w" to listOf(0xFFFF2E97, 0xFF7B61FF)),
            enterGradientColors = listOf(0xFFFF2E97, 0xFF00FF9D, 0xFF00CFFF),
            backgroundImageAsset = "theme_weather_cloud",
            keyTextStyle = "bold_italic"
        )
        assertEquals("1.0.54", ThemePackageCodec.requiredMinAppVersion(theme))
        // Gambar latar merujuk aset bawaan: tidak wajib ter-bundle (hybrid).
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(theme, icons = emptyMap())
        )
        assertEquals(theme, decoded.manifest.theme)
        assertEquals("1.0.54", decoded.manifest.minAppVersion)
        assertTrue(ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.53"))
        assertTrue(!ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.54"))
    }

    @Test
    fun genericEffects_invalidValuesAreRejected() {
        val badBorder = SboardTheme.OledBlack.copy(keyBorderWidthDp = 99)
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(badBorder, icons = emptyMap())
        }
        val badStyle = SboardTheme.OledBlack.copy(keyTextStyle = "blink")
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(badStyle, icons = emptyMap())
        }
        val badGradient = SboardTheme.OledBlack.copy(
            enterGradientColors = listOf(0xFFFF2E97)
        )
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(badGradient, icons = emptyMap())
        }
        val badBackground = SboardTheme.OledBlack.copy(
            backgroundImageAsset = "latar_asing_xyz"
        )
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(badBackground, icons = emptyMap())
        }
    }

    @Test
    fun galleryFile_rgbNeonInDocsDecodesAsDataOnlyTheme() {
        // Bukti tema murni data: RGB Neon hanya berkas unduhan, bukan bawaan,
        // tanpa code khusus. Harus valid menurut logika import aplikasi.
        val candidates = listOf(
            java.io.File("../docs/themes/RGB-Neon.sboardtheme"),
            java.io.File("docs/themes/RGB-Neon.sboardtheme")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("docs/themes/RGB-Neon.sboardtheme tidak ditemukan")
        val decoded = ThemePackageCodec.decode(file.readBytes())
        val theme = decoded.manifest.theme
        assertEquals("rgb_neon", theme.id)
        assertEquals("RGB Neon", theme.name)
        assertEquals("1.0.54", decoded.manifest.minAppVersion)
        assertTrue(decoded.icons.isEmpty())
        assertTrue(SboardTheme.AvailableThemes.none { it.id == theme.id })
        assertEquals(1, theme.keyBorderWidthDp)
        assertEquals(5, theme.keyBorderGradientColors.size)
        assertEquals(6, theme.keyGlowStrengthDp)
        assertEquals(listOf("w", "a", "s", "d"), theme.accentKeyLabels)
        assertEquals(setOf("w", "a", "s", "d"), theme.keyGradientMap.keys)
        assertEquals(5, theme.enterGradientColors.size)
        assertEquals("bold", theme.keyTextStyle)
        assertEquals(
            "1.0.54",
            ThemePackageCodec.requiredMinAppVersion(theme)
        )
    }

    @Test
    fun galleryFiles_pitaThemesInDocsDecodeWithBundledStickers() {
        // Pita Hitam/Pita Susu hanya berkas galeri (bukan bawaan, tanpa
        // code khusus) yang memakai penuh format v1.0.57: stiker spasi,
        // label fungsi, dan strip saran, semua aset ter-bundle di ZIP.
        val expected = listOf(
            Triple("Pita-Hitam.sboardtheme", "pita_hitam", "Pita Hitam"),
            Triple("Pita-Susu.sboardtheme", "pita_susu", "Pita Susu")
        )
        expected.forEach { (fileName, id, name) ->
            val candidates = listOf(
                java.io.File("../docs/themes/$fileName"),
                java.io.File("docs/themes/$fileName")
            )
            val file = candidates.firstOrNull { it.isFile }
                ?: throw AssertionError("docs/themes/$fileName tidak ditemukan")
            val decoded = ThemePackageCodec.decode(file.readBytes())
            val theme = decoded.manifest.theme
            assertEquals(id, theme.id)
            assertEquals(name, theme.name)
            assertEquals("Sboard", decoded.manifest.author)
            assertEquals("1.0.57", decoded.manifest.minAppVersion)
            assertEquals(
                "1.0.57",
                ThemePackageCodec.requiredMinAppVersion(theme)
            )
            assertTrue(ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.56"))
            assertTrue(!ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.57"))
            assertTrue(SboardTheme.AvailableThemes.none { it.id == theme.id })
            // Semua aset terujuk ter-bundle persis: tidak ada yang hilang
            // dan tidak ada aset ekstra (decode menolak keduanya).
            assertEquals(
                ThemePackageCodec.referencedAssetNames(theme),
                decoded.icons.keys
            )
            assertEquals(16, decoded.icons.size)
            assertTrue(decoded.icons.values.all { it.extension == "webp" })
            assertEquals("pita_cat", theme.spaceIconAsset)
            assertEquals(7, theme.suggestionStripIcons.size)
            assertEquals("pita_heart_bow", theme.keyIconMap["shift"])
            assertEquals("pita_paw", theme.keyIconMap["emoji"])
            assertEquals("pita_rabbit", theme.keyIconMap["enter"])
            assertTrue(theme.keyGradientMap.containsKey("backspace"))
            assertTrue(theme.keyGradientMap.containsKey("sym"))
            assertEquals("bold", theme.keyTextStyle)
            assertEquals(false, theme.isDark)
        }
    }

    @Test
    fun galleryFile_saljuBeningInDocsDecodesWithBundledBackgroundAndFlakes() {
        // Salju Bening hanya berkas galeri (bukan bawaan): latar es +
        // kepingan salju ter-bundle, bentuk pill, gradasi kaca alpha.
        // Fitur terbarunya gambar latar/bentuk pill/garis tepi/glow
        // (v1.0.54), jadi tidak butuh update APK di atas itu.
        val candidates = listOf(
            java.io.File("../docs/themes/Salju-Bening.sboardtheme"),
            java.io.File("docs/themes/Salju-Bening.sboardtheme")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("docs/themes/Salju-Bening.sboardtheme tidak ditemukan")
        val decoded = ThemePackageCodec.decode(file.readBytes())
        val theme = decoded.manifest.theme
        assertEquals("salju_bening", theme.id)
        assertEquals("Salju Bening", theme.name)
        assertEquals("Sboard", decoded.manifest.author)
        assertEquals("1.0.54", decoded.manifest.minAppVersion)
        assertEquals(
            "1.0.54",
            ThemePackageCodec.requiredMinAppVersion(theme)
        )
        assertTrue(ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.53"))
        assertTrue(!ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.54"))
        assertTrue(SboardTheme.AvailableThemes.none { it.id == theme.id })
        assertEquals(
            ThemePackageCodec.referencedAssetNames(theme),
            decoded.icons.keys
        )
        assertEquals(4, decoded.icons.size)
        assertTrue(decoded.icons.values.all { it.extension == "webp" })
        assertEquals("salju_bg", theme.backgroundImageAsset)
        assertEquals("pill", theme.keyShape)
        assertEquals(
            mapOf(
                "e" to "salju_flake_a",
                "u" to "salju_flake_b",
                "h" to "salju_flake_c",
                "k" to "salju_flake_a"
            ),
            theme.keyIconMap
        )
        assertEquals(false, theme.isDark)
    }

    @Test
    fun decode_oldThemeWithout1057FieldsUsesOldDefaults() {
        // Berkas sebelum v1.0.57: tanpa stiker spasi/strip/label fungsi.
        val decoded = ThemePackageCodec.decode(
            zipOf("theme.json" to manifestJson().toByteArray(Charsets.UTF_8))
        )
        val theme = decoded.manifest.theme
        assertEquals("", theme.spaceIconAsset)
        assertTrue(theme.suggestionStripIcons.isEmpty())
        assertEquals("1.0.52", ThemePackageCodec.requiredMinAppVersion(theme))
    }

    @Test
    fun spaceFunctionStrip_roundTripIdenticalWithBundledAssets() {
        val theme = SboardTheme.OledBlack.copy(
            id = "uji_1057",
            name = "Uji 1057",
            spaceIconAsset = "stiker_spasi",
            suggestionStripIcons = listOf("strip_a", "strip_b", "strip_a"),
            keyIconMap = mapOf(
                "q" to "ikon_q",
                "shift" to "ikon_shift",
                "backspace" to "ikon_hapus",
                "sym" to "ikon_sym",
                "emoji" to "ikon_emoji",
                "enter" to "ikon_enter"
            ),
            keyColorMap = mapOf("backspace" to 0xFF111111, "shift" to 0xFFFFC7E3),
            keyTextColorMap = mapOf("sym" to 0xFF222222),
            keyGradientMap = mapOf("emoji" to listOf(0xFFFF2E97, 0xFF7B61FF))
        )
        // Semua aset yang hanya dirujuk field baru ikut ter-bundle.
        val referenced = ThemePackageCodec.referencedAssetNames(theme)
        assertEquals(
            setOf(
                "stiker_spasi", "strip_a", "strip_b", "ikon_q", "ikon_shift",
                "ikon_hapus", "ikon_sym", "ikon_emoji", "ikon_enter"
            ),
            referenced
        )
        val icons = referenced.associateWith { assetName ->
            ThemeIconData(extension = "png", bytes = fakePng(assetName))
        }
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(theme, author = "Penguji", icons = icons)
        )
        assertEquals(theme, decoded.manifest.theme)
        assertEquals(icons.keys, decoded.icons.keys)
        icons.forEach { (assetName, icon) ->
            assertEquals(icon, decoded.icons[assetName])
        }
        assertEquals("1.0.57", decoded.manifest.minAppVersion)
    }

    @Test
    fun requiredMinAppVersion_each1057FeatureNeeds1057() {
        val base = SboardTheme.OledBlack
        assertEquals("1.0.52", ThemePackageCodec.requiredMinAppVersion(base))
        assertEquals(
            "1.0.57",
            ThemePackageCodec.requiredMinAppVersion(
                base.copy(spaceIconAsset = "theme_weather_sun")
            )
        )
        assertEquals(
            "1.0.57",
            ThemePackageCodec.requiredMinAppVersion(
                base.copy(suggestionStripIcons = listOf("theme_weather_sun"))
            )
        )
        // Label fungsi di peta mana pun, termasuk alias dan beda huruf.
        assertEquals(
            "1.0.57",
            ThemePackageCodec.requiredMinAppVersion(
                base.copy(keyIconMap = mapOf("shift" to "theme_weather_sun"))
            )
        )
        assertEquals(
            "1.0.57",
            ThemePackageCodec.requiredMinAppVersion(
                base.copy(keyColorMap = mapOf("Backspace" to 0xFF111111))
            )
        )
        assertEquals(
            "1.0.57",
            ThemePackageCodec.requiredMinAppVersion(
                base.copy(keyTextColorMap = mapOf("sym" to 0xFFFFFFFF))
            )
        )
        assertEquals(
            "1.0.57",
            ThemePackageCodec.requiredMinAppVersion(
                base.copy(keyGradientMap = mapOf("action" to listOf(1L, 2L)))
            )
        )
        // Tema lama tetap versi lamanya.
        assertEquals(
            "1.0.52",
            ThemePackageCodec.requiredMinAppVersion(SboardTheme.Cuaca3D)
        )
        assertEquals(
            "1.0.53",
            ThemePackageCodec.requiredMinAppVersion(SboardTheme.CyberMecha)
        )
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(
                base.copy(spaceIconAsset = "theme_weather_sun"),
                icons = emptyMap()
            )
        )
        assertTrue(ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.56"))
        assertTrue(!ThemePackageCodec.needsNewerApp(decoded.manifest, "1.0.57"))
    }

    @Test
    fun spaceFunctionStrip_hybridBuiltInAssetsNeedNoBundle() {
        // Hybrid tetap jalan untuk field baru: rujukan aset bawaan tidak
        // wajib ter-bundle, sama seperti ikon tombol lama.
        val theme = SboardTheme.OledBlack.copy(
            spaceIconAsset = "theme_weather_sun",
            suggestionStripIcons = listOf("theme_weather_cloud", "theme_weather_rain"),
            keyIconMap = mapOf("backspace" to "theme_weather_moon")
        )
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(theme, icons = emptyMap())
        )
        assertEquals(theme, decoded.manifest.theme)
        assertTrue(decoded.icons.isEmpty())
    }

    @Test
    fun spaceFunctionStrip_missingAssetIsRejected() {
        val base = SboardTheme.OledBlack
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(spaceIconAsset = "stiker_hilang_xyz"),
                icons = emptyMap()
            )
        }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(suggestionStripIcons = listOf("strip_hilang_xyz")),
                icons = emptyMap()
            )
        }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(keyIconMap = mapOf("enter" to "ikon_hilang_xyz")),
                icons = emptyMap()
            )
        }
        // Aset ter-bundle yang tidak dirujuk field mana pun tetap ekstra.
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(spaceIconAsset = "theme_weather_sun"),
                icons = mapOf(
                    "ekstra_xyz" to ThemeIconData("png", fakePng("ekstra_xyz"))
                )
            )
        }
    }

    @Test
    fun spaceFunctionStrip_invalidValuesAreRejected() {
        val base = SboardTheme.OledBlack
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(spaceIconAsset = "../stiker"),
                icons = emptyMap()
            )
        }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(
                    suggestionStripIcons = List(13) { "theme_weather_sun" }
                ),
                icons = emptyMap()
            )
        }
        assertThrows(ThemePackageException::class.java) {
            ThemePackageCodec.encode(
                base.copy(suggestionStripIcons = listOf("strip/tidak-aman")),
                icons = emptyMap()
            )
        }
        // Tepat 12 strip masih sah.
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(
                base.copy(
                    suggestionStripIcons = List(12) { "theme_weather_sun" }
                ),
                icons = emptyMap()
            )
        )
        assertEquals(12, decoded.manifest.theme.suggestionStripIcons.size)
    }

    @Test
    fun unknownFunctionLabel_decodesAndIsSafelyIgnored() {
        // Pola validasi existing: label peta bebas, label asing tidak
        // ditolak dan tidak menaikkan minAppVersion ke 1.0.57; render
        // mengabaikannya (dibuktikan ThemeKeyLabelsTest). keyColorMap
        // sendiri fitur 1.0.54, jadi kebutuhan tema ini tetap 1.0.54.
        val theme = SboardTheme.OledBlack.copy(
            keyColorMap = mapOf("tombol_asing" to 0xFF111111),
            keyIconMap = mapOf("spasi" to "theme_weather_sun")
        )
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(theme, icons = emptyMap())
        )
        assertEquals(theme, decoded.manifest.theme)
        assertEquals("1.0.54", decoded.manifest.minAppVersion)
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
    fun hybrid_missingBuiltInIconIsAllowedFromResources() {
        // Sejak hybrid v1.0.54 ikon bawaan yang tidak ter-bundle bukan
        // kesalahan: render mengambilnya dari resources APK.
        val theme = SboardTheme.Cuaca3D
        val icons = theme.keyIconMap.values.toSet()
            .drop(1)
            .associateWith { ThemeIconData("png", fakePng(it)) }
        val decoded = ThemePackageCodec.decode(
            ThemePackageCodec.encode(theme, icons = icons)
        )
        assertEquals(theme, decoded.manifest.theme)
        assertEquals(icons.keys, decoded.icons.keys)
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
