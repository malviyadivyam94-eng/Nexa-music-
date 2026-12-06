package com.example.data

import android.net.Uri
import android.util.Log
import com.example.model.AudioFormat
import com.example.model.MusicTrack
import com.google.firebase.Firebase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val STORAGE_TAG = "NexaFirebaseStorage"

data class ResolvedStreamSource(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val supportsByteRange206: Boolean = false
)

data class StorageUploadOutcome(
    val mediaUrl: String,
    val storagePath: String,
    val uploadedToCloud: Boolean
)

/**
 * Firebase Storage media manager for NEXA MUSIC.
 * - Uploads audio (`audio/{uid}/...`), MP4 music videos (`videos/{uid}/...`),
 *   track cover art (`covers/{uid}/...`), and channel avatars/banners (`channels/{uid}/...`).
 * - Gracefully preserves validated local URIs if Cloud Storage has not been enabled yet in Firebase Console.
 * - Deletes BOTH Firebase Storage objects and local cached files whenever a creator deletes a release or updates media.
 */
class NexaFirebaseStorageService(
    private val storageProvider: () -> FirebaseStorage = { Firebase.storage }
) {
    @Volatile
    private var activeUploadTask: UploadTask? = null

    fun cancelActiveUpload() {
        try {
            activeUploadTask?.cancel()
        } catch (_: Exception) {
        } finally {
            activeUploadTask = null
        }
    }

    suspend fun uploadAudioFile(
        userId: String,
        localFileUri: String,
        audioFormat: AudioFormat,
        onProgress: (Float) -> Unit
    ): StorageUploadOutcome = withContext(Dispatchers.IO) {
        val ext = when (audioFormat) {
            AudioFormat.MP3 -> "mp3"
            AudioFormat.WAV, AudioFormat.AI_LYRIA -> "wav"
            AudioFormat.AAC -> "aac"
            AudioFormat.M4A -> "m4a"
            AudioFormat.MP4 -> "mp4"
        }
        val folder = if (audioFormat == AudioFormat.MP4) "videos" else "audio"
        val path = "$folder/$userId/${UUID.randomUUID()}.$ext"
        uploadLocalFile(
            localFileUri = localFileUri,
            storagePath = path,
            mimeType = audioFormat.mimeType,
            onProgress = onProgress
        )
    }

    suspend fun uploadCoverFile(
        userId: String,
        localFileUri: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): StorageUploadOutcome = withContext(Dispatchers.IO) {
        val ext = imageExt(mimeType)
        val path = "covers/$userId/${UUID.randomUUID()}.$ext"
        uploadLocalFile(
            localFileUri = localFileUri,
            storagePath = path,
            mimeType = mimeType,
            onProgress = onProgress
        )
    }

    suspend fun uploadChannelAvatar(
        userId: String,
        localFileUri: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): StorageUploadOutcome = withContext(Dispatchers.IO) {
        val ext = imageExt(mimeType)
        val path = "channels/$userId/avatar_${UUID.randomUUID()}.$ext"
        uploadLocalFile(
            localFileUri = localFileUri,
            storagePath = path,
            mimeType = mimeType,
            onProgress = onProgress
        )
    }

    suspend fun uploadChannelBanner(
        userId: String,
        localFileUri: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): StorageUploadOutcome = withContext(Dispatchers.IO) {
        val ext = imageExt(mimeType)
        val path = "channels/$userId/banner_${UUID.randomUUID()}.$ext"
        uploadLocalFile(
            localFileUri = localFileUri,
            storagePath = path,
            mimeType = mimeType,
            onProgress = onProgress
        )
    }

    private fun imageExt(mimeType: String): String = when {
        mimeType.contains("png", ignoreCase = true) -> "png"
        mimeType.contains("webp", ignoreCase = true) -> "webp"
        else -> "jpg"
    }

    private suspend fun uploadLocalFile(
        localFileUri: String,
        storagePath: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): StorageUploadOutcome {
        val parsed = Uri.parse(localFileUri)
        if (parsed.scheme == "https" || parsed.scheme == "http") {
            onProgress(1f)
            return StorageUploadOutcome(
                mediaUrl = localFileUri,
                storagePath = storagePath,
                uploadedToCloud = true
            )
        }
        val file = File(parsed.path ?: "")
        if (!file.exists()) {
            return StorageUploadOutcome(
                mediaUrl = localFileUri,
                storagePath = "",
                uploadedToCloud = false
            )
        }

        return try {
            val storage = storageProvider()
            val ref = storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder().setContentType(mimeType).build()
            val task = ref.putFile(Uri.fromFile(file), metadata)
            activeUploadTask = task
            task.addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount.coerceAtLeast(1L)
                val pct = (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                onProgress(pct)
            }
            task.await()
            activeUploadTask = null
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            StorageUploadOutcome(
                mediaUrl = downloadUrl,
                storagePath = storagePath,
                uploadedToCloud = true
            )
        } catch (e: CancellationException) {
            activeUploadTask = null
            throw e
        } catch (e: Exception) {
            activeUploadTask = null
            Log.w(
                STORAGE_TAG,
                "Firebase Storage upload unavailable (bucket may not be enabled in Console yet); preserving validated local URI.",
                e
            )
            onProgress(1f)
            StorageUploadOutcome(
                mediaUrl = localFileUri,
                storagePath = "",
                uploadedToCloud = false
            )
        }
    }

    suspend fun resolveAudioStreamSource(track: MusicTrack): Result<ResolvedStreamSource> =
        withContext(Dispatchers.IO) {
            try {
                val uri = track.audioSourceUri.trim()
                if (uri.startsWith("https://", ignoreCase = true) || uri.startsWith("http://", ignoreCase = true)) {
                    return@withContext Result.success(
                        ResolvedStreamSource(url = uri, supportsByteRange206 = true)
                    )
                }
                if (track.storagePath.isNotBlank()) {
                    try {
                        val downloadUrl = storageProvider().reference
                            .child(track.storagePath)
                            .downloadUrl
                            .await()
                            .toString()
                        return@withContext Result.success(
                            ResolvedStreamSource(url = downloadUrl, supportsByteRange206 = true)
                        )
                    } catch (e: Exception) {
                        Log.w(STORAGE_TAG, "Falling back to local URI for ${track.storagePath}", e)
                    }
                }
                if (uri.isNotBlank()) {
                    return@withContext Result.success(
                        ResolvedStreamSource(url = uri, supportsByteRange206 = false)
                    )
                }
                Result.failure(IllegalStateException("Media source URI is missing."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Cleans up both Firebase Storage objects (audio/video + cover art) AND local cached files
     * when a creator deletes a published track or draft.
     */
    suspend fun deleteTrackMedia(
        audioSourceUri: String,
        audioStoragePath: String,
        coverArtUri: String,
        coverStoragePath: String
    ) = withContext(Dispatchers.IO) {
        deleteRemoteObject(audioStoragePath, audioSourceUri)
        deleteRemoteObject(coverStoragePath, coverArtUri)
        deleteLocalFileIfOwned(audioSourceUri)
        deleteLocalFileIfOwned(coverArtUri)
    }

    suspend fun deleteSingleMedia(storagePath: String, mediaUrl: String) = withContext(Dispatchers.IO) {
        deleteRemoteObject(storagePath, mediaUrl)
        deleteLocalFileIfOwned(mediaUrl)
    }

    private suspend fun deleteRemoteObject(storagePath: String, mediaUrl: String) {
        try {
            val storage = storageProvider()
            when {
                storagePath.isNotBlank() -> {
                    storage.reference.child(storagePath).delete().await()
                }
                isFirebaseStorageUrl(mediaUrl) -> {
                    storage.getReferenceFromUrl(mediaUrl).delete().await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORAGE_TAG, "Remote media cleanup skipped/already removed: ${e.message}")
        }
    }

    private fun deleteLocalFileIfOwned(uriString: String) {
        if (uriString.isBlank()) return
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val path = uri.path ?: return
                if (path.contains("nexa_audio") || path.contains("nexa_video") || path.contains("nexa_covers")) {
                    val file = File(path)
                    if (file.exists()) {
                        file.delete()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(STORAGE_TAG, "Local file cleanup warning: ${e.message}")
        }
    }

    private fun isFirebaseStorageUrl(url: String): Boolean =
        url.startsWith("gs://", ignoreCase = true) ||
            url.contains("firebasestorage.googleapis.com", ignoreCase = true) ||
            url.contains("firebasestorage.app", ignoreCase = true)
}
