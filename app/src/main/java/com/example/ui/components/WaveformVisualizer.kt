package com.example.ui.components

import androidx.compose.ui.semantics.*
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTometoPalette
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WaveformVisualizer(
    progress: Float,
    isPlaying: Boolean,
    seedKey: String,
    modifier: Modifier = Modifier,
    waveform: List<Int> = emptyList(),
    barHeight: Dp = 56.dp,
    showCursor: Boolean = true,
    onSeekFraction: ((Float) -> Unit)? = null,
    onSeekFinished: (() -> Unit)? = null,
    onSeekCancelled: (() -> Unit)? = null
) {
    val palette = LocalTometoPalette.current

    val baseHeights = remember(seedKey, waveform) {
        if (waveform.isNotEmpty()) {
            waveform.map { (it.coerceAtLeast(8) / 100f).coerceIn(0.08f, 1f) }
        } else {
            val count = 64
            val hash = seedKey.hashCode()
            List(count) { idx ->
                val raw = abs(sin((idx * 0.43f) + (hash % 19) * 0.31f))
                (0.14f + (raw * 0.84f)).coerceIn(0.12f, 1f)
            }
        }
    }

    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "waveform_pulse")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveform_phase"
        )
        animated
    } else {
        0f
    }

    val clampedProgress = progress.coerceIn(0f, 1f)

    val seekNow = rememberUpdatedState(onSeekFraction)
    val cancelNow = rememberUpdatedState(onSeekCancelled)
    val finishNow = rememberUpdatedState(onSeekFinished)
    val interactiveModifier = if (onSeekFraction != null) {
        modifier.semantics {
            contentDescription = "Playback position"
            progressBarRangeInfo = ProgressBarRangeInfo(clampedProgress, 0f..1f)
            setProgress { target ->
                seekNow.value?.invoke(target.coerceIn(0f,1f))
                finishNow.value?.invoke()
                true
            }
        }
            .pointerInput(seedKey) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    seekNow.value?.invoke(frac)
                    finishNow.value?.invoke()
                }
            }
            .pointerInput(seedKey) {
                detectHorizontalDragGestures(
                    onDragEnd = { finishNow.value?.invoke() },
                    onDragCancel = { cancelNow.value?.invoke() }
                ) { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    seekNow.value?.invoke(frac)
                }
            }
    } else {
        modifier
    }

    Canvas(
        modifier = interactiveModifier
            .fillMaxWidth()
            .height(barHeight)
            .testTag("waveform_visualizer")
    ) {
        val totalBars = baseHeights.size
        val slotWidth = size.width / totalBars
        val barWidth = (slotWidth * 0.62f).coerceAtLeast(2.2f)
        val centerY = size.height / 2f
        val pastCount = (clampedProgress * totalBars).roundToInt()

        for (i in 0 until totalBars) {
            val dynamicMod = if (isPlaying) {
                0.88f + 0.12f * sin(phase + i * 0.42f)
            } else {
                1f
            }
            val barFraction = (baseHeights[i] * dynamicMod).coerceIn(0.08f, 1f)
            val rectHeight = size.height * barFraction
            val barColor = if (i < pastCount) {
                palette.accent5
            } else {
                palette.waveformRest
            }
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, centerY - rectHeight / 2f),
                size = Size(barWidth, rectHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }

        // CSS .cursor vertical needle
        if (showCursor) {
            val cursorX = (clampedProgress * size.width).coerceIn(1.5.dp.toPx(), size.width - 1.5.dp.toPx())
            val needleWidth = 2.dp.toPx()
            drawRoundRect(
                color = palette.background50.copy(alpha = 0.7f),
                topLeft = Offset(cursorX - needleWidth / 2f - 1.dp.toPx(), -1.dp.toPx()),
                size = Size(needleWidth + 2.dp.toPx(), size.height + 2.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                color = palette.text15,
                topLeft = Offset(cursorX - needleWidth / 2f, -1.dp.toPx()),
                size = Size(needleWidth, size.height + 2.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}
