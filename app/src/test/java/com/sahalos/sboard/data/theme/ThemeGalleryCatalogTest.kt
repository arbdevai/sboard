package com.sahalos.sboard.data.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeGalleryCatalogTest {

    private fun entryJson(
        id: String = "tema_uji",
        previewFile: String = "tema-uji.png",
        themeFile: String = "Tema-Uji.sboardtheme",
        sizeBytes: Long = 1024,
        minAppVersion: String = "1.0.54"
    ): String = """
        {
          "id": "$id",
          "name": "Tema Uji",
          "author": "Sboard",
          "description": "Tema untuk pengujian katalog.",
          "previewFile": "$previewFile",
          "themeFile": "$themeFile",
          "sizeBytes": $sizeBytes,
          "minAppVersion": "$minAppVersion"
        }
    """.trimIndent()

    private fun catalogJson(vararg entries: String): String =
        """{"formatVersion": 1, "themes": [${entries.joinToString(",")}]}"""

    @Test
    fun parse_validCatalog() {
        val catalog = ThemeGalleryCatalogCodec.parse(catalogJson(entryJson()))
        assertEquals(1, catalog.formatVersion)
        assertEquals(1, catalog.themes.size)
        val entry = catalog.themes.first()
        assertEquals("tema_uji", entry.id)
        assertEquals(1024L, entry.sizeBytes)
        assertEquals(
            "https://arbdevai.github.io/sboard/themes/Tema-Uji.sboardtheme",
            ThemeGalleryCatalogCodec.fileUrl(entry.themeFile)
        )
    }

    @Test
    fun parse_realCatalogInDocsMatchesLiveFiles() {
        // Katalog yang hidup di GitHub Pages harus lolos validasi aplikasi
        // dan nilainya persis berkas tema yang ada di docs/themes.
        val candidates = listOf(
            java.io.File("../docs/themes/catalog.json"),
            java.io.File("docs/themes/catalog.json")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("docs/themes/catalog.json tidak ditemukan")
        val catalog = ThemeGalleryCatalogCodec.parse(file.readText(Charsets.UTF_8))
        assertEquals(
            listOf("cyber_mecha", "rgb_neon", "pita_hitam", "pita_susu", "salju_bening"),
            catalog.themes.map { it.id }
        )

        val docsDir = file.parentFile
        catalog.themes.forEach { entry ->
            val themeFile = java.io.File(docsDir, entry.themeFile)
            assertTrue("berkas tema katalog hilang: ${entry.themeFile}", themeFile.isFile)
            assertEquals(
                "ukuran katalog tidak sama dengan berkas: ${entry.themeFile}",
                themeFile.length(),
                entry.sizeBytes
            )
            val previewFile = java.io.File(docsDir, entry.previewFile)
            assertTrue("pratinjau katalog hilang: ${entry.previewFile}", previewFile.isFile)
            val decoded = ThemePackageCodec.decode(themeFile.readBytes())
            assertEquals(entry.id, decoded.manifest.theme.id)
            assertEquals(entry.name, decoded.manifest.theme.name)
            assertEquals(entry.minAppVersion, decoded.manifest.minAppVersion)
        }
    }

    @Test
    fun parse_foreignHostEntryIsRejected() {
        // Entri katalog tidak boleh menunjuk unduhan ke host asing:
        // URL penuh, path, dan ".." semuanya ditolak.
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(
                catalogJson(entryJson(themeFile = "https://contoh-jahat.example/Tema.sboardtheme"))
            )
        }
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(
                catalogJson(entryJson(previewFile = "https://contoh-jahat.example/x.png"))
            )
        }
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(
                catalogJson(entryJson(themeFile = "../Tema.sboardtheme"))
            )
        }
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(
                catalogJson(entryJson(themeFile = "sub/Tema.sboardtheme"))
            )
        }
    }

    @Test
    fun parse_unreasonableSizeIsRejected() {
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(catalogJson(entryJson(sizeBytes = 0)))
        }
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(
                catalogJson(
                    entryJson(sizeBytes = ThemePackageCodec.MAX_PACKAGE_BYTES + 1L)
                )
            )
        }
    }

    @Test
    fun parse_unknownFormatVersionAndDuplicateIdAreRejected() {
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse("""{"formatVersion": 99, "themes": []}""")
        }
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse(catalogJson(entryJson(), entryJson()))
        }
        assertThrows(ThemeGalleryException::class.java) {
            ThemeGalleryCatalogCodec.parse("bukan json")
        }
    }

    @Test
    fun isAllowedGalleryUrl_onlyHttpsOfficialHostAndFolder() {
        assertTrue(
            ThemeGalleryCatalogCodec.isAllowedGalleryUrl(
                "https://arbdevai.github.io/sboard/themes/catalog.json"
            )
        )
        assertTrue(
            ThemeGalleryCatalogCodec.isAllowedGalleryUrl(
                "https://arbdevai.github.io/sboard/themes/RGB-Neon.sboardtheme"
            )
        )
        assertFalse(
            ThemeGalleryCatalogCodec.isAllowedGalleryUrl(
                "http://arbdevai.github.io/sboard/themes/catalog.json"
            )
        )
        assertFalse(
            ThemeGalleryCatalogCodec.isAllowedGalleryUrl(
                "https://contoh-jahat.example/sboard/themes/catalog.json"
            )
        )
        assertFalse(
            ThemeGalleryCatalogCodec.isAllowedGalleryUrl(
                "https://arbdevai.github.io/lain/catalog.json"
            )
        )
        assertFalse(
            ThemeGalleryCatalogCodec.isAllowedGalleryUrl(
                "https://arbdevai.github.io/sboard/themes/sub/catalog.json"
            )
        )
    }

    @Test
    fun needsNewerApp_comparesDeclaredVersion() {
        val catalog = ThemeGalleryCatalogCodec.parse(
            catalogJson(entryJson(minAppVersion = "1.0.54"))
        )
        val entry = catalog.themes.first()
        assertTrue(ThemeGalleryCatalogCodec.needsNewerApp(entry, "1.0.53"))
        assertFalse(ThemeGalleryCatalogCodec.needsNewerApp(entry, "1.0.54"))
        assertFalse(ThemeGalleryCatalogCodec.needsNewerApp(entry, "1.0.56"))
    }
}
