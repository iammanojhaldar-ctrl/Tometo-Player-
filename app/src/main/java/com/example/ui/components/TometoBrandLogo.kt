package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

@Composable
fun TometoBrandLogo(tint: Color,modifier:Modifier=Modifier.size(34.dp)) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(com.example.R.drawable.tometo_mark),
        contentDescription=null,modifier=modifier)
}
