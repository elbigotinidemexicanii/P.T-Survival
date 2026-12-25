package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.CorridorCanvas
import com.example.game.CorridorMap
import com.example.game.GameEngine
import com.example.game.GameState
import com.example.game.MicMonitor
import com.example.game.PlayerInput
import com.example.game.ProceduralAudioEngine
import com.example.game.SaveRepository
import com.example.ui.EndingOverlay
import com.example.ui.GameHudOverlay
import com.example.ui.JournalOverlay
import com.example.ui.OptionsOverlay
import com.example.ui.PauseMenuOverlay
import com.example.ui.TitleScreenOverlay
import com.example.ui.theme.PT2DTheme
import kotlin.math.abs
import kotlin.random.Random

/**
 * Full-screen landscape immersive host wiring GameEngine, ProceduralAudioEngine,
 * optional MicMonitor (RECORD_AUDIO runtime flow with tactile fallback), haptics,
 * WakeLock, Android Back button, and Bluetooth/USB Gamepad + Keyboard controls.
 */
class MainActivity : ComponentActivity() {

    private lateinit var saveRepo: SaveRepository
    private lateinit var engine: GameEngine
    private lateinit var audioEngine: ProceduralAudioEngine
    private val micMonitor = MicMonitor()

    // External gamepad / hardware keyboard input state
    private var extMoveX = 0f
    private var extSprint = false
    private var extFocus = false
    private var extCrouch = false
    private var extHoldBreath = false
    private var extInteract = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enterImmersiveMode()

        saveRepo = SaveRepository(this)
        val loadedSave = saveRepo.load()
        engine = GameEngine(loadedSave) { updated ->
            saveRepo.save(updated)
            applyWakeLock(updated.settings.wakeLock)
        }
        audioEngine = ProceduralAudioEngine(this)
        applyWakeLock(loadedSave.settings.wakeLock)

        setContent {
            PT2DTheme {
                var snapshot by remember { mutableStateOf(engine.currentSnapshot()) }
                var micGranted by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                // Touch input states
                var touchMoveX by remember { mutableFloatStateOf(0f) }
                var touchSprint by remember { mutableStateOf(false) }
                var touchFocus by remember { mutableStateOf(false) }
                var touchCrouch by remember { mutableStateOf(false) }
                var touchHoldBreath by remember { mutableStateOf(false) }
                var touchInteract by remember { mutableStateOf(false) }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    micGranted = granted
                    if (granted && engine.currentSnapshot().saveData.settings.micEnabled) {
                        micMonitor.start(true)
                    } else {
                        micMonitor.stop()
                    }
                }

                // Manage MicMonitor lifecycle smoothly
                LaunchedEffect(micGranted, snapshot.saveData.settings.micEnabled) {
                    if (micGranted && snapshot.saveData.settings.micEnabled) {
                        micMonitor.start(true)
                    } else {
                        micMonitor.stop()
                    }
                }

                // Haptic feedback pulse listener
                var lastHapticPulse by remember { mutableStateOf(0) }
                LaunchedEffect(snapshot.hasHapticPulse) {
                    if (snapshot.hasHapticPulse != lastHapticPulse) {
                        lastHapticPulse = snapshot.hasHapticPulse
                        if (snapshot.saveData.settings.vibration) {
                            performHaptic(heavy = snapshot.hapticHeavy)
                        }
                    }
                }

                // Hardware Back button opens Pause overlay without losing loopIndex
                BackHandler(enabled = snapshot.state != GameState.TITLE && snapshot.state != GameState.ENDING) {
                    engine.togglePause()
                    snapshot = engine.currentSnapshot()
                }

                // Fixed-timestep simulation loop respecting configured fpsCap (30 or 60)
                LaunchedEffect(Unit) {
                    var lastNanos = 0L
                    var syntheticTick = 0f
                    val synthRng = Random(7)

                    while (true) {
                        withFrameNanos { now ->
                            val rawDt = if (lastNanos == 0L) 0.016f else (now - lastNanos) / 1_000_000_000f
                            val cap = engine.currentSnapshot().saveData.settings.fpsCap
                            val minInterval = if (cap <= 30) 0.031f else 0.0f
                            if (rawDt >= minInterval) {
                                lastNanos = now

                                val combinedMoveX = if (abs(extMoveX) > CorridorMap.DEADZONE) extMoveX else touchMoveX
                                val input = PlayerInput(
                                    moveX = combinedMoveX,
                                    sprint = touchSprint || extSprint,
                                    focus = touchFocus || extFocus,
                                    crouch = touchCrouch || extCrouch,
                                    holdBreath = touchHoldBreath || extHoldBreath,
                                    interactPressed = touchInteract || extInteract
                                )

                                // Update honest waveform telemetry (real mic RMS or quiet synthetic indicator)
                                val cur = engine.currentSnapshot()
                                if (cur.saveData.settings.micEnabled && micGranted && !micMonitor.fallbackActive) {
                                    engine.updateMicTelemetry(
                                        rms = micMonitor.currentRms,
                                        fallbackActive = false,
                                        permissionGranted = true,
                                        waveform = micMonitor.snapshotWaveform()
                                    )
                                } else {
                                    syntheticTick += rawDt
                                    if (syntheticTick > 0.06f) {
                                        syntheticTick = 0f
                                        val simNoise = when {
                                            input.holdBreath -> 0.03f
                                            input.sprint && abs(input.moveX) > 0.2f -> 0.58f + synthRng.nextFloat() * 0.25f
                                            abs(input.moveX) > 0.2f -> 0.22f + synthRng.nextFloat() * 0.14f
                                            else -> 0.05f + synthRng.nextFloat() * 0.07f
                                        }
                                        micMonitor.pushSyntheticNoise(simNoise)
                                    }
                                    engine.updateMicTelemetry(
                                        rms = 0f,
                                        fallbackActive = true,
                                        permissionGranted = micGranted,
                                        waveform = micMonitor.snapshotWaveform()
                                    )
                                }

                                engine.tick(rawDt, input)
                                val next = engine.currentSnapshot()
                                audioEngine.updateFromSnapshot(next)
                                snapshot = next
                            }
                        }
                    }
                }

                val strings = remember(snapshot.saveData.settings.language) { engine.strings() }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Always render live atmospheric corridor behind Title / Gameplay / Pause
                    CorridorCanvas(snapshot = snapshot)

                    when (snapshot.state) {
                        GameState.BOOT, GameState.TITLE -> {
                            if (snapshot.showOptions) {
                                OptionsOverlay(
                                    settings = snapshot.saveData.settings,
                                    micPermissionGranted = micGranted,
                                    strings = strings,
                                    onSettingsChange = {
                                        engine.updateSettings(it)
                                        snapshot = engine.currentSnapshot()
                                    },
                                    onRequestMicPermission = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onClose = {
                                        engine.closeSubOverlay()
                                        snapshot = engine.currentSnapshot()
                                    }
                                )
                            } else {
                                TitleScreenOverlay(
                                    snapshot = snapshot,
                                    strings = strings,
                                    onStartNew = {
                                        touchMoveX = 0f
                                        engine.startGame(0)
                                        snapshot = engine.currentSnapshot()
                                    },
                                    onContinueLoop = {
                                        touchMoveX = 0f
                                        engine.startGame(snapshot.maxUnlockedLoop)
                                        snapshot = engine.currentSnapshot()
                                    },
                                    onOpenOptions = {
                                        engine.openOptions()
                                        snapshot = engine.currentSnapshot()
                                    }
                                )
                            }
                        }

                        GameState.LOOP_ACTIVE, GameState.RADIO_EVENT, GameState.STALK_TENSION, GameState.JUMPSCARE -> {
                            GameHudOverlay(
                                snapshot = snapshot,
                                strings = strings,
                                onMoveChange = { touchMoveX = it },
                                onSprintChange = { touchSprint = it },
                                onFocusChange = { touchFocus = it },
                                onInteractChange = { touchInteract = it },
                                onToggleCrouch = { touchCrouch = !touchCrouch },
                                onHoldBreathChange = { touchHoldBreath = it },
                                onToggleFlashlight = {
                                    engine.toggleFlashlight()
                                    snapshot = engine.currentSnapshot()
                                },
                                onPauseClick = {
                                    touchMoveX = 0f
                                    engine.togglePause()
                                    snapshot = engine.currentSnapshot()
                                },
                                onJournalClick = {
                                    touchMoveX = 0f
                                    engine.openJournal()
                                    snapshot = engine.currentSnapshot()
                                }
                            )
                        }

                        GameState.PAUSE -> {
                            when {
                                snapshot.showJournal -> {
                                    JournalOverlay(
                                        snapshot = snapshot,
                                        strings = strings,
                                        onClose = {
                                            engine.closeSubOverlay()
                                            snapshot = engine.currentSnapshot()
                                        }
                                    )
                                }
                                snapshot.showOptions -> {
                                    OptionsOverlay(
                                        settings = snapshot.saveData.settings,
                                        micPermissionGranted = micGranted,
                                        strings = strings,
                                        onSettingsChange = {
                                            engine.updateSettings(it)
                                            snapshot = engine.currentSnapshot()
                                        },
                                        onRequestMicPermission = {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        onClose = {
                                            engine.closeSubOverlay()
                                            snapshot = engine.currentSnapshot()
                                        }
                                    )
                                }
                                else -> {
                                    PauseMenuOverlay(
                                        snapshot = snapshot,
                                        strings = strings,
                                        onResume = {
                                            engine.togglePause()
                                            snapshot = engine.currentSnapshot()
                                        },
                                        onOpenJournal = {
                                            engine.openJournal()
                                            snapshot = engine.currentSnapshot()
                                        },
                                        onOpenOptions = {
                                            engine.openOptions()
                                            snapshot = engine.currentSnapshot()
                                        },
                                        onRestartLoop = {
                                            touchMoveX = 0f
                                            touchCrouch = false
                                            engine.restartCurrentLoop()
                                            snapshot = engine.currentSnapshot()
                                        },
                                        onReturnToTitle = {
                                            touchMoveX = 0f
                                            touchCrouch = false
                                            engine.returnToTitle()
                                            snapshot = engine.currentSnapshot()
                                        }
                                    )
                                }
                            }
                        }

                        GameState.ENDING -> {
                            EndingOverlay(
                                snapshot = snapshot,
                                strings = strings,
                                onPlayAgain = {
                                    touchMoveX = 0f
                                    touchCrouch = false
                                    engine.startGame(0)
                                    snapshot = engine.currentSnapshot()
                                },
                                onBackToTitle = {
                                    touchMoveX = 0f
                                    touchCrouch = false
                                    engine.returnToTitle()
                                    snapshot = engine.currentSnapshot()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        audioEngine.start()
        audioEngine.setPaused(false)
    }

    override fun onPause() {
        super.onPause()
        audioEngine.setPaused(true)
        micMonitor.stop()
        if (engine.currentSnapshot().state in listOf(
                GameState.LOOP_ACTIVE,
                GameState.RADIO_EVENT,
                GameState.STALK_TENSION
            )
        ) {
            engine.togglePause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioEngine.release()
        micMonitor.stop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val fromGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK

        if (fromGamepad) {
            engine.updateExternalControllerStatus(true)
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                extMoveX = if (isDown) -1f else if (extMoveX < 0f) 0f else extMoveX
                return true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                extMoveX = if (isDown) 1f else if (extMoveX > 0f) 0f else extMoveX
                return true
            }
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                extInteract = isDown
                return true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> {
                extFocus = isDown
                return true
            }
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_B -> {
                extHoldBreath = isDown
                return true
            }
            KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_BUTTON_X -> {
                extSprint = isDown
                return true
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BUTTON_Y -> {
                if (isDown && event.repeatCount == 0) extCrouch = !extCrouch
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE -> {
                if (isDown && event.repeatCount == 0) engine.togglePause()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if ((ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            ev.action == MotionEvent.ACTION_MOVE
        ) {
            engine.updateExternalControllerStatus(true)
            val axisX = ev.getAxisValue(MotionEvent.AXIS_X)
            val hatX = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
            val rawX = if (abs(axisX) > abs(hatX)) axisX else hatX
            extMoveX = if (abs(rawX) < CorridorMap.DEADZONE) 0f else rawX.coerceIn(-1f, 1f)

            val lt = ev.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            val rt = ev.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            extFocus = lt > 0.3f || rt > 0.3f
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun applyWakeLock(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun performHaptic(heavy: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val duration = if (heavy) 160L else 38L
                val amp = if (heavy) 220 else 90
                it.vibrate(VibrationEffect.createOneShot(duration, amp))
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(if (heavy) 140L else 32L)
            }
        }
    }
}
