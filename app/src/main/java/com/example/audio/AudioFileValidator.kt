package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.AudioFormat
import com.example.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

const val MAX_AUDIO_BYTES = 25L * 1024L * 1024L  // 25 MB for audio tracks
const val MAX_VIDEO_BYTES = 100L * 1024L * 1024L // 100 MB for MP4 music videos
const val MAX_COVER_BYTES = 5L * 1024L * 1024L   // 5 MB for cover/avatar/banner images

data class ValidatedAudioFile(
    val displayName: String,
    val localFileUri: String,
    val format: AudioFormat,
    val mediaType: MediaType = MediaType.AUDIO,
    val sizeBytes: Long,
    val durationMs: Long,
    val sha256Hash: String,
    val autoThumbnail: ValidatedCoverFile? = null
)

data class ValidatedCoverFile(
    val displayName: String,
    val localFileUri: String,
    val mimeType: String,
    val sizeBytes: Long
)

object AudioFileValidator {

    suspend fun inspectAndStoreAudio(
        context: Context,
        sourceUri: Uri
    ): Result<ValidatedAudioFile> = inspectAndStoreMedia(context, sourceUri, MediaType.AUDIO)

    suspend fun inspectAndStoreMedia(
        context: Context,
        sourceUri: Uri,
        expectedMediaType: MediaType
    ): Result<ValidatedAudioFile> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(context, sourceUri) ?: "media_${System.currentTimeMillis()}"
            val maxBytes = if (expectedMediaType == MediaType.VIDEO) MAX_VIDEO_BYTES else MAX_AUDIO_BYTES
            val maxMbLabel = if (expectedMediaType == MediaType.VIDEO) "100 MB" else "25 MB"

            val folderName = if (expectedMediaType == MediaType.VIDEO) "nexa_video" else "nexa_audio"
            val tempDir = File(context.filesDir, folderName).apply { mkdirs() }
            val tempFile = File(tempDir, "tmp_${UUID.randomUUID()}.bin")

            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            val headerBytes = ByteArray(16)
            var headerFilled = 0

            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            tempFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("File exceeds $maxMbLabel streaming limit (${formatMb(totalBytes)}).")
                            )
                        }
                        if (headerFilled < headerBytes.size) {
                            val toCopy = minOf(read, headerBytes.size - headerFilled)
                            System.arraycopy(buffer, 0, headerBytes, headerFilled, toCopy)
                            headerFilled += toCopy
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to open selected media file."))

            if (totalBytes < 12) {
                tempFile.delete()
                return@withContext Result.failure(IllegalArgumentException("Selected file is empty or corrupted."))
            }

            val detectedFormat = if (expectedMediaType == MediaType.VIDEO) {
                detectVideoMagicBytes(headerBytes, headerFilled)
            } else {
                detectAudioMagicBytes(headerBytes, headerFilled)
            }

            if (detectedFormat == null) {
                tempFile.delete()
                val msg = if (expectedMediaType == MediaType.VIDEO) {
                    "Invalid video signature (Magic Bytes check failed). Only genuine MP4 music videos are accepted."
                } else {
                    "Invalid audio signature (Magic Bytes check failed). Only genuine MP3, WAV, or AAC/M4A files are accepted."
                }
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            val ext = when (detectedFormat) {
                AudioFormat.MP3 -> "mp3"
                AudioFormat.WAV -> "wav"
                AudioFormat.AAC -> "aac"
                AudioFormat.M4A -> "m4a"
                AudioFormat.MP4 -> "mp4"
                AudioFormat.AI_LYRIA -> "wav"
            }
            val finalFile = File(tempDir, "${if (expectedMediaType == MediaType.VIDEO) "video" else "audio"}_${UUID.randomUUID()}.$ext")
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val metadata = extractMediaMetadata(finalFile.absolutePath)
            if (metadata.durationMs <= 0L) {
                finalFile.delete()
                return@withContext Result.failure(
                    IllegalArgumentException("Could not decode media duration. File may be corrupted.")
                )
            }
            if (expectedMediaType == MediaType.VIDEO && !metadata.hasVideo) {
                finalFile.delete()
                return@withContext Result.failure(
                    IllegalArgumentException("Selected MP4 file has no video track. Switch to Audio Song mode for audio-only files.")
                )
            }

            val sha256Hex = digest.digest().joinToString("") { "%02x".format(it) }
            val autoThumb = if (expectedMediaType == MediaType.VIDEO) {
                captureVideoThumbnailAt2s(context, finalFile.absolutePath, displayName)
            } else {
                null
            }

            Result.success(
                ValidatedAudioFile(
                    displayName = displayName,
                    localFileUri = Uri.fromFile(finalFile).toString(),
                    format = detectedFormat,
                    mediaType = expectedMediaType,
                    sizeBytes = totalBytes,
                    durationMs = metadata.durationMs,
                    sha256Hash = sha256Hex,
                    autoThumbnail = autoThumb
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun inspectAndStoreCover(
        context: Context,
        sourceUri: Uri
    ): Result<ValidatedCoverFile> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(context, sourceUri) ?: "image_${System.currentTimeMillis()}"
            val coverDir = File(context.filesDir, "nexa_covers").apply { mkdirs() }
            val tempFile = File(coverDir, "tmp_${UUID.randomUUID()}.bin")

            var totalBytes = 0L
            val header = ByteArray(16)
            var headerFilled = 0

            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_COVER_BYTES) {
                            tempFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("Image exceeds 5 MB limit (${formatMb(totalBytes)}).")
                            )
                        }
                        if (headerFilled < header.size) {
                            val toCopy = minOf(read, header.size - headerFilled)
                            System.arraycopy(buffer, 0, header, headerFilled, toCopy)
                            headerFilled += toCopy
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to open selected image."))

            val (mime, ext) = detectImageMagicBytes(header, headerFilled)
                ?: run {
                    tempFile.delete()
                    return@withContext Result.failure(
                        IllegalArgumentException("Unsupported image format. Use genuine JPG, PNG, or WEBP artwork.")
                    )
                }

            val finalFile = File(coverDir, "img_${UUID.randomUUID()}.$ext")
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            Result.success(
                ValidatedCoverFile(
                    displayName = displayName,
                    localFileUri = Uri.fromFile(finalFile).toString(),
                    mimeType = mime,
                    sizeBytes = totalBytes
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveGeneratedAudioBytes(
        context: Context,
        audioBytes: ByteArray,
        mimeType: String,
        displayName: String
    ): Result<ValidatedAudioFile> = withContext(Dispatchers.IO) {
        try {
            if (audioBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Generated audio payload is empty."))
            }
            val dir = File(context.filesDir, "nexa_audio").apply { mkdirs() }
            val ext = when {
                mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "mp3"
                mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "m4a"
                mimeType.contains("aac", ignoreCase = true) -> "aac"
                else -> "wav"
            }
            val file = File(dir, "lyria_${UUID.randomUUID()}.$ext")
            file.writeBytes(audioBytes)

            val sha256 = MessageDigest.getInstance("SHA-256")
                .digest(audioBytes)
                .joinToString("") { "%02x".format(it) }

            val durationMs = extractMediaMetadata(file.absolutePath).durationMs.coerceAtLeast(1000L)

            Result.success(
                ValidatedAudioFile(
                    displayName = displayName,
                    localFileUri = Uri.fromFile(file).toString(),
                    format = AudioFormat.AI_LYRIA,
                    mediaType = MediaType.AUDIO,
                    sizeBytes = audioBytes.size.toLong(),
                    durationMs = durationMs,
                    sha256Hash = sha256
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readAudioBytesForAi(
        context: Context,
        audioSourceUri: String,
        maxBytes: Int = 18 * 1024 * 1024
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(audioSourceUri)
            val bytes = if (uri.scheme == "file") {
                val file = File(uri.path ?: "")
                if (!file.exists()) {
                    return@withContext Result.failure(IllegalStateException("Media file not found on device."))
                }
                if (file.length() > maxBytes) {
                    return@withContext Result.failure(IllegalArgumentException("Media exceeds 18 MB limit for AI transcription."))
                }
                file.readBytes()
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val data = input.readBytes()
                    if (data.size > maxBytes) {
                        return@withContext Result.failure(IllegalArgumentException("Media exceeds 18 MB limit for AI transcription."))
                    }
                    data
                } ?: return@withContext Result.failure(IllegalStateException("Cannot read stream for transcription."))
            }
            Result.success(bytes)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Binary Magic Byte signature verification for Audio (MP3, WAV, M4A, AAC).
     */
    fun detectAudioMagicBytes(bytes: ByteArray, length: Int): AudioFormat? {
        if (length < 4) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF

        // ID3 tag (MP3)
        if (b0 == 0x49 && b1 == 0x44 && b2 == 0x33) return AudioFormat.MP3

        // WAV: RIFF....WAVE
        if (length >= 12 &&
            b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
            (bytes[8].toInt() and 0xFF) == 0x57 &&
            (bytes[9].toInt() and 0xFF) == 0x41 &&
            (bytes[10].toInt() and 0xFF) == 0x56 &&
            (bytes[11].toInt() and 0xFF) == 0x45
        ) return AudioFormat.WAV

        // M4A / ISO Base Media: ....ftyp
        if (length >= 8 &&
            (bytes[4].toInt() and 0xFF) == 0x66 &&
            (bytes[5].toInt() and 0xFF) == 0x74 &&
            (bytes[6].toInt() and 0xFF) == 0x79 &&
            (bytes[7].toInt() and 0xFF) == 0x70
        ) return AudioFormat.M4A

        // Raw AAC ADTS frame sync (0xFFF1 or 0xFFF9)
        if (b0 == 0xFF && (b1 == 0xF1 || b1 == 0xF9)) return AudioFormat.AAC

        // Raw MP3 frame sync (0xFF 0xFB / 0xFA / 0xF3 / 0xF2 / 0xE3)
        if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return AudioFormat.MP3

        return null
    }

    /**
     * Binary Magic Byte signature verification for MP4 Music Video (ISO Base Media `ftyp` box).
     */
    fun detectVideoMagicBytes(bytes: ByteArray, length: Int): AudioFormat? {
        if (length < 8) return null
        val isFtyp = (bytes[4].toInt() and 0xFF) == 0x66 &&
            (bytes[5].toInt() and 0xFF) == 0x74 &&
            (bytes[6].toInt() and 0xFF) == 0x79 &&
            (bytes[7].toInt() and 0xFF) == 0x70
        return if (isFtyp) AudioFormat.MP4 else null
    }

    private fun detectImageMagicBytes(bytes: ByteArray, length: Int): Pair<String, String>? {
        if (length < 4) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF

        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return "image/jpeg" to "jpg"
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return "image/png" to "png"
        if (length >= 12 &&
            b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
            (bytes[8].toInt() and 0xFF) == 0x57 &&
            (bytes[9].toInt() and 0xFF) == 0x45 &&
            (bytes[10].toInt() and 0xFF) == 0x42 &&
            (bytes[11].toInt() and 0xFF) == 0x50
        ) return "image/webp" to "webp"

        return null
    }

    private data class ExtractedMediaMeta(val durationMs: Long, val hasVideo: Boolean)

    private fun extractMediaMetadata(filePath: String): ExtractedMediaMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasVid = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                ?.equals("yes", ignoreCase = true) == true
            ExtractedMediaMeta(dur, hasVid)
        } catch (_: Exception) {
            ExtractedMediaMeta(0L, false)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Auto-captures a fallback JPEG thumbnail from an MP4 video at the 2-second mark
     * (falling back to the first sync frame for very short clips).
     */
    fun captureVideoThumbnailAt2s(
        context: Context,
        videoFilePath: String,
        sourceDisplayName: String
    ): ValidatedCoverFile? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFilePath)
            val bitmap = retriever.getFrameAtTime(2_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val coverDir = File(context.filesDir, "nexa_covers").apply { mkdirs() }
            val outFile = File(coverDir, "autothumb_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            bitmap.recycle()
            if (!outFile.exists() || outFile.length() <= 0L) return null
            ValidatedCoverFile(
                displayName = "${sourceDisplayName.substringBeforeLast('.')}_auto_thumb.jpg",
                localFileUri = Uri.fromFile(outFile).toString(),
                mimeType = "image/jpeg",
                sizeBytes = outFile.length()
            )
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatMb(bytes: Long): String = "%.2f MB".format(bytes / (1024.0 * 1024.0))
}
