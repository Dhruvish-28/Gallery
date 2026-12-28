package com.gallery.app

import com.gallery.app.core.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun parsesVersionCodeFromReleaseTags() {
        assertEquals(42, AppUpdater.parseVersionCodeFromTag("v1.0.42"))
        assertEquals(7, AppUpdater.parseVersionCodeFromTag("1.2.7"))
        assertEquals(15, AppUpdater.parseVersionCodeFromTag("v1.0.0+15"))
        assertEquals(99, AppUpdater.parseVersionCodeFromTag("V99"))
        assertNull(AppUpdater.parseVersionCodeFromTag("invalid-tag"))
    }

    @Test
    fun comparesVersionCodesCorrectly() {
        assertTrue(AppUpdater.isNewerRelease(remoteCode = 5, currentCode = 4))
        assertFalse(AppUpdater.isNewerRelease(remoteCode = 4, currentCode = 4))
        assertFalse(AppUpdater.isNewerRelease(remoteCode = 3, currentCode = 4))
    }

    @Test
    fun parsesValidSha256ChecksumLine() {
        val valid = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855  Gallery-release.apk\n"
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            AppUpdater.parseSha256Text(valid),
        )
        assertNull(AppUpdater.parseSha256Text("short-checksum  Gallery-release.apk"))
        assertNull(AppUpdater.parseSha256Text(""))
    }
}
