package com.example.game

import androidx.compose.runtime.Immutable

/**
 * Explicit Finite State Machine matching Section 13 of the design specification.
 */
enum class GameState {
    BOOT,
    TITLE,
    LOOP_ACTIVE,
    RADIO_EVENT,
    STALK_TENSION,
    JUMPSCARE,
    PAUSE,
    ENDING
}

/**
 * Persistent settings matching the JSON schema in Section 18 (pt2d_save_v1).
 */
@Immutable
data class GameSettings(
    val masterVol: Float = 0.8f,
    val ambVol: Float = 0.7f,
    val radioVol: Float = 0.8f,
    val sfxVol: Float = 0.9f,
    val brightness: Float = 1.0f,
    val crtEffect: Boolean = true,
    val fpsCap: Int = 60,
    val touchOpacity: Float = 0.70f,
    val touchScale: Float = 1.0f,
    val vibration: Boolean = true,
    val micEnabled: Boolean = true,
    val micThreshold: Float = 0.15f,
    val subtitles: Boolean = true,
    val visualNoiseMeter: Boolean = true,
    val wakeLock: Boolean = true,
    val autoHideTouchOnGamepad: Boolean = true,
    val language: String = "es"
)

@Immutable
data class SaveData(
    val version: Int = 1,
    val loopIndex: Int = 0,
    val endingsUnlocked: Set<String> = emptySet(),
    val settings: GameSettings = GameSettings()
)

/**
 * Normalized logical corridor zones (0.0..1.0 along corridor X axis).
 * Virtual coordinate space: 1280x720 logical 16:9 aspect-fit corridor.
 */
object CorridorMap {
    const val LOGICAL_WIDTH = 1280f
    const val LOGICAL_HEIGHT = 720f
    const val TOTAL_CORRIDOR_LENGTH = 1600f // Extended scrollable horizontal span inside viewport
    const val FLOOR_Y = 568f

    const val PLAYER_MIN_X = 70f
    const val PLAYER_MAX_X = 1520f

    const val ZONE_SPAWN_X = 150f
    const val ZONE_WINDOW_X = 415f
    const val ZONE_RADIO_X = 590f
    const val ZONE_CLOCK_X = 710f
    const val ZONE_BAG_X = 845f
    const val ZONE_PORTRAIT_X = 965f
    const val ZONE_CORNER_START = 1020f
    const val ZONE_PHONE_X = 1110f
    const val ZONE_CRIB_X = 1215f
    const val ZONE_BATHROOM_X = 1315f
    const val ZONE_EXIT_X = 1485f

    const val MAX_PARTICLES = 110
    const val JUMPSCARE_MAX_DURATION = 1.15f
    const val DEADZONE = 0.15f
}

enum class PropType {
    SPAWN_DOOR,
    WINDOW,
    RADIO,
    CLOCK,
    PAPER_BAG,
    PORTRAIT,
    PHONE,
    CRIB,
    BATHROOM,
    EXIT_DOOR
}

@Immutable
data class InteractableProp(
    val type: PropType,
    val x: Float,
    val radius: Float = 86f
)

@Immutable
data class PlayerInput(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprint: Boolean = false,
    val focus: Boolean = false,
    val crouch: Boolean = false,
    val holdBreath: Boolean = false,
    val interactPressed: Boolean = false,
    val externalDeviceActive: Boolean = false
)

@Immutable
data class DustParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val alpha: Float
)

@Immutable
data class RainStreak(
    val x: Float, // 0..1 relative to window pane
    val y: Float,
    val speed: Float,
    val length: Float
)

@Immutable
data class JournalEntry(
    val loopIndex: Int,
    val titleKey: String,
    val textKey: String,
    val unlocked: Boolean
)

/**
 * Snapshot passed to Compose UI / Canvas every frame without mutating internal simulation state.
 */
@Immutable
data class GameSnapshot(
    val state: GameState = GameState.BOOT,
    val previousPlayState: GameState = GameState.LOOP_ACTIVE,
    val loopIndex: Int = 0, // 0..4 (Loop 0..3 + Loop 4 Final)
    val maxUnlockedLoop: Int = 0,
    val elapsedTime: Float = 0f,
    val loopTime: Float = 0f,

    // Player & Camera
    val playerX: Float = CorridorMap.ZONE_SPAWN_X,
    val playerFacing: Float = 1f, // 1f = right, -1f = left
    val playerSpeedNorm: Float = 0f,
    val walkPhase: Float = 0f,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isFocusing: Boolean = false,
    val isHoldingBreath: Boolean = false,
    val flashlightOn: Boolean = true,
    val flashlightFlicker: Float = 1f,
    val cameraX: Float = 0f,
    val zoomFactor: Float = 1f,
    val shakeIntensity: Float = 0f,

    // World & Loop events
    val tension: Float = 0f, // 0..1
    val silenceProgress: Float = 0f, // 0..1 for Loop 2 hold-breath challenge
    val radioListened: Boolean = false,
    val phoneAnswered: Boolean = false,
    val phoneRinging: Boolean = false,
    val bathroomInspected: Boolean = false,
    val portraitAltered: Boolean = false,
    val bagTwitch: Float = 0f,
    val lightningFlash: Float = 0f,
    val bulbFlicker: Float = 1f,
    val bathLightFlicker: Float = 1f,
    val exitDoorOpenAmount: Float = 0f, // 0 closed, 0.35 ajar (loop 3), 1.0 open (ending)
    val transitionAlpha: Float = 0f, // black blink/fade between loops
    val clockAngleOffset: Float = 0f,

    // Lisa entity
    val lisaVisible: Boolean = false,
    val lisaX: Float = 1180f,
    val lisaAlpha: Float = 0f,
    val lisaAtCorner: Boolean = false,
    val lisaEyeGlow: Float = 0f,
    val lisaJitter: Float = 0f,

    // Jumpscare
    val jumpscareTimer: Float = 0f,
    val jumpscareStatic: Float = 0f,

    // Audio & Mic telemetry
    val noiseRms: Float = 0f,
    val micFallbackActive: Boolean = true,
    val micPermissionGranted: Boolean = false,
    val micWaveform: List<Float> = List(24) { 0.08f },
    val isTooLoud: Boolean = false,
    val inCornerReverb: Boolean = false,
    val footstepPulse: Int = 0,
    val dripPulse: Int = 0,
    val radioChatterActive: Boolean = false,

    // Interaction & Subtitles
    val activeProp: PropType? = null,
    val subtitleText: String = "",
    val subtitleAccent: SubtitleTone = SubtitleTone.NORMAL,
    val subtitleTimer: Float = 0f,
    val radioEventTimer: Float = 0f,

    // Particles
    val dustParticles: List<DustParticle> = emptyList(),
    val rainStreaks: List<RainStreak> = emptyList(),

    // Persistence & UI toggles
    val saveData: SaveData = SaveData(),
    val showJournal: Boolean = false,
    val showOptions: Boolean = false,
    val externalControllerConnected: Boolean = false,
    val hasHapticPulse: Int = 0,
    val hapticHeavy: Boolean = false,
    val endingTriggeredId: String = "awakening"
)

enum class SubtitleTone {
    NORMAL,
    RADIO,
    WHISPER,
    WARNING,
    SYSTEM
}
