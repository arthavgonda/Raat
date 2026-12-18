package com.example.raat

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/** Speech-sized audio: 16 kHz mono AAC, about 4 KB a second, so it sends on a weak signal. */
class Recorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var startedAt = 0L
    val file = File(context.filesDir, "report.m4a")

    fun start() {
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16_000)
            r.setAudioChannels(1)
            r.setAudioEncodingBitRate(32_000)
            r.setOutputFile(file.path)
            r.prepare()
            r.start()
        } catch (e: Exception) {
            r.release()
            throw e
        }
        recorder = r
        startedAt = System.currentTimeMillis()
    }

    /** 0 to 1, curved so quiet speech still moves the waveform. */
    fun level(): Float {
        val peak = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return kotlin.math.sqrt(peak / 32767f).coerceIn(0f, 1f)
    }

    /** Seconds recorded, or null when there is nothing usable. */
    fun stop(): Int? {
        val r = recorder ?: return null
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        val seconds = ((System.currentTimeMillis() - startedAt + 999) / 1000).toInt()
        return if (ok && seconds >= 1 && file.length() > 500) seconds else null
    }

    companion object {
        const val MAX_SECONDS = 30
    }
}
