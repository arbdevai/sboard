plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.sahalos.sboard"
    // v1.0.40: Compose 1.13 (BOM 2026.11.01) mensyaratkan compileSdk 37.1
    // (minCompileSdk=37 + minCompileMinorSdk=1 di AAR ui-android 1.13.0).
    // targetSdk TETAP 36 — tidak ada keharusan menaikkan target, dan ini
    // menghindari behavior change Android 17 di rilis ini.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.sahalos.sboard"
        // v1.0.42: minSdk 30 → 29 (Android 10, buat HP teman user).
        // Lantai dependensi = API 24 (Compose 1.13, Material3 1.5,
        // firebase-auth 25, firebase-database 23 semua minSdk 24), jadi
        // tidak butuh downgrade library. Satu-satunya API 26+ di kode,
        // VibrationEffect.createOneShot (SboardIME.kt:1572), aman di 29;
        // lint NewApi di CI adalah penentu akhir.
        minSdk = 29
        targetSdk = 36
        versionCode = 10043
        versionName = "1.0.43"

        ndk {
            // v1.0.44: armeabi-v7a WAJIB — APK tanpa lib/armeabi-v7a/
            // ditolak installer di HP 32-bit (INSTALL_FAILED_NO_MATCHING_ABIS).
            // Kasus nyata: Samsung Galaxy J1 Ace SM-J111F (Android 5.1.1)
            // tidak bisa instal legacy v1.0.43 yang hanya arm64-v8a + x86_64.
            abiFilters.addAll(listOf("arm64-v8a", "armeabi-v7a", "x86_64"))
        }
    }

    // v1.0.43 Bag.2: product flavors — modern (saat ini, minSdk 29) +
    // legacy (Android 5, minSdk 21). applicationId + sertifikat rilis
    // SAMA di kedua flavor. versionCode legacy = modern + 50000.
    // BuildConfig.FLAVOR ("modern"/"legacy") dipakai kode untuk perilaku
    // yang beda per flavor (mis. App Check di legacy dilewati, Bag.3).
    flavorDimensions.add("api")
    productFlavors {
        create("modern") {
            dimension = "api"
            // minSdk 29 + versionCode 10043 dari defaultConfig.
        }
        create("legacy") {
            dimension = "api"
            minSdk = 21
            versionCode = 60043
        }
    }

    // v1.0.35: lint jalan di CI sebagai laporan, bukan gerbang rilis —
    // abortOnError=false supaya temuan lint lama tidak memblokir rilis.
    lint {
        abortOnError = false
    }

    // v1.0.43 Bag.2 fix: blok sourceSets lama dihapus — `jniLibs.srcDirs`
    // deprecated di AGP 9, dan `src/main/jniLibs` sudah lokasi default
    // jniLibs, jadi tidak ada perubahan perilaku.

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("RELEASE_KEYSTORE") ?: "release.keystore"
            val keystoreFile = file(keystorePath)
            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "dummyPass"
                keyAlias = System.getenv("KEY_ALIAS") ?: "releaseKey"
                keyPassword = System.getenv("KEY_PASSWORD") ?: "dummyPass"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseKeystore = System.getenv("RELEASE_KEYSTORE") ?: "release.keystore"
            if (file(releaseKeystore).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Kotlin 2.4.0: jvmTarget pindah ke ekstensi `kotlin` top-level (bukan di
// dalam blok `android` — `android.compilerOptions` tidak dikenali AGP 8.13).
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // v1.0.43 Bag.2: versi berbeda per flavor — activity-compose dan
    // lifecycle-runtime-compose punya versi tertulis di katalog.
    "modernImplementation"(libs.androidx.activity.compose)
    "legacyImplementation"(libs.androidx.activity.compose.legacy)
    // BOM Compose per flavor: modern 2026.11.01 (UI 1.13.0), legacy
    // 2025.05.00 (UI 1.8.1). Library Compose tanpa versi di bawah ini
    // di-resolve dari BOM masing-masing varian.
    "modernImplementation"(platform(libs.androidx.compose.bom))
    "legacyImplementation"(platform(libs.androidx.compose.bom.legacy))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    "modernImplementation"(libs.androidx.lifecycle.runtime.compose)
    "legacyImplementation"(libs.androidx.lifecycle.runtime.compose.legacy)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.emoji2)

    // v1.0.38: sinkronisasi clipboard multi-perangkat (Firebase Spark).
    // google-services.json di-inject CI dari secret GOOGLE_SERVICES_JSON,
    // tidak pernah di-commit (lihat .gitignore).
    // BOM Firebase per flavor: modern 35.2.0 (auth 25.0.0), legacy 32.8.0
    // (auth 22.3.1). Library Firebase tanpa versi di-resolve dari BOM
    // masing-masing varian.
    "modernImplementation"(platform(libs.firebase.bom))
    "legacyImplementation"(platform(libs.firebase.bom.legacy))
    implementation(libs.firebase.database)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.appcheck.playintegrity)
    implementation(libs.play.services.auth)

    // ui-tooling TANPA versi (ikut BOM) — sebagai debugImplementation
    // biasa, bukan per flavor: konfigurasi modernDebugImplementation /
    // legacyDebugImplementation BELUM ADA saat blok dependencies
    // dievaluasi (AGP 9 membuatnya belakangan, saat varian dibuat),
    // jadi add() ke sana gagal "Configuration ... not found" (CI
    // 46831102395). debugImplementation diwarisi kedua varian, dan
    // versinya tetap ikut BOM masing-masing flavor — platform()
    // di modernImplementation/legacyImplementation men-constrain
    // graph varian itu saja (mekanisme yang sama seperti
    // implementation(ui) di atas).
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
