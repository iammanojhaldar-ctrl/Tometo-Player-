package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.LocalTometoPalette

/**
 * Ports `.ocean`, `.ocean:before` (--tide), and `.ocean:after` (--veil) atmospheric backdrop.
 */
@Composable
fun TometoOceanBackdrop(modifier: Modifier = Modifier) {
    val palette = LocalTometoPalette.current

    val lightInvertFilter = remember {
        // Grayscale + invert matrix inspired by CSS `filter: grayscale(1) invert(1)`
        val matrix = ColorMatrix(
            floatArrayOf(
                -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                -0.2126f, -0.7152f, -0.0722f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorFilter.colorMatrix(matrix)
    }

    val darkSaturateFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.91f) })
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors = palette.canvasColors))
    ) {
        Image(
            painter = painterResource(id = R.drawable.bg_ocean_tide),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (palette.isDark) darkSaturateFilter else lightInvertFilter,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (palette.isDark) 0.92f else 0.34f)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = palette.veilColors))
        )
    }
}
