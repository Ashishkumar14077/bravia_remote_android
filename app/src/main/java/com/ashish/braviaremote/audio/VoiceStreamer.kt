package com.ashish.braviaremote.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Native 8 kHz, 16-bit signed little-endian mono PCM microphone capture for Android TV Remote v2,
 * with non-clipping streaming AGC matching the verified voice_diag.go profile (target peak ~22000).
 */
class VoiceStreamer(
    private val scope: CoroutineScope,
    private val onChunk: (ByteArray) -> Unit,
    private val onLevel: (Float) -> Unit,
) {
    companion object {
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val TARGET_PEAK = 22000f
        private const val MAX_GAIN = 16f
        private const val MIN_VOICE_PEAK = 80f
    }

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    fun start(sampleRate: Int = 8000, onError: (Throwable) -> Unit) {
        stop()
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, CHANNEL, ENCODING)
            .coerceAtLeast(3200)
        val bufferSize = maxOf(minBuf * 2, 16384)

        val sources = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT,
        )

        var rec: AudioRecord? = null
        for (src in sources) {
            val candidate = try {
                AudioRecord(src, sampleRate, CHANNEL, ENCODING, bufferSize)
            } catch (_: Throwable) {
                null
            }
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                rec = candidate
                break
            } else {
                runCatching { candidate?.release() }
            }
        }

        if (rec == null) {
            onError(IllegalStateException("AudioRecord failed to initialize at ${sampleRate}Hz"))
            return
        }

        audioRecord = rec
        val readChunk = if (sampleRate >= 16000) 6400 else 3200 // ~200 ms chunks
        recordJob = scope.launch(Dispatchers.IO) {
            var currentGain = 1f
            try {
                rec.startRecording()
                val buf = ByteArray(readChunk)
                while (isActive) {
                    val read = rec.read(buf, 0, buf.size)
                    if (read > 0) {
                        val raw = buf.copyOf(read)
                        val chunkPeak = computePeak(raw).toFloat()
                        if (chunkPeak > MIN_VOICE_PEAK) {
                            val desired = (TARGET_PEAK / chunkPeak).coerceIn(0.5f, MAX_GAIN)
                            // Fast attack (never clip!), smooth release (keep quiet speech audible)
                            currentGain = if (desired < currentGain) desired else (currentGain * 0.7f + desired * 0.3f)
                        }
                        val normalized = applyGainWithSoftLimit(raw, currentGain)
                        onLevel(computeRms(normalized))
                        onChunk(normalized)
                    }
                }
            } catch (t: Throwable) {
                onError(t)
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
                onLevel(0f)
            }
        }
    }

    fun stop() {
        recordJob?.cancel()
        recordJob = null
        audioRecord?.let { rec ->
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        audioRecord = null
        onLevel(0f)
    }

    private fun computePeak(pcm: ByteArray): Int {
        var peak = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val v = abs(((hi shl 8) or lo).toShort().toInt())
            if (v > peak) peak = v
            i += 2
        }
        return peak
    }

    private fun applyGainWithSoftLimit(pcm: ByteArray, gain: Float): ByteArray {
        val peak = computePeak(pcm).toFloat()
        val safeGain = if (peak > 0f && peak * gain > 28000f) 28000f / peak else gain
        val out = ByteArray(pcm.size)
        var i = 0
        while (i + 1 < pcm.size) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toFloat()
            val scaled = (sample * safeGain).toInt().coerceIn(-32768, 32767)
            out[i] = (scaled and 0xFF).toByte()
            out[i + 1] = ((scaled ushr 8) and 0xFF).toByte()
            i += 2
        }
        return out
    }

    private fun computeRms(pcm: ByteArray): Float {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            sum += sample * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        return (sqrt(sum / count) * 4.5).toFloat().coerceIn(0f, 1f)
    }
}
