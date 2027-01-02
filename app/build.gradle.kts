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
        // Experimental channel: its own app next to the stable one, numbered v1, v2, v3...
        applicationId = "com.rigatoni534.pastaboard.experimental"
        minSdk = 26
        targetSdk = 37
        versionCode = 33
        versionName = "v33"
        buildConfigField("String", "CHANNEL", "\"experimental\"")
        // The stable version this branch is built on: modules check compatibility against it.
        buildConfigField("String", "BASE_VERSION", "\"1.0.1\"")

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
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":module-api"))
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
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.work.runtime)
    implementation(libs.material.kolor)
    implementation(libs.mlkit.translate)
    implementation(libs.kyant.backdrop) {
        // Annotations only; the stdlib already brings a copy.
        exclude(group = "org.jetbrains", module = "annotations")
    }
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
