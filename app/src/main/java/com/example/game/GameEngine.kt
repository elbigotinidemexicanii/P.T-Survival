package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure decoupled fixed-timestep simulation engine (no Android UI calls).
 * Drives the FSM, L-corridor exploration, 5 playable loops, Lisa AI tension/punishment,
 * particle pool (<= 110), anti-softlock safety, and audio/haptic event pulses.
 */
class GameEngine(
    initialSave: SaveData,
    private val onPersistSave: (SaveData) -> Unit
) {
    private val rng = Random(42)
    private var snapshot: GameSnapshot = GameSnapshot(
        state = GameState.TITLE,
        loopIndex = 0,
        maxUnlockedLoop = initialSave.loopIndex,
        saveData = initialSave,
        dustParticles = createInitialDust(),
        rainStreaks = createInitialRain()
    )

    private var strings = GameStrings(initialSave.settings.language)

    // Internal simulation accumulators
    private var playerX = CorridorMap.ZONE_SPAWN_X
    private var playerFacing = 1f
    private var walkPhase = 0f
    private var stepAccum = 0f
    private var footstepPulse = 0
    private var dripTimer = 2.1f
    private var dripPulse = 0
    private var lightningTimer = 6.5f
    private var lightningFlash = 0f
    private var transitionTargetLoop: Int? = null
    private var transitionPhase = 0f // 0 idle, >0 fading out then in
    private var transitionToEnding = false
    private var loopCompletedFlag = false
    private var silencePassedLoop2 = false
    private var silenceTimer = 0f
    private var loudExposureTimer = 0f
    private var falseExitTriggered = false
    private var finalKeyFound = false
    private var lastInteractConsumed = false
    private var hapticPulse = 0
    private var hapticHeavy = false
    private var subtitleTimer = 0f
    private var radioEventTimer = 0f
    private var jumpscareTimer = 0f
    private var lisaWarningPlayed = false

    private val props = listOf(
        InteractableProp(PropType.SPAWN_DOOR, CorridorMap.ZONE_SPAWN_X - 40f, 65f),
        InteractableProp(PropType.WINDOW, CorridorMap.ZONE_WINDOW_X, 78f),
        InteractableProp(PropType.RADIO, CorridorMap.ZONE_RADIO_X, 78f),
        InteractableProp(PropType.CLOCK, CorridorMap.ZONE_CLOCK_X, 68f),
        InteractableProp(PropType.PAPER_BAG, CorridorMap.ZONE_BAG_X, 72f),
        InteractableProp(PropType.PORTRAIT, CorridorMap.ZONE_PORTRAIT_X, 76f),
        InteractableProp(PropType.PHONE, CorridorMap.ZONE_PHONE_X, 78f),
        InteractableProp(PropType.CRIB, CorridorMap.ZONE_CRIB_X, 76f),
        InteractableProp(PropType.BATHROOM, CorridorMap.ZONE_BATHROOM_X, 86f),
        InteractableProp(PropType.EXIT_DOOR, CorridorMap.ZONE_EXIT_X, 92f)
    )

    private var dust = createInitialDust().toMutableList()
    private var rain = createInitialRain().toMutableList()

    fun currentSnapshot(): GameSnapshot = snapshot

    fun strings(): GameStrings = strings

    fun startGame(loopIndex: Int) {
        val target = loopIndex.coerceIn(0, 4)
        transitionTargetLoop = null
        transitionPhase = 0f
        transitionToEnding = false
        setupLoop(target, announce = true)
        snapshot = snapshot.copy(
            state = GameState.LOOP_ACTIVE,
            previousPlayState = GameState.LOOP_ACTIVE,
            showJournal = false,
            showOptions = false
        )
    }

    fun togglePause() {
        when (snapshot.state) {
            GameState.LOOP_ACTIVE, GameState.RADIO_EVENT, GameState.STALK_TENSION -> {
                snapshot = snapshot.copy(
                    previousPlayState = snapshot.state,
                    state = GameState.PAUSE,
                    showJournal = false,
                    showOptions = false
                )
            }
            GameState.PAUSE -> {
                if (snapshot.showOptions || snapshot.showJournal) {
                    snapshot = snapshot.copy(showOptions = false, showJournal = false)
                } else {
                    snapshot = snapshot.copy(state = snapshot.previousPlayState)
                }
            }
            else -> Unit
        }
    }

    fun openJournal() {
        if (snapshot.state == GameState.PAUSE) {
            snapshot = snapshot.copy(showJournal = true, showOptions = false)
        } else if (snapshot.state in listOf(GameState.LOOP_ACTIVE, GameState.RADIO_EVENT, GameState.STALK_TENSION)) {
            snapshot = snapshot.copy(
                previousPlayState = snapshot.state,
                state = GameState.PAUSE,
                showJournal = true,
                showOptions = false
            )
        }
    }

    fun openOptions() {
        if (snapshot.state == GameState.PAUSE) {
            snapshot = snapshot.copy(showOptions = true, showJournal = false)
        } else if (snapshot.state == GameState.TITLE) {
            snapshot = snapshot.copy(showOptions = true, showJournal = false)
        }
    }

    fun closeSubOverlay() {
        snapshot = snapshot.copy(showJournal = false, showOptions = false)
    }

    fun restartCurrentLoop() {
        setupLoop(snapshot.loopIndex, announce = true)
        snapshot = snapshot.copy(
            state = GameState.LOOP_ACTIVE,
            previousPlayState = GameState.LOOP_ACTIVE,
            showJournal = false,
            showOptions = false
        )
    }

    fun returnToTitle() {
        transitionTargetLoop = null
        transitionToEnding = false
        transitionPhase = 0f
        snapshot = snapshot.copy(
            state = GameState.TITLE,
            showJournal = false,
            showOptions = false,
            tension = 0f,
            lisaVisible = false,
            subtitleText = "",
            subtitleTimer = 0f
        )
    }

    fun updateSettings(newSettings: GameSettings) {
        val oldLang = snapshot.saveData.settings.language
        val updatedSave = snapshot.saveData.copy(settings = newSettings)
        if (oldLang != newSettings.language) {
            strings = GameStrings(newSettings.language)
        }
        snapshot = snapshot.copy(saveData = updatedSave)
        onPersistSave(updatedSave)
    }

    fun updateExternalControllerStatus(connected: Boolean) {
        if (snapshot.externalControllerConnected != connected) {
            snapshot = snapshot.copy(externalControllerConnected = connected)
        }
    }

    fun updateMicTelemetry(
        rms: Float,
        fallbackActive: Boolean,
        permissionGranted: Boolean,
        waveform: List<Float>
    ) {
        snapshot = snapshot.copy(
            noiseRms = rms,
            micFallbackActive = fallbackActive,
            micPermissionGranted = permissionGranted,
            micWaveform = waveform
        )
    }

    fun toggleFlashlight() {
        val next = !snapshot.flashlightOn
        triggerHaptic(heavy = false)
        snapshot = snapshot.copy(flashlightOn = next)
    }

    private fun triggerHaptic(heavy: Boolean) {
        hapticPulse++
        hapticHeavy = heavy
    }

    private fun showSubtitle(text: String, tone: SubtitleTone, duration: Float = 4.2f) {
        subtitleTimer = duration
        snapshot = snapshot.copy(
            subtitleText = text,
            subtitleAccent = tone,
            subtitleTimer = duration
        )
    }

    private fun setupLoop(loopIdx: Int, announce: Boolean) {
        playerX = CorridorMap.ZONE_SPAWN_X
        playerFacing = 1f
        walkPhase = 0f
        stepAccum = 0f
        loopCompletedFlag = false
        silencePassedLoop2 = false
        silenceTimer = 0f
        loudExposureTimer = 0f
        falseExitTriggered = false
        finalKeyFound = false
        lisaWarningPlayed = false
        radioEventTimer = 0f
        jumpscareTimer = 0f

        val nextMax = maxOf(snapshot.maxUnlockedLoop, loopIdx)
        if (nextMax != snapshot.saveData.loopIndex) {
            val saved = snapshot.saveData.copy(loopIndex = nextMax)
            snapshot = snapshot.copy(saveData = saved, maxUnlockedLoop = nextMax)
            onPersistSave(saved)
        }

        val exitOpen = when (loopIdx) {
            3 -> 0.34f // False exit ajar glowing red
            else -> 0f
        }

        snapshot = snapshot.copy(
            loopIndex = loopIdx,
            maxUnlockedLoop = nextMax,
            loopTime = 0f,
            playerX = playerX,
            playerFacing = playerFacing,
            playerSpeedNorm = 0f,
            walkPhase = 0f,
            cameraX = 0f,
            tension = when (loopIdx) {
                0 -> 0.08f
                1 -> 0.20f
                2 -> 0.36f
                3 -> 0.45f
                else -> 0.32f
            },
            silenceProgress = 0f,
            radioListened = false,
            phoneAnswered = false,
            phoneRinging = loopIdx == 4,
            bathroomInspected = false,
            portraitAltered = loopIdx >= 1,
            exitDoorOpenAmount = exitOpen,
            lisaVisible = loopIdx == 2 || loopIdx == 3,
            lisaX = if (loopIdx == 2) 1190f else 1420f,
            lisaAlpha = if (loopIdx == 2) 0.55f else 0.0f,
            lisaAtCorner = loopIdx == 2,
            lisaEyeGlow = if (loopIdx >= 2) 0.8f else 0f,
            jumpscareTimer = 0f,
            jumpscareStatic = 0f,
            radioChatterActive = false
        )

        if (announce) {
            showSubtitle(strings.loopIntro(loopIdx), SubtitleTone.SYSTEM, 5.2f)
        }
    }

    /**
     * Fixed-timestep update called every frame (rawDt clamped <= 0.05s per Section 12).
     */
    fun tick(rawDt: Float, input: PlayerInput) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        val totalTime = snapshot.elapsedTime + dt

        // Ambient particles & rain animate gently even on Title screen
        updateParticles(dt)
        updateRain(dt)

        // Subtle lightning flash
        lightningTimer -= dt
        if (lightningTimer <= 0f) {
            lightningFlash = 0.72f
            lightningTimer = 7.5f + rng.nextFloat() * 9.5f
        }
        lightningFlash = (lightningFlash - dt * 2.4f).coerceAtLeast(0f)

        // Bulb flicker logic intensifies by loop
        val baseBulb = when (snapshot.loopIndex) {
            0 -> 0.96f
            1 -> 0.90f
            2 -> if (sin(totalTime * 19.0) > 0.78) 0.32f else 0.86f
            3 -> if (sin(totalTime * 11.0) > 0.82) 0.25f else 0.72f
            else -> if (sin(totalTime * 7.0) > 0.88) 0.45f else 0.92f
        }
        val bulbFlicker = (baseBulb + (rng.nextFloat() - 0.5f) * 0.05f).coerceIn(0.18f, 1f)
        val bathFlicker = if (sin(totalTime * 14.3 + 1.2) > 0.84) 0.22f else 0.92f

        if (snapshot.state == GameState.PAUSE || snapshot.state == GameState.TITLE ||
            snapshot.state == GameState.BOOT || snapshot.state == GameState.ENDING
        ) {
            snapshot = snapshot.copy(
                elapsedTime = totalTime,
                dustParticles = dust.toList(),
                rainStreaks = rain.toList(),
                lightningFlash = lightningFlash,
                bulbFlicker = bulbFlicker,
                bathLightFlicker = bathFlicker,
                hasHapticPulse = hapticPulse,
                hapticHeavy = hapticHeavy
            )
            return
        }

        // Subtitle decay
        if (subtitleTimer > 0f) {
            subtitleTimer = (subtitleTimer - dt).coerceAtLeast(0f)
            if (subtitleTimer <= 0f && snapshot.subtitleText.isNotEmpty()) {
                snapshot = snapshot.copy(subtitleText = "", subtitleTimer = 0f)
            }
        }

        // Handle Jumpscare state (strict max 1.15s cap per Section 13)
        if (snapshot.state == GameState.JUMPSCARE) {
            jumpscareTimer += dt
            val staticPower = (1f - (jumpscareTimer / CorridorMap.JUMPSCARE_MAX_DURATION)).coerceIn(0f, 1f)
            if (jumpscareTimer >= CorridorMap.JUMPSCARE_MAX_DURATION) {
                setupLoop(snapshot.loopIndex, announce = true)
                snapshot = snapshot.copy(
                    state = GameState.LOOP_ACTIVE,
                    transitionAlpha = 0.85f,
                    jumpscareStatic = 0f,
                    jumpscareTimer = 0f
                )
            } else {
                snapshot = snapshot.copy(
                    elapsedTime = totalTime,
                    jumpscareTimer = jumpscareTimer,
                    jumpscareStatic = staticPower,
                    shakeIntensity = 14f * staticPower,
                    hasHapticPulse = hapticPulse,
                    hapticHeavy = hapticHeavy
                )
            }
            return
        }

        // Handle smooth black loop transition
        if (transitionTargetLoop != null || transitionToEnding) {
            transitionPhase += dt * 1.45f
            val alpha = when {
                transitionPhase < 0.5f -> (transitionPhase * 2f).coerceIn(0f, 1f)
                else -> ((1f - transitionPhase) * 2f).coerceIn(0f, 1f)
            }
            if (transitionPhase >= 0.5f && transitionTargetLoop != null) {
                val target = transitionTargetLoop!!
                transitionTargetLoop = null
                setupLoop(target, announce = true)
                snapshot = snapshot.copy(state = GameState.LOOP_ACTIVE)
            } else if (transitionPhase >= 0.5f && transitionToEnding) {
                transitionToEnding = false
                val endings = snapshot.saveData.endingsUnlocked + "awakening"
                val saved = snapshot.saveData.copy(loopIndex = 4, endingsUnlocked = endings)
                onPersistSave(saved)
                snapshot = snapshot.copy(
                    state = GameState.ENDING,
                    saveData = saved,
                    transitionAlpha = 0f,
                    exitDoorOpenAmount = 1f,
                    tension = 0f,
                    lisaVisible = false
                )
                return
            }
            if (transitionPhase >= 1f) {
                transitionPhase = 0f
            }
            snapshot = snapshot.copy(
                elapsedTime = totalTime,
                transitionAlpha = alpha,
                dustParticles = dust.toList(),
                rainStreaks = rain.toList(),
                lightningFlash = lightningFlash,
                bulbFlicker = bulbFlicker,
                bathLightFlicker = bathFlicker
            )
            return
        }

        // Decay transition flash if returning from jumpscare
        val nextTransitionAlpha = (snapshot.transitionAlpha - dt * 1.8f).coerceAtLeast(0f)

        // Radio event auto-release timer
        var curState = snapshot.state
        if (curState == GameState.RADIO_EVENT) {
            radioEventTimer -= dt
            if (radioEventTimer <= 0f) {
                curState = GameState.LOOP_ACTIVE
            }
        }

        // Process deadzone radial movement
        val rawMoveX = input.moveX
        val mag = abs(rawMoveX)
        val moveX = if (mag < CorridorMap.DEADZONE) 0f else rawMoveX.coerceIn(-1f, 1f)

        val crouching = input.crouch
        val holdingBreath = input.holdBreath
        val sprinting = input.sprint && !crouching && !holdingBreath && abs(moveX) > 0.25f
        val focusing = input.focus

        val speed = when {
            curState == GameState.RADIO_EVENT -> 22f // Slow eerie drift during broadcast
            crouching -> 95f
            holdingBreath -> 108f
            sprinting -> 270f
            focusing -> 115f
            else -> 165f
        }

        val prevX = playerX
        playerX = (playerX + moveX * speed * dt).coerceIn(
            CorridorMap.PLAYER_MIN_X,
            CorridorMap.PLAYER_MAX_X
        )
        if (abs(moveX) > 0.08f) {
            playerFacing = if (moveX > 0f) 1f else -1f
        }
        val actualSpeedNorm = (abs(playerX - prevX) / (270f * dt.coerceAtLeast(0.001f))).coerceIn(0f, 1f)

        if (actualSpeedNorm > 0.08f) {
            val phaseSpeed = if (sprinting) 11.5f else if (crouching) 4.8f else 7.4f
            walkPhase += dt * phaseSpeed
            stepAccum += dt * (if (sprinting) 3.2f else if (crouching) 1.3f else 2.0f)
            if (stepAccum >= 1f) {
                stepAccum -= 1f
                footstepPulse++
                if (sprinting) triggerHaptic(heavy = false)
            }
        } else {
            // Subtle breathing sway
            walkPhase += dt * 0.4f
        }

        // Bathroom water drip timer
        dripTimer -= dt
        if (dripTimer <= 0f) {
            dripPulse++
            dripTimer = if (playerX > 1050f) 1.6f + rng.nextFloat() * 1.4f else 3.2f + rng.nextFloat() * 2.2f
        }

        // Camera smooth follow with look-ahead & zoom focus
        val targetCam = (playerX - CorridorMap.LOGICAL_WIDTH * 0.42f + playerFacing * 70f)
            .coerceIn(0f, CorridorMap.TOTAL_CORRIDOR_LENGTH - CorridorMap.LOGICAL_WIDTH)
        val camX = snapshot.cameraX + (targetCam - snapshot.cameraX) * (dt * 4.5f).coerceAtMost(1f)
        val targetZoom = if (focusing) 1.18f else 1.0f
        val zoom = snapshot.zoomFactor + (targetZoom - snapshot.zoomFactor) * (dt * 5f).coerceAtMost(1f)

        // Nearby interactable prop detection
        val activeProp = props
            .filter { abs(it.x - playerX) <= it.radius }
            .minByOrNull { abs(it.x - playerX) }
            ?.type

        val inCorner = playerX >= CorridorMap.ZONE_CORNER_START

        // Evaluate noise level (real mic RMS OR movement/button)
        val settings = snapshot.saveData.settings
        val micLoud = settings.micEnabled &&
            !snapshot.micFallbackActive &&
            snapshot.noiseRms > settings.micThreshold &&
            !holdingBreath
        val stepLoud = sprinting && inCorner
        val isTooLoud = micLoud || stepLoud

        // Loop-specific dynamic storytelling & tension
        var tension = snapshot.tension
        var lisaVisible = snapshot.lisaVisible
        var lisaX = snapshot.lisaX
        var lisaAlpha = snapshot.lisaAlpha
        var lisaEyeGlow = snapshot.lisaEyeGlow
        var lisaJitter = 0f
        var phoneRinging = snapshot.phoneRinging
        var exitOpen = snapshot.exitDoorOpenAmount
        var bagTwitch = (sin(totalTime * 6.5).toFloat().coerceAtLeast(0f)) *
            if (abs(playerX - CorridorMap.ZONE_BAG_X) < 220f) 1f else 0.25f

        when (snapshot.loopIndex) {
            0 -> {
                val targetTension = 0.08f + (playerX / CorridorMap.TOTAL_CORRIDOR_LENGTH) * 0.24f
                tension += (targetTension - tension) * dt * 1.2f
                lisaVisible = false
                // Ambient first sight at far end if player walks straight to exit
                if (playerX > 1360f && !loopCompletedFlag) {
                    lisaVisible = true
                    lisaAlpha = 0.35f
                    lisaX = 1140f
                }
            }
            1 -> {
                val targetTension = 0.22f + if (inCorner) 0.28f else 0f
                tension += (targetTension - tension) * dt * 1.5f
                if (!snapshot.phoneAnswered && playerX > 920f && !phoneRinging) {
                    phoneRinging = true
                }
                if (snapshot.bathroomInspected) {
                    lisaVisible = true
                    lisaX = 1170f
                    lisaAlpha = (sin(totalTime * 3.0).toFloat() * 0.5f + 0.5f) * 0.55f
                    lisaEyeGlow = 0.7f
                }
            }
            2 -> {
                // Stalk / Silence challenge at the L-corner
                if (inCorner && !silencePassedLoop2) {
                    curState = GameState.STALK_TENSION
                    lisaVisible = true
                    lisaX = 1265f
                    lisaAlpha = 0.85f
                    lisaEyeGlow = 1f
                    lisaJitter = if (isTooLoud) 8f else 2.2f
                    if (!lisaWarningPlayed) {
                        lisaWarningPlayed = true
                        showSubtitle(strings.stalkWarning, SubtitleTone.WARNING, 4.0f)
                        triggerHaptic(heavy = true)
                    }

                    if (holdingBreath || (!snapshot.micFallbackActive && snapshot.noiseRms < settings.micThreshold && !sprinting)) {
                        silenceTimer += dt
                        loudExposureTimer = (loudExposureTimer - dt * 1.5f).coerceAtLeast(0f)
                        tension = (tension + (0.62f - tension) * dt).coerceIn(0f, 1f)
                        if (silenceTimer >= 2.2f) {
                            silencePassedLoop2 = true
                            loopCompletedFlag = true
                            lisaAlpha = 0.08f
                            lisaVisible = false
                            curState = GameState.LOOP_ACTIVE
                            showSubtitle(strings.silencePassed, SubtitleTone.SYSTEM, 3.8f)
                            triggerHaptic(heavy = false)
                        }
                    } else if (isTooLoud || (!holdingBreath && playerX > 1130f)) {
                        loudExposureTimer += dt * (if (isTooLoud) 1.65f else 0.75f)
                        tension = (tension + dt * 0.45f).coerceIn(0f, 1f)
                        if (loudExposureTimer > 1.85f) {
                            triggerJumpscare()
                            return
                        } else if (loudExposureTimer > 0.75f && subtitleTimer <= 0.2f) {
                            showSubtitle(strings.exitSilenceWarning, SubtitleTone.WARNING, 2.0f)
                        }
                    }
                } else if (!silencePassedLoop2) {
                    lisaVisible = true
                    lisaX = 1220f
                    lisaAlpha = 0.48f
                    tension += (0.38f - tension) * dt
                } else {
                    tension += (0.28f - tension) * dt
                    lisaVisible = false
                }
            }
            3 -> {
                // False exit glowing red
                exitOpen = 0.34f + sin(totalTime * 2.2).toFloat() * 0.04f
                lisaVisible = true
                lisaX = if (playerX > 900f) playerX - 310f else 1170f
                lisaAlpha = if (playerX > 900f) 0.42f else 0.25f
                lisaEyeGlow = 0.9f
                tension += ((0.44f + (playerX / CorridorMap.TOTAL_CORRIDOR_LENGTH) * 0.35f) - tension) * dt
                // Walking right into the red glowing doorway springs the false-exit rewind
                if (playerX > 1425f && !falseExitTriggered) {
                    falseExitTriggered = true
                    triggerHaptic(heavy = true)
                    showSubtitle(strings.falseExitSub, SubtitleTone.WARNING, 2.6f)
                    transitionTargetLoop = 4
                    transitionPhase = 0.01f
                }
            }
            else -> {
                // Final loop: ring phone -> bathroom key -> open exit
                phoneRinging = !snapshot.phoneAnswered
                if (finalKeyFound && snapshot.phoneAnswered) {
                    exitOpen = (exitOpen + dt * 0.32f).coerceAtMost(0.92f)
                    tension += (0.14f - tension) * dt
                    lisaVisible = false
                } else {
                    tension += (0.34f - tension) * dt
                    lisaVisible = !finalKeyFound
                    lisaX = 1410f
                    lisaAlpha = 0.24f
                    lisaEyeGlow = 0.55f
                }
            }
        }

        // Interaction handling (edge-triggered so holding [USAR] doesn't spam)
        val interactEdge = input.interactPressed && !lastInteractConsumed
        lastInteractConsumed = input.interactPressed
        if (interactEdge && activeProp != null) {
            handleInteract(activeProp)
        }

        val clockOffset = when (snapshot.loopIndex) {
            0 -> 0f
            1 -> -totalTime * 0.12f
            2 -> -totalTime * 0.85f
            3 -> -totalTime * 1.9f
            else -> 0f
        }

        val shake = (tension * tension * 3.8f) + if (sprinting) 1.6f else 0f

        snapshot = snapshot.copy(
            state = curState,
            elapsedTime = totalTime,
            loopTime = snapshot.loopTime + dt,
            playerX = playerX,
            playerFacing = playerFacing,
            playerSpeedNorm = actualSpeedNorm,
            walkPhase = walkPhase,
            isCrouching = crouching,
            isSprinting = sprinting,
            isFocusing = focusing,
            isHoldingBreath = holdingBreath,
            flashlightFlicker = if (snapshot.loopIndex == 2 && isTooLoud) 0.35f else bulbFlicker,
            cameraX = camX,
            zoomFactor = zoom,
            shakeIntensity = shake,
            tension = tension.coerceIn(0f, 1f),
            silenceProgress = (silenceTimer / 2.2f).coerceIn(0f, 1f),
            phoneRinging = phoneRinging,
            bagTwitch = bagTwitch,
            lightningFlash = lightningFlash,
            bulbFlicker = bulbFlicker,
            bathLightFlicker = bathFlicker,
            exitDoorOpenAmount = exitOpen,
            transitionAlpha = nextTransitionAlpha,
            clockAngleOffset = clockOffset,
            lisaVisible = lisaVisible,
            lisaX = lisaX,
            lisaAlpha = lisaAlpha,
            lisaEyeGlow = lisaEyeGlow,
            lisaJitter = lisaJitter,
            isTooLoud = isTooLoud,
            inCornerReverb = inCorner,
            footstepPulse = footstepPulse,
            dripPulse = dripPulse,
            radioChatterActive = radioEventTimer > 0f,
            activeProp = activeProp,
            radioEventTimer = radioEventTimer.coerceAtLeast(0f),
            dustParticles = dust.toList(),
            rainStreaks = rain.toList(),
            hasHapticPulse = hapticPulse,
            hapticHeavy = hapticHeavy
        )
    }

    private fun handleInteract(prop: PropType) {
        triggerHaptic(heavy = false)
        when (prop) {
            PropType.SPAWN_DOOR -> showSubtitle(strings.spawnDoorLocked, SubtitleTone.NORMAL, 3.0f)
            PropType.WINDOW -> showSubtitle(strings.windowSubtitle, SubtitleTone.NORMAL, 3.8f)
            PropType.CLOCK -> {
                val msg = if (snapshot.loopIndex == 0) strings.clockStopped else strings.clockBackward
                showSubtitle(msg, SubtitleTone.NORMAL, 3.8f)
            }
            PropType.PAPER_BAG -> {
                val msg = if (snapshot.loopIndex >= 2) strings.bagHint else strings.bagSubtitle
                showSubtitle(msg, SubtitleTone.WHISPER, 4.0f)
            }
            PropType.PORTRAIT -> {
                val msg = if (snapshot.portraitAltered) strings.portraitAltered else strings.portraitNormal
                showSubtitle(msg, SubtitleTone.NORMAL, 3.8f)
            }
            PropType.CRIB -> showSubtitle(strings.cribSubtitle, SubtitleTone.WHISPER, 3.8f)
            PropType.RADIO -> {
                val msg = when (snapshot.loopIndex) {
                    0 -> strings.radioLoop0
                    1 -> strings.radioLoop1
                    2 -> strings.radioLoop2
                    3 -> strings.radioLoop3
                    else -> strings.radioLoopFinal
                }
                radioEventTimer = 5.0f
                if (snapshot.loopIndex == 0) loopCompletedFlag = true
                snapshot = snapshot.copy(
                    state = GameState.RADIO_EVENT,
                    radioListened = true,
                    radioEventTimer = 5.0f
                )
                showSubtitle(msg, SubtitleTone.RADIO, 5.2f)
            }
            PropType.PHONE -> {
                when (snapshot.loopIndex) {
                    1 -> {
                        snapshot = snapshot.copy(phoneAnswered = true, phoneRinging = false)
                        showSubtitle(strings.phoneLoop1, SubtitleTone.WHISPER, 4.8f)
                        radioEventTimer = 3.2f
                    }
                    4 -> {
                        snapshot = snapshot.copy(phoneAnswered = true, phoneRinging = false)
                        loopCompletedFlag = finalKeyFound
                        showSubtitle(strings.phoneFinal, SubtitleTone.RADIO, 5.0f)
                        triggerHaptic(heavy = true)
                    }
                    else -> showSubtitle(strings.phoneDead, SubtitleTone.NORMAL, 3.0f)
                }
            }
            PropType.BATHROOM -> {
                snapshot = snapshot.copy(bathroomInspected = true)
                when (snapshot.loopIndex) {
                    0 -> showSubtitle(strings.bathLoop0, SubtitleTone.NORMAL, 3.8f)
                    1 -> {
                        loopCompletedFlag = true
                        showSubtitle(strings.bathLoop1, SubtitleTone.WHISPER, 4.5f)
                        triggerHaptic(heavy = true)
                    }
                    4 -> {
                        finalKeyFound = true
                        loopCompletedFlag = snapshot.phoneAnswered
                        showSubtitle(strings.bathLoopFinal, SubtitleTone.SYSTEM, 4.8f)
                        triggerHaptic(heavy = false)
                    }
                    else -> showSubtitle(strings.bathLoop0, SubtitleTone.NORMAL, 3.5f)
                }
            }
            PropType.EXIT_DOOR -> {
                when (snapshot.loopIndex) {
                    0 -> {
                        advanceToLoop(1)
                    }
                    1 -> {
                        if (loopCompletedFlag || snapshot.bathroomInspected || snapshot.phoneAnswered) {
                            advanceToLoop(2)
                        } else {
                            showSubtitle(strings.exitLocked, SubtitleTone.NORMAL, 3.4f)
                        }
                    }
                    2 -> {
                        if (silencePassedLoop2) {
                            advanceToLoop(3)
                        } else {
                            showSubtitle(strings.exitSilenceWarning, SubtitleTone.WARNING, 3.4f)
                        }
                    }
                    3 -> {
                        falseExitTriggered = true
                        showSubtitle(strings.falseExitSub, SubtitleTone.WARNING, 2.5f)
                        triggerHaptic(heavy = true)
                        transitionTargetLoop = 4
                        transitionPhase = 0.01f
                    }
                    else -> {
                        if (snapshot.phoneAnswered && finalKeyFound) {
                            showSubtitle(strings.exitOpening, SubtitleTone.SYSTEM, 3.5f)
                            transitionToEnding = true
                            transitionPhase = 0.01f
                        } else {
                            showSubtitle(strings.exitLocked, SubtitleTone.NORMAL, 3.5f)
                        }
                    }
                }
            }
        }
    }

    private fun advanceToLoop(nextLoop: Int) {
        triggerHaptic(heavy = false)
        transitionTargetLoop = nextLoop
        transitionPhase = 0.01f
    }

    private fun triggerJumpscare() {
        jumpscareTimer = 0f
        triggerHaptic(heavy = true)
        snapshot = snapshot.copy(
            state = GameState.JUMPSCARE,
            jumpscareTimer = 0f,
            jumpscareStatic = 1f,
            lisaVisible = true,
            lisaAlpha = 1f
        )
    }

    private fun createInitialDust(): List<DustParticle> {
        return List(64) {
            DustParticle(
                x = rng.nextFloat() * CorridorMap.TOTAL_CORRIDOR_LENGTH,
                y = 140f + rng.nextFloat() * (CorridorMap.FLOOR_Y - 150f),
                vx = (rng.nextFloat() - 0.5f) * 14f,
                vy = (rng.nextFloat() - 0.35f) * 10f,
                size = 1.2f + rng.nextFloat() * 2.4f,
                alpha = 0.14f + rng.nextFloat() * 0.42f
            )
        }
    }

    private fun createInitialRain(): List<RainStreak> {
        return List(34) {
            RainStreak(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 1.1f + rng.nextFloat() * 1.4f,
                length = 0.08f + rng.nextFloat() * 0.11f
            )
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in dust.indices) {
            val p = dust[i]
            var nx = p.x + p.vx * dt
            var ny = p.y + p.vy * dt
            if (nx < 0f) nx = CorridorMap.TOTAL_CORRIDOR_LENGTH
            if (nx > CorridorMap.TOTAL_CORRIDOR_LENGTH) nx = 0f
            if (ny < 120f) ny = CorridorMap.FLOOR_Y - 20f
            if (ny > CorridorMap.FLOOR_Y - 10f) ny = 130f
            dust[i] = p.copy(x = nx, y = ny)
        }
    }

    private fun updateRain(dt: Float) {
        for (i in rain.indices) {
            val r = rain[i]
            var ny = r.y + r.speed * dt
            var nx = r.x - r.speed * 0.12f * dt
            if (ny > 1.1f) {
                ny = -0.15f
                nx = rng.nextFloat() * 1.15f
            }
            if (nx < -0.1f) nx = 1.05f
            rain[i] = r.copy(x = nx, y = ny)
        }
    }
}
