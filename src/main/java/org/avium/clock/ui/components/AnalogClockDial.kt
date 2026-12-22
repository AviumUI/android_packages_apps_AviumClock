/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Expressive Material 3 Analog Clock Canvas with adaptive DayNight Monet colors.
 */
@Composable
fun AnalogClockDial(
    time: ZonedDateTime,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
) {
    val dialFill = MaterialTheme.colorScheme.surfaceContainerLow
    val outerRing = MaterialTheme.colorScheme.surfaceContainerHighest
    val majorTick = MaterialTheme.colorScheme.primary
    val minorTick = MaterialTheme.colorScheme.outlineVariant
    val hourHandColor = MaterialTheme.colorScheme.onSurface
    val minuteHandColor = MaterialTheme.colorScheme.primary
    val secondHandColor = MaterialTheme.colorScheme.tertiary
    val hubInner = MaterialTheme.colorScheme.surface

    val seconds = time.second + (time.nano / 1_000_000_000f)
    val minutes = time.minute + (seconds / 60f)
    val hours = (time.hour % 12) + (minutes / 60f)

    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // Dial surface
        drawCircle(
            color = dialFill,
            radius = radius,
            center = center,
        )

        // Expressive outer bezel ring
        drawCircle(
            color = outerRing,
            radius = radius - 4.dp.toPx(),
            center = center,
            style = Stroke(width = 6.dp.toPx()),
        )

        // 12 hour markers (bold pills at 12/3/6/9)
        for (i in 0 until 12) {
            val angleRad = ((i * 30.0) - 90.0) * PI / 180.0
            val isCardinal = i % 3 == 0
            val outerR = radius - 14.dp.toPx()
            val innerR = if (isCardinal) radius - 25.dp.toPx() else radius - 20.dp.toPx()
            val start = Offset(
                center.x + (cos(angleRad) * innerR).toFloat(),
                center.y + (sin(angleRad) * innerR).toFloat(),
            )
            val end = Offset(
                center.x + (cos(angleRad) * outerR).toFloat(),
                center.y + (sin(angleRad) * outerR).toFloat(),
            )
            drawLine(
                color = if (isCardinal) majorTick else minorTick,
                start = start,
                end = end,
                strokeWidth = if (isCardinal) 4.dp.toPx() else 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Hour hand
        val hourAngleRad = ((hours * 30.0) - 90.0) * PI / 180.0
        val hourLen = radius * 0.46f
        drawLine(
            color = hourHandColor,
            start = center,
            end = Offset(
                center.x + (cos(hourAngleRad) * hourLen).toFloat(),
                center.y + (sin(hourAngleRad) * hourLen).toFloat(),
            ),
            strokeWidth = 6.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Minute hand
        val minuteAngleRad = ((minutes * 6.0) - 90.0) * PI / 180.0
        val minuteLen = radius * 0.68f
        drawLine(
            color = minuteHandColor,
            start = center,
            end = Offset(
                center.x + (cos(minuteAngleRad) * minuteLen).toFloat(),
                center.y + (sin(minuteAngleRad) * minuteLen).toFloat(),
            ),
            strokeWidth = 4.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Second hand with counterweight tail
        val secondAngleRad = ((seconds * 6.0) - 90.0) * PI / 180.0
        val secondLen = radius * 0.74f
        val tailLen = radius * 0.16f
        drawLine(
            color = secondHandColor,
            start = Offset(
                center.x - (cos(secondAngleRad) * tailLen).toFloat(),
                center.y - (sin(secondAngleRad) * tailLen).toFloat(),
            ),
            end = Offset(
                center.x + (cos(secondAngleRad) * secondLen).toFloat(),
                center.y + (sin(secondAngleRad) * secondLen).toFloat(),
            ),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Center hub
        drawCircle(
            color = minuteHandColor,
            radius = 6.5.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = hubInner,
            radius = 2.8.dp.toPx(),
            center = center,
        )
    }
}
