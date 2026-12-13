package com.eldadkd.mediacenter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionCodeMatchesReleaseWorkflow() {
        assertEquals(100L, AppUpdater.versionCodeFromTag("v0.1.0"))
        assertEquals(10203L, AppUpdater.versionCodeFromTag("v1.2.3"))
        assertEquals(200L, AppUpdater.versionCodeFromTag("0.2.0"))
    }

    @Test
    fun badTagsGiveNull() {
        assertNull(AppUpdater.versionCodeFromTag("v1.2"))
        assertNull(AppUpdater.versionCodeFromTag("v1.2.3-beta"))
        assertNull(AppUpdater.versionCodeFromTag("latest"))
    }
}
