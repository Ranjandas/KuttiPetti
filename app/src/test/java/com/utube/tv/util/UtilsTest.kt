package com.utube.tv.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilsTest {
    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("0:45", TimeUtils.formatDuration(45))
        assertEquals("6:05", TimeUtils.formatDuration(365))
        assertEquals("1:02:03", TimeUtils.formatDuration(3723))
        assertEquals("0:00", TimeUtils.formatDuration(-5))
    }

    @Test
    fun formatMinutes_formatsReadableLabels() {
        assertEquals("0m", TimeUtils.formatMinutes(0))
        assertEquals("32m", TimeUtils.formatMinutes(32))
        assertEquals("1h", TimeUtils.formatMinutes(60))
        assertEquals("1h 25m", TimeUtils.formatMinutes(85))
    }

    @Test
    fun formatBytes_formatsMbAndGb() {
        assertEquals("50 MB", TimeUtils.formatBytes(50L * 1024L * 1024L))
        assertEquals("1.5 GB", TimeUtils.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun isNewerVersion_comparesSemverProperly() {
        assertTrue(VersionUtils.isNewerVersion("1.0.0", "v1.0.1"))
        assertTrue(VersionUtils.isNewerVersion("1.0.0", "v1.2.0"))
        assertTrue(VersionUtils.isNewerVersion("1.9.9", "2.0.0"))
        assertFalse(VersionUtils.isNewerVersion("1.0.0", "v1.0.0"))
        assertFalse(VersionUtils.isNewerVersion("1.2.0", "v1.1.9"))
        assertFalse(VersionUtils.isNewerVersion("2.0.0", "v1.9.9"))
    }
}
