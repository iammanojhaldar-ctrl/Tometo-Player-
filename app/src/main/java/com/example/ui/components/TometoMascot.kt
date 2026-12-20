package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalTometoPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class DancePose(
    val sway: Float,
    val lean: Float,
    val leftArm: Float,
    val rightArm: Float,
    val step: Float,
    val look: Float,
    val bow: Float
)

private val TometoDancePoses = listOf(
    DancePose(3f, 5f, 12f, 12f, 1f, 0f, 0f),
    DancePose(4f, 8f, 40f, 10f, 3f, -3f, 1f),
    DancePose(4f, 8f, 10f, 40f, 3f, 3f, 1f),
    DancePose(5f, 10f, 68f, 26f, 4f, -4f, 0f),
    DancePose(5f, 10f, 26f, 68f, 4f, 4f, 0f),
    DancePose(3f, 6f, -38f, -38f, 1f, 0f, 4f),
    DancePose(2f, 5f, -30f, 55f, 2f, 4f, 0f),
    DancePose(4f, 9f, 85f, 12f, 4f, -4f, 1f),
    DancePose(4f, 9f, 12f, 85f, 4f, 4f, 1f),
    DancePose(3f, 7f, 72f, 72f, 3f, 0f, 0f),
    DancePose(2f, 4f, 4f, 4f, 1f, 0f, 5f),
    DancePose(4f, 8f, 10f, 64f, 3f, 4f, 0f),
    DancePose(4f, 8f, 64f, 10f, 3f, -4f, 0f),
    DancePose(5f, 11f, 40f, 40f, 5f, 0f, 1f),
    DancePose(5f, 10f, 100f, 22f, 5f, -4f, 0f),
    DancePose(5f, 10f, 22f, 100f, 5f, 4f, 0f),
    DancePose(4f, 6f, -32f, -32f, 2f, 0f, 3f),
    DancePose(3f, 7f, 89f, 89f, 4f, 0f, 0f),
    DancePose(4f, 9f, 54f, 33f, 3f, -3f, 1f),
    DancePose(3f, 6f, 16f, 38f, 2f, 2f, 2f)
)

private val TometoBlinks = floatArrayOf(
    2.1f, 5.8f, 10f, 14.7f, 18.2f, 23.8f, 29.9f, 34.6f, 39f, 44.1f, 48.8f, 53.3f, 58.4f
)

private fun parseSvgPath(d: String): Path = PathParser().parsePathString(d).toPath()

private class TomatoVectorPaths {
    val leftFoot = parseSvgPath("M32 102Q24 104 23 112Q23 118 37 117Q48 117 48 107L44 100Z")
    val leftFootHi = parseSvgPath("M28 111Q30 107 34 107")
    val rightFoot = parseSvgPath("M88 102Q96 104 97 112Q97 118 83 117Q72 117 72 107L76 100Z")
    val rightFootHi = parseSvgPath("M92 111Q90 107 86 107")

    val body = parseSvgPath("M60 29C48 22 36 22 24 29 9 37 3 52 5 69 7 89 21 103 40 107 48 110 55 109 61 108 73 111 87 107 96 101 109 94 116 79 115 63 115 47 107 33 94 28 83 23 72 22 60 29Z")
    val shineArea = parseSvgPath("M11 70C7 51 19 31 37 30 62 28 58 42 40 53 24 63 21 84 11 70Z")
    val specularArc = parseSvgPath("M19 55Q23 41 36 38")
    val rightRimHi = parseSvgPath("M88 32Q115 40 109 72Q105 44 88 32Z")
    val lowerRimHi = parseSvgPath("M19 85Q30 100 53 102Q30 104 19 85ZM72 103Q97 96 103 82Q99 99 72 103Z")
    val shadeFlanks = parseSvgPath("M30 93Q18 56 56 34Q21 59 30 93ZM84 101Q104 55 67 35Q99 60 84 101Z")
    val calyxShadow = parseSvgPath("M30 33Q44 26 60 29Q79 21 96 31Q79 31 72 36L83 46Q70 45 61 40L48 52 51 38 32 40Z")

    val leavesMain = parseSvgPath("M59 27Q48 14 30 17Q40 20 44 28Q29 25 19 35Q34 31 46 35Q37 39 36 50Q49 40 60 36Q65 44 77 48Q75 39 69 34Q83 30 98 37Q90 25 76 26Q80 20 90 17Q71 14 62 27Z")
    val stem = parseSvgPath("M56 30Q55 13 65 5Q69 2 74 7Q62 17 64 30Q60 34 56 30Z")
    val leafVeins = parseSvgPath("M59 24Q59 14 68 7M31 30Q44 28 55 32M69 29Q79 25 87 29")

    val leftBrow = parseSvgPath("M29 49Q34 44 39 46")
    val rightBrow = parseSvgPath("M81 46Q86 44 91 49")
    val smile = parseSvgPath("M50 74Q59.7 86 70 74")

    val heartShadow = parseSvgPath("M60 91C48 78 37 94 60 105C83 94 72 78 60 91Z")
    val heartMain = parseSvgPath("M60 89C50 77 35 92 60 104C85 92 70 77 60 89Z")
    val heartShine = parseSvgPath("M50 91Q51 87 55 88")

    val leftArm = parseSvgPath("M19 69Q28 72 17 85Q8 96 2 88Q-2 83 5 76Q12 68 19 69Z")
    val rightArm = parseSvgPath("M101 69Q92 72 103 85Q112 96 118 88Q122 83 115 76Q108 68 101 69Z")
}

private fun smoothstep(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

internal fun wrapSeconds(seconds: Float): Float {
    val loop = 60f
    return ((seconds % loop) + loop) % loop
}

/**
 * Smiling glass tomato mascot (`3-095 Tomato Red` + `5-045 Electric Blue` heart badge)
 * running the 60-second 80 BPM dance synchronized with real Media3 playback/pause/buffering/seek/end.
 */
@Composable
fun TometoMascotButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 50.dp,
    speed: Float = 1f,
    sleeping: Boolean = false,
    energy: Float = 1f
) {
    val palette = LocalTometoPalette.current
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val isDancing = isPlaying && !isBuffering && !reducedMotion
    val limbAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 220),
        label = "tomato_limbs_alpha"
    )

    var danceSeconds by remember { mutableFloatStateOf(0f) }

    // Synchronize dance clock with real playhead + 60fps frame advance while playing
    LaunchedEffect(positionMs, isDancing) {
        val playerSec = wrapSeconds(positionMs / 1000f)
        if (!isDancing) {
            if (positionMs == 0L) {
                danceSeconds = 0f
            } else {
                danceSeconds = playerSec
            }
            return@LaunchedEffect
        }
        // Snap if drift > 0.35s (seek / track switch)
        val diff = abs(danceSeconds - playerSec)
        if (min(diff, 60f - diff) > 0.35f) {
            danceSeconds = playerSec
        }
    }

    LaunchedEffect(isDancing, speed) {
        if (!isDancing) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            androidx.compose.animation.core.withInfiniteAnimationFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = (frameNanos - lastNanos) / 1_000_000_000f
                    danceSeconds = wrapSeconds(danceSeconds + deltaSec.coerceIn(0f, 0.1f) * speed)
                }
                lastNanos = frameNanos
            }
        }
    }

    var breath by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isDancing, reducedMotion) {
        if (isDancing || reducedMotion) return@LaunchedEffect
        val origin=withFrameNanos { it }
        while (true) {
            androidx.compose.animation.core.withInfiniteAnimationFrameNanos { breath=((it-origin)%60_000_000_000L)/1_000_000_000f }
            kotlinx.coroutines.delay(32)
        }
    }
    val paths = remember { TomatoVectorPaths() }
    val tomatoContentDesc = if (sleeping) stringResource(R.string.action_tomato_pick) else "Tometo mascot"

    Box(
        modifier = modifier
            .size(buttonSize)
            .semantics { contentDescription = tomatoContentDesc }
            .then(if (!sleeping) Modifier else Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = palette.tomato),
                role = Role.Button,
                onClick = onClick
            ))
            .testTag("tomato_mascot_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val scaleFactor = size.minDimension / 120f
            val offsetX = (size.width - 120f * scaleFactor) / 2f
            val offsetY = (size.height - 120f * scaleFactor) / 2f

            withTransform({
                translate(offsetX, offsetY)
                scale(scaleFactor, scaleFactor, Offset.Zero)
            }) {
                drawDancingTomato(
                    paths = paths,
                    t = if(isDancing) danceSeconds else breath,
                    sleeping = sleeping && !isDancing,
                    waiting = isBuffering,
                    energy = energy,
                    isDancing = isDancing,
                    limbAlpha = limbAlpha,
                    tomatoBase = palette.tomato,
                    blueHeartBase = palette.heart
                )
            }
        }
    }
}

private fun sideWave(t:Float) = sin(3f*t)

private fun DrawScope.drawDancingTomato(
    paths: TomatoVectorPaths,
    t: Float,
    sleeping:Boolean,
    waiting:Boolean,
    energy:Float,
    isDancing: Boolean,
    limbAlpha: Float,
    tomatoBase: Color,
    blueHeartBase: Color
) {
    val bar = 3f
    val tau = (2.0 * PI).toFloat()
    val index = floor(t / bar).toInt() % TometoDancePoses.size
    val fraction = smoothstep((t % bar) / bar)
    val p0 = TometoDancePoses[index]
    val p1 = TometoDancePoses[(index + 1) % TometoDancePoses.size]

    fun lerp(a: Float, b: Float) = a + (b - a) * fraction
    val sway = lerp(p0.sway, p1.sway)*energy
    val lean = lerp(p0.lean, p1.lean)*energy
    val leftArmDeg = if(isDancing) lerp(p0.leftArm, p1.leftArm) else -27f
    val rightArmDeg = if(isDancing) lerp(p0.rightArm, p1.rightArm) else if (waiting) 46f + 14f*sideWave(t) else -27f
    val step = if(isDancing) lerp(p0.step, p1.step)*energy else 0f
    val look = lerp(p0.look, p1.look)
    val bow = lerp(p0.bow, p1.bow)

    val phase = tau * t / bar
    val side = if (isDancing) sin(phase) else 0f
    val beat = (1f - cos(4f * phase)) / 2f
    val lift = (1f - cos(2f * phase)) / 2f
    var minBlink = 1f
    for (b in TometoBlinks) {
        minBlink = min(minBlink, abs(t - b) / 0.115f)
    }

    val angle = if (isDancing) lean * sin(phase - 0.23f) else 0f
    val dx = if (isDancing) sway * side else 0f
    val dy = if (isDancing) -2.4f - 2.8f * lift - 1.1f * beat + bow * 0.42f else 0f
    val armSwing = if (isDancing) 15f * sin(phase - 0.36f) + 6f * sin(2f * phase) else 0f

    val fruitBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to Color(0xFFFF7350).copy(alpha = 0.95f),
            0.38f to Color(0xFFFA3E23).copy(alpha = 0.98f),
            0.67f to tomatoBase.copy(alpha = 0.96f),
            0.88f to Color(0xFFBD1D10).copy(alpha = 0.95f),
            1f to Color(0xFFFF7560).copy(alpha = 0.90f)
        ),
        center = Offset(0.39f * 120f, 0.31f * 120f),
        radius = 0.72f * 110f
    )
    val rimBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color(0xFFFFF7E6),
            0.48f to Color(0xFFFFAB92).copy(alpha = 0.22f),
            0.8f to Color(0xFF95140A).copy(alpha = 0.45f),
            1f to Color(0xFFFFDBBD)
        ),
        start = Offset(5f, 22f),
        end = Offset(42f, 110f)
    )
    val shineBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.89f),
            0.45f to Color(0xFFFFF4D8).copy(alpha = 0.32f),
            1f to Color.White.copy(alpha = 0f)
        ),
        start = Offset(20f, 28f),
        end = Offset(45f, 75f)
    )
    val greenBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color(0xFFBFE75B),
            0.44f to Color(0xFF6CB33E),
            0.8f to Color(0xFF2F812C),
            1f to Color(0xFF124B1B)
        ),
        start = Offset(20f, 8f),
        end = Offset(44f, 50f)
    )
    val glowBrush = Brush.radialGradient(
        colors = listOf(Color(0xFFFFAD52).copy(alpha = 0.65f), Color(0xFFFF972D).copy(alpha = 0f)),
        center = Offset(63f, 89f),
        radius = 44f
    )
    val noseBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to Color(0xFFFFF0C8),
            0.46f to Color(0xFFFF9965),
            1f to Color(0xFFEE4C2D)
        ),
        center = Offset(58.5f, 64.5f),
        radius = 8f
    )
    val blueHeartBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color(0xFF65C9FF),
            0.5f to blueHeartBase,
            1f to Color(0xFF0644C6)
        ),
        start = Offset(52f, 78f),
        end = Offset(68f, 104f)
    )

    // 1. Dancing Feet (fade in when playing)
    if (limbAlpha > 0.01f) {
        withTransform({
            translate(dx * 0.35f, -step * max(0f, side))
            rotate(10f * side, Offset(38f, 106f))
        }) {
            drawPath(paths.leftFoot, fruitBrush, alpha = limbAlpha)
            drawPath(paths.leftFoot, Color(0xFFA42019), alpha = limbAlpha, style = Stroke(1.5f))
            drawPath(paths.leftFootHi, Color(0xFFFFE5CC), alpha = limbAlpha, style = Stroke(2.5f, cap = StrokeCap.Round))
        }
        withTransform({
            translate(dx * 0.35f, -step * max(0f, -side))
            rotate(10f * side, Offset(82f, 106f))
        }) {
            drawPath(paths.rightFoot, fruitBrush, alpha = limbAlpha)
            drawPath(paths.rightFoot, Color(0xFFA42019), alpha = limbAlpha, style = Stroke(1.5f))
            drawPath(paths.rightFootHi, Color(0xFFFFE5CC), alpha = limbAlpha, style = Stroke(2.5f, cap = StrokeCap.Round))
        }
    }

    // 2. Fruit Body + Leaves + Face + Heart + Arms
    withTransform({
        if (isDancing) {
            translate(dx, dy)
            rotate(angle, Offset(60f, 72f))
            scale(0.95f, 0.95f, Offset(60f, 70f))
        } else {
            translate(0f, 3.4f + 1.25f*cos(phase))
            scale(1f, .94f + .012f * sin(phase),Offset(60f,100f))
            if (sleeping) rotate(-7f,Offset(60f,96f))
        }
    }) {
        drawPath(paths.body, fruitBrush)
        drawPath(paths.body, rimBrush, style = Stroke(2.4f))

        drawOval(
            brush = glowBrush,
            topLeft = Offset(19f, 71f),
            size = Size(88f, 36f)
        )
        drawPath(paths.shineArea, shineBrush, alpha = 0.78f)
        drawPath(paths.specularArc, Color.White, alpha = 0.9f, style = Stroke(5.3f, cap = StrokeCap.Round))
        drawCircle(Color.White, radius = 2.8f, center = Offset(17f, 64f), alpha = 0.89f)
        drawPath(paths.rightRimHi, Color(0xFFFFD8C2), alpha = 0.63f)
        drawPath(paths.lowerRimHi, Color(0xFFFFD2A0), alpha = 0.77f)
        drawPath(paths.shadeFlanks, Color(0xFFAD1C0C), alpha = 0.26f)
        drawPath(paths.calyxShadow, Color(0xFF8D1B07), alpha = 0.56f)

        // Leaves
        val leavesRot = if (isDancing) -6f * sin(phase - 0.8f) + 3f * sin(2f * phase) else 0f
        withTransform({
            if (isDancing) rotate(leavesRot, Offset(60f, 32f))
        }) {
            drawPath(paths.leavesMain, greenBrush)
            drawPath(paths.leavesMain, Color(0xFF34651E), style = Stroke(1.3f, join = StrokeJoin.Round))
            drawPath(paths.stem, greenBrush)
            drawPath(paths.stem, Color(0xFF34651E), style = Stroke(1.3f, join = StrokeJoin.Round))
            drawPath(paths.leafVeins, Color(0xFFEDFFAB), alpha = 0.86f, style = Stroke(2.5f, cap = StrokeCap.Round))
        }

        // Face
        withTransform({
            if (isDancing) {
                translate(look - 1.8f * side, bow + 0.9f * beat)
                rotate(-angle * 0.35f, Offset(60f, 64f))
            }
        }) {
            drawOval(
                color = Color(0xFFFFABB6).copy(alpha = 0.72f),
                topLeft = Offset(17.2f, 67.8f),
                size = Size(23.6f, 12.4f)
            )
            drawOval(
                color = Color(0xFFFFABB6).copy(alpha = 0.72f),
                topLeft = Offset(79.2f, 67.8f),
                size = Size(23.6f, 12.4f)
            )

            drawPath(paths.leftBrow, Color(0xFF4C1515), style = Stroke(3.2f, cap = StrokeCap.Round))
            drawPath(paths.rightBrow, Color(0xFF4C1515), style = Stroke(3.2f, cap = StrokeCap.Round))

            // Eyes with blink
            val eyeScaleY = if(sleeping) .08f else .07f + .93f * smoothstep(minBlink)
            withTransform({
                scale(1f,eyeScaleY,Offset(60f,62f))
                if (waiting) translate(3f*sideWave(t),-2f)
            }) {
                drawTomatoEye(cx = 38f, cy = 61.5f)
                drawTomatoEye(cx = 82f, cy = 61.5f)
            }

            // Nose
            drawOval(brush = noseBrush, topLeft = Offset(54.8f, 62.4f), size = Size(10.4f, 8.2f))
            drawOval(color = Color(0xFF952918), topLeft = Offset(54.8f, 62.4f), size = Size(10.4f, 8.2f), style = Stroke(1.7f))

            // Smile
            if(sleeping || waiting) drawCircle(Color(0xFF612126), if(sleeping) 3.3f else 4f,Offset(60f,77f))
            else drawPath(paths.smile, Color(0xFF351021), style = Stroke(4.3f, cap = StrokeCap.Round))
        }

        // Beating Blue Heart (5-045 #0066FF)
        val heartScale = if (isDancing) 1f + 0.12f * beat else 1f
        withTransform({
            if (isDancing) scale(heartScale, heartScale, Offset(60f, 94f))
        }) {
            drawPath(paths.heartShadow, Color(0xFF881C20), alpha = 0.48f)
            drawPath(paths.heartMain, blueHeartBrush)
            drawPath(paths.heartMain, Color(0xFFD6F4FF), style = Stroke(1.5f, join = StrokeJoin.Round))
            drawPath(paths.heartShine, Color.White, alpha = 0.9f, style = Stroke(2.3f, cap = StrokeCap.Round))
        }

        // Dancing Arms (fade in when playing)
        if (limbAlpha > 0.01f) {
            withTransform({
                rotate(leftArmDeg + armSwing, Offset(17f, 73f))
            }) {
                drawPath(paths.leftArm, fruitBrush, alpha = limbAlpha)
                drawPath(paths.leftArm, Color(0xFFAD2720), alpha = limbAlpha, style = Stroke(1.8f))
            }
            withTransform({
                rotate(-rightArmDeg + armSwing, Offset(103f, 73f))
            }) {
                drawPath(paths.rightArm, fruitBrush, alpha = limbAlpha)
                drawPath(paths.rightArm, Color(0xFFAD2720), alpha = limbAlpha, style = Stroke(1.8f))
            }
        }
    }
}

private fun DrawScope.drawTomatoEye(cx: Float, cy: Float) {
    drawOval(
        color = Color(0xFFFFD6BB).copy(alpha = 0.65f),
        topLeft = Offset(cx - 9.8f, cy + 0.6f - 11.6f),
        size = Size(19.6f, 23.2f)
    )
    drawOval(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color(0xFF382432),
                0.65f to Color(0xFF130D1B),
                0.88f to Color(0xFF21111C),
                1f to Color(0xFF4E2330)
            ),
            center = Offset(cx - 2.2f, cy - 4.3f),
            radius = 15.5f
        ),
        topLeft = Offset(cx - 9.1f, cy - 10.9f),
        size = Size(18.2f, 21.8f)
    )
    drawCircle(Color.White, radius = 3.4f, center = Offset(cx - 2.6f, cy - 4.4f))
    drawCircle(Color(0xFFFEFBFF), radius = 1.7f, center = Offset(cx + 3.8f, cy + 3.6f))
}
