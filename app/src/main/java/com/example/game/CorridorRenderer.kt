package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.ui.theme.AgedWallBottom
import com.example.ui.theme.AgedWallTop
import com.example.ui.theme.BathFluorescent
import com.example.ui.theme.BathGlow
import com.example.ui.theme.CrimsonDried
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.DamaskOlive
import com.example.ui.theme.DawnMist
import com.example.ui.theme.ParchmentBone
import com.example.ui.theme.TungstenAmber
import com.example.ui.theme.TungstenWarmGlow
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WoodFloorDark
import com.example.ui.theme.WoodFloorMid
import com.example.ui.theme.WoodTrim
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Multi-plane procedural 2D perspective L-corridor renderer.
 * Mirrors the muted olive-sepia, amber tungsten, cyan fluorescent bath, and crimson dread
 * aesthetic of the P.T. 2D concept art while running smoothly at 60 FPS with zero external assets.
 */
@Composable
fun CorridorCanvas(
    snapshot: GameSnapshot,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        // Fill full edge-to-edge screen with deep void black (aspect-fit letterbox safety)
        drawRect(color = VoidBlack)

        val logicalW = CorridorMap.LOGICAL_WIDTH
        val logicalH = CorridorMap.LOGICAL_HEIGHT
        val scale = min(size.width / logicalW, size.height / logicalH)
        val viewW = logicalW * scale
        val viewH = logicalH * scale
        val offsetX = (size.width - viewW) * 0.5f
        val offsetY = (size.height - viewH) * 0.5f

        val t = snapshot.elapsedTime
        val shakeMag = snapshot.shakeIntensity
        val shakeX = if (shakeMag > 0.05f) (sin(t * 53.0) * shakeMag).toFloat() else 0f
        val shakeY = if (shakeMag > 0.05f) (cos(t * 67.0) * shakeMag * 0.7f).toFloat() else 0f

        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            clipRect(left = 0f, top = 0f, right = logicalW, bottom = logicalH)
            // Focus zoom centered gently toward the player
            val zoomPivotX = (snapshot.playerX - snapshot.cameraX).coerceIn(220f, logicalW - 220f)
            val zoomPivotY = CorridorMap.FLOOR_Y - 120f
            scale(
                scaleX = snapshot.zoomFactor,
                scaleY = snapshot.zoomFactor,
                pivot = Offset(zoomPivotX, zoomPivotY)
            )
            translate(left = -snapshot.cameraX + shakeX, top = shakeY)
        }) {
            drawArchitectureAndWalls(snapshot)
            drawCeilingWiresAndBulb(snapshot)
            drawFloorboards(snapshot)
            drawWindowAndRadiator(snapshot)
            drawSpawnDoor(snapshot)
            drawPortraits(snapshot)
            drawRadioTable(snapshot)
            drawGrandfatherClock(snapshot)
            drawPaperBag(snapshot)
            drawCornerTunnel(snapshot)
            drawTelephoneTable(snapshot)
            drawCribAndDoll(snapshot)
            drawBathroomDoorway(snapshot)
            drawExitDoor(snapshot)

            // Lisa entity inside shadows
            if (snapshot.lisaVisible && snapshot.lisaAlpha > 0.01f) {
                drawLisaEntity(snapshot)
            }

            // Protagonist + volumetric flashlight beam + illuminated dust motes
            drawProtagonist(snapshot)
            if (snapshot.flashlightOn) {
                drawFlashlightBeam(snapshot)
            }
            drawDustMotes(snapshot)

            // Interactive subtle highlight marker on active prop
            snapshot.activeProp?.let { prop ->
                drawActivePropGlint(prop, snapshot)
            }
        }

        // Screen-space atmospheric post-processing inside aspect-fit viewport
        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            clipRect(left = 0f, top = 0f, right = logicalW, bottom = logicalH)
        }) {
            drawTensionVignette(snapshot, logicalW, logicalH)
            if (snapshot.saveData.settings.crtEffect) {
                drawCrtOverlay(logicalW, logicalH, t)
            }
            drawBrightnessAdjustment(snapshot.saveData.settings.brightness, logicalW, logicalH)

            if (snapshot.state == GameState.JUMPSCARE) {
                drawJumpscareOverlay(snapshot, logicalW, logicalH)
            }

            if (snapshot.transitionAlpha > 0.01f) {
                drawRect(
                    color = VoidBlack.copy(alpha = snapshot.transitionAlpha.coerceIn(0f, 1f)),
                    size = Size(logicalW, logicalH)
                )
            }
        }
    }
}

private fun DrawScope.drawArchitectureAndWalls(snapshot: GameSnapshot) {
    val worldW = CorridorMap.TOTAL_CORRIDOR_LENGTH
    val ceilH = 128f
    val floorY = CorridorMap.FLOOR_Y

    // Ceiling gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0E0E0A), Color(0xFF28261E), Color(0xFF1A1914)),
            startY = 0f,
            endY = ceilH
        ),
        size = Size(worldW, ceilH)
    )

    // Ceiling water stains & cracks
    drawOval(
        color = Color(0x440D0B08),
        topLeft = Offset(320f, 18f),
        size = Size(210f, 64f)
    )
    drawOval(
        color = Color(0x550C0A07),
        topLeft = Offset(890f, 10f),
        size = Size(260f, 74f)
    )

    // Main wall with aged olive-sepia peeling damask tone
    val wallTint = when (snapshot.loopIndex) {
        2 -> Color(0xFF2E382B) // Subtle sickly green shift
        3 -> Color(0xFF3A2923) // Subtle rust crimson shift
        else -> AgedWallTop
    }
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1E1E16), wallTint, DamaskOlive, AgedWallBottom),
            startY = ceilH,
            endY = floorY
        ),
        topLeft = Offset(0f, ceilH),
        size = Size(worldW, floorY - ceilH)
    )

    // Subtle vintage damask wallpaper diamond motif across the corridor wall
    val stepX = 68f
    val stepY = 74f
    val damaskColor = Color(0x18D8CFA8)
    var x = 24f
    while (x < worldW) {
        var y = ceilH + 26f
        var row = 0
        while (y < 435f) {
            val ox = if (row % 2 == 0) 0f else stepX * 0.5f
            val diamond = Path().apply {
                moveTo(x + ox, y - 16f)
                lineTo(x + ox + 11f, y)
                lineTo(x + ox, y + 16f)
                lineTo(x + ox - 11f, y)
                close()
            }
            drawPath(diamond, color = damaskColor, style = Stroke(width = 1.4f))
            drawCircle(color = Color(0x12C7BA8E), radius = 3f, center = Offset(x + ox, y))
            y += stepY
            row++
        }
        x += stepX
    }

    // Damp peeling plaster patches & cracks matching concept art
    val peelPatches = listOf(
        Offset(180f, 165f) to Size(110f, 90f),
        Offset(535f, 150f) to Size(95f, 120f),
        Offset(795f, 145f) to Size(125f, 130f),
        Offset(1390f, 160f) to Size(140f, 110f)
    )
    peelPatches.forEach { (pos, sz) ->
        drawOval(color = Color(0x4512100C), topLeft = pos, size = sz)
        drawOval(
            color = Color(0x280B0A07),
            topLeft = Offset(pos.x + 12f, pos.y + 8f),
            size = Size(sz.width * 0.6f, sz.height * 0.5f)
        )
    }

    // Jagged plaster cracks
    val crackColor = Color(0x700B0907)
    val crack1 = Path().apply {
        moveTo(290f, ceilH + 2f)
        lineTo(304f, ceilH + 44f)
        lineTo(292f, ceilH + 86f)
        lineTo(312f, ceilH + 128f)
    }
    drawPath(crack1, color = crackColor, style = Stroke(width = 2.2f))

    val crack2 = Path().apply {
        moveTo(815f, ceilH + 4f)
        lineTo(800f, ceilH + 58f)
        lineTo(822f, ceilH + 112f)
        lineTo(810f, ceilH + 175f)
    }
    drawPath(crack2, color = crackColor, style = Stroke(width = 2.0f))

    // Lower wainscoting timber paneling
    val wainscotTop = 432f
    drawRect(
        color = Color(0xFF212018),
        topLeft = Offset(0f, wainscotTop),
        size = Size(worldW, floorY - wainscotTop)
    )
    drawLine(
        color = Color(0xFF3E3528),
        start = Offset(0f, wainscotTop),
        end = Offset(worldW, wainscotTop),
        strokeWidth = 8f
    )
    drawLine(
        color = Color(0xFF100E0A),
        start = Offset(0f, wainscotTop + 6f),
        end = Offset(worldW, wainscotTop + 6f),
        strokeWidth = 3f
    )
    // Panel slats
    var px = 0f
    while (px < worldW) {
        drawRect(
            color = Color(0x28100C09),
            topLeft = Offset(px + 12f, wainscotTop + 18f),
            size = Size(58f, 96f),
            style = Stroke(width = 2f)
        )
        px += 82f
    }

    // Crown molding & dark baseboard
    drawRect(color = Color(0xFF1B1610), topLeft = Offset(0f, ceilH - 10f), size = Size(worldW, 18f))
    drawRect(color = Color(0xFF15100B), topLeft = Offset(0f, floorY - 18f), size = Size(worldW, 18f))
}

private fun DrawScope.drawCeilingWiresAndBulb(snapshot: GameSnapshot) {
    val t = snapshot.elapsedTime
    val wireColor = Color(0xCC0D0B09)

    // Sagging electrical wires matching the concept art
    val wire1 = Path().apply {
        moveTo(0f, 152f)
        cubicTo(220f, 194f, 430f, 146f, 680f, 178f)
        cubicTo(840f, 198f, 980f, 128f, 1140f, 112f)
    }
    drawPath(wire1, color = wireColor, style = Stroke(width = 3.2f))

    val wire2 = Path().apply {
        moveTo(0f, 166f)
        cubicTo(190f, 176f, 510f, 188f, 760f, 142f)
        cubicTo(910f, 116f, 1080f, 140f, 1290f, 116f)
    }
    drawPath(wire2, color = Color(0x9912100C), style = Stroke(width = 2.1f))

    // Hanging bare tungsten bulb swaying gently near the L-corner
    val anchorX = 1135f
    val anchorY = 112f
    val sway = sin(t * 1.15).toFloat() * (6f + snapshot.tension * 9f)
    val bulbX = anchorX + sway
    val bulbY = 205f

    drawLine(
        color = Color(0xFF16130E),
        start = Offset(anchorX, anchorY),
        end = Offset(bulbX, bulbY - 10f),
        strokeWidth = 3f
    )
    // Socket
    drawRect(
        color = Color(0xFF2B241A),
        topLeft = Offset(bulbX - 6f, bulbY - 14f),
        size = Size(12f, 12f)
    )

    val flicker = snapshot.bulbFlicker
    val glowColor = when (snapshot.loopIndex) {
        2 -> Color(0xFF8FB878) // Eerie greenish flicker in Loop 2
        3 -> Color(0xFFD66A52) // Rust crimson undertone in Loop 3
        else -> TungstenAmber
    }

    // Large soft pre-composed radial glow (no expensive shadowBlur!)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.42f * flicker),
                glowColor.copy(alpha = 0.14f * flicker),
                Color.Transparent
            ),
            center = Offset(bulbX, bulbY + 8f),
            radius = 290f
        ),
        radius = 290f,
        center = Offset(bulbX, bulbY + 8f)
    )
    drawCircle(
        color = TungstenWarmGlow.copy(alpha = flicker),
        radius = 9.5f,
        center = Offset(bulbX, bulbY + 4f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f * flicker),
        radius = 4f,
        center = Offset(bulbX, bulbY + 4f)
    )
}

private fun DrawScope.drawFloorboards(snapshot: GameSnapshot) {
    val worldW = CorridorMap.TOTAL_CORRIDOR_LENGTH
    val floorY = CorridorMap.FLOOR_Y
    val floorH = CorridorMap.LOGICAL_HEIGHT - floorY

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(WoodFloorDark, WoodFloorMid, Color(0xFF16110C)),
            startY = floorY,
            endY = CorridorMap.LOGICAL_HEIGHT
        ),
        topLeft = Offset(0f, floorY),
        size = Size(worldW, floorH)
    )

    // Horizontal plank seams
    var y = floorY + 18f
    while (y < CorridorMap.LOGICAL_HEIGHT) {
        drawLine(
            color = Color(0x550C0806),
            start = Offset(0f, y),
            end = Offset(worldW, y),
            strokeWidth = 2f
        )
        y += 22f
    }

    // Subtle perspective cross-joints
    var px = 40f
    var row = 0
    while (px < worldW) {
        val slant = ((px - 800f) / 800f) * 38f
        drawLine(
            color = Color(0x33090604),
            start = Offset(px, floorY),
            end = Offset(px + slant, CorridorMap.LOGICAL_HEIGHT),
            strokeWidth = 1.6f
        )
        px += if (row % 2 == 0) 95f else 120f
        row++
    }

    // Crimson spill on floor near exit door during Loop 3
    if (snapshot.loopIndex == 3) {
        val pulse = 0.45f + sin(snapshot.elapsedTime * 2.5).toFloat() * 0.12f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(CrimsonPulse.copy(alpha = pulse), Color.Transparent),
                center = Offset(CorridorMap.ZONE_EXIT_X - 45f, floorY + 26f),
                radius = 180f
            ),
            topLeft = Offset(CorridorMap.ZONE_EXIT_X - 220f, floorY - 6f),
            size = Size(320f, 82f)
        )
    }

    // Soft cold bathroom floor reflection
    val bFlick = snapshot.bathLightFlicker
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(BathFluorescent.copy(alpha = 0.25f * bFlick), Color.Transparent),
            center = Offset(CorridorMap.ZONE_BATHROOM_X, floorY + 24f),
            radius = 155f
        ),
        topLeft = Offset(CorridorMap.ZONE_BATHROOM_X - 155f, floorY - 4f),
        size = Size(310f, 70f)
    )
}

private fun DrawScope.drawSpawnDoor(snapshot: GameSnapshot) {
    val x = 58f
    val y = 216f
    val w = 104f
    val h = CorridorMap.FLOOR_Y - y

    // Frame
    drawRect(color = WoodTrim, topLeft = Offset(x - 10f, y - 10f), size = Size(w + 20f, h + 10f))
    // Door wood
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF3E3022), Color(0xFF231B13))),
        topLeft = Offset(x, y),
        size = Size(w, h)
    )
    // Recessed panels
    drawRect(color = Color(0xFF1A140E), topLeft = Offset(x + 14f, y + 26f), size = Size(w - 28f, 118f), style = Stroke(width = 3f))
    drawRect(color = Color(0xFF1A140E), topLeft = Offset(x + 14f, y + 174f), size = Size(w - 28f, 130f), style = Stroke(width = 3f))
    // Brass knob
    drawCircle(color = TungstenAmber.copy(alpha = 0.7f), radius = 6.5f, center = Offset(x + w - 18f, y + 190f))
    // Under-door shadow crack
    drawRect(color = VoidBlack, topLeft = Offset(x, CorridorMap.FLOOR_Y - 5f), size = Size(w, 5f))
    // Subtle scratch mark echoing P.T. door icon
    drawLine(color = Color(0x448F221F), start = Offset(x + 38f, y + 72f), end = Offset(x + 62f, y + 112f), strokeWidth = 2f)
}

private fun DrawScope.drawWindowAndRadiator(snapshot: GameSnapshot) {
    val wx = CorridorMap.ZONE_WINDOW_X - 74f
    val wy = 198f
    val ww = 148f
    val wh = 216f

    // Rainy night sky glass
    val skyBright = snapshot.lightningFlash * 0.6f
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFF18222B).copy(alpha = 1f),
                Color(0xFF283743).copy(alpha = 1f)
            )
        ),
        topLeft = Offset(wx, wy),
        size = Size(ww, wh)
    )
    if (skyBright > 0.02f) {
        drawRect(
            color = DawnMist.copy(alpha = skyBright),
            topLeft = Offset(wx, wy),
            size = Size(ww, wh)
        )
    }

    // Animated rain streaks clipped to window glass
    withTransform({
        clipRect(wx, wy, wx + ww, wy + wh)
    }) {
        snapshot.rainStreaks.forEach { r ->
            val rx = wx + r.x * ww
            val ry = wy + r.y * wh
            drawLine(
                color = Color(0x66A9BDC9),
                start = Offset(rx, ry),
                end = Offset(rx - 4f, ry + r.length * wh),
                strokeWidth = 1.6f
            )
        }
    }

    // Window mullions
    drawRect(color = WoodTrim, topLeft = Offset(wx - 8f, wy - 8f), size = Size(ww + 16f, wh + 18f), style = Stroke(width = 14f))
    for (i in 1..2) {
        val mx = wx + (ww / 3f) * i
        drawLine(color = Color(0xFF221B14), start = Offset(mx, wy), end = Offset(mx, wy + wh), strokeWidth = 4f)
    }
    for (j in 1..3) {
        val my = wy + (wh / 4f) * j
        drawLine(color = Color(0xFF221B14), start = Offset(wx, my), end = Offset(wx + ww, my), strokeWidth = 4.5f)
    }
    // Sill
    drawRect(color = Color(0xFF33291F), topLeft = Offset(wx - 14f, wy + wh), size = Size(ww + 28f, 12f))

    // Soft cool diagonal moonlight splash on floorboards
    drawPath(
        Path().apply {
            moveTo(wx, wy + wh + 10f)
            lineTo(wx + ww, wy + wh + 10f)
            lineTo(wx + ww + 90f, CorridorMap.FLOOR_Y + 95f)
            lineTo(wx + 24f, CorridorMap.FLOOR_Y + 95f)
            close()
        },
        color = Color(0xFF6B8596).copy(alpha = 0.08f + skyBright * 0.25f)
    )

    // Cast-iron radiator below window
    val rx = wx + 12f
    val ry = 456f
    val rw = ww - 24f
    val rh = CorridorMap.FLOOR_Y - ry - 4f
    drawRoundRect(
        color = Color(0xFF292722),
        topLeft = Offset(rx, ry),
        size = Size(rw, rh),
        cornerRadius = CornerRadius(6f, 6f)
    )
    var fx = rx + 10f
    while (fx < rx + rw - 8f) {
        drawRoundRect(
            color = Color(0xFF3F3B34),
            topLeft = Offset(fx, ry + 6f),
            size = Size(8f, rh - 12f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawLine(
            color = Color(0xFF151411),
            start = Offset(fx + 9f, ry + 8f),
            end = Offset(fx + 9f, ry + rh - 8f),
            strokeWidth = 2f
        )
        fx += 14f
    }
}

private fun DrawScope.drawPortraits(snapshot: GameSnapshot) {
    // Portrait 1 (left of window)
    drawSinglePortrait(
        cx = 262f,
        cy = 312f,
        w = 88f,
        h = 72f,
        tiltDeg = if (snapshot.portraitAltered) -8.5f else -3.2f,
        shattered = false
    )

    // Portrait 2 (near L-corner — shatters and bleeds slightly in Loops 1+)
    drawSinglePortrait(
        cx = CorridorMap.ZONE_PORTRAIT_X,
        cy = 318f,
        w = 80f,
        h = 98f,
        tiltDeg = if (snapshot.portraitAltered) 7.5f else 0.8f,
        shattered = snapshot.portraitAltered
    )
}

private fun DrawScope.drawSinglePortrait(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    tiltDeg: Float,
    shattered: Boolean
) {
    withTransform({
        rotate(degrees = tiltDeg, pivot = Offset(cx, cy - h * 0.45f))
    }) {
        // Outer tarnished frame
        drawRect(
            color = Color(0xFF473724),
            topLeft = Offset(cx - w * 0.5f - 6f, cy - h * 0.5f - 6f),
            size = Size(w + 12f, h + 12f)
        )
        drawRect(
            color = Color(0xFF1A140F),
            topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
            size = Size(w, h)
        )
        // Sepia canvas background
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF4C483A), Color(0xFF28241C))),
            topLeft = Offset(cx - w * 0.5f + 4f, cy - h * 0.5f + 4f),
            size = Size(w - 8f, h - 8f)
        )
        // Eerie minimal portrait silhouettes
        drawCircle(color = Color(0xFF1A1612), radius = 12f, center = Offset(cx - 12f, cy - 8f))
        drawOval(color = Color(0xFF1A1612), topLeft = Offset(cx - 28f, cy + 4f), size = Size(32f, 28f))
        drawCircle(color = Color(0xFF1A1612), radius = 10f, center = Offset(cx + 14f, cy - 4f))
        drawOval(color = Color(0xFF1A1612), topLeft = Offset(cx, cy + 7f), size = Size(28f, 25f))

        // Shattered glass crack & crimson hole in Loop 1+
        if (shattered) {
            drawCircle(color = VoidBlack, radius = 9f, center = Offset(cx + 2f, cy - 2f))
            val rayAngles = listOf(0.2, 0.9, 1.7, 2.5, 3.6, 4.7, 5.5)
            rayAngles.forEach { ang ->
                val ex = cx + 2f + (cos(ang) * 34f).toFloat()
                val ey = cy - 2f + (sin(ang) * 38f).toFloat()
                drawLine(
                    color = Color(0x99D6D0BC),
                    start = Offset(cx + 2f, cy - 2f),
                    end = Offset(ex, ey),
                    strokeWidth = 1.4f
                )
            }
            drawLine(
                color = CrimsonDried.copy(alpha = 0.8f),
                start = Offset(cx + 2f, cy + 5f),
                end = Offset(cx + 3f, cy + 36f),
                strokeWidth = 2.4f
            )
        }
    }
}

private fun DrawScope.drawRadioTable(snapshot: GameSnapshot) {
    val cx = CorridorMap.ZONE_RADIO_X
    val floorY = CorridorMap.FLOOR_Y

    // Wooden console table
    drawRect(color = Color(0xFF2D2116), topLeft = Offset(cx - 46f, 476f), size = Size(92f, 12f))
    drawRect(color = Color(0xFF1F160E), topLeft = Offset(cx - 38f, 488f), size = Size(10f, floorY - 488f))
    drawRect(color = Color(0xFF1F160E), topLeft = Offset(cx + 28f, 488f), size = Size(10f, floorY - 488f))

    // Vintage tube radio body
    val rw = 54f
    val rh = 34f
    val rx = cx - rw * 0.5f
    val ry = 476f - rh
    drawRoundRect(
        color = Color(0xFF3E291A),
        topLeft = Offset(rx, ry),
        size = Size(rw, rh),
        cornerRadius = CornerRadius(4f, 4f)
    )
    // Speaker grille
    for (i in 0..3) {
        val gy = ry + 8f + i * 5f
        drawLine(color = Color(0xFF1A120C), start = Offset(rx + 6f, gy), end = Offset(rx + 28f, gy), strokeWidth = 2f)
    }
    // Glowing amber tuning dial
    val dialPulse = if (snapshot.radioChatterActive) 0.9f + sin(snapshot.elapsedTime * 18.0).toFloat() * 0.1f else 0.55f
    drawRect(
        color = TungstenAmber.copy(alpha = dialPulse),
        topLeft = Offset(rx + 33f, ry + 7f),
        size = Size(16f, 11f)
    )
    val needleX = rx + 35f + (sin(snapshot.elapsedTime * 2.1).toFloat() * 0.5f + 0.5f) * 12f
    drawLine(color = CrimsonPulse, start = Offset(needleX, ry + 7f), end = Offset(needleX, ry + 18f), strokeWidth = 1.6f)

    // Broadcast wave rings when active
    if (snapshot.radioChatterActive || abs(snapshot.playerX - cx) < 120f) {
        val phase = (snapshot.elapsedTime * 1.4f) % 1f
        drawCircle(
            color = TungstenAmber.copy(alpha = (1f - phase) * 0.45f),
            radius = 18f + phase * 38f,
            center = Offset(cx, ry + 14f),
            style = Stroke(width = 1.6f)
        )
    }
}

private fun DrawScope.drawGrandfatherClock(snapshot: GameSnapshot) {
    val cx = CorridorMap.ZONE_CLOCK_X
    val floorY = CorridorMap.FLOOR_Y

    // Tall carved wooden casing
    drawRect(color = Color(0xFF281D13), topLeft = Offset(cx - 28f, 224f), size = Size(56f, floorY - 224f))
    drawRect(color = Color(0xFF3E2D1D), topLeft = Offset(cx - 32f, 214f), size = Size(64f, 14f))
    drawRect(color = Color(0xFF17110B), topLeft = Offset(cx - 22f, 310f), size = Size(44f, 165f))

    // Clock dial face
    val faceCenter = Offset(cx, 266f)
    drawCircle(color = Color(0xFFCEC7AE), radius = 21f, center = faceCenter)
    drawCircle(color = Color(0xFF473624), radius = 21f, center = faceCenter, style = Stroke(width = 3f))

    // Hands stuck near 23:59 (or spinning backwards in Loops 1..3)
    val minAng = -PI / 2.0 - 0.14 + snapshot.clockAngleOffset
    val hrAng = -PI / 2.0 - 0.04 + snapshot.clockAngleOffset * 0.15
    drawLine(
        color = VoidBlack,
        start = faceCenter,
        end = Offset(faceCenter.x + cos(minAng).toFloat() * 15f, faceCenter.y + sin(minAng).toFloat() * 15f),
        strokeWidth = 2.2f
    )
    drawLine(
        color = VoidBlack,
        start = faceCenter,
        end = Offset(faceCenter.x + cos(hrAng).toFloat() * 10f, faceCenter.y + sin(hrAng).toFloat() * 10f),
        strokeWidth = 3f
    )

    // Swinging brass pendulum
    val pSwing = if (snapshot.loopIndex == 0 && abs(snapshot.playerX - cx) < 95f) 0f else sin(snapshot.elapsedTime * 2.1).toFloat() * 12f
    drawLine(
        color = Color(0xFF9C7A3D),
        start = Offset(cx, 326f),
        end = Offset(cx + pSwing, 428f),
        strokeWidth = 2.5f
    )
    drawCircle(
        color = TungstenAmber.copy(alpha = 0.85f),
        radius = 8.5f,
        center = Offset(cx + pSwing, 430f)
    )
}

private fun DrawScope.drawPaperBag(snapshot: GameSnapshot) {
    val bx = CorridorMap.ZONE_BAG_X
    val by = CorridorMap.FLOOR_Y + 4f
    val twitch = snapshot.bagTwitch * 3.5f

    // Subtle shadow
    drawOval(color = Color(0x88000000), topLeft = Offset(bx - 18f, by - 4f), size = Size(36f, 12f))

    // Crumpled blood-stained paper bag
    val bag = Path().apply {
        moveTo(bx - 14f, by)
        lineTo(bx - 12f - twitch * 0.4f, by - 36f - twitch)
        lineTo(bx + 1f, by - 42f - twitch * 0.5f)
        lineTo(bx + 13f + twitch * 0.4f, by - 34f - twitch)
        lineTo(bx + 15f, by)
        close()
    }
    drawPath(bag, color = Color(0xFF6B533B))
    drawPath(bag, color = Color(0xFF3E2D1E), style = Stroke(width = 1.6f))
    // Blood stain corner
    drawOval(color = CrimsonDried.copy(alpha = 0.72f), topLeft = Offset(bx - 6f, by - 22f), size = Size(14f, 12f))
}

private fun DrawScope.drawCornerTunnel(snapshot: GameSnapshot) {
    // Architectural corner recession echoing the haunting deep corridor turn in the concept art
    val startX = 1008f
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color(0xCC060605), Color(0xAA0A0A08))
        ),
        topLeft = Offset(startX - 30f, 128f),
        size = Size(90f, CorridorMap.FLOOR_Y - 128f)
    )
    // Corner vertical wood pillar trim
    drawRect(
        color = Color(0xFF28221A),
        topLeft = Offset(startX, 128f),
        size = Size(14f, CorridorMap.FLOOR_Y - 128f)
    )
}

private fun DrawScope.drawTelephoneTable(snapshot: GameSnapshot) {
    val cx = CorridorMap.ZONE_PHONE_X
    val floorY = CorridorMap.FLOOR_Y

    // Small round hallway table
    drawRect(color = Color(0xFF291F15), topLeft = Offset(cx - 28f, 480f), size = Size(56f, 10f))
    drawRect(color = Color(0xFF1A130D), topLeft = Offset(cx - 5f, 490f), size = Size(10f, floorY - 490f))

    // Shake when ringing!
    val jitter = if (snapshot.phoneRinging) (sin(snapshot.elapsedTime * 48.0).toFloat() * 3.5f) else 0f
    val px = cx + jitter
    val py = 468f

    // Antique rotary phone silhouette
    drawRoundRect(
        color = Color(0xFF1A1918),
        topLeft = Offset(px - 16f, py - 8f),
        size = Size(32f, 20f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    // Handset cradle
    drawLine(
        color = Color(0xFF2C2B28),
        start = Offset(px - 20f, py - 11f),
        end = Offset(px + 20f, py - 11f),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )
    // Dial face
    drawCircle(color = Color(0xFF9C947C), radius = 6f, center = Offset(px, py + 3f))

    // Visual ring ripple
    if (snapshot.phoneRinging) {
        val phase = (snapshot.elapsedTime * 2.2f) % 1f
        drawCircle(
            color = TungstenAmber.copy(alpha = (1f - phase) * 0.72f),
            radius = 20f + phase * 42f,
            center = Offset(px, py - 4f),
            style = Stroke(width = 2.2f)
        )
    }
}

private fun DrawScope.drawCribAndDoll(snapshot: GameSnapshot) {
    val cx = CorridorMap.ZONE_CRIB_X
    val floorY = CorridorMap.FLOOR_Y + 6f

    // Wooden baby crib
    drawRect(color = Color(0xFF4F4334), topLeft = Offset(cx - 42f, floorY - 58f), size = Size(84f, 44f), style = Stroke(width = 4f))
    for (i in 1..6) {
        val bx = cx - 42f + i * 12f
        drawLine(color = Color(0xFF3E3428), start = Offset(bx, floorY - 58f), end = Offset(bx, floorY - 14f), strokeWidth = 2.4f)
    }
    // Rockers
    drawLine(color = Color(0xFF2B2219), start = Offset(cx - 48f, floorY - 4f), end = Offset(cx + 48f, floorY - 4f), strokeWidth = 4f)
    // Blood smudge on crib
    drawOval(color = CrimsonDried.copy(alpha = 0.55f), topLeft = Offset(cx - 26f, floorY - 48f), size = Size(18f, 12f))

    // Fallen rag doll on the floor next to crib
    val dx = cx - 64f
    val dy = floorY + 2f
    drawCircle(color = Color(0xFF9F8974), radius = 7.5f, center = Offset(dx, dy - 6f))
    drawOval(color = Color(0xFF6B5344), topLeft = Offset(dx + 4f, dy - 10f), size = Size(16f, 11f))
    drawCircle(color = Color(0xFF1A1412), radius = 1.6f, center = Offset(dx - 2f, dy - 8f))
    drawCircle(color = Color(0xFF1A1412), radius = 1.6f, center = Offset(dx + 2f, dy - 7f))
}

private fun DrawScope.drawBathroomDoorway(snapshot: GameSnapshot) {
    val bx = CorridorMap.ZONE_BATHROOM_X - 58f
    val by = 204f
    val bw = 116f
    val bh = CorridorMap.FLOOR_Y - by
    val f = snapshot.bathLightFlicker

    // Outer frame
    drawRect(color = WoodTrim, topLeft = Offset(bx - 12f, by - 12f), size = Size(bw + 24f, bh + 12f))
    // Cold sickly cyan-green fluorescent interior
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFF1B3A35),
                BathFluorescent.copy(alpha = 0.42f * f),
                Color(0xFF162724)
            )
        ),
        topLeft = Offset(bx, by),
        size = Size(bw, bh)
    )
    // Overhead fluorescent tube
    drawRect(
        color = BathGlow.copy(alpha = 0.9f * f),
        topLeft = Offset(bx + 20f, by + 18f),
        size = Size(bw - 40f, 7f)
    )
    // Mirror
    drawRect(
        color = Color(0xFF284844),
        topLeft = Offset(bx + 26f, by + 76f),
        size = Size(58f, 96f)
    )
    drawRect(color = Color(0xFF4F7872), topLeft = Offset(bx + 26f, by + 76f), size = Size(58f, 96f), style = Stroke(width = 3f))

    // Creepy reflection in mirror during Loops 1+
    if (snapshot.loopIndex >= 1) {
        drawCircle(color = Color(0xAA070A09), radius = 11f, center = Offset(bx + 54f, by + 114f))
        drawOval(color = Color(0xAA070A09), topLeft = Offset(bx + 38f, by + 126f), size = Size(32f, 44f))
    }

    // Porcelain pedestal sink
    drawOval(color = Color(0xFF7B9B96).copy(alpha = 0.72f), topLeft = Offset(bx + 24f, by + 216f), size = Size(60f, 22f))
    drawRect(color = Color(0xFF5D7B77).copy(alpha = 0.7f), topLeft = Offset(bx + 46f, by + 236f), size = Size(16f, bh - 236f))

    // Dripping water drop synced roughly to audio dripTimer
    val dropY = by + 202f + ((snapshot.elapsedTime * 88f) % 24f)
    drawCircle(color = BathGlow.copy(alpha = 0.7f), radius = 2.4f, center = Offset(bx + 54f, dropY))
}

private fun DrawScope.drawExitDoor(snapshot: GameSnapshot) {
    val ex = CorridorMap.ZONE_EXIT_X - 52f
    val ey = 212f
    val ew = 104f
    val eh = CorridorMap.FLOOR_Y - ey

    // Frame
    drawRect(color = WoodTrim, topLeft = Offset(ex - 12f, ey - 12f), size = Size(ew + 24f, eh + 12f))

    // Behind door: void, pulsing crimson (Loop 3 false exit), or dawn mist (Final Loop!)
    val behindColor = when {
        snapshot.exitDoorOpenAmount > 0.45f -> DawnMist
        snapshot.loopIndex == 3 -> CrimsonPulse
        else -> VoidBlack
    }
    drawRect(
        brush = Brush.verticalGradient(listOf(behindColor.copy(alpha = 0.9f), behindColor.copy(alpha = 0.55f))),
        topLeft = Offset(ex, ey),
        size = Size(ew, eh)
    )

    // Swinging door leaf scaled horizontally by openAmount
    val leafWidth = ew * (1f - snapshot.exitDoorOpenAmount * 0.78f)
    if (leafWidth > 4f) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF423224), Color(0xFF231A12))),
            topLeft = Offset(ex, ey),
            size = Size(leafWidth, eh)
        )
        if (leafWidth > 32f) {
            drawRect(color = Color(0xFF1A130D), topLeft = Offset(ex + 12f, ey + 28f), size = Size(leafWidth - 24f, 114f), style = Stroke(width = 3f))
            drawRect(color = Color(0xFF1A130D), topLeft = Offset(ex + 12f, ey + 172f), size = Size(leafWidth - 24f, 134f), style = Stroke(width = 3f))
            // Brass deadbolt knob
            drawCircle(color = TungstenAmber.copy(alpha = 0.85f), radius = 6.5f, center = Offset(ex + leafWidth - 15f, ey + 188f))
        }
    }

    // Subtle pulsing crimson frame aura in Loop 3
    if (snapshot.loopIndex == 3) {
        val pulse = 0.35f + sin(snapshot.elapsedTime * 3.1).toFloat() * 0.14f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(CrimsonPulse.copy(alpha = pulse), Color.Transparent),
                center = Offset(ex + ew * 0.6f, ey + eh * 0.5f),
                radius = 230f
            ),
            radius = 230f,
            center = Offset(ex + ew * 0.6f, ey + eh * 0.5f)
        )
    }

    // Cool dawn mist light pouring through open exit in Final Loop
    if (snapshot.exitDoorOpenAmount > 0.4f) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(DawnMist.copy(alpha = 0.48f), Color.Transparent),
                center = Offset(ex + ew * 0.5f, ey + eh * 0.5f),
                radius = 300f
            ),
            radius = 300f,
            center = Offset(ex + ew * 0.5f, ey + eh * 0.5f)
        )
    }
}

private fun DrawScope.drawLisaEntity(snapshot: GameSnapshot) {
    val jitterX = if (snapshot.lisaJitter > 0.1f) {
        sin(snapshot.elapsedTime * 57.0).toFloat() * snapshot.lisaJitter
    } else 0f
    val lx = snapshot.lisaX + jitterX
    val floorY = CorridorMap.FLOOR_Y + 6f
    val alpha = snapshot.lisaAlpha.coerceIn(0f, 1f)
    val bob = sin(snapshot.elapsedTime * 1.9).toFloat() * 3f

    // Uncanny aura behind figure
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xFF060605).copy(alpha = 0.72f * alpha), Color.Transparent),
            center = Offset(lx, floorY - 120f),
            radius = 120f
        ),
        topLeft = Offset(lx - 75f, floorY - 265f),
        size = Size(150f, 260f)
    )

    // Torn elongated dress silhouette
    val dress = Path().apply {
        moveTo(lx - 18f, floorY - 196f + bob)
        lineTo(lx + 18f, floorY - 196f + bob)
        lineTo(lx + 34f, floorY - 6f)
        lineTo(lx + 12f, floorY - 18f)
        lineTo(lx, floorY)
        lineTo(lx - 16f, floorY - 16f)
        lineTo(lx - 32f, floorY - 4f)
        close()
    }
    drawPath(dress, color = Color(0xFF0B0A09).copy(alpha = alpha))

    // Slender dangling arms
    drawLine(
        color = Color(0xFF141110).copy(alpha = alpha),
        start = Offset(lx - 18f, floorY - 190f + bob),
        end = Offset(lx - 26f, floorY - 108f + bob),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF141110).copy(alpha = alpha),
        start = Offset(lx + 18f, floorY - 190f + bob),
        end = Offset(lx + 24f, floorY - 114f + bob),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )

    // Head & long stringy hair
    drawOval(
        color = Color(0xFF090807).copy(alpha = alpha),
        topLeft = Offset(lx - 24f, floorY - 252f + bob),
        size = Size(48f, 68f)
    )

    // Faint glowing pinprick eyes
    val eyeAlpha = (snapshot.lisaEyeGlow * alpha).coerceIn(0f, 1f)
    if (eyeAlpha > 0.05f) {
        drawCircle(color = ParchmentBone.copy(alpha = eyeAlpha), radius = 2.6f, center = Offset(lx - 6f, floorY - 224f + bob))
        drawCircle(color = ParchmentBone.copy(alpha = eyeAlpha), radius = 2.6f, center = Offset(lx + 6f, floorY - 224f + bob))
    }
}

private fun DrawScope.drawProtagonist(snapshot: GameSnapshot) {
    val px = snapshot.playerX
    val floorY = CorridorMap.FLOOR_Y + 18f
    val facing = snapshot.playerFacing
    val crouchDrop = if (snapshot.isCrouching) 44f else 0f
    val moving = snapshot.playerSpeedNorm > 0.08f
    val stride = if (moving) sin(snapshot.walkPhase.toDouble()).toFloat() else 0f
    val bob = if (moving) abs(cos(snapshot.walkPhase.toDouble()).toFloat()) * 5.5f else sin(snapshot.walkPhase.toDouble()).toFloat() * 1.8f

    // Grounded elliptical shadow
    drawOval(
        color = Color(0x99000000),
        topLeft = Offset(px - 36f, floorY - 10f),
        size = Size(72f, 20f)
    )

    withTransform({
        scale(scaleX = facing, scaleY = 1f, pivot = Offset(px, floorY))
    }) {
        val lean = if (snapshot.isSprinting) 9f else if (snapshot.isCrouching) 12f else 0f

        // Back leg (denim jeans)
        val backFootX = px - stride * 24f
        drawLine(
            color = Color(0xFF283443),
            start = Offset(px - 4f + lean * 0.2f, floorY - 96f + crouchDrop * 0.55f - bob),
            end = Offset(backFootX, floorY - 8f),
            strokeWidth = 17f,
            cap = StrokeCap.Round
        )
        drawOval(color = Color(0xFF241B14), topLeft = Offset(backFootX - 10f, floorY - 12f), size = Size(26f, 12f))

        // Front leg
        val frontFootX = px + stride * 24f
        drawLine(
            color = Color(0xFF334357),
            start = Offset(px + 4f + lean * 0.2f, floorY - 96f + crouchDrop * 0.55f - bob),
            end = Offset(frontFootX, floorY - 6f),
            strokeWidth = 18f,
            cap = StrokeCap.Round
        )
        drawOval(color = Color(0xFF2E2218), topLeft = Offset(frontFootX - 8f, floorY - 11f), size = Size(27f, 12f))

        // Torso (olive-brown hooded jacket matching concept art!)
        val torsoTop = floorY - 178f + crouchDrop - bob
        val torso = Path().apply {
            moveTo(px - 18f + lean * 0.3f, torsoTop + 82f)
            lineTo(px - 20f + lean, torsoTop + 8f)
            lineTo(px + 18f + lean, torsoTop + 6f)
            lineTo(px + 20f + lean * 0.3f, torsoTop + 82f)
            close()
        }
        drawPath(torso, color = Color(0xFF534E3C))
        drawPath(torso, color = Color(0xFF2B281E), style = Stroke(width = 2.5f))

        // Hood fold on back
        drawOval(
            color = Color(0xFF423D2E),
            topLeft = Offset(px - 25f + lean, torsoTop - 4f),
            size = Size(24f, 20f)
        )

        // Head & dark brown hair
        val headCenter = Offset(px + 4f + lean, torsoTop - 22f)
        drawCircle(color = Color(0xFFB8967B), radius = 19f, center = headCenter)
        // Hair cap
        drawArc(
            color = Color(0xFF261D16),
            startAngle = 140f,
            sweepAngle = 225f,
            useCenter = true,
            topLeft = Offset(headCenter.x - 21f, headCenter.y - 21f),
            size = Size(42f, 40f)
        )
        // Subtle eye/profile shade
        drawCircle(color = Color(0xFF1F1915), radius = 2.2f, center = Offset(headCenter.x + 11f, headCenter.y - 2f))

        // Forearm holding flashlight
        val handX = px + 36f + lean
        val handY = torsoTop + 44f
        drawLine(
            color = Color(0xFF5D5744),
            start = Offset(px + 10f + lean, torsoTop + 26f),
            end = Offset(handX, handY),
            strokeWidth = 14f,
            cap = StrokeCap.Round
        )
        // Hand & Flashlight barrel
        drawCircle(color = Color(0xFFB8967B), radius = 6f, center = Offset(handX, handY))
        drawRect(
            color = Color(0xFF252420),
            topLeft = Offset(handX - 2f, handY - 5f),
            size = Size(22f, 10f)
        )
        if (snapshot.flashlightOn) {
            drawCircle(
                color = TungstenWarmGlow.copy(alpha = snapshot.flashlightFlicker),
                radius = 4.5f,
                center = Offset(handX + 20f, handY)
            )
        }
    }
}

private fun DrawScope.drawFlashlightBeam(snapshot: GameSnapshot) {
    val px = snapshot.playerX
    val floorY = CorridorMap.FLOOR_Y + 18f
    val facing = snapshot.playerFacing
    val crouchDrop = if (snapshot.isCrouching) 44f else 0f
    val lean = if (snapshot.isSprinting) 9f else if (snapshot.isCrouching) 12f else 0f
    val bob = if (snapshot.playerSpeedNorm > 0.08f) abs(cos(snapshot.walkPhase.toDouble()).toFloat()) * 5.5f else 0f

    val originX = px + facing * (56f + lean)
    val originY = floorY - 134f + crouchDrop - bob

    val beamLen = if (snapshot.isFocusing) 480f else 370f
    val spread = if (snapshot.isFocusing) 68f else 128f
    val alpha = (if (snapshot.isFocusing) 0.44f else 0.30f) * snapshot.flashlightFlicker

    val endX = originX + facing * beamLen
    val cone = Path().apply {
        moveTo(originX, originY - 4f)
        lineTo(endX, originY - spread * 0.45f)
        lineTo(endX, originY + spread * 0.92f)
        lineTo(originX, originY + 5f)
        close()
    }

    drawPath(
        path = cone,
        brush = Brush.horizontalGradient(
            colors = listOf(
                TungstenWarmGlow.copy(alpha = alpha),
                TungstenAmber.copy(alpha = alpha * 0.45f),
                Color.Transparent
            ),
            startX = originX,
            endX = endX
        )
    )
}

private fun DrawScope.drawDustMotes(snapshot: GameSnapshot) {
    val px = snapshot.playerX
    val facing = snapshot.playerFacing
    snapshot.dustParticles.forEach { p ->
        val distAhead = (p.x - px) * facing
        val inBeam = snapshot.flashlightOn && distAhead in 25f..390f && p.y in 310f..560f
        val color = if (inBeam) {
            TungstenWarmGlow.copy(alpha = (p.alpha * 1.45f).coerceAtMost(0.92f))
        } else {
            ParchmentBone.copy(alpha = p.alpha * 0.28f)
        }
        drawCircle(
            color = color,
            radius = if (inBeam) p.size * 1.25f else p.size,
            center = Offset(p.x, p.y)
        )
    }
}

private fun DrawScope.drawActivePropGlint(prop: PropType, snapshot: GameSnapshot) {
    val x = when (prop) {
        PropType.SPAWN_DOOR -> CorridorMap.ZONE_SPAWN_X - 40f
        PropType.WINDOW -> CorridorMap.ZONE_WINDOW_X
        PropType.RADIO -> CorridorMap.ZONE_RADIO_X
        PropType.CLOCK -> CorridorMap.ZONE_CLOCK_X
        PropType.PAPER_BAG -> CorridorMap.ZONE_BAG_X
        PropType.PORTRAIT -> CorridorMap.ZONE_PORTRAIT_X
        PropType.PHONE -> CorridorMap.ZONE_PHONE_X
        PropType.CRIB -> CorridorMap.ZONE_CRIB_X
        PropType.BATHROOM -> CorridorMap.ZONE_BATHROOM_X
        PropType.EXIT_DOOR -> CorridorMap.ZONE_EXIT_X
    }
    val y = when (prop) {
        PropType.PAPER_BAG -> 510f
        PropType.RADIO, PropType.PHONE -> 418f
        PropType.CRIB -> 472f
        else -> 355f
    }
    val pulse = 0.5f + sin(snapshot.elapsedTime * 5.0).toFloat() * 0.35f
    drawCircle(
        color = ParchmentBone.copy(alpha = pulse * 0.8f),
        radius = 8f,
        center = Offset(x, y),
        style = Stroke(width = 2f)
    )
    drawCircle(
        color = TungstenWarmGlow.copy(alpha = pulse),
        radius = 3f,
        center = Offset(x, y)
    )
}

private fun DrawScope.drawTensionVignette(snapshot: GameSnapshot, w: Float, h: Float) {
    val ten = snapshot.tension
    val edgeColor = if (ten > 0.42f || snapshot.isTooLoud) {
        val redMix = ((ten - 0.38f) * 1.2f).coerceIn(0f, 0.55f)
        Color(
            red = redMix * 0.7f,
            green = 0.02f,
            blue = 0.02f,
            alpha = 0.72f + ten * 0.22f
        )
    } else {
        Color(0xBB050504)
    }

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Transparent, edgeColor),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = w * (0.68f - ten * 0.14f)
        ),
        size = Size(w, h)
    )
}

private fun DrawScope.drawCrtOverlay(w: Float, h: Float, time: Float) {
    // Subtle dark horizontal scanlines
    val lineColor = Color(0x16000000)
    var y = 0f
    while (y < h) {
        drawLine(color = lineColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.5f)
        y += 5f
    }
    // Lightweight moving grain specks (few points = zero perf drag)
    val frameSeed = (time * 24f).toInt()
    val grainRng = Random(frameSeed)
    repeat(32) {
        val gx = grainRng.nextFloat() * w
        val gy = grainRng.nextFloat() * h
        drawCircle(
            color = Color(0x18FFFFFF),
            radius = 1.2f,
            center = Offset(gx, gy)
        )
    }
}

private fun DrawScope.drawBrightnessAdjustment(brightness: Float, w: Float, h: Float) {
    when {
        brightness < 0.98f -> {
            drawRect(
                color = Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.6f)),
                size = Size(w, h)
            )
        }
        brightness > 1.02f -> {
            drawRect(
                color = Color(0xFFEEE8D2).copy(alpha = ((brightness - 1f) * 0.35f).coerceIn(0f, 0.3f)),
                size = Size(w, h)
            )
        }
    }
}

private fun DrawScope.drawJumpscareOverlay(snapshot: GameSnapshot, w: Float, h: Float) {
    val p = snapshot.jumpscareStatic
    drawRect(color = CrimsonDried.copy(alpha = 0.52f * p), size = Size(w, h))

    // Looming grotesque silhouette flash
    val rng = Random((snapshot.elapsedTime * 60f).toInt())
    val cx = w * 0.5f + (rng.nextFloat() - 0.5f) * 32f
    val cy = h * 0.48f + (rng.nextFloat() - 0.5f) * 24f
    drawOval(color = VoidBlack.copy(alpha = 0.94f), topLeft = Offset(cx - 170f, cy - 230f), size = Size(340f, 490f))
    drawCircle(color = ParchmentBone, radius = 14f, center = Offset(cx - 54f, cy - 42f))
    drawCircle(color = ParchmentBone, radius = 14f, center = Offset(cx + 54f, cy - 42f))

    // Horizontal static tear bars
    repeat(18) {
        val sy = rng.nextFloat() * h
        val sh = 3f + rng.nextFloat() * 14f
        drawRect(
            color = ParchmentBone.copy(alpha = 0.25f + rng.nextFloat() * 0.4f),
            topLeft = Offset(0f, sy),
            size = Size(w, sh)
        )
    }
}
