package com.arslandaim.omegaplayer

import com.arslandaim.omegaplayer.util.FormatUtils
import com.arslandaim.omegaplayer.util.MediaFileOps
import com.arslandaim.omegaplayer.util.SecurityUtils
import com.arslandaim.omegaplayer.util.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class SecurityAndFormatUtilsTest {

    @Test
    fun pbkdf2HashAndVerify_succeedsForCorrectSecretAndRejectsWrongSecret() {
        val hash1 = SecurityUtils.hashSecret("4829")
        val hash2 = SecurityUtils.hashSecret("4829")

        assertTrue(hash1.startsWith("pbkdf2_v1:"))
        // Salted hashes for identical secrets must differ
        assertFalse(hash1 == hash2)
        assertTrue(SecurityUtils.verifySecret("4829", hash1))
        assertTrue(SecurityUtils.verifySecret("4829", hash2))
        assertFalse(SecurityUtils.verifySecret("0000", hash1))
        assertFalse(SecurityUtils.needsRehash(hash1))
    }

    @Test
    fun legacySha256Hash_verifiesAndFlagsForTransparentRehash() {
        val digest = MessageDigest.getInstance("SHA-256").digest("1234".toByteArray())
        val legacyHex = digest.joinToString("") { "%02x".format(it) }

        assertTrue(SecurityUtils.verifySecret("1234", legacyHex))
        assertFalse(SecurityUtils.verifySecret("9999", legacyHex))
        assertTrue(SecurityUtils.needsRehash(legacyHex))
    }

    @Test
    fun securityAnswerNormalization_isCaseAndWhitespaceInsensitive() {
        val normalized = SecurityUtils.normalizeSecurityAnswer("  Fluffy Dog  ")
        assertEquals("fluffy dog", normalized)
    }

    @Test
    fun formatDuration_handlesMinutesAndHoursCorrectly() {
        assertEquals("0:00", FormatUtils.formatDuration(0L))
        assertEquals("0:00", FormatUtils.formatDuration(-5000L))
        assertEquals("0:45", FormatUtils.formatDuration(45_000L))
        assertEquals("5:03", FormatUtils.formatDuration(303_000L))
        assertEquals("1:05:09", FormatUtils.formatDuration(3_909_000L))
    }

    @Test
    fun formatRemainingTime_formatsReadableLeftTime() {
        assertEquals("<1m left", FormatUtils.formatRemainingTime(55_000L, 60_000L))
        assertEquals("15m left", FormatUtils.formatRemainingTime(0L, 15 * 60_000L))
        assertEquals("1h 30m left", FormatUtils.formatRemainingTime(0L, 90 * 60_000L))
    }

    @Test
    fun formatResolutionBadge_mapsCommonCinemaResolutions() {
        assertEquals("4K", FormatUtils.formatResolutionBadge(3840, 2160))
        assertEquals("2K", FormatUtils.formatResolutionBadge(2560, 1440))
        assertEquals("1080p", FormatUtils.formatResolutionBadge(1920, 1080))
        assertEquals("720p", FormatUtils.formatResolutionBadge(1280, 720))
        assertEquals("480p", FormatUtils.formatResolutionBadge(854, 480))
        assertNull(FormatUtils.formatResolutionBadge(0, 0))
    }

    @Test
    fun formatFileSize_formatsBytesToGigabytes() {
        assertEquals("0 B", FormatUtils.formatFileSize(0L))
        assertEquals("512 B", FormatUtils.formatFileSize(512L))
        assertEquals("1.0 KB", FormatUtils.formatFileSize(1024L))
        assertEquals("1.5 MB", FormatUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun sanitizeFolderName_stripsIllegalCharactersAndEdges() {
        assertEquals("My_Vacation_Clips", MediaFileOps.sanitizeFolderName("  My/Vacation:Clips  "))
        assertEquals("Archive", MediaFileOps.sanitizeFolderName("..Archive.."))
        assertEquals("", MediaFileOps.sanitizeFolderName("   ...   "))
    }

    @Test
    fun updateVersionComparison_handlesSemverAndPrefixesCorrectly() {
        assertTrue(UpdateChecker.isNewerVersion("v2.1.0", "2.0.0"))
        assertTrue(UpdateChecker.isNewerVersion("2.0.1", "2.0.0"))
        assertTrue(UpdateChecker.isNewerVersion("V3.0", "2.9.9"))
        assertFalse(UpdateChecker.isNewerVersion("v2.0.0", "2.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("2.0", "2.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.9.9", "2.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("invalid-tag", "2.0.0"))
    }
}
