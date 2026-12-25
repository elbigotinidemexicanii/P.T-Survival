package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure procedural stereo spatial audio synthesizer (22050 Hz PCM via AudioTrack).
 * Implements rain/room tone, biquad-filtered radio static & distant broadcast cadence,
 * twin-bell telephone ring, dripping foley, wood footsteps, LFO heartbeat scaled by tension,
 * corner reverb/filter shift, and safe gain-limited jumpscare burst.
 */
class ProceduralAudioEngine(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null

    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var hasAudioFocus = true
    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    // Thread-safe dynamic synthesis parameters updated from GameEngine snapshots
    @Volatile private var masterVol = 0.8f
    @Volatile private var ambVol = 0.7f
    @Volatile private var radioVol = 0.8f
    @Volatile private var sfxVol = 0.9f
    @Volatile private var tension = 0f
    @Volatile private var inCorner = false
    @Volatile private var inTitle = true
    @Volatile private var radioPan = 0f // -1 left .. +1 right
    @Volatile private var radioProximity = 0.3f
    @Volatile private var radioChatter = false
    @Volatile private var phoneRinging = false
    @Volatile private var phonePan = 0.5f
    @Volatile private var phoneProximity = 0f
    @Volatile private var holdingBreath = false
    @Volatile private var jumpscareActive = false
    @Volatile private var endingMist = false

    @Volatile private var pendingFootstep = 0
    @Volatile private var pendingDrip = 0
    @Volatile private var pendingDoorCreak = 0
    @Volatile private var pendingJumpscareStart = 0

    private var lastFootstepPulse = 0
    private var lastDripPulse = 0
    private var wasJumpscare = false
    private var lastLoopIndex = -1

    private val sampleRate = 22050
    private val chunkFrames = 512

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        hasAudioFocus = when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> true
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> false
            else -> hasAudioFocus
        }
    }

    fun start() {
        if (running) return
        requestFocus()
        running = true
        paused = false

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 4 * 2)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        audioTrack = AudioTrack(
            attrs,
            format,
            minBuf,
            AudioTrack.MODE_STREAM,
            AudioManager.AUDIO_SESSION_ID_GENERATE
        ).apply { play() }

        workerThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            renderLoop()
        }, "PT2D-Audio").apply {
            isDaemon = true
            start()
        }
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        if (isPaused) {
            runCatching { audioTrack?.pause() }
        } else {
            requestFocus()
            runCatching { audioTrack?.play() }
        }
    }

    fun release() {
        running = false
        workerThread?.join(300)
        workerThread = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        abandonFocus()
    }

    fun updateFromSnapshot(snapshot: GameSnapshot) {
        val s = snapshot.saveData.settings
        masterVol = s.masterVol
        ambVol = s.ambVol
        radioVol = s.radioVol
        sfxVol = s.sfxVol

        inTitle = snapshot.state == GameState.TITLE || snapshot.state == GameState.BOOT
        endingMist = snapshot.state == GameState.ENDING
        tension = snapshot.tension
        inCorner = snapshot.inCornerReverb
        holdingBreath = snapshot.isHoldingBreath
        radioChatter = snapshot.radioChatterActive || snapshot.state == GameState.RADIO_EVENT
        phoneRinging = snapshot.phoneRinging && snapshot.state != GameState.PAUSE

        val radioDelta = (CorridorMap.ZONE_RADIO_X - snapshot.playerX) / 520f
        radioPan = radioDelta.coerceIn(-1f, 1f)
        radioProximity = (1f - (abs(CorridorMap.ZONE_RADIO_X - snapshot.playerX) / 760f)).coerceIn(0.08f, 1f)

        val phoneDelta = (CorridorMap.ZONE_PHONE_X - snapshot.playerX) / 520f
        phonePan = phoneDelta.coerceIn(-1f, 1f)
        phoneProximity = (1f - (abs(CorridorMap.ZONE_PHONE_X - snapshot.playerX) / 780f)).coerceIn(0.10f, 1f)

        if (snapshot.footstepPulse != lastFootstepPulse) {
            lastFootstepPulse = snapshot.footstepPulse
            pendingFootstep++
        }
        if (snapshot.dripPulse != lastDripPulse) {
            lastDripPulse = snapshot.dripPulse
            pendingDrip++
        }
        if (snapshot.loopIndex != lastLoopIndex) {
            if (lastLoopIndex >= 0 && snapshot.state != GameState.TITLE) {
                pendingDoorCreak++
            }
            lastLoopIndex = snapshot.loopIndex
        }

        val nowScare = snapshot.state == GameState.JUMPSCARE
        if (nowScare && !wasJumpscare) {
            pendingJumpscareStart++
        }
        wasJumpscare = nowScare
        jumpscareActive = nowScare
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    private fun renderLoop() {
        val pcm = ShortArray(chunkFrames * 2)
        val rng = Random(1337)

        // Filter & envelope states
        var brown = 0f
        var lpAmb = 0f
        var bpRadio = 0f
        var lpRadio = 0f
        var humPhase = 0.0
        var phonePhase1 = 0.0
        var phonePhase2 = 0.0
        var phoneEnvTime = 0.0
        var heartTimer = 0.0
        var heartBeatEnv = 0f
        var heartSecondScheduled = false
        var heartSecondTimer = 0f

        var stepEnv = 0f
        var stepPhase = 0.0
        var dripEnv = 0f
        var dripFreq = 860f
        var dripPhase = 0.0
        var creakEnv = 0f
        var creakPhase = 0.0
        var scareEnv = 0f
        var scarePhase = 0.0

        var seenSteps = 0
        var seenDrips = 0
        var seenCreaks = 0
        var seenScares = 0

        val invSr = 1.0 / sampleRate
        val delayLen = 3300 // ~150ms subtle corridor slapback echo
        val echoBuf = FloatArray(delayLen)
        var echoIdx = 0

        while (running) {
            if (paused || !hasAudioFocus) {
                try {
                    Thread.sleep(25)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            if (pendingFootstep != seenSteps) {
                seenSteps = pendingFootstep
                stepEnv = 1f
            }
            if (pendingDrip != seenDrips) {
                seenDrips = pendingDrip
                dripEnv = 1f
                dripFreq = 780f + rng.nextFloat() * 480f
            }
            if (pendingDoorCreak != seenCreaks) {
                seenCreaks = pendingDoorCreak
                creakEnv = 1f
            }
            if (pendingJumpscareStart != seenScares) {
                seenScares = pendingJumpscareStart
                scareEnv = 1f
            }

            val mVol = masterVol
            val aVol = ambVol * if (holdingBreath) 0.45f else 1f
            val rVol = radioVol
            val sVol = sfxVol
            val curTension = tension
            val cornerDamp = if (inCorner) 0.14f else 0.28f
            val titleAtten = if (inTitle) 0.55f else 1f

            // Heartbeat interval tightens from 1.25s down to 0.42s with tension
            val beatPeriod = 1.25 - curTension * 0.82

            for (i in 0 until chunkFrames) {
                val white = (rng.nextFloat() * 2f - 1f)

                // 1) Continuous rain / dark room drone (brown + filtered noise)
                brown = (brown + 0.025f * white).coerceIn(-1f, 1f)
                lpAmb += cornerDamp * (brown * 0.9f + white * 0.08f - lpAmb)
                humPhase += 2.0 * PI * (if (endingMist) 110.0 else 58.0) * invSr
                val drone = (sin(humPhase).toFloat() * (if (endingMist) 0.05f else 0.075f))
                val rainLayer = (lpAmb * (if (endingMist) 0.35f else 0.52f) + drone) * aVol * titleAtten

                // 2) Spatial Radio static + eerie formant voice cadence
                val radBandAlpha = if (radioChatter) 0.32f else 0.16f
                bpRadio += radBandAlpha * (white - bpRadio)
                lpRadio += 0.09f * (bpRadio - lpRadio)
                val radioRaw = if (inTitle || endingMist) {
                    0f
                } else {
                    val chatterMod = if (radioChatter) {
                        val syllable = sin(humPhase * 0.18) * sin(humPhase * 0.043)
                        0.55f + 0.45f * abs(syllable.toFloat())
                    } else 0.28f
                    (bpRadio - lpRadio) * chatterMod * radioProximity * rVol * 0.42f
                }

                // 3) Antique rotary telephone twin-bell ring near corner
                var phoneSample = 0f
                if (phoneRinging) {
                    phoneEnvTime += invSr
                    val cycle = phoneEnvTime % 3.2
                    val bellGate = if (cycle < 1.35 && ((cycle * 14.0).toInt() % 2 == 0)) 1f else 0f
                    phonePhase1 += 2.0 * PI * 1120.0 * invSr
                    phonePhase2 += 2.0 * PI * 1480.0 * invSr
                    phoneSample = ((sin(phonePhase1) + sin(phonePhase2)) * 0.16 * bellGate).toFloat() *
                        phoneProximity * rVol
                } else {
                    phoneEnvTime = 0.0
                }

                // 4) Heartbeat LFO scaled by tension
                if (curTension > 0.12f && !inTitle && !endingMist) {
                    heartTimer += invSr
                    if (heartTimer >= beatPeriod) {
                        heartTimer = 0.0
                        heartBeatEnv = 1f
                        heartSecondScheduled = true
                        heartSecondTimer = 0.18f
                    }
                    if (heartSecondScheduled) {
                        heartSecondTimer -= invSr.toFloat()
                        if (heartSecondTimer <= 0f) {
                            heartBeatEnv = 0.72f
                            heartSecondScheduled = false
                        }
                    }
                }
                val heartOsc = sin(humPhase * 0.92).toFloat()
                val heartSample = heartOsc * heartBeatEnv * (0.28f + curTension * 0.42f) * sVol
                heartBeatEnv *= 0.9965f

                // 5) Wood floorboard footstep thud
                var stepSample = 0f
                if (stepEnv > 0.005f) {
                    stepPhase += 2.0 * PI * (68.0 + stepEnv * 45.0) * invSr
                    stepSample = (sin(stepPhase).toFloat() * 0.55f + white * 0.12f) * stepEnv * 0.40f * sVol
                    stepEnv *= 0.992f
                }

                // 6) Bathroom water drip ping
                var dripSample = 0f
                if (dripEnv > 0.004f) {
                    dripPhase += 2.0 * PI * (dripFreq * (1.0 + (1f - dripEnv) * 0.35)) * invSr
                    dripSample = sin(dripPhase).toFloat() * dripEnv * 0.18f * sVol
                    dripEnv *= 0.9938f
                }

                // 7) Subtle low door groan / loop transition thump
                var creakSample = 0f
                if (creakEnv > 0.004f) {
                    creakPhase += 2.0 * PI * (92.0 + sin(humPhase * 0.06) * 18.0) * invSr
                    creakSample = (sin(creakPhase).toFloat() * 0.4f + lpAmb * 0.5f) * creakEnv * 0.32f * sVol
                    creakEnv *= 0.9972f
                }

                // 8) Gain-limited jumpscare burst (static tear + dissonant shriek + sub boom)
                var scareSample = 0f
                if (scareEnv > 0.004f) {
                    scarePhase += 2.0 * PI * (420.0 + sin(humPhase * 0.7) * 190.0) * invSr
                    val screech = sin(scarePhase).toFloat() * 0.25f + white * 0.34f
                    val sub = sin(humPhase * 0.78).toFloat() * 0.30f
                    scareSample = (screech + sub) * scareEnv * sVol * 0.58f
                    scareEnv *= if (jumpscareActive) 0.99985f else 0.992f
                }

                // Subtle slapback echo stronger around L-corner
                val wet = if (inCorner) 0.34f else 0.10f
                val echoSrc = dripSample + stepSample * 0.5f + phoneSample * 0.4f
                val delayed = echoBuf[echoIdx]
                echoBuf[echoIdx] = echoSrc + delayed * 0.32f
                echoIdx = (echoIdx + 1) % delayLen

                // Stereo L/R panning
                val radL = ((1f - radioPan) * 0.5f).coerceIn(0.1f, 0.9f)
                val radR = ((1f + radioPan) * 0.5f).coerceIn(0.1f, 0.9f)
                val phL = ((1f - phonePan) * 0.5f).coerceIn(0.1f, 0.9f)
                val phR = ((1f + phonePan) * 0.5f).coerceIn(0.1f, 0.9f)

                val centerMix = rainLayer + heartSample + stepSample + dripSample + creakSample +
                    scareSample + delayed * wet

                var outL = (centerMix + radioRaw * radL + phoneSample * phL) * mVol
                var outR = (centerMix + radioRaw * radR + phoneSample * phR) * mVol

                // Soft limiter to protect headphones
                outL = (outL / (1f + abs(outL) * 0.45f)).coerceIn(-0.92f, 0.92f)
                outR = (outR / (1f + abs(outR) * 0.45f)).coerceIn(-0.92f, 0.92f)

                pcm[i * 2] = (outL * 32767f).toInt().toShort()
                pcm[i * 2 + 1] = (outR * 32767f).toInt().toShort()
            }

            audioTrack?.write(pcm, 0, pcm.size)
        }
    }
}
