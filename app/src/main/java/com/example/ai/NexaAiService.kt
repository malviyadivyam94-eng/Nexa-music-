package com.example.ai

import android.content.Context
import android.util.Log
import com.example.audio.AudioFileValidator
import com.example.audio.ValidatedAudioFile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "NexaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MUSIC_GEN_TIMEOUT_MS = 90_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class MusicGenMode(val modelName: String, val label: String, val subtitle: String) {
    CLIP_30S(
        modelName = "lyria-3-clip-preview",
        label = "30s Hook / Clip",
        subtitle = "lyria-3-clip-preview • Fast 30-second original clip"
    ),
    FULL_TRACK(
        modelName = "lyria-3-pro-preview",
        label = "Full-Length Track",
        subtitle = "lyria-3-pro-preview • Extended studio arrangement"
    )
}

sealed interface TranscriptionState {
    data object Idle : TranscriptionState
    data object Loading : TranscriptionState
    data class Streaming(val text: String) : TranscriptionState
    data class Success(val text: String) : TranscriptionState
    data class Error(val message: String) : TranscriptionState
}

sealed interface MusicGenerationState {
    data object Idle : MusicGenerationState
    data class Generating(val mode: MusicGenMode) : MusicGenerationState
    data class Success(
        val audioFile: ValidatedAudioFile,
        val prompt: String,
        val mode: MusicGenMode,
        val modelNotes: String
    ) : MusicGenerationState
    data class Error(val message: String) : MusicGenerationState
}

class NexaAiService {

    private fun createTranscriptionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are Nexa Music's studio audio transcription engineer. " +
                        "Listen carefully to the provided audio and output an accurate, clean lyric and vocal transcript " +
                        "organized by sections (e.g., [Verse], [Chorus], [Spoken]) when discernible. " +
                        "If the track is purely instrumental, state '[Instrumental]' and briefly note key musical elements."
                )
            }
        )

    private val primaryTranscriptionModel by lazy {
        createTranscriptionModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTranscriptionModel by lazy {
        createTranscriptionModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val lyriaClipModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MusicGenMode.CLIP_30S.modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
            }
        )
    }

    private val lyriaProModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MusicGenMode.FULL_TRACK.modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    /**
     * Streams audio transcription via Firebase AI Logic with automatic split-timeout failover
     * from gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL).
     */
    fun transcribeAudioStream(
        audioBytes: ByteArray,
        mimeType: String,
        languageHint: String = ""
    ): Flow<TranscriptionState> = flow {
        emit(TranscriptionState.Loading)
        if (audioBytes.isEmpty()) {
            emit(TranscriptionState.Error("Selected audio file is empty."))
            return@flow
        }
        if (audioBytes.size > 20 * 1024 * 1024) {
            emit(TranscriptionState.Error("Audio exceeds 20 MB inline limit for AI transcription."))
            return@flow
        }

        val instruction = buildString {
            append("Transcribe all spoken words and sung lyrics from this audio accurately.")
            if (languageHint.isNotBlank() && languageHint != "All") {
                append(" Primary language hint: $languageHint.")
            }
        }

        val prompt = content {
            inlineData(audioBytes, mimeType)
            text(instruction)
        }

        suspend fun runModelStream(model: GenerativeModel): String {
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(TranscriptionState.Streaming(accumulated.toString()))
                }
            }
            return accumulated.toString()
        }

        try {
            val resultText = try {
                withTimeout(PRIMARY_TIMEOUT_MS) { runModelStream(primaryTranscriptionModel) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary transcription model timed out; falling back", e)
                emit(TranscriptionState.Loading)
                withTimeout(FALLBACK_TIMEOUT_MS) { runModelStream(fallbackTranscriptionModel) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary transcription model hit transient error; falling back", e)
                emit(TranscriptionState.Loading)
                withTimeout(FALLBACK_TIMEOUT_MS) { runModelStream(fallbackTranscriptionModel) }
            }

            if (resultText.isNotBlank()) {
                emit(TranscriptionState.Success(resultText.trim()))
            } else {
                emit(TranscriptionState.Error("The AI model returned an empty transcription."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio transcription timed out after fallback", e)
            emit(TranscriptionState.Error("Transcription timed out. Please try a shorter clip or retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio transcription failed", e)
            emit(TranscriptionState.Error(e.localizedMessage ?: "Audio transcription failed."))
        }
    }

    /**
     * Generates original music audio via Lyria (lyria-3-clip-preview or lyria-3-pro-preview)
     * through Firebase AI Logic, saves the real binary audio to device storage, computes its
     * SHA-256 hash and duration, and returns a playable ValidatedAudioFile.
     */
    suspend fun generateMusic(
        context: Context,
        promptText: String,
        genre: String,
        mood: String,
        mode: MusicGenMode
    ): Result<MusicGenerationState.Success> {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.length < 4) {
            return Result.failure(IllegalArgumentException("Describe the music style, instruments, or vibe first."))
        }

        val composedPrompt = buildString {
            append(cleanPrompt)
            if (genre.isNotBlank()) append(". Genre: $genre")
            if (mood.isNotBlank()) append(". Mood: $mood")
        }

        return try {
            val model = when (mode) {
                MusicGenMode.CLIP_30S -> lyriaClipModel
                MusicGenMode.FULL_TRACK -> lyriaProModel
            }

            val response = withTimeout(MUSIC_GEN_TIMEOUT_MS) {
                model.generateContent(composedPrompt)
            }

            val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val audioPart = parts.filterIsInstance<InlineDataPart>()
                .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) || it.inlineData.isNotEmpty() }

            if (audioPart == null || audioPart.inlineData.isEmpty()) {
                return Result.failure(
                    IllegalStateException(
                        "No audio track was returned by ${mode.modelName}. Please refine your prompt and retry."
                    )
                )
            }

            val safeTitle = cleanPrompt.take(36).replace(Regex("[^a-zA-Z0-9 ]"), "").trim().ifBlank { "Nexa AI Composition" }
            val stored = AudioFileValidator.saveGeneratedAudioBytes(
                context = context,
                audioBytes = audioPart.inlineData,
                mimeType = audioPart.mimeType,
                displayName = "$safeTitle (${mode.label})"
            ).getOrElse { return Result.failure(it) }

            Result.success(
                MusicGenerationState.Success(
                    audioFile = stored,
                    prompt = composedPrompt,
                    mode = mode,
                    modelNotes = response.text.orEmpty()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Lyria music generation timed out", e)
            Result.failure(Exception("Music generation timed out after 90 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lyria music generation failed", e)
            Result.failure(e)
        }
    }
}
