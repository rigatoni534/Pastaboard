plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/** The modules compiled into the app (folders in modules/). Keep in step with BuiltInModules.kt. */
val builtInModules = listOf(
    "calculator", "case-converter", "date-time", "fancy-text", "kaomoji",
    "share-pastaboard", "styler", "styler-advanced", "text-expander", "word-counter",
)

/** Copies each built-in module's module.json into the app's assets as modules/<id>.json. */
abstract class CopyModuleListings : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val listings: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val dir = outputDir.get().asFile
        dir.deleteRecursively()
        listings.forEach { it.copyTo(File(dir, "modules/${it.parentFile.name}.json")) }
    }
}

val copyModuleListings = tasks.register<CopyModuleListings>("copyModuleListings") {
    listings.from(builtInModules.map { rootProject.file("modules/$it/module.json") })
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyModuleListings, CopyModuleListings::outputDir)
    }
}

android {
    namespace = "com.rigatoni534.pastaboard"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // The Google Play app: its own app next to the ones from GitHub. This can never change once
        // it's on Play.
        applicationId = "com.rigatoni534.keyboard"
        minSdk = 26
        targetSdk = 37
        // Play counts these on its own: raise it for every upload, test builds included.
        versionCode = 1
        versionName = "2.0.0"
        buildConfigField("String", "CHANNEL", "\"play\"")
        // The stable version this branch is built on. Modules see it as Pastaboard's version.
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
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":module-api"))
    builtInModules.forEach { implementation(project(":modules:$it")) }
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
