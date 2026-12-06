package com.sarim.khata.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {

    @Test
    fun `a higher version is newer`() {
        assertTrue(compareVersions("0.2.0", "0.1.0") > 0)
        assertTrue(compareVersions("1.0.0", "0.9.9") > 0)
        assertTrue(compareVersions("0.1.1", "0.1.0") > 0)
        assertTrue(compareVersions("2.0", "1.99.99") > 0)
    }

    @Test
    fun `a lower version is older`() {
        assertTrue(compareVersions("0.1.0", "0.2.0") < 0)
        assertTrue(compareVersions("1.0.0", "1.0.1") < 0)
    }

    @Test
    fun `equal versions compare equal`() {
        assertEquals(0, compareVersions("1.0.0", "1.0.0"))
        assertEquals(0, compareVersions("1.2", "1.2.0"))
        assertEquals(0, compareVersions("1", "1.0.0"))
    }

    @Test
    fun `a tag prefix is ignored`() {
        val release = ReleaseInfo(tagName = "v0.2.0")
        assertEquals("0.2.0", release.version)
        assertTrue(release.isNewerThan("0.1.0"))
        assertFalse(release.isNewerThan("0.3.0"))
        assertFalse(release.isNewerThan("0.2.0"))
    }

    @Test
    fun `an upper-case prefix is ignored too`() {
        assertEquals("1.2.3", ReleaseInfo(tagName = "V1.2.3").version)
    }

    @Test
    fun `non-numeric parts do not crash the comparison`() {
        assertEquals(0, compareVersions("1.0.0", "1.0.0-beta"))
        assertTrue(compareVersions("1.0.1", "1.0.0-beta") > 0)
    }

    @Test
    fun `an empty version is older than anything real`() {
        assertTrue(compareVersions("0.1.0", "") > 0)
        assertEquals(0, compareVersions("", ""))
    }

    @Test
    fun `the apk asset is found among others`() {
        val release = ReleaseInfo(
            tagName = "v0.1.0",
            assets = listOf(
                ReleaseAsset("notes.txt", "https://example.com/notes.txt"),
                ReleaseAsset("app-release.apk", "https://example.com/app.apk"),
            ),
        )
        assertEquals("app-release.apk", release.apk?.name)
    }

    @Test
    fun `a release with no apk reports none`() {
        assertEquals(null, ReleaseInfo(tagName = "v0.1.0").apk)
    }
}
