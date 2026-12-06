package com.example.ai

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.UUID

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): Result<File> {
        return try {
            stopRecording()
            val dir = File(context.cacheDir, "nexa_recordings").apply { mkdirs() }
            val file = File(dir, "vocal_${UUID.randomUUID()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(128000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            Result.success(file)
        } catch (e: Exception) {
            release()
            Result.failure(e)
        }
    }

    fun stopRecording(): Uri? {
        val file = outputFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        release()
        return file?.takeIf { it.exists() && it.length() > 0 }?.let { Uri.fromFile(it) }
    }

    fun release() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }
}
