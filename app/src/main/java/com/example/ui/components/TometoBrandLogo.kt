package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * Tometo Player 5-stroke tilted waveform logo mark (SVG viewBox 0 0 44 40).
 */
@Composable
fun TometoBrandLogo(
    tint: Color,
    modifier: Modifier = Modifier.size(width = 34.dp, height = 31.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 44f
        val sy = size.height / 40f
        val strokePx = 5.8f * ((sx + sy) / 2f)

        val segments = listOf(
            Offset(6f * sx, 23f * sy) to Offset(7.8f * sx, 16f * sy),
            Offset(12.1f * sx, 30f * sy) to Offset(17.1f * sx, 10f * sy),
            Offset(17.6f * sx, 35f * sy) to Offset(25.2f * sx, 5f * sy),
            Offset(26f * sx, 29f * sy) to Offset(30.7f * sx, 11f * sy),
            Offset(35f * sx, 24f * sy) to Offset(37.1f * sx, 16f * sy)
        )
        segments.forEach { (start, end) ->
            drawLine(
                color = tint,
                start = start,
                end = end,
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}
