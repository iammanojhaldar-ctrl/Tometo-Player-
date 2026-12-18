package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.Track
import com.example.ui.theme.LocalTometoPalette

@Composable
fun AlbumArtwork(
    track: Track?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    isSpinningVinyl: Boolean = false,
    isPlaying: Boolean = false
) {
    val palette = LocalTometoPalette.current
    val shape = if (isSpinningVinyl) CircleShape else RoundedCornerShape(cornerRadius)

    val rotationAngle = if (isSpinningVinyl && isPlaying) {
        val transition = rememberInfiniteTransition(label = "vinyl_spin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vinyl_angle"
        )
        angle
    } else {
        0f
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (isSpinningVinyl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                palette.accent5.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                                palette.accent5.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize(if (isSpinningVinyl) 0.90f else 1f)
                .clip(shape)
                .rotate(rotationAngle)
                .background(Brush.linearGradient(colors = palette.deckColors))
                .border(
                    width = if (isSpinningVinyl) 2.dp else 1.dp,
                    color = palette.glassStroke,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            TrackCoverImage(track = track, tintFallback = palette.text15)

            if (isSpinningVinyl) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    val grooveFractions = listOf(0.54f, 0.68f, 0.80f, 0.91f)
                    grooveFractions.forEach { frac ->
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.28f),
                            radius = radius * frac,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = radius * 0.98f,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    palette.accent5,
                                    palette.accent5.copy(alpha = 0.85f),
                                    palette.background50
                                )
                            )
                        )
                        .border(2.5.dp, Color(0xFF0A0A0A), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(palette.onAccent)
                    )
                }
            }
        }
    }
}

/**
 * Tometo Player Hero Vinyl + Sleeve artwork (.sleeve > .art > .record + #coverZoom)
 */
@Composable
fun TometoVinylSleeve(
    track: Track?,
    isPlaying: Boolean,
    onCoverClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTometoPalette.current

    val rotationAngle = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "hero_vinyl_spin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hero_vinyl_angle"
        )
        angle
    } else {
        0f
    }

    val vinylSlideOut by animateDpAsState(
        targetValue = if (isPlaying) 8.dp else 0.dp,
        animationSpec = tween(durationMillis = 600),
        label = "vinyl_slide"
    )

    // Track switch arrive animation matching @keyframes arrive
    val arriveScale = remember { Animatable(1f) }
    val arriveAlpha = remember { Animatable(1f) }
    LaunchedEffect(track?.id) {
        arriveAlpha.snapTo(0.35f)
        arriveScale.snapTo(1.035f)
        arriveAlpha.animateTo(1f, animationSpec = tween(320))
    }
    LaunchedEffect(track?.id) {
        arriveScale.animateTo(1f, animationSpec = tween(320))
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val sleeveSize = (maxWidth * 0.72f).coerceIn(190.dp, 310.dp)
        val recordSize = sleeveSize * 0.94f
        val recordShiftX = (sleeveSize * 0.31f) + vinylSlideOut

        // --sleeve-aura radial glow
        Box(
            modifier = Modifier
                .size(sleeveSize * 1.45f)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.accent5.copy(alpha = if (palette.isDark) 0.22f else 0.16f),
                            palette.accent5.copy(alpha = 0.07f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .size(width = sleeveSize + recordShiftX, height = sleeveSize),
            contentAlignment = Alignment.CenterStart
        ) {
            // Peeking Vinyl Record (.record)
            Box(
                modifier = Modifier
                    .offset(x = recordShiftX)
                    .size(recordSize)
                    .shadow(18.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(CircleShape)
                    .rotate(rotationAngle)
                    .background(
                        Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF070708),
                                Color(0xFF101010),
                                Color(0xFF272727),
                                Color(0xFF575555),
                                Color(0xFF252525),
                                Color(0xFF111111),
                                Color(0xFF080808),
                                Color(0xFF161616),
                                Color(0xFF353434),
                                Color(0xFF121212),
                                Color(0xFF080808),
                                Color(0xFF131313),
                                Color(0xFF454545),
                                Color(0xFF101010),
                                Color(0xFF070708)
                            )
                        )
                    )
                    .border(1.4.dp, Color(0x88AAAAAA), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val bands = listOf(0.54f, 0.62f, 0.70f, 0.78f, 0.86f, 0.93f)
                    bands.forEach { frac ->
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.55f),
                            radius = r * frac,
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = r * (frac + 0.015f),
                            style = Stroke(width = 0.7.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = Color(0xFF0A0A0A),
                        radius = r * 0.95f,
                        style = Stroke(width = 4.dp.toPx())
                    )
                }

                // Vinyl center accent label (--label-rings)
                Box(
                    modifier = Modifier
                        .size(recordSize * 0.38f)
                        .clip(CircleShape)
                        .border(4.dp, Color(0xFF111111), CircleShape)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to palette.accent5,
                                    0.68f to palette.accent5,
                                    0.72f to Color(0x33080808),
                                    0.89f to palette.accent5,
                                    1f to Color(0xAA171717)
                                )
                            )
                        )
                        .border(2.dp, Color(0xFF070707), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0A0A))
                            .border(1.dp, Color(0x55FFFFFF), CircleShape)
                    )
                }
            }

            // Square Rounded Album Sleeve (#coverZoom)
            val sleeveShape = RoundedCornerShape(20.dp)
            Box(
                modifier = Modifier
                    .size(sleeveSize)
                    .aspectRatio(1f)
                    .shadow(
                        elevation = 24.dp,
                        shape = sleeveShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(sleeveShape)
                    .graphicsLayer {
                        scaleX = arriveScale.value
                        scaleY = arriveScale.value
                        alpha = arriveAlpha.value
                    }
                    .background(palette.surfaceElevated)
                    .clickable(onClick = onCoverClick)
                    .testTag("hero_cover_zoom_button")
            ) {
                TrackCoverImage(track = track, tintFallback = palette.text15)

                // Specular sleeve rim (--sleeve-rim)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, Color.White.copy(alpha = 0.34f), sleeveShape)
                )

                // Zoom badge at bottom right
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC080808)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "View cover art",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackCoverImage(track: Track?, tintFallback: Color) {
    when {
        track?.sourceType == com.example.data.AudioSourceType.ONLINE -> {
            SleeveScene(track.id.hashCode(), Modifier.fillMaxSize())
        }
        track?.artworkUriString != null -> {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(track.artworkUriString)
                    .crossfade(true)
                    .build(),
                contentDescription = "${track.title} artwork",
                contentScale = ContentScale.Crop,
                error = track.fallbackCoverRes?.let { painterResource(id = it) },
                modifier = Modifier.fillMaxSize()
            )
        }
        track?.fallbackCoverRes != null -> {
            Image(
                painter = painterResource(id = track.fallbackCoverRes),
                contentDescription = "${track.title} artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        else -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = tintFallback,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}
