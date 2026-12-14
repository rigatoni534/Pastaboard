package com.rigatoni534.pastaboard.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * The order of the two update sources: the website's version file first, GitHub Releases only
 * when the file is missing, unreadable, or older than the version the phone runs.
 */
class UpdaterFallbackTest {
    private fun release(version: String, fromSite: Boolean) = Release(
        version = version,
        name = "Pastaboard $version",
        notes = "",
        apkUrl = "https://example.test/$version.apk",
        pageUrl = "https://example.test/",
        sha256 = if (fromSite) "a".repeat(64) else null,
        size = if (fromSite) 1L else null,
    )

    private fun choose(installed: String, site: Release?, releases: Release?) =
        Updater.chooseNewest(installed, site) { releases }

    @Test
    fun usesTheWebsiteWhenItIsNewer() {
        val site = release("2.0.0", fromSite = true)
        val releases = release("1.0.1", fromSite = false)
        assertSame(site, choose("1.0.1", site, releases))
    }

    @Test
    fun fallsBackToReleasesWhenTheWebsiteIsOlder() {
        // The local test the task asks for: an old manifest must not hide the newer release.
        val site = release("1.0.1", fromSite = true)
        val releases = release("2.0.0", fromSite = false)
        assertSame(releases, choose("1.0.1", site, releases))
    }

    @Test
    fun fallsBackToReleasesWhenTheWebsiteMatchesTheInstalledVersion() {
        val site = release("2.0.0", fromSite = true)
        val releases = release("2.1.0", fromSite = false)
        assertSame(releases, choose("2.0.0", site, releases))
    }

    @Test
    fun fallsBackToReleasesWhenTheWebsiteIsMissing() {
        val releases = release("2.0.0", fromSite = false)
        assertSame(releases, choose("1.0.1", null, releases))
    }

    @Test
    fun returnsNullWhenNeitherSourceHasAnything() {
        assertNull(choose("2.0.0", null, null))
    }

    @Test
    fun aWebsiteBuildThatIsNotNewerIsNotOffered() {
        val site = release("2.0.0", fromSite = true)
        assertNull(choose("2.0.0", site, null))
    }

    @Test
    fun theWebsiteReleaseKeepsItsChecksum() {
        val site = release("2.0.0", fromSite = true)
        assertEquals("a".repeat(64), choose("1.0.0", site, null)?.sha256)
        assertEquals(1L, choose("1.0.0", site, null)?.size)
    }
}
