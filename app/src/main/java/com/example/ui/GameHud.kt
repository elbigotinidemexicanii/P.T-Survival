package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AirlineSeatLegroomReduced
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.CorridorMap
import com.example.game.GameSnapshot
import com.example.game.GameState
import com.example.game.GameStrings
import com.example.game.SubtitleTone
import com.example.ui.theme.BathFluorescent
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudPillFill
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ParchmentBone
import com.example.ui.theme.ParchmentSoft
import com.example.ui.theme.TungstenAmber
import com.example.ui.theme.VoidBlack
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Translucent landscape tactical HUD modeled after the P.T. 2D concept image.
 * All interactive elements respect 48.dp+ minimum touch targets and safe drawing cutouts.
 */
@Composable
fun GameHudOverlay(
    snapshot: GameSnapshot,
    strings: GameStrings,
    onMoveChange: (Float) -> Unit,
    onSprintChange: (Boolean) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onInteractChange: (Boolean) -> Unit,
    onToggleCrouch: () -> Unit,
    onHoldBreathChange: (Boolean) -> Unit,
    onToggleFlashlight: () -> Unit,
    onPauseClick: () -> Unit,
    onJournalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = snapshot.saveData.settings
    val showTouch = !(snapshot.externalControllerConnected && settings.autoHideTouchOnGamepad)
    val touchAlpha = settings.touchOpacity.coerceIn(0.25f, 1f)
    val scale = settings.touchScale.coerceIn(0.75f, 1.3f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // TOP-LEFT: Pause + Journal + Loop chip
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = HudPillFill,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, HudBorder, RoundedCornerShape(10.dp))
            ) {
                IconButton(
                    onClick = onPauseClick,
                    modifier = Modifier.testTag("pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = ParchmentBone,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Surface(
                color = HudPillFill,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.border(1.dp, HudBorder, RoundedCornerShape(10.dp))
            ) {
                IconButton(
                    onClick = onJournalClick,
                    modifier = Modifier.testTag("journal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = stringResource(R.string.cd_journal),
                        tint = ParchmentSoft,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Surface(
                color = HudPillFill,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.dp, HudBorder.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = strings.loopLabel(snapshot.loopIndex).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snapshot.loopIndex == 3) CrimsonPulse else ParchmentSoft,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // TOP-RIGHT: Live Microphone Waveform Meter & External Controller indicator
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (settings.visualNoiseMeter) {
                MicWaveformWidget(
                    waveform = snapshot.micWaveform,
                    isTooLoud = snapshot.isTooLoud,
                    isHoldingBreath = snapshot.isHoldingBreath,
                    micEnabled = settings.micEnabled,
                    micFallback = snapshot.micFallbackActive,
                    threshold = settings.micThreshold,
                    strings = strings
                )
            }

            if (snapshot.externalControllerConnected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(HudPillFill, RoundedCornerShape(6.dp))
                        .border(1.dp, BathFluorescent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Gamepad,
                        contentDescription = null,
                        tint = BathFluorescent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = strings.hudGamepad,
                        style = MaterialTheme.typography.labelSmall,
                        color = BathFluorescent
                    )
                }
            }
        }

        // CENTER-TOP: Silence progress bar when holding breath during Loop 2 Stalk Tension
        if (snapshot.state == GameState.STALK_TENSION || snapshot.silenceProgress > 0.02f) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (snapshot.isHoldingBreath) strings.hudSilentActive else strings.hudBreath.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snapshot.isTooLoud) CrimsonPulse else BathFluorescent
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { snapshot.silenceProgress.coerceIn(0f, 1f) },
                    color = if (snapshot.isTooLoud) CrimsonPulse else BathFluorescent,
                    trackColor = VoidBlack.copy(alpha = 0.7f),
                    modifier = Modifier
                        .width(150.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }

        // LEFT TOUCH CONTROLS: Sprint hold pill + Virtual Joystick
        if (showTouch) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 10.dp)
                    .alpha(touchAlpha),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.Start
            ) {
                HoldPillButton(
                    icon = Icons.AutoMirrored.Filled.DirectionsRun,
                    label = strings.hudSprint,
                    active = snapshot.isSprinting,
                    activeColor = TungstenAmber,
                    onPressedChange = onSprintChange,
                    modifier = Modifier.testTag("sprint_button")
                )

                VirtualJoystick(
                    scale = scale,
                    onMoveXChange = onMoveChange,
                    modifier = Modifier.testTag("virtual_joystick")
                )
            }
        }

        // RIGHT TOUCH CONTROLS: Flashlight/Focus, Interact, Crouch, Breath/Mic
        if (showTouch) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp)
                    .alpha(touchAlpha),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Bottom-inner pair: Crouch & Hold Breath
                HoldCircleButton(
                    icon = Icons.Default.AirlineSeatLegroomReduced,
                    label = strings.hudCrouch,
                    contentDesc = stringResource(R.string.cd_crouch),
                    active = snapshot.isCrouching,
                    activeColor = TungstenAmber,
                    sizeDp = (58f * scale).coerceAtLeast(48f),
                    onTap = onToggleCrouch,
                    onHoldChange = null,
                    modifier = Modifier.testTag("crouch_button")
                )

                HoldCircleButton(
                    icon = Icons.Default.Hearing,
                    label = strings.hudBreath,
                    contentDesc = stringResource(R.string.cd_breath),
                    active = snapshot.isHoldingBreath,
                    activeColor = BathFluorescent,
                    sizeDp = (64f * scale).coerceAtLeast(52f),
                    onTap = null,
                    onHoldChange = onHoldBreathChange,
                    modifier = Modifier.testTag("breath_button")
                )

                // Outer vertical stack: Flashlight/Focus + Investigate
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HoldCircleButton(
                        icon = Icons.Default.FlashlightOn,
                        label = if (snapshot.isFocusing) strings.hudFocus else strings.hudFlashlight,
                        contentDesc = stringResource(R.string.cd_flashlight),
                        active = snapshot.isFocusing || snapshot.flashlightOn,
                        activeColor = if (snapshot.isFocusing) TungstenAmber else ParchmentBone,
                        sizeDp = (60f * scale).coerceAtLeast(48f),
                        onTap = onToggleFlashlight,
                        onHoldChange = onFocusChange,
                        modifier = Modifier.testTag("flashlight_button")
                    )

                    HoldCircleButton(
                        icon = Icons.Default.Visibility,
                        label = strings.hudInteract,
                        contentDesc = stringResource(R.string.cd_interact),
                        active = snapshot.activeProp != null,
                        activeColor = TungstenAmber,
                        sizeDp = (64f * scale).coerceAtLeast(52f),
                        onTap = null,
                        onHoldChange = onInteractChange,
                        modifier = Modifier.testTag("interact_button")
                    )
                }
            }
        }

        // BOTTOM-CENTER: Contextual prop prompt pill & Subtitles
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .fillMaxWidth(0.52f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            snapshot.activeProp?.let { prop ->
                Surface(
                    color = HudPillFill,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.border(1.dp, TungstenAmber.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                ) {
                    Text(
                        text = "[USAR] ${strings.propPrompt(prop)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TungstenAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }

            if (settings.subtitles && snapshot.subtitleText.isNotBlank()) {
                val subColor = when (snapshot.subtitleAccent) {
                    SubtitleTone.RADIO -> TungstenAmber
                    SubtitleTone.WHISPER -> BathFluorescent
                    SubtitleTone.WARNING -> CrimsonPulse
                    SubtitleTone.SYSTEM -> ParchmentBone
                    SubtitleTone.NORMAL -> ParchmentSoft
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xB8090907), RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = snapshot.subtitleText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subColor,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MicWaveformWidget(
    waveform: List<Float>,
    isTooLoud: Boolean,
    isHoldingBreath: Boolean,
    micEnabled: Boolean,
    micFallback: Boolean,
    threshold: Float,
    strings: GameStrings
) {
    val barColor = when {
        isTooLoud -> CrimsonPulse
        isHoldingBreath -> BathFluorescent
        else -> ParchmentSoft
    }
    val statusText = when {
        !micEnabled -> strings.hudMicOff
        micFallback -> strings.hudMicFallback
        else -> strings.hudMicOk
    }

    Column(horizontalAlignment = Alignment.End) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(HudPillFill, RoundedCornerShape(10.dp))
                .border(
                    width = 1.dp,
                    color = if (isTooLoud) CrimsonPulse else HudBorder.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(96.dp)
                    .height(22.dp)
            ) {
                val count = waveform.size.coerceAtLeast(1)
                val step = size.width / count
                val midY = size.height * 0.5f
                waveform.forEachIndexed { i, v ->
                    val x = i * step + step * 0.5f
                    val amp = (v * size.height * 0.48f).coerceIn(1.5f, size.height * 0.48f)
                    drawLine(
                        color = barColor,
                        start = Offset(x, midY - amp),
                        end = Offset(x, midY + amp),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )
                }
                // Faint threshold guide
                val ty = size.height * (0.5f - (threshold * 0.8f).coerceAtMost(0.45f))
                drawLine(
                    color = CrimsonPulse.copy(alpha = 0.35f),
                    start = Offset(0f, ty),
                    end = Offset(size.width, ty),
                    strokeWidth = 1f
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (micEnabled && !micFallback) Icons.Default.Mic else Icons.Default.MicOff,
                contentDescription = stringResource(R.string.cd_mic_meter),
                tint = barColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isTooLoud) CrimsonPulse else MutedAsh
        )
    }
}

@Composable
private fun VirtualJoystick(
    scale: Float,
    onMoveXChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerDp = (116f * scale).coerceIn(96f, 148f).dp
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { (outerDp * 0.34f).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(outerDp)
            .pointerInput(maxRadiusPx) {
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMoveXChange(0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMoveXChange(0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val dist = hypot(raw.x, raw.y)
                        val clamped = if (dist > maxRadiusPx) {
                            Offset(raw.x / dist * maxRadiusPx, raw.y / dist * maxRadiusPx)
                        } else raw
                        knobOffset = clamped
                        val normX = (clamped.x / maxRadiusPx).coerceIn(-1f, 1f)
                        onMoveXChange(if (kotlin.math.abs(normX) < CorridorMap.DEADZONE) 0f else normX)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.48f
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(color = HudPillFill, radius = r, center = c)
            drawCircle(color = HudBorder, radius = r, center = c, style = Stroke(width = 2.2f))
            // Subtle directional ticks matching concept art
            val tickDist = r * 0.72f
            drawCircle(color = ParchmentBone.copy(alpha = 0.5f), radius = 3.5f, center = Offset(c.x - tickDist, c.y))
            drawCircle(color = ParchmentBone.copy(alpha = 0.5f), radius = 3.5f, center = Offset(c.x + tickDist, c.y))
            drawCircle(color = ParchmentBone.copy(alpha = 0.25f), radius = 2.5f, center = Offset(c.x, c.y - tickDist))
            drawCircle(color = ParchmentBone.copy(alpha = 0.25f), radius = 2.5f, center = Offset(c.x, c.y + tickDist))
        }

        // Movable thumb puck
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(outerDp * 0.38f)
                .background(ParchmentBone.copy(alpha = 0.22f), CircleShape)
                .border(1.5.dp, ParchmentBone.copy(alpha = 0.72f), CircleShape)
        )
    }
}

@Composable
private fun HoldPillButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (active) activeColor.copy(alpha = 0.28f) else HudPillFill)
            .border(
                width = 1.2.dp,
                color = if (active) activeColor else HudBorder,
                shape = RoundedCornerShape(24.dp)
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressedChange(true)
                        tryAwaitRelease()
                        onPressedChange(false)
                    }
                )
            }
            .padding(horizontal = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else ParchmentBone,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) activeColor else ParchmentBone
        )
    }
}

@Composable
private fun HoldCircleButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    active: Boolean,
    activeColor: Color,
    sizeDp: Float,
    onTap: (() -> Unit)?,
    onHoldChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(if (active) activeColor.copy(alpha = 0.28f) else HudPillFill)
                .border(
                    width = if (active) 2.dp else 1.2.dp,
                    color = if (active) activeColor else HudBorder,
                    shape = CircleShape
                )
                .pointerInput(onTap, onHoldChange) {
                    detectTapGestures(
                        onPress = {
                            onHoldChange?.invoke(true)
                            tryAwaitRelease()
                            onHoldChange?.invoke(false)
                        },
                        onTap = {
                            onTap?.invoke()
                        }
                    )
                }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (active) activeColor else ParchmentBone,
                modifier = Modifier.size((sizeDp * 0.44f).dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else ParchmentSoft,
            maxLines = 1
        )
    }
}
