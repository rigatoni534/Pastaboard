plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rigatoni534.pastaboard"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // Pastaboard Lite: the same app for Android 6 and 7, installed next to the stable one and
        // numbered v1, v2, v3... (tags "lite-v1"), like Experimental.
        applicationId = "com.rigatoni534.pastaboard.lite"
        minSdk = 23
        targetSdk = 37
        versionCode = 2
        versionName = "v2"
        buildConfigField("String", "CHANNEL", "\"lite\"")
        // The stable version this branch is built on: modules check compatibility against it.
        buildConfigField("String", "BASE_VERSION", "\"2.0.0\"")

        // Phones only. ML Kit's translation engine is ~16 MB per CPU type, so leaving out the
        // emulator (x86) builds roughly halves the APK.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Built unsigned, then signed with the release key (and its rotation from the beta key)
            // by tools/sign_release.py. See that file for where the keys live.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time (typing stats, the week chart) only exists from Android 8; this bundles it.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Pastaboard Lite runs on Android 6 (API 23). These are the newest versions of each library that
// still do: Compose 1.13, Material 3 1.5.0-alpha26+, DataStore 1.3 and emoji2 1.7 need Android 7.
// Pinned here so nothing (the BOM or a library's own dependencies) pulls a newer one in.
val liteVersions = mapOf(
    "androidx.compose.material3" to "1.5.0-alpha25",
    "androidx.compose.animation" to "1.12.1",
    "androidx.compose.foundation" to "1.12.1",
    "androidx.compose.material" to "1.12.1",
    "androidx.compose.runtime" to "1.12.1",
    "androidx.compose.ui" to "1.12.1",
    "androidx.datastore" to "1.2.1",
    "androidx.emoji2" to "1.6.0",
)
configurations.configureEach {
    resolutionStrategy.eachDependency {
        liteVersions[requested.group]?.let { useVersion(it); because("Pastaboard Lite supports Android 6") }
    }
}

dependencies {
    implementation(project(":module-api"))
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.savedstate.ktx)
    implementation(libs.androidx.emoji2.emojipicker)
    implementation(libs.androidx.emoji2)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.material.kolor)
    implementation(libs.mlkit.translate)
    implementation(libs.androidx.compose.ui.text.google.fonts)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(kotlin("test-junit"))
    // Real org.json for unit tests (android.jar only has stubs).
    testImplementation("org.json:json:20240303")
}
