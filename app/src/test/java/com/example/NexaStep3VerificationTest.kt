package com.example

import com.example.audio.AudioFileValidator
import com.example.data.NexaAntiFraudService
import com.example.data.NexaRoleGuard
import com.example.model.AudioFormat
import com.example.model.CreatorProfile
import com.example.model.MediaType
import com.example.model.MusicTrack
import com.example.model.NexaNotification
import com.example.model.NotificationType
import com.example.model.TrackComment
import com.example.model.UserRole
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexaStep3VerificationTest {

    @Test
    fun test1_registrationRoleSanitizationAndFirestoreAdminRoleParsing() {
        // Zero client trust: self-registration allows LISTENER and CREATOR, never ADMIN
        assertEquals(UserRole.LISTENER, NexaRoleGuard.sanitizeRegistrationRole(UserRole.LISTENER))
        assertEquals(UserRole.CREATOR, NexaRoleGuard.sanitizeRegistrationRole(UserRole.CREATOR))
        assertEquals(UserRole.LISTENER, NexaRoleGuard.sanitizeRegistrationRole(UserRole.ADMIN))

        // Firestore role field supports both 'admin' (lowercase console entry) and 'ADMIN'
        assertEquals(UserRole.ADMIN, UserRole.fromWire("admin"))
        assertEquals(UserRole.ADMIN, UserRole.fromWire("ADMIN"))
        assertEquals(UserRole.CREATOR, UserRole.fromWire("creator"))
        assertEquals(UserRole.LISTENER, UserRole.fromWire("listener"))
    }

    @Test
    fun test2_listenerBlockedFromUploadingAndStudio_creatorAllowed_threeStrikeBlocked() {
        // Listener blocked from Studio & Uploading
        assertFalse(NexaRoleGuard.canAccessStudio(UserRole.LISTENER))
        assertFalse(NexaRoleGuard.canUploadTrack(UserRole.LISTENER, strikesCount = 0L, restricted = false))

        // Creator in good standing allowed
        assertTrue(NexaRoleGuard.canAccessStudio(UserRole.CREATOR))
        assertTrue(NexaRoleGuard.canUploadTrack(UserRole.CREATOR, strikesCount = 0L, restricted = false))
        assertTrue(NexaRoleGuard.canUploadTrack(UserRole.CREATOR, strikesCount = 2L, restricted = false))

        // 3-strike enforcement blocks uploads automatically
        assertFalse(NexaRoleGuard.canUploadTrack(UserRole.CREATOR, strikesCount = 3L, restricted = false))
        assertFalse(NexaRoleGuard.canUploadTrack(UserRole.CREATOR, strikesCount = 1L, restricted = true))

        // Admin always retains studio & upload capability
        assertTrue(NexaRoleGuard.canAccessStudio(UserRole.ADMIN))
        assertTrue(NexaRoleGuard.canUploadTrack(UserRole.ADMIN, strikesCount = 0L, restricted = false))
    }

    @Test
    fun test3_magicByteRejectionOfFakeMp3AndDuplicateHashAndQuotaPreflight() = runBlocking {
        // Binary magic-bytes checks reject text files & images renamed to .mp3
        val fakeMp3Text = "This is a fake mp3 text file disguised as audio".toByteArray()
        assertNull(AudioFileValidator.detectAudioMagicBytes(fakeMp3Text, fakeMp3Text.size))

        val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        assertNull(AudioFileValidator.detectAudioMagicBytes(pngHeader, pngHeader.size))

        // Genuine audio binary headers accepted
        val validId3Mp3 = byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        assertEquals(AudioFormat.MP3, AudioFileValidator.detectAudioMagicBytes(validId3Mp3, validId3Mp3.size))

        val validWav = byteArrayOf(
            0x52, 0x49, 0x46, 0x46, 0x24, 0x00, 0x00, 0x00,
            0x57, 0x41, 0x56, 0x45
        )
        assertEquals(AudioFormat.WAV, AudioFileValidator.detectAudioMagicBytes(validWav, validWav.size))

        val validM4a = byteArrayOf(0x00, 0x00, 0x00, 0x20, 0x66, 0x74, 0x79, 0x70, 0x4D, 0x34, 0x41, 0x20)
        assertEquals(AudioFormat.M4A, AudioFileValidator.detectAudioMagicBytes(validM4a, validM4a.size))

        val validAac = byteArrayOf(0xFF.toByte(), 0xF1.toByte(), 0x50, 0x80.toByte(), 0x00, 0x1F, 0xFC.toByte(), 0x00)
        assertEquals(AudioFormat.AAC, AudioFileValidator.detectAudioMagicBytes(validAac, validAac.size))

        // Duplicate SHA-256 hash, >25MB file, and 500MB creator storage quota preflight checks
        val antiFraud = NexaAntiFraudService()
        val hashA = "a".repeat(64)
        val hashB = "b".repeat(64)

        val duplicateCheck = antiFraud.checkUploadPreflight(
            fileHash = hashA,
            fileSizeBytes = 4_000_000L,
            existingHashes = setOf(hashA),
            currentUsedBytes = 0L
        )
        assertFalse(duplicateCheck.allowed)
        assertTrue(duplicateCheck.reason.orEmpty().contains("Duplicate", ignoreCase = true))

        val oversizedCheck = antiFraud.checkUploadPreflight(
            fileHash = hashB,
            fileSizeBytes = 30L * 1024L * 1024L,
            existingHashes = emptySet(),
            currentUsedBytes = 0L
        )
        assertFalse(oversizedCheck.allowed)
        assertTrue(oversizedCheck.reason.orEmpty().contains("25 MB", ignoreCase = true))

        val quotaCheck = antiFraud.checkUploadPreflight(
            fileHash = hashB,
            fileSizeBytes = 15L * 1024L * 1024L,
            existingHashes = setOf(hashA),
            currentUsedBytes = 495L * 1024L * 1024L
        )
        assertFalse(quotaCheck.allowed)
        assertTrue(quotaCheck.reason.orEmpty().contains("quota", ignoreCase = true))

        val validCheck = antiFraud.checkUploadPreflight(
            fileHash = hashB,
            fileSizeBytes = 5L * 1024L * 1024L,
            existingHashes = setOf(hashA),
            currentUsedBytes = 10L * 1024L * 1024L
        )
        assertTrue(validCheck.allowed)
    }

    @Test
    fun test4_heartbeatPlayValidationRejectsEarlySkipsAndFraudAndAcceptsGenuine30sListens() = runBlocking {
        var fakeClockMs = 1_700_000_000_000L
        val antiFraud = NexaAntiFraudService(clockMs = { fakeClockMs })

        // Threshold formula verification
        assertNull(antiFraud.computeRequiredSeconds(10))
        assertEquals(20, antiFraud.computeRequiredSeconds(40))
        assertEquals(30, antiFraud.computeRequiredSeconds(180))

        // 1. Track <= 10s rejected
        val shortEvent = antiFraud.startListeningSession("song_short", 10)
        fakeClockMs += 10_000L
        val shortOutcome = antiFraud.validateListeningEvent(shortEvent, 10)
        assertFalse(shortOutcome.validated)
        assertEquals("track_too_short_for_validation", shortOutcome.reason)

        // 2. Skip before 30s on 180s track rejected
        val skipEvent = antiFraud.startListeningSession("song_main", 180)
        fakeClockMs += 15_000L
        antiFraud.recordHeartbeat(skipEvent, 15)
        val skipOutcome = antiFraud.validateListeningEvent(skipEvent, 15)
        assertFalse(skipOutcome.validated)
        assertEquals("threshold_not_reached", skipOutcome.reason)

        // 3. Sped-up / forged playback rejected (claiming 35s after only 15s elapsed)
        val fraudOutcome = antiFraud.validateListeningEvent(skipEvent, 35)
        assertFalse(fraudOutcome.validated)
        assertEquals("elapsed_time_fraud_detected", fraudOutcome.reason)

        // 4. Genuine >= 30s listen accepted
        fakeClockMs += 16_000L // total elapsed = 31s
        antiFraud.recordHeartbeat(skipEvent, 31)
        val validOutcome = antiFraud.validateListeningEvent(skipEvent, 31)
        assertTrue(validOutcome.validated)
        assertEquals("validated", validOutcome.reason)
        assertTrue(validOutcome.creditedUsd > 0.0)

        // 5. Double-validation of same eventId rejected
        val doubleOutcome = antiFraud.validateListeningEvent(skipEvent, 45)
        assertFalse(doubleOutcome.validated)
        assertEquals("already_validated", doubleOutcome.reason)

        // 6. 5-plays / 24h anti-farming cap enforced (plays #2..#5 succeed, #6 rejected)
        for (i in 2..5) {
            val ev = antiFraud.startListeningSession("song_main", 180)
            fakeClockMs += 32_000L
            val res = antiFraud.validateListeningEvent(ev, 31)
            assertTrue("Expected play #$i to validate", res.validated)
        }
        val sixthEv = antiFraud.startListeningSession("song_main", 180)
        fakeClockMs += 32_000L
        val sixthRes = antiFraud.validateListeningEvent(sixthEv, 31)
        assertFalse(sixthRes.validated)
        assertEquals("user_24h_cap_exceeded", sixthRes.reason)
    }

    @Test
    fun test5_adminGuardsAndCreatorNotificationsModelParsing() {
        assertFalse(NexaRoleGuard.canAccessAdmin(UserRole.LISTENER, isAdminFlag = false))
        assertFalse(NexaRoleGuard.canAccessAdmin(UserRole.CREATOR, isAdminFlag = false))
        assertTrue(NexaRoleGuard.canAccessAdmin(UserRole.ADMIN, isAdminFlag = false))
        assertTrue(NexaRoleGuard.canAccessAdmin(UserRole.CREATOR, isAdminFlag = true))

        val strikeNotif = NexaNotification(
            id = "n_1",
            userId = "creator_1",
            type = NotificationType.STRIKE_ISSUED.wire,
            title = "Copyright Strike Issued (1/3)",
            message = "A copyright claim was upheld.",
            targetId = "rep_1",
            read = false
        )
        assertEquals(NotificationType.STRIKE_ISSUED, strikeNotif.parsedType)
        assertFalse(strikeNotif.read)

        val approvalNotif = NexaNotification(
            id = "n_2",
            userId = "creator_1",
            type = NotificationType.TRACK_APPROVED.wire,
            title = "Track Approved",
            message = "Your track is now published.",
            targetId = "track_1",
            read = true
        )
        assertEquals(NotificationType.TRACK_APPROVED, approvalNotif.parsedType)
        assertTrue(approvalNotif.read)
    }

    @Test
    fun test6_dualAudioVideoValidationAndChannelModelHelpers() = runBlocking {
        // MP4 ISO Base Media ftyp magic bytes detection
        val validMp4Header = byteArrayOf(
            0x00, 0x00, 0x00, 0x20,
            0x66, 0x74, 0x79, 0x70, // "ftyp"
            0x69, 0x73, 0x6F, 0x6D  // "isom"
        )
        assertEquals(AudioFormat.MP4, AudioFileValidator.detectVideoMagicBytes(validMp4Header, validMp4Header.size))

        // Fake MP4 (text disguised as .mp4) rejected
        val fakeMp4 = "not a real mp4 file".toByteArray()
        assertNull(AudioFileValidator.detectVideoMagicBytes(fakeMp4, fakeMp4.size))

        // Anti-fraud preflight allows up to 100 MB for MP4 Video while capping Audio at 25 MB
        val antiFraud = NexaAntiFraudService()
        val hashV = "c".repeat(64)
        val mp4Within100Mb = antiFraud.checkUploadPreflight(
            fileHash = hashV,
            fileSizeBytes = 95L * 1024L * 1024L,
            existingHashes = emptySet(),
            currentUsedBytes = 0L,
            isVideo = true
        )
        assertTrue(mp4Within100Mb.allowed)

        val mp4Over100Mb = antiFraud.checkUploadPreflight(
            fileHash = hashV,
            fileSizeBytes = 105L * 1024L * 1024L,
            existingHashes = emptySet(),
            currentUsedBytes = 0L,
            isVideo = true
        )
        assertFalse(mp4Over100Mb.allowed)
        assertTrue(mp4Over100Mb.reason.orEmpty().contains("100 MB", ignoreCase = true))

        // MusicTrack video, explicit content flag, & credits model helpers
        val videoTrack = MusicTrack(
            id = "vid_1",
            title = "Midnight Skyline (Official Video)",
            primaryArtist = "Aarav",
            lyricist = "Kavi Raj",
            composer = "Aarav Beats",
            mediaType = MediaType.VIDEO.name,
            audioFormat = AudioFormat.MP4.name,
            qualityTag = "1080p HD MP4",
            explicit = true
        )
        assertTrue(videoTrack.isVideo)
        assertTrue(videoTrack.explicit)
        assertEquals(MediaType.VIDEO, videoTrack.parsedMediaType)
        assertEquals("HD MP4", videoTrack.shortBadgeLabel)

        val comment = TrackComment(
            id = "c_1",
            trackId = "vid_1",
            userId = "u_2",
            authorName = "Maya",
            text = "Fire video!",
            creatorHearted = true
        )
        assertTrue(comment.creatorHearted)

        val channelProfile = CreatorProfile(
            userId = "u_1",
            username = "aarav_official",
            handleLowercase = "aarav_official",
            displayName = "Aarav",
            channelName = "Aarav Official Music",
            channelCreated = true
        )
        assertEquals("Aarav Official Music", channelProfile.effectiveChannelName)
    }
}
