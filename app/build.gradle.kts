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
        versionCode = 10042
        versionName = "1.0.42"

        ndk {
            abiFilters.addAll(listOf("arm64-v8a", "x86_64"))
        }
    }

    // v1.0.35: lint jalan di CI sebagai laporan, bukan gerbang rilis —
    // abortOnError=false supaya temuan lint lama tidak memblokir rilis.
    lint {
        abortOnError = false
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("src/main/jniLibs")
        }
    }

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
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.emoji2)

    // v1.0.38: sinkronisasi clipboard multi-perangkat (Firebase Spark).
    // google-services.json di-inject CI dari secret GOOGLE_SERVICES_JSON,
    // tidak pernah di-commit (lihat .gitignore).
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.database)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.appcheck.playintegrity)
    implementation(libs.play.services.auth)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
