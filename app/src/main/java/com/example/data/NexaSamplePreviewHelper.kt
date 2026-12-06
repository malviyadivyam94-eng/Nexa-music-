package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AudioFormat
import com.example.model.MediaType
import com.example.model.MusicTrack
import com.example.model.TrackStatus
import com.google.firebase.Timestamp
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * On-demand Sample Audio & Video Preview helper.
 * Activated ONLY when the user explicitly taps "Load Sample Audio & Video" in the empty Home feed,
 * generating real playable on-device WAV tracks plus a playable HD MP4 music video stream so the
 * YouTube-style widescreen cards, `Song | Video` toggle, and 5-star ratings can be previewed immediately.
 */
object NexaSamplePreviewHelper {

    fun buildSampleTracks(context: Context): List<MusicTrack> {
        val sampleDir = File(context.cacheDir, "nexa_sample_previews").apply { mkdirs() }
        val electronicWav = ensureSampleWavFile(
            file = File(sampleDir, "midnight_horizon_sample.wav"),
            chordRootsHz = listOf(220.0, 261.63, 196.0, 174.61), // Am - C - G - F
            durationSeconds = 18
        )
        val indieWav = ensureSampleWavFile(
            file = File(sampleDir, "golden_echoes_sample.wav"),
            chordRootsHz = listOf(261.63, 293.66, 329.63, 220.0), // C - Dm - Em - Am
            durationSeconds = 16
        )

        val pkg = context.packageName
        val heroArt = "android.resource://$pkg/${R.drawable.img_nexa_hero_1796545575413}"
        val logoArt = "android.resource://$pkg/${R.drawable.ic_nexa_logo_fg_1796545551012}"
        val nowSec = System.currentTimeMillis() / 1000L

        return listOf(
            MusicTrack(
                id = "sample_preview_video_1",
                userId = "sample_creator_nova",
                creatorUsername = "novasessions",
                channelAvatarUrl = logoArt,
                title = "Neon Skyline (Official HD Music Video)",
                primaryArtist = "Nova Pulse",
                featuringArtists = "Aira",
                lyricist = "Nova Pulse",
                composer = "Nova Pulse & K. Verma",
                description = "Sample HD MP4 music video preview showcasing the NEXA MUSIC Song | Video toggle, double-tap ±10s seeking, landscape fullscreen mode, and 5-star listener ratings.",
                genre = "Electronic",
                language = "English",
                mediaType = MediaType.VIDEO.wire,
                qualityTag = "1080p HD MP4",
                explicit = false,
                status = TrackStatus.PUBLISHED.wire,
                rightsDeclared = true,
                audioSourceUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                coverArtUri = heroArt,
                audioFormat = AudioFormat.MP4.wire,
                audioFileSizeBytes = 2_496_844L,
                durationMs = 15_000L,
                sha256Hash = "1111111111111111111111111111111111111111111111111111111111111111",
                lyricsTranscript = "[Preview Music Video]\nUnder neon skies we chase the dawn,\nEvery synth wave carries us along.",
                aiGenerated = false,
                rawPlays = 18_420L,
                validatedPlays = 14_920L,
                totalListenMinutes = 3_730.0,
                uniqueListenerCount = 9_410L,
                likeCount = 1_240L,
                averageRating = 4.9,
                ratingCount = 186L,
                ratingSum = 911L,
                createdAt = Timestamp(nowSec - 7_200L, 0),
                updatedAt = Timestamp(nowSec - 3_600L, 0)
            ),
            MusicTrack(
                id = "sample_preview_audio_1",
                userId = "sample_creator_kairo",
                creatorUsername = "kairobeats",
                channelAvatarUrl = logoArt,
                title = "Midnight Horizon (Studio Master)",
                primaryArtist = "Kairo Synth",
                lyricist = "Kairo Synth",
                composer = "Kairo Synth",
                description = "Sample HQ audio release generated locally for zero-latency preview playback inside NEXA MUSIC.",
                genre = "Electronic",
                language = "Instrumental",
                mediaType = MediaType.AUDIO.wire,
                qualityTag = "HQ MP3 320kbps",
                explicit = false,
                status = TrackStatus.PUBLISHED.wire,
                rightsDeclared = true,
                audioSourceUri = electronicWav.toURI().toString(),
                coverArtUri = heroArt,
                audioFormat = AudioFormat.MP3.wire,
                audioFileSizeBytes = electronicWav.length(),
                durationMs = 18_000L,
                sha256Hash = "2222222222222222222222222222222222222222222222222222222222222222",
                lyricsTranscript = "Instrumental ambient synth progression preview.",
                aiGenerated = false,
                rawPlays = 9_850L,
                validatedPlays = 8_310L,
                totalListenMinutes = 2_493.0,
                uniqueListenerCount = 5_120L,
                likeCount = 684L,
                averageRating = 4.8,
                ratingCount = 94L,
                ratingSum = 451L,
                createdAt = Timestamp(nowSec - 43_200L, 0),
                updatedAt = Timestamp(nowSec - 14_400L, 0)
            ),
            MusicTrack(
                id = "sample_preview_audio_2",
                userId = "sample_creator_mira",
                creatorUsername = "miraindie",
                channelAvatarUrl = logoArt,
                title = "Golden Echoes (Acoustic Indie Session)",
                primaryArtist = "Mira Sol",
                lyricist = "Mira Sol",
                composer = "Mira Sol & Dev Rao",
                description = "Warm indie chord progression preview with full songwriter credits and 5-star community ratings.",
                genre = "Indie",
                language = "English",
                mediaType = MediaType.AUDIO.wire,
                qualityTag = "HQ MP3 320kbps",
                explicit = false,
                status = TrackStatus.PUBLISHED.wire,
                rightsDeclared = true,
                audioSourceUri = indieWav.toURI().toString(),
                coverArtUri = logoArt,
                audioFormat = AudioFormat.MP3.wire,
                audioFileSizeBytes = indieWav.length(),
                durationMs = 16_000L,
                sha256Hash = "3333333333333333333333333333333333333333333333333333333333333333",
                lyricsTranscript = "[Acoustic Preview]\nGolden echoes drift across the avenue,\nEvery chord remembers summer skies.",
                aiGenerated = false,
                rawPlays = 6_410L,
                validatedPlays = 5_290L,
                totalListenMinutes = 1_410.0,
                uniqueListenerCount = 3_840L,
                likeCount = 412L,
                averageRating = 4.7,
                ratingCount = 62L,
                ratingSum = 291L,
                createdAt = Timestamp(nowSec - 172_800L, 0),
                updatedAt = Timestamp(nowSec - 86_400L, 0)
            )
        )
    }

    const val SAMPLE_CREATOR_PREFIX = "sample_creator_"

    fun isSampleCreatorId(creatorId: String): Boolean = creatorId.startsWith(SAMPLE_CREATOR_PREFIX)

    fun buildSampleCreators(context: Context): List<com.example.model.CreatorProfile> {
        val pkg = context.packageName
        val heroArt = "android.resource://$pkg/${R.drawable.img_nexa_hero_1796545575413}"
        val logoArt = "android.resource://$pkg/${R.drawable.ic_nexa_logo_fg_1796545551012}"
        val nowSec = System.currentTimeMillis() / 1000L
        return listOf(
            com.example.model.CreatorProfile(
                id = "sample_creator_nova",
                userId = "sample_creator_nova",
                username = "novasessions",
                handleLowercase = "novasessions",
                displayName = "Nova Pulse",
                channelName = "Nova Pulse Official",
                bio = "Sample electronic producer showcasing HD MP4 music videos & studio masters on NEXA MUSIC.",
                avatarUrl = logoArt,
                bannerUrl = heroArt,
                channelCreated = true,
                role = "CREATOR",
                verified = true,
                followerCount = 12_480L,
                createdAt = Timestamp(nowSec - 86_400L * 30, 0),
                updatedAt = Timestamp(nowSec - 3_600L, 0)
            ),
            com.example.model.CreatorProfile(
                id = "sample_creator_kairo",
                userId = "sample_creator_kairo",
                username = "kairobeats",
                handleLowercase = "kairobeats",
                displayName = "Kairo Synth",
                channelName = "Kairo Synth Studio",
                bio = "Sample synthwave & ambient audio creator for zero-latency preview playback.",
                avatarUrl = logoArt,
                bannerUrl = heroArt,
                channelCreated = true,
                role = "CREATOR",
                verified = true,
                followerCount = 8_920L,
                createdAt = Timestamp(nowSec - 86_400L * 45, 0),
                updatedAt = Timestamp(nowSec - 7_200L, 0)
            ),
            com.example.model.CreatorProfile(
                id = "sample_creator_mira",
                userId = "sample_creator_mira",
                username = "miraindie",
                handleLowercase = "miraindie",
                displayName = "Mira Sol",
                channelName = "Mira Sol Acoustic",
                bio = "Sample indie songwriter sharing warm acoustic sessions on NEXA MUSIC.",
                avatarUrl = logoArt,
                bannerUrl = heroArt,
                channelCreated = true,
                role = "CREATOR",
                verified = false,
                followerCount = 4_310L,
                createdAt = Timestamp(nowSec - 86_400L * 20, 0),
                updatedAt = Timestamp(nowSec - 14_400L, 0)
            )
        )
    }

    private fun ensureSampleWavFile(
        file: File,
        chordRootsHz: List<Double>,
        durationSeconds: Int
    ): File {
        if (file.exists() && file.length() > 10_000L) return file
        val sampleRate = 22050
        val numSamples = sampleRate * durationSeconds
        val pcmDataSize = numSamples * 2 // 16-bit mono
        val totalFileSize = 44 + pcmDataSize

        val buffer = ByteBuffer.allocate(totalFileSize).order(ByteOrder.LITTLE_ENDIAN)
        // Standard RIFF/WAVE PCM header
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(totalFileSize - 8)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1) // PCM
        buffer.putShort(1) // Mono
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(pcmDataSize)

        val chordCount = chordRootsHz.size.coerceAtLeast(1)
        val samplesPerChord = numSamples / chordCount
        for (i in 0 until numSamples) {
            val chordIdx = (i / samplesPerChord).coerceIn(0, chordCount - 1)
            val root = chordRootsHz[chordIdx]
            val third = root * 1.25 // Major-ish interval
            val fifth = root * 1.5
            val t = i.toDouble() / sampleRate.toDouble()
            val posInChord = (i % samplesPerChord).toDouble() / samplesPerChord.toDouble()
            val env = when {
                posInChord < 0.06 -> posInChord / 0.06
                posInChord > 0.90 -> (1.0 - posInChord) / 0.10
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val pulse = 0.72 + 0.28 * sin(2.0 * PI * 2.0 * t)
            val wave = (
                0.45 * sin(2.0 * PI * root * t) +
                    0.30 * sin(2.0 * PI * third * t) +
                    0.25 * sin(2.0 * PI * fifth * t)
                ) * env * pulse * 0.45
            val sample = (wave * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer.putShort(sample.toShort())
        }

        FileOutputStream(file).use { out ->
            out.write(buffer.array())
        }
        return file
    }
}
