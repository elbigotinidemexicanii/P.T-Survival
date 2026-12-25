package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameSettings
import com.example.game.GameSnapshot
import com.example.game.GameStrings
import com.example.ui.theme.BathFluorescent
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.DawnMist
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ParchmentBone
import com.example.ui.theme.ParchmentSoft
import com.example.ui.theme.PlasterDark
import com.example.ui.theme.PlasterSurface
import com.example.ui.theme.TungstenAmber
import com.example.ui.theme.VoidBlack

/**
 * Full-screen atmospheric Title Screen featuring the user's doorway key art,
 * photosensitivity warning, headphones badge, and quick Start / Continue actions.
 */
@Composable
fun TitleScreenOverlay(
    snapshot: GameSnapshot,
    strings: GameStrings,
    onStartNew: () -> Unit,
    onContinueLoop: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "title_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        // User's custom P.T. doorway key art framed cinematically on the right
        Image(
            painter = painterResource(id = R.drawable.ic_pt_door_art),
            contentDescription = stringResource(R.string.cd_title_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.55f)
                .align(Alignment.CenterEnd)
                .alpha(0.62f)
        )

        // Seamless horizontal darkness gradient blending the door into the title panel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to VoidBlack,
                            0.45f to VoidBlack.copy(alpha = 0.94f),
                            0.78f to VoidBlack.copy(alpha = 0.35f),
                            1.0f to VoidBlack.copy(alpha = 0.72f)
                        )
                    )
                )
        )

        // Options gear top-right
        IconButton(
            onClick = onOpenOptions,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(8.dp)
                .testTag("title_options_button")
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = strings.options,
                tint = ParchmentSoft
            )
        }

        // Main left-aligned title composition
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 36.dp, vertical = 20.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .background(PlasterSurface.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    .border(1.dp, TungstenAmber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = null,
                    tint = TungstenAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = strings.headphonesBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = TungstenAmber
                )
            }

            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.displayLarge,
                color = ParchmentBone
            )
            Text(
                text = strings.appSubtitle,
                style = MaterialTheme.typography.titleMedium,
                color = CrimsonPulse
            )

            Spacer(Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .background(Color(0x88191311), RoundedCornerShape(8.dp))
                    .border(1.dp, CrimsonPulse.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = CrimsonPulse,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = strings.warningPhotoTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonPulse
                    )
                    Text(
                        text = strings.warningPhotoBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentSoft
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onStartNew,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TungstenAmber,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .alpha(0.88f + pulse * 0.12f)
                        .testTag("start_game_button")
                ) {
                    Text(
                        text = strings.tapToStart,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (snapshot.maxUnlockedLoop > 0) {
                    OutlinedButton(
                        onClick = onContinueLoop,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ParchmentBone),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("continue_loop_button")
                    ) {
                        Text(
                            text = "${strings.continueLoop} ${snapshot.maxUnlockedLoop}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PauseMenuOverlay(
    snapshot: GameSnapshot,
    strings: GameStrings,
    onResume: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenOptions: () -> Unit,
    onRestartLoop: () -> Unit,
    onReturnToTitle: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC9090907))
            .clickable(enabled = true) { }
    ) {
        Surface(
            color = PlasterDark.copy(alpha = 0.96f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 380.dp)
                .border(1.dp, HudBorder, RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.pauseTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ParchmentBone
                )
                Text(
                    text = strings.loopLabel(snapshot.loopIndex).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TungstenAmber
                )
                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = TungstenAmber, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Text(strings.resume, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onOpenJournal,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_journal_button")
                ) {
                    Text(strings.journal, color = ParchmentBone, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onOpenOptions,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_options_button")
                ) {
                    Text(strings.options, color = ParchmentBone, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onRestartLoop,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restart_loop_button")
                ) {
                    Text(strings.restartLoop, color = ParchmentSoft, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onReturnToTitle,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("main_menu_button")
                ) {
                    Text(strings.mainMenu, color = MutedAsh, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun JournalOverlay(
    snapshot: GameSnapshot,
    strings: GameStrings,
    onClose: () -> Unit
) {
    val entries = strings.journalEntries(snapshot.maxUnlockedLoop)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD8090907))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Surface(
            color = PlasterDark,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .border(1.dp, HudBorder, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.journalTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TungstenAmber
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("journal_close_button")) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = ParchmentBone)
                    }
                }
                HorizontalDivider(color = HudBorder.copy(alpha = 0.4f))
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    entries.forEach { e ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PlasterSurface, RoundedCornerShape(8.dp))
                                .border(
                                    1.dp,
                                    if (e.unlocked) TungstenAmber.copy(alpha = 0.4f) else MutedAsh.copy(alpha = 0.25f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Text(
                                text = if (e.unlocked) strings.textForKey(e.titleKey) else "${strings.loopLabel(e.loopIndex)} — ???",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (e.unlocked) ParchmentBone else MutedAsh
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (e.unlocked) strings.textForKey(e.textKey) else "—",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (e.unlocked) ParchmentSoft else MutedAsh
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OptionsOverlay(
    settings: GameSettings,
    micPermissionGranted: Boolean,
    strings: GameStrings,
    onSettingsChange: (GameSettings) -> Unit,
    onRequestMicPermission: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD090907))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Surface(
            color = PlasterDark,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .border(1.dp, HudBorder, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.options.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TungstenAmber
                    )
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = TungstenAmber, contentColor = VoidBlack),
                        modifier = Modifier.height(48.dp).testTag("options_close_button")
                    ) {
                        Text(strings.saveAndClose, style = MaterialTheme.typography.labelLarge)
                    }
                }
                HorizontalDivider(color = HudBorder.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(strings.optAudioHeader)
                    SliderRow(strings.optMaster, settings.masterVol) { onSettingsChange(settings.copy(masterVol = it)) }
                    SliderRow(strings.optAmbient, settings.ambVol) { onSettingsChange(settings.copy(ambVol = it)) }
                    SliderRow(strings.optRadio, settings.radioVol) { onSettingsChange(settings.copy(radioVol = it)) }
                    SliderRow(strings.optSfx, settings.sfxVol) { onSettingsChange(settings.copy(sfxVol = it)) }

                    Spacer(Modifier.height(4.dp))
                    SectionHeader(strings.optDisplayHeader)
                    SliderRow(
                        label = strings.optBrightness,
                        value = settings.brightness,
                        range = 0.6f..1.4f
                    ) { onSettingsChange(settings.copy(brightness = it)) }
                    SwitchRow(strings.optCrt, settings.crtEffect) { onSettingsChange(settings.copy(crtEffect = it)) }
                    SwitchRow(strings.optWakeLock, settings.wakeLock) { onSettingsChange(settings.copy(wakeLock = it)) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.optFps, style = MaterialTheme.typography.bodyMedium, color = ParchmentBone)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60).forEach { cap ->
                                FilterChip(
                                    selected = settings.fpsCap == cap,
                                    onClick = { onSettingsChange(settings.copy(fpsCap = cap)) },
                                    label = { Text("$cap FPS") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TungstenAmber,
                                        selectedLabelColor = VoidBlack
                                    )
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    SectionHeader(strings.optControlsHeader)
                    SliderRow(strings.optTouchOpacity, settings.touchOpacity, 0.3f..1f) {
                        onSettingsChange(settings.copy(touchOpacity = it))
                    }
                    SliderRow(strings.optTouchScale, settings.touchScale, 0.8f..1.25f) {
                        onSettingsChange(settings.copy(touchScale = it))
                    }
                    SwitchRow(strings.optVibration, settings.vibration) { onSettingsChange(settings.copy(vibration = it)) }
                    SwitchRow(strings.optSubtitles, settings.subtitles) { onSettingsChange(settings.copy(subtitles = it)) }
                    SwitchRow(strings.optNoiseMeter, settings.visualNoiseMeter) {
                        onSettingsChange(settings.copy(visualNoiseMeter = it))
                    }
                    SwitchRow(strings.optAutoHideTouch, settings.autoHideTouchOnGamepad) {
                        onSettingsChange(settings.copy(autoHideTouchOnGamepad = it))
                    }
                    SwitchRow(strings.optMicEnabled, settings.micEnabled) { onSettingsChange(settings.copy(micEnabled = it)) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (micPermissionGranted) strings.optMicGranted else strings.optMicFallbackNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (micPermissionGranted) BathFluorescent else MutedAsh
                        )
                        if (!micPermissionGranted && settings.micEnabled) {
                            OutlinedButton(
                                onClick = onRequestMicPermission,
                                modifier = Modifier.height(48.dp).testTag("request_mic_button")
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.optMicPermRequest, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    SliderRow(
                        label = strings.optMicThreshold,
                        value = settings.micThreshold,
                        range = 0.06f..0.35f
                    ) { onSettingsChange(settings.copy(micThreshold = it)) }

                    // Language selector ES / EN
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.optLanguage, style = MaterialTheme.typography.bodyMedium, color = ParchmentBone)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("es" to "Español", "en" to "English").forEach { (code, name) ->
                                FilterChip(
                                    selected = settings.language == code,
                                    onClick = { onSettingsChange(settings.copy(language = code)) },
                                    label = { Text(name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TungstenAmber,
                                        selectedLabelColor = VoidBlack
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EndingOverlay(
    snapshot: GameSnapshot,
    strings: GameStrings,
    onPlayAgain: () -> Unit,
    onBackToTitle: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1D2930), Color(0xFF0E1418), VoidBlack)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 540.dp)
        ) {
            Text(
                text = strings.endingTitle,
                style = MaterialTheme.typography.displayMedium,
                color = DawnMist
            )
            Text(
                text = strings.endingSubtitle,
                style = MaterialTheme.typography.labelLarge,
                color = TungstenAmber
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.endingQuote,
                style = MaterialTheme.typography.bodyLarge,
                color = ParchmentSoft,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${strings.endingUnlockedLabel} ${snapshot.saveData.endingsUnlocked.joinToString()}",
                style = MaterialTheme.typography.labelSmall,
                color = BathFluorescent
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = DawnMist, contentColor = VoidBlack),
                    modifier = Modifier.height(48.dp).testTag("play_again_button")
                ) {
                    Text(strings.playAgain, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onBackToTitle,
                    modifier = Modifier.height(48.dp).testTag("ending_title_button")
                ) {
                    Text(strings.backToTitle, color = ParchmentBone, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = BathFluorescent,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ParchmentBone,
            modifier = Modifier.weight(0.45f)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = TungstenAmber,
                activeTrackColor = TungstenAmber,
                inactiveTrackColor = PlasterSurface
            ),
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ParchmentBone
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = TungstenAmber
            )
        )
    }
}
