package com.sahalos.sboard.data.theme

import com.sahalos.sboard.model.SboardTheme
import com.sahalos.sboard.model.ThemeKeyLabels
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Format berkas tema Sboard (`.sboardtheme`, ekstensi lama
 * `.sboard-theme` tetap diterima saat import): arsip ZIP berisi
 * `theme.json` dan ikon yang dirujuk `keyIconMap` di folder `icons/`.
 *
 * Berkas tema murni data + gambar. Tidak ada code yang dijalankan dari
 * berkas ini. Semua batas di bawah divalidasi sebelum tema dipasang,
 * supaya berkas rusak/berbahaya ditolak dengan pesan yang jelas.
 */
@Serializable
data class ThemePackageManifest(
    val formatVersion: Int,
    val theme: SboardTheme,
    val author: String = "",
    // Versi aplikasi minimum (semver, mis. "1.0.53") supaya tema tampil
    // penuh. Kosong pada berkas lama sebelum v1.0.54. Semver dipakai, bukan
    // versionCode, karena versionCode legacy = modern + 50000 sehingga
    // perbandingan mentah antar-flavor menyesatkan.
    val minAppVersion: String = ""
)

data class ThemeIconData(
    val extension: String,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ThemeIconData) return false
        return extension == other.extension && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * extension.hashCode() + bytes.contentHashCode()
}

data class DecodedThemePackage(
    val manifest: ThemePackageManifest,
    val icons: Map<String, ThemeIconData>
)

class ThemePackageException(message: String) : IllegalArgumentException(message)

object ThemePackageCodec {
    const val CURRENT_FORMAT_VERSION = 1
    const val FILE_EXTENSION = "sboardtheme"

    const val MAX_PACKAGE_BYTES = 5 * 1024 * 1024
    const val MAX_JSON_BYTES = 256 * 1024
    const val MAX_ICON_COUNT = 64
    const val MAX_ICON_BYTES = 1024 * 1024
    const val MAX_TOTAL_ICON_BYTES = 4 * 1024 * 1024
    const val MAX_ICON_DIMENSION = 512
    const val MAX_ICON_PIXELS = 512 * 512
    const val MAX_SUGGESTION_STRIP_ICONS = 12
    const val MAX_BACKGROUND_DIMENSION = 2048
    const val MAX_BACKGROUND_PIXELS = 2048 * 2048

    /**
     * Nama aset bawaan APK (hybrid): berkas tema boleh merujuk nama ini
     * tanpa membundel berkasnya, render mengambil dari resources. Nama
     * asing yang hilang dari ZIP tetap ditolak. Daftar ini harus sinkron
     * dengan BuiltInThemeAssets.
     */
    val BUILT_IN_ASSET_NAMES: Set<String> = setOf(
        "theme_weather_sun",
        "theme_weather_sun_cloud",
        "theme_weather_cloud",
        "theme_weather_rain",
        "theme_weather_storm",
        "theme_weather_tornado",
        "theme_weather_umbrella",
        "theme_weather_rainbow",
        "theme_weather_moon",
        "theme_weather_snow",
        "theme_weather_wind",
        "theme_weather_cloud_stars"
    )

    private const val MAX_ZIP_ENTRIES = 80
    private const val MAX_KEY_ICON_ENTRIES = 128
    private const val ZIP_ENTRY_TIME_MS = 315_532_800_000L // 1980-01-01, deterministik

    private val idPattern = Regex("[A-Za-z0-9_-]{1,80}")
    private val assetPattern = Regex("[A-Za-z0-9_-]{1,80}")
    private val iconEntryPattern = Regex("icons/([A-Za-z0-9_-]{1,80})\\.(webp|png)")

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Versi aplikasi minimum supaya [theme] tampil penuh, dihitung dari
     * fitur yang benar-benar dipakai tema — bukan versi aplikasi saat
     * export. Tema polos yang diexport dari aplikasi baru tetap bisa
     * dipasang penuh di aplikasi lama yang sudah punya import/export.
     *
     * Peta fitur -> versi:
     * - 1.0.52: dasar import/export, warna, gradasi, ikon tombol, awan spasi.
     * - 1.0.53: bentuk clipped, tombol aksen, warna enter khusus, garis
     *   hazard atas, saran tengah aksen.
     * - 1.0.54: efek generik (garis tepi, glow, bentuk pill/sharp, warna
     *   per tombol, gambar latar, gaya teks).
     * - 1.0.57: stiker spasi, label fungsi (shift/backspace/sym/emoji/
     *   enter) di peta per tombol, strip dekoratif bilah saran.
     */
    fun requiredMinAppVersion(theme: SboardTheme): String {
        var required = "1.0.52"
        fun bump(version: String) {
            if (compareVersions(version, required) > 0) required = version
        }
        if (theme.keyShape == "clipped" || theme.keyClipSizeDp != 0 ||
            theme.accentKeyLabels.isNotEmpty() || theme.accentKeyTextColor != 0L ||
            theme.actionKeyColor != 0L || theme.topStripeStyle.isNotEmpty() ||
            theme.topStripeColor != 0L || theme.topStripeAltColor != 0L ||
            theme.topStripeHeightDp != 0 || theme.highlightMiddleSuggestion
        ) {
            bump("1.0.53")
        }
        if (theme.keyShape == "pill" || theme.keyShape == "sharp" ||
            theme.keyBorderColor != 0L || theme.keyBorderWidthDp != 0 ||
            theme.keyBorderGradientColors.isNotEmpty() ||
            theme.keyGlowColor != 0L || theme.keyGlowStrengthDp != 0 ||
            theme.keyColorMap.isNotEmpty() || theme.keyTextColorMap.isNotEmpty() ||
            theme.keyGradientMap.isNotEmpty() || theme.enterGradientColors.isNotEmpty() ||
            theme.backgroundImageAsset.isNotEmpty() || theme.keyTextStyle.isNotEmpty()
        ) {
            bump("1.0.54")
        }
        if (theme.spaceIconAsset.isNotEmpty() ||
            theme.suggestionStripIcons.isNotEmpty() ||
            ThemeKeyLabels.usesFunctionLabels(theme)
        ) {
            bump("1.0.57")
        }
        return required
    }

    /**
     * Kebutuhan versi efektif sebuah berkas: yang lebih tinggi antara
     * deklarasi berkas dan hitungan fitur yang dikenal aplikasi ini.
     * Berkas lama tanpa deklarasi tetap dinilai dari fiturnya, jadi tema
     * berefek baru tidak lagi terpasang polos diam-diam.
     */
    fun effectiveMinAppVersion(manifest: ThemePackageManifest): String {
        val computed = requiredMinAppVersion(manifest.theme)
        val declared = manifest.minAppVersion.trim()
        return if (declared.isNotEmpty() && compareVersions(declared, computed) > 0) {
            declared
        } else {
            computed
        }
    }

    /** True bila [currentVersion] lebih lama dari kebutuhan berkas. */
    fun needsNewerApp(manifest: ThemePackageManifest, currentVersion: String): Boolean =
        compareVersions(currentVersion, effectiveMinAppVersion(manifest)) < 0

    /** Bandingkan semver "x.y.z" secara numerik; bagian tak valid = 0. */
    fun compareVersions(a: String, b: String): Int {
        fun parts(version: String): List<Int> =
            version.trim().removePrefix("v").split(".")
                .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val left = parts(a)
        val right = parts(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val diff = (left.getOrElse(i) { 0 }).compareTo(right.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    fun encode(
        theme: SboardTheme,
        author: String = "",
        icons: Map<String, ThemeIconData>
    ): ByteArray {
        val manifest = ThemePackageManifest(
            formatVersion = CURRENT_FORMAT_VERSION,
            theme = theme,
            author = author.trim(),
            minAppVersion = requiredMinAppVersion(theme)
        )
        validateManifest(manifest)
        validateIcons(theme, icons)

        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.setLevel(9)
            writeEntry(zip, "theme.json", json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
            icons.keys.sorted().forEach { assetName ->
                val icon = icons.getValue(assetName)
                writeEntry(zip, "icons/$assetName.${icon.extension}", icon.bytes)
            }
        }
        val bytes = output.toByteArray()
        if (bytes.size > MAX_PACKAGE_BYTES) {
            throw ThemePackageException("Berkas tema terlalu besar (maksimal 5 MB).")
        }
        return bytes
    }

    fun decode(bytes: ByteArray): DecodedThemePackage {
        if (bytes.isEmpty()) {
            throw ThemePackageException("Berkas tema kosong.")
        }
        if (bytes.size > MAX_PACKAGE_BYTES) {
            throw ThemePackageException("Berkas tema terlalu besar (maksimal 5 MB).")
        }

        var manifestBytes: ByteArray? = null
        val icons = linkedMapOf<String, ThemeIconData>()
        val seenEntries = mutableSetOf<String>()
        var entryCount = 0
        var totalUncompressed = 0L

        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        throw ThemePackageException("Berkas tema berisi terlalu banyak berkas.")
                    }
                    val name = entry.name
                    if (!seenEntries.add(name)) {
                        throw ThemePackageException("Berkas tema berisi entri ganda: $name")
                    }
                    when {
                        name == "theme.json" && !entry.isDirectory -> {
                            val data = readEntry(zip, MAX_JSON_BYTES, "Data tema terlalu besar.")
                            totalUncompressed += data.size
                            manifestBytes = data
                        }
                        name == "icons/" && entry.isDirectory -> {
                            // Folder ikon; tidak ada isi yang perlu dibaca.
                        }
                        else -> {
                            val match = iconEntryPattern.matchEntire(name)
                                ?: throw ThemePackageException(
                                    "Isi berkas tema tidak dikenal: $name"
                                )
                            if (entry.isDirectory) {
                                throw ThemePackageException("Isi berkas tema tidak dikenal: $name")
                            }
                            val assetName = match.groupValues[1]
                            val extension = match.groupValues[2]
                            if (icons.containsKey(assetName)) {
                                throw ThemePackageException("Ikon tema ganda: $assetName")
                            }
                            if (icons.size >= MAX_ICON_COUNT) {
                                throw ThemePackageException("Ikon tema terlalu banyak (maksimal 64).")
                            }
                            val data = readEntry(zip, MAX_ICON_BYTES, "Ikon tema terlalu besar: $assetName")
                            totalUncompressed += data.size
                            if (totalUncompressed > MAX_PACKAGE_BYTES) {
                                throw ThemePackageException("Isi berkas tema terlalu besar setelah dibuka.")
                            }
                            icons[assetName] = ThemeIconData(extension, data)
                        }
                    }
                    zip.closeEntry()
                }
            }
        } catch (e: ThemePackageException) {
            throw e
        } catch (e: Exception) {
            throw ThemePackageException("Berkas tema tidak bisa dibuka. Pastikan berkasnya .sboardtheme yang utuh.")
        }

        val themeJson = manifestBytes
            ?: throw ThemePackageException("Berkas tema tidak berisi theme.json.")
        val manifest = parseManifest(themeJson)
        validateManifest(manifest)
        validateIcons(manifest.theme, icons)
        return DecodedThemePackage(manifest = manifest, icons = icons)
    }

    /** Baca berkas pilihan user dengan batas keras, tanpa memuat file raksasa ke memori. */
    fun readPackageBytes(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_PACKAGE_BYTES) {
                throw ThemePackageException("Berkas tema terlalu besar (maksimal 5 MB).")
            }
            output.write(buffer, 0, read)
        }
        if (total == 0) throw ThemePackageException("Berkas tema kosong.")
        return output.toByteArray()
    }

    fun suggestedFileName(theme: SboardTheme): String {
        val base = theme.name
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .take(60)
            .trim('-')
            .ifEmpty { theme.id }
        return "$base.$FILE_EXTENSION"
    }

    /** Dipakai lapisan Android setelah membaca dimensi ikon tanpa decode penuh. */
    fun validateIconDimensions(assetName: String, width: Int, height: Int) {
        if (width <= 0 || height <= 0) {
            throw ThemePackageException("Ikon tema tidak bisa dibaca: $assetName")
        }
        if (width > MAX_ICON_DIMENSION || height > MAX_ICON_DIMENSION ||
            width.toLong() * height.toLong() > MAX_ICON_PIXELS
        ) {
            throw ThemePackageException(
                "Ikon tema terlalu besar dimensinya: $assetName (maksimal 512x512)."
            )
        }
    }

    /** Dimensi gambar latar: lebih longgar dari ikon, tetap dibatasi keras. */
    fun validateBackgroundDimensions(assetName: String, width: Int, height: Int) {
        if (width <= 0 || height <= 0) {
            throw ThemePackageException("Gambar latar tema tidak bisa dibaca: $assetName")
        }
        if (width > MAX_BACKGROUND_DIMENSION || height > MAX_BACKGROUND_DIMENSION ||
            width.toLong() * height.toLong() > MAX_BACKGROUND_PIXELS
        ) {
            throw ThemePackageException(
                "Gambar latar tema terlalu besar dimensinya: $assetName (maksimal 2048x2048)."
            )
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        val entry = ZipEntry(name).apply { time = ZIP_ENTRY_TIME_MS }
        zip.putNextEntry(entry)
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun readEntry(input: InputStream, maxBytes: Int, tooLargeMessage: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw ThemePackageException(tooLargeMessage)
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun parseManifest(bytes: ByteArray): ThemePackageManifest {
        val text = try {
            bytes.toString(Charsets.UTF_8)
        } catch (e: Exception) {
            throw ThemePackageException("Data tema rusak dan tidak bisa dibaca.")
        }
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
                ?: throw ThemePackageException("Data tema rusak: format JSON tidak dikenal.")
        } catch (e: ThemePackageException) {
            throw e
        } catch (e: Exception) {
            throw ThemePackageException("Data tema rusak: JSON tidak valid.")
        }

        val formatVersion = (root["formatVersion"] as? JsonPrimitive)?.intOrNull
            ?: throw ThemePackageException("Data tema rusak: versi format tidak ada.")
        if (formatVersion != CURRENT_FORMAT_VERSION) {
            throw ThemePackageException(
                "Versi format tema tidak dikenal (versi $formatVersion). Perbarui Sboard lalu coba lagi."
            )
        }
        val themeObject = root["theme"] as? JsonObject
            ?: throw ThemePackageException("Data tema rusak: data tema tidak ada.")
        val themeId = (themeObject["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val themeName = (themeObject["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (themeId.isNullOrBlank() || themeName.isNullOrBlank()) {
            throw ThemePackageException("Data tema rusak: id atau nama tema tidak ada.")
        }

        return try {
            json.decodeFromString<ThemePackageManifest>(text)
        } catch (e: Exception) {
            throw ThemePackageException("Data tema rusak dan tidak bisa dibaca.")
        }
    }

    private fun validateManifest(manifest: ThemePackageManifest) {
        if (manifest.formatVersion != CURRENT_FORMAT_VERSION) {
            throw ThemePackageException(
                "Versi format tema tidak dikenal (versi ${manifest.formatVersion}). Perbarui Sboard lalu coba lagi."
            )
        }
        if (manifest.author.length > 80 || manifest.author.any { it.isISOControl() }) {
            throw ThemePackageException("Data tema rusak: nama penulis tidak valid.")
        }
        val declared = manifest.minAppVersion.trim()
        if (declared.isNotEmpty() &&
            !Regex("\\d{1,4}\\.\\d{1,4}\\.\\d{1,4}").matches(declared)
        ) {
            throw ThemePackageException("Data tema rusak: versi aplikasi minimum tidak valid.")
        }
        validateTheme(manifest.theme)
    }

    private fun validateTheme(theme: SboardTheme) {
        if (!idPattern.matches(theme.id)) {
            throw ThemePackageException("Data tema rusak: id tema tidak valid.")
        }
        if (theme.name.isBlank() || theme.name.length > 80 ||
            theme.name.any { it.isISOControl() }
        ) {
            throw ThemePackageException("Data tema rusak: nama tema tidak valid.")
        }
        if (theme.keyCornerRadiusDp !in 0..32 || theme.keyElevationDp !in 0..16) {
            throw ThemePackageException("Data tema rusak: ukuran tombol di luar batas.")
        }
        val colors = listOf(
            theme.backgroundColor,
            theme.surfaceColor,
            theme.keyBackgroundColor,
            theme.keyActionColor,
            theme.keyTextColor,
            theme.keySecondaryTextColor,
            theme.accentColor,
            theme.keyGradientTopColor,
            theme.keyGradientBottomColor,
            theme.actionGradientTopColor,
            theme.actionGradientBottomColor,
            theme.backgroundGradientTopColor,
            theme.backgroundGradientBottomColor,
            theme.spaceGradientTopColor,
            theme.spaceGradientBottomColor,
            theme.accentKeyTextColor,
            theme.actionKeyColor,
            theme.topStripeColor,
            theme.topStripeAltColor,
            theme.keyBorderColor,
            theme.keyGlowColor
        ) + theme.keyBorderGradientColors + theme.enterGradientColors +
            theme.keyColorMap.values + theme.keyTextColorMap.values +
            theme.keyGradientMap.values.flatten()
        if (colors.any { it !in 0..0xFFFF_FFFFL }) {
            throw ThemePackageException("Data tema rusak: nilai warna tidak valid.")
        }
        if (theme.keyShape !in setOf("rounded", "clipped", "pill", "sharp") ||
            theme.keyClipSizeDp !in 0..16
        ) {
            throw ThemePackageException("Data tema rusak: bentuk tombol tidak dikenal.")
        }
        if (theme.keyBorderWidthDp !in 0..4 || theme.keyGlowStrengthDp !in 0..16) {
            throw ThemePackageException("Data tema rusak: efek tombol di luar batas.")
        }
        fun validGradient(colors: List<Long>): Boolean =
            colors.isEmpty() || colors.size in 2..8
        if (!validGradient(theme.keyBorderGradientColors) ||
            !validGradient(theme.enterGradientColors) ||
            theme.keyGradientMap.values.any { !validGradient(it) || it.isEmpty() }
        ) {
            throw ThemePackageException("Data tema rusak: gradasi tema tidak valid.")
        }
        if (theme.keyTextStyle !in setOf("", "bold", "italic", "bold_italic")) {
            throw ThemePackageException("Data tema rusak: gaya teks tombol tidak dikenal.")
        }
        if (theme.backgroundImageAsset.isNotEmpty() &&
            !assetPattern.matches(theme.backgroundImageAsset)
        ) {
            throw ThemePackageException("Data tema rusak: nama gambar latar tidak valid.")
        }
        if (theme.spaceIconAsset.isNotEmpty() &&
            !assetPattern.matches(theme.spaceIconAsset)
        ) {
            throw ThemePackageException("Data tema rusak: nama stiker spasi tidak valid.")
        }
        if (theme.suggestionStripIcons.size > MAX_SUGGESTION_STRIP_ICONS ||
            theme.suggestionStripIcons.any { !assetPattern.matches(it) }
        ) {
            throw ThemePackageException(
                "Data tema rusak: strip saran tidak valid (maksimal 12 ikon)."
            )
        }
        listOf(theme.keyColorMap.keys, theme.keyTextColorMap.keys, theme.keyGradientMap.keys)
            .forEach { labels ->
                if (labels.size > 64 || labels.any {
                        it.isEmpty() || it.length > 32 ||
                            it.any { ch -> ch.isISOControl() || ch == '/' || ch == '\\' }
                    }
                ) {
                    throw ThemePackageException("Data tema rusak: label warna tombol tidak valid.")
                }
            }
        if (theme.topStripeStyle !in setOf("", "hazard") ||
            theme.topStripeHeightDp !in 0..16
        ) {
            throw ThemePackageException("Data tema rusak: garis atas tema tidak dikenal.")
        }
        if (theme.accentKeyLabels.size > 64 ||
            theme.accentKeyLabels.any {
                it.isEmpty() || it.length > 32 ||
                    it.any { ch -> ch.isISOControl() || ch == '/' || ch == '\\' }
            }
        ) {
            throw ThemePackageException("Data tema rusak: label tombol aksen tidak valid.")
        }
        if (theme.keyIconMap.size > MAX_KEY_ICON_ENTRIES) {
            throw ThemePackageException("Data tema rusak: pemetaan ikon terlalu banyak.")
        }
        theme.keyIconMap.forEach { (label, assetName) ->
            if (label.isEmpty() || label.length > 32 || label.any { it.isISOControl() || it == '/' || it == '\\' }) {
                throw ThemePackageException("Data tema rusak: label tombol ikon tidak valid.")
            }
            if (!assetPattern.matches(assetName)) {
                throw ThemePackageException("Data tema rusak: nama ikon tidak valid: $assetName")
            }
        }
    }

    /**
     * Semua nama aset yang dirujuk tema: ikon tombol (termasuk tombol
     * fungsi), gambar latar, stiker spasi, dan strip saran. Daftar ini
     * yang menentukan aset wajib ter-bundle saat import, aset yang ikut
     * saat export, dan aset yang di-decode untuk render.
     */
    fun referencedAssetNames(theme: SboardTheme): Set<String> {
        val names = theme.keyIconMap.values.toMutableSet()
        if (theme.backgroundImageAsset.isNotEmpty()) names += theme.backgroundImageAsset
        if (theme.spaceIconAsset.isNotEmpty()) names += theme.spaceIconAsset
        names += theme.suggestionStripIcons
        return names
    }

    private fun validateIcons(theme: SboardTheme, icons: Map<String, ThemeIconData>) {
        val referenced = referencedAssetNames(theme)
        if (referenced.size > MAX_ICON_COUNT || icons.size > MAX_ICON_COUNT) {
            throw ThemePackageException("Ikon tema terlalu banyak (maksimal 64).")
        }
        // Hybrid: rujukan ke aset bawaan APK tidak wajib ter-bundle di ZIP
        // (render dari resources). Nama asing yang hilang tetap ditolak.
        val missing = referenced - icons.keys - BUILT_IN_ASSET_NAMES
        if (missing.isNotEmpty()) {
            throw ThemePackageException("Ikon tema hilang dari berkas: ${missing.sorted().first()}")
        }
        val extra = icons.keys - referenced
        if (extra.isNotEmpty()) {
            throw ThemePackageException("Berkas tema berisi ikon yang tidak dipakai: ${extra.sorted().first()}")
        }
        var total = 0L
        icons.forEach { (assetName, icon) ->
            if (!assetPattern.matches(assetName)) {
                throw ThemePackageException("Nama ikon tidak valid: $assetName")
            }
            if (icon.extension != "webp" && icon.extension != "png") {
                throw ThemePackageException("Format ikon tidak didukung: $assetName")
            }
            if (icon.bytes.isEmpty() || icon.bytes.size > MAX_ICON_BYTES) {
                throw ThemePackageException("Ikon tema terlalu besar: $assetName")
            }
            if (!hasValidMagic(icon)) {
                throw ThemePackageException("Ikon tema rusak atau formatnya tidak cocok: $assetName")
            }
            total += icon.bytes.size
        }
        if (total > MAX_TOTAL_ICON_BYTES) {
            throw ThemePackageException("Total ikon tema terlalu besar (maksimal 4 MB).")
        }
    }

    private fun hasValidMagic(icon: ThemeIconData): Boolean {
        val bytes = icon.bytes
        return when (icon.extension) {
            "png" -> bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() &&
                bytes[3] == 0x47.toByte() &&
                bytes[4] == 0x0D.toByte() &&
                bytes[5] == 0x0A.toByte() &&
                bytes[6] == 0x1A.toByte() &&
                bytes[7] == 0x0A.toByte()
            "webp" -> bytes.size >= 12 &&
                bytes.copyOfRange(0, 4).contentEquals("RIFF".toByteArray(Charsets.US_ASCII)) &&
                bytes.copyOfRange(8, 12).contentEquals("WEBP".toByteArray(Charsets.US_ASCII))
            else -> false
        }
    }
}
