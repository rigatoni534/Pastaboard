package com.rigatoni534.pastaboard.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class UpdateManifestTest {
    private val stableUrl = "https://rigatoni534.github.io/Pastaboard/stuff/apks/stable.json"

    private fun parse(json: String, experimental: Boolean = false) =
        UpdateManifests.parse(
            stableUrl,
            json,
            if (experimental) UpdateManifests::isExperimentalVersion else UpdateManifests::isStableVersion,
        )

    @Test
    fun readsEveryFieldFromTheSiteFile() {
        val json = """
            {
              "version": "2.0.0",
              "versionCode": 16,
              "name": "Pastaboard 2.0",
              "notes": "- Liquid glass\n- New setup",
              "apk": "https://github.com/rigatoni534/Pastaboard/releases/download/v2.0.0/Pastaboard-2.0.0.apk",
              "file": "Pastaboard-2.0.0.apk",
              "size": 45579269,
              "sha256": "3CC7418903054D80BEE51625EF0D141CB35CDC895B6FED6CC960C405CBA470EF",
              "published": "2026-12-14T02:00:00Z",
              "page": "https://rigatoni534.github.io/Pastaboard/"
            }
        """.trimIndent()

        val manifest = parse(json)
        assertEquals("2.0.0", manifest.version)
        assertEquals(16, manifest.versionCode)
        assertEquals("Pastaboard 2.0", manifest.name)
        assertEquals("- Liquid glass\n- New setup", manifest.notes)
        assertEquals(
            "https://github.com/rigatoni534/Pastaboard/releases/download/v2.0.0/Pastaboard-2.0.0.apk",
            manifest.apkUrl,
        )
        assertEquals("Pastaboard-2.0.0.apk", manifest.fileName)
        assertEquals(45579269L, manifest.size)
        // Stored lowercase, so the download check is a plain string compare.
        assertEquals("3cc7418903054d80bee51625ef0d141cb35cdc895b6fed6cc960c405cba470ef", manifest.sha256)
        assertEquals("2026-12-14T02:00:00Z", manifest.published)
        assertEquals("https://rigatoni534.github.io/Pastaboard/", manifest.pageUrl)
    }

    @Test
    fun readsTheOldShapeWithOnlyVersionApkAndPage() {
        // The hand-written file from before the size and SHA-256 were added.
        val manifest = parse("""{"version": "v25", "apk": "experimental.apk", "page": "https://rigatoni534.github.io/Pastaboard/"}""", experimental = true)
        assertEquals("v25", manifest.version)
        assertNull(manifest.versionCode)
        assertNull(manifest.size)
        assertNull(manifest.sha256)
        // A relative "apk" points at a file next to the manifest.
        assertEquals("https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.apk", manifest.apkUrl)
        assertEquals("Pastaboard v25", manifest.name)
    }

    @Test
    fun keepsAnAbsoluteApkUrl() {
        val manifest = parse("""{"version": "1.0.1", "apk": "https://example.test/a.apk"}""")
        assertEquals("https://example.test/a.apk", manifest.apkUrl)
    }

    @Test
    fun missingApkIsAllowed() {
        val manifest = parse("""{"version": "1.0.1"}""")
        assertNull(manifest.apkUrl)
        assertEquals(UpdateManifests.DefaultPage, manifest.pageUrl)
    }

    @Test
    fun rejectsAFileFromTheOtherChannel() {
        // A stable file that offers "v25", and an Experimental file that offers "1.0.1".
        assertFailsWith<IllegalArgumentException> { parse("""{"version": "v25"}""") }
        assertFailsWith<IllegalArgumentException> { parse("""{"version": "1.0.1"}""", experimental = true) }
    }

    @Test
    fun rejectsAFileWithNoVersionOrBadJson() {
        assertFailsWith<IllegalArgumentException> { parse("""{"version": ""}""") }
        assertFailsWith<Exception> { parse("""{"version": """) }
    }

    @Test
    fun ignoresASha256ThatIsNotAFullDigest() {
        val manifest = parse("""{"version": "1.0.1", "sha256": "abc123"}""")
        assertNull(manifest.sha256)
    }

    @Test
    fun sha256IsLowercaseHexOfTheFile() {
        // The standard SHA-256 of "abc", the digest the download check compares against.
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Updater.sha256Hex("abc".toByteArray()),
        )
    }
}
