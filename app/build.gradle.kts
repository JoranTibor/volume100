// SPDX-License-Identifier: GPL-3.0-or-later
// AGP 9 compiles Kotlin itself ("built-in Kotlin"), so org.jetbrains.kotlin.android is not applied.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.volume100"
    // Compose BOM 2026.12 needs Android API 37.1 or later to compile against; targetSdk stays 36.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.volume100" // working name, change before the first release
        minSdk = 28   // DynamicsProcessing and AudioManager.getStreamVolumeDb need API 28
        targetSdk = 36
        // Every GitHub Actions build gets its own number, so you can see which build is on the phone.
        // versionCode must only go up, across both workflows (Android CI and Test release, which
        // count separately), so it is the number of minutes since 1 Jan 2026 (fits until ~6000 AD).
        val run = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull()
        val isTestRelease = providers.environmentVariable("GITHUB_WORKFLOW").orNull == "Test release"
        versionCode = if (run == null) 1 else
            ((System.currentTimeMillis() / 60_000L) - 29_453_760L).toInt() // 29_453_760 = 2026-01-01 00:00 UTC in minutes
        versionName = "0.3.0 (${if (isTestRelease) "test" else "build"} ${run ?: 0})"
    }

    // Test builds (debug) are signed with the Volume100 test key so a new test build installs over
    // the old one. The key is NOT in the repo: GitHub Actions decodes it from repository secrets
    // (TEST_KEYSTORE_BASE64 / TEST_KEYSTORE_PASSWORD); JT keeps the original on his own PC.
    // Without it (a local build, or a pull request from someone else) Android's own debug key is used.
    signingConfigs {
        val testStore = providers.environmentVariable("TEST_KEYSTORE_PATH").orNull
        if (testStore != null) {
            create("test") {
                storeFile = file(testStore)
                storePassword = providers.environmentVariable("TEST_KEYSTORE_PASSWORD").get()
                keyAlias = "volume100-test"
                keyPassword = providers.environmentVariable("TEST_KEYSTORE_PASSWORD").get()
            }
        }
        // Play Store upload key. Never in the repo: GitHub Actions decodes it from repository
        // secrets (see .github/workflows/release.yml). Absent locally, so release builds stay unsigned.
        val uploadStore = providers.environmentVariable("UPLOAD_KEYSTORE_PATH").orNull
        if (uploadStore != null) {
            create("upload") {
                storeFile = file(uploadStore)
                storePassword = providers.environmentVariable("UPLOAD_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("UPLOAD_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("UPLOAD_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("test")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfigs.findByName("upload")?.let { signingConfig = it }
        }
    }

    // Two versions of the app that differ only in the optional donation card:
    //  - github: GitHub releases / F-Droid / test builds. Shows the Ko-fi card (src/github).
    //  - play:   Google Play. No donation link at all (src/play), because Play only allows
    //            donations through its own billing or to registered charities.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            isDefault = true
        }
        create("play") {
            dimension = "store"
        }
    }

    buildFeatures { compose = true }

    // F-Droid / reproducible builds: no Google-encrypted dependency metadata in the APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}
