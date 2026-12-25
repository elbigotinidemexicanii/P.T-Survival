package com.example.game

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.sqrt

/**
 * Optional real-time RMS microphone level monitor with graceful fallback to tactile [BREATH] control.
 * Never crashes or throws if RECORD_AUDIO permission is denied or device lacks a mic.
 */
class MicMonitor {
    @Volatile var currentRms: Float = 0f
        private set
    @Volatile var fallbackActive: Boolean = true
        private set
    @Volatile var isRunning: Boolean = false
        private set

    private val waveformLock = Any()
    private val waveformRing = FloatArray(24) { 0.06f }
    private var ringCursor = 0
    private var workerThread: Thread? = null
    private var recorder: AudioRecord? = null

    fun snapshotWaveform(): List<Float> {
        synchronized(waveformLock) {
            return List(waveformRing.size) { idx ->
                waveformRing[(ringCursor + idx) % waveformRing.size]
            }
        }
    }

    /**
     * Feed synthetic idle/footstep wave when mic is disabled or fallback is active
     * so the top-right waveform bar still gives honest visual noise telemetry.
     */
    fun pushSyntheticNoise(level: Float) {
        val clamped = level.coerceIn(0.02f, 1f)
        synchronized(waveformLock) {
            waveformRing[ringCursor] = clamped
            ringCursor = (ringCursor + 1) % waveformRing.size
        }
        currentRms = clamped
    }

    @SuppressLint("MissingPermission")
    fun start(hasPermission: Boolean) {
        if (!hasPermission) {
            fallbackActive = true
            isRunning = false
            return
        }
        if (isRunning) return

        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            fallbackActive = true
            return
        }

        val rec = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull()

        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec?.release() }
            fallbackActive = true
            return
        }

        recorder = rec
        isRunning = true
        fallbackActive = false

        workerThread = Thread({
            val buf = ShortArray(512)
            runCatching { rec.startRecording() }.onFailure {
                fallbackActive = true
                isRunning = false
                return@Thread
            }

            while (isRunning) {
                val read = runCatching { rec.read(buf, 0, buf.size) }.getOrDefault(-1)
                if (read > 0) {
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val norm = buf[i] / 32768.0
                        sumSq += norm * norm
                    }
                    val rms = sqrt(sumSq / read).toFloat().coerceIn(0f, 1f)
                    // Boost gently so quiet speech/breath reads clearly on mobile mics
                    val displayLevel = (rms * 3.2f).coerceIn(0.02f, 1f)
                    currentRms = rms
                    synchronized(waveformLock) {
                        waveformRing[ringCursor] = displayLevel
                        ringCursor = (ringCursor + 1) % waveformRing.size
                    }
                } else if (read < 0) {
                    fallbackActive = true
                    break
                }
            }
            runCatching {
                rec.stop()
                rec.release()
            }
        }, "PT2D-MicMonitor").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        isRunning = false
        workerThread?.join(200)
        workerThread = null
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        fallbackActive = true
    }
}
