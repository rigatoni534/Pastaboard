package com.rigatoni534.pastaboard.update

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The files the app downloads, as they are checked in. tools/update_manifest.py writes them, so
 * this also catches a change to that script that would break the app.
 *
 * Unit tests run with the app module as the working directory, so the site files are one level up.
 */
class SiteManifestFilesTest {
    private val site = File("../stuff/apks")

    @Test
    fun stableFileIsUsable() {
        val file = File(site, "stable.json")
        assertTrue(file.exists(), "Missing ${file.absolutePath}")
        val url = "https://rigatoni534.github.io/Pastaboard/stuff/apks/stable.json"
        val manifest = UpdateManifests.parse(url, file.readText(), UpdateManifests::isStableVersion)
        assertTrue(UpdateManifests.isStableVersion(manifest.version))
        assertEquals(64, manifest.sha256?.length)
        assertTrue((manifest.size ?: 0) > 1_000_000)
        assertTrue(manifest.apkUrl?.startsWith("https://github.com/rigatoni534/Pastaboard/releases/download/") == true)
        assertTrue((manifest.versionCode ?: 0) > 0)
    }

    @Test
    fun experimentalFileIsUsable() {
        val file = File(site, "experimental.json")
        assertTrue(file.exists(), "Missing ${file.absolutePath}")
        val url = "https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.json"
        val manifest = UpdateManifests.parse(url, file.readText(), UpdateManifests::isExperimentalVersion)
        assertTrue(manifest.version.startsWith("v"))
        assertEquals(64, manifest.sha256?.length)
        assertTrue((manifest.size ?: 0) > 1_000_000)
        assertTrue(manifest.apkUrl?.endsWith(".apk") == true)
    }
}
