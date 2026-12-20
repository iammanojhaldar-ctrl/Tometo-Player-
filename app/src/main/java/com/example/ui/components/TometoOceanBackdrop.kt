package com.example.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.composed
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*
import kotlin.math.*
import kotlin.random.Random

/** Diffuse colour behind the glass. The content and its hit targets stay sharp. */
@Composable
fun TometoOceanBackdrop(modifier: Modifier = Modifier, playing: Boolean = false) {
    val level = if (playing) com.example.player.musicLevel.collectAsStateWithLifecycle() else null
    val p = LocalTometoPalette.current
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(p.canvasColors))) {
        Canvas(Modifier.fillMaxSize().blur(45.dp)) {
            val w = size.width
            val h = size.height
            fun glow(c: Color, x: Float, y: Float, radius: Float) {
                val center = Offset(w*x,h*y)
                drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha=0f)),center,w*radius),w*radius,center)
            }
            glow(if(p.isDark) Color(0x70337595) else Color(0x9FFFFFFF), .08f,-.02f,.84f)
            val energy = ((level?.value ?: 0f)*3f).coerceAtMost(1f)
            if (energy > 0f) glow(p.accent5.copy(.15f*energy), .75f, .33f, .56f + .24f*energy)
            glow(if(p.isDark) Color(0x54257676) else Color(0x9060C799), .99f,.27f,.84f)
            glow(if(p.isDark) Color(0x46335095) else Color(0x84B5E9D8), .1f,.76f,.88f)
            glow(if(p.isDark) Color(0x5246817E) else Color(0xCCFFFEEE), .93f,1.1f,.9f)
        }
    }
}

// Only sample the independent ocean layer. The dock records the foreground separately.
val LocalOcean = staticCompositionLocalOf<GraphicsLayer?> { null }

private fun Modifier.lens(): Modifier = composed {
    val ocean = LocalOcean.current
    if (ocean == null || android.os.Build.VERSION.SDK_INT < 31) this
    else {
        var origin by remember { mutableStateOf(Offset.Zero) }
        onGloballyPositioned { origin = it.positionInRoot() }.drawWithContent {
            if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                scale(1.08f, 1.08f, center) {
                    translate(-origin.x, -origin.y) { drawLayer(ocean) }
                }
            }
            drawContent()
        }
    }
}

@Composable
fun Modifier.likePulse(liked: Boolean): Modifier {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    var previous by remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        val pulse = !previous && liked
        previous = liked
        if (pulse) scale.animateTo(1.32f, androidx.compose.animation.core.tween(105))
        scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio=.52f))
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

fun Modifier.liquid(p: TometoPalette, radius: Dp = 24.dp, dense: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return shadow(if (dense) 12.dp else 5.dp, shape, clip = false, ambientColor = p.shadeShadow,
        spotColor = p.shadeShadow)
        .clip(shape).then(if (dense) Modifier.lens() else Modifier)
        .background(Brush.linearGradient(if (dense) p.dockColors else p.deckColors))
        .drawWithCache {
            val glint = Brush.linearGradient(listOf(Color.White.copy(if (p.isDark) .15f else .43f),
                Color.Transparent, p.accent5.copy(.065f)), Offset.Zero, Offset(size.width, size.height))
            val edge = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(.62f),
                Color.Transparent, p.accent5.copy(.30f), Color.Transparent))
            onDrawBehind {
                drawRect(glint)
                drawLine(edge, Offset.Zero, Offset(size.width, 0f), 2.dp.toPx())
            }
        }
}

/** Original artwork, drawn at the size of each sleeve. A new seed changes the skyline. */
private val skies = listOf(
    listOf(0xFF1F265A,0xFFAF86BA,0xFFFFB386,0xFF522D63,0xFF160F35),
    listOf(0xFF003353,0xFF11888E,0xFFB9FFE2,0xFF20516D,0xFF071839),
    listOf(0xFF782846,0xFFF05B51,0xFFFFDB8A,0xFF822F50,0xFF2E1236),
    listOf(0xFF271D54,0xFF6D66CD,0xFFF2B2E8,0xFF503F86,0xFF130C31),
    listOf(0xFF224340,0xFF6A997B,0xFFFFE4AC,0xFF336050,0xFF102B2A),
    listOf(0xFF043263,0xFF4673BA,0xFFFECDAB,0xFF194E80,0xFF081A40)
).map { row -> row.map { Color(it) } }

@Composable
fun SleeveScene(seed: Int, modifier: Modifier, hero: Boolean=false) {
    val p = LocalTometoPalette.current
    val colors = when {
        hero && p.isDark -> listOf(0xFF081D3E,0xFF146E80,0xFF83F6DC,0xFF12466B,0xFF06152E).map { Color(it) }
        hero -> listOf(0xFF92D5C0,0xFFC4ECCD,0xFFFFF4CF,0xFF70AA87,0xFF2F6E60).map { Color(it) }
        else -> skies[Math.floorMod(seed,skies.size)]
    }
    Canvas(modifier.clipToBounds()) {
        val w = size.width
        val h = size.height
        val rng = Random(seed)
        val (night, haze, dawn, ridge, near) = colors
        if (hero) {
            val base = if (p.isDark) near else Color(0xFFE3F6ED)
            val axis = Offset(w*.84f,h*.38f)
            val r = min(w*.395f,h*.68f)
            drawRect(Brush.horizontalGradient(listOf(base,base,haze)))
            drawCircle(Brush.radialGradient(listOf(haze,dawn,haze.copy(0f)),axis,r*1.45f),r*1.45f,axis)
            drawCircle(Brush.sweepGradient(listOf(near,ridge,near,haze,near,ridge,near),axis),r,axis)
            repeat(24) { i ->
                drawCircle(dawn.copy(if(i%5==0) .44f else .15f),r*(.38f+.026f*i),axis,style=Stroke(.65.dp.toPx()))
            }
            drawCircle(dawn,r*.35f,axis)
            drawCircle(near,r*.067f,axis)
            drawRect(Brush.horizontalGradient(0f to base,.34f to base.copy(.97f),.7f to base.copy(0f)))
            drawRect(Brush.verticalGradient(0f to base.copy(0f),.58f to base.copy(0f),1f to base))
            return@Canvas
        }
        // Distinct original cover designs for abstract mixes and individual songs.
        if (!hero && Math.floorMod(seed, 3) != 0) {
            val style = Math.floorMod(seed, 3)
            val center = Offset(w * (.36f + .28f * rng.nextFloat()), h * .48f)
            val r = min(w, h)
            drawRect(Brush.linearGradient(listOf(near, night, haze), Offset.Zero, Offset(w, h)))
            if (style == 1) {
                drawCircle(Brush.radialGradient(listOf(dawn, haze, haze.copy(0f)), center, r * .7f),
                    r * .7f, center)
                for (i in 0..8) {
                    drawCircle(lerp(dawn, haze, i / 9f).copy(.75f), r * (.12f + i * .046f),
                        center, style = Stroke(r * .007f))
                }
                drawCircle(near, r * .11f, center)
                drawCircle(dawn, r * .026f, center)
            } else {
                for (i in 0..9) {
                    val angle = i * PI.toFloat() / 5f
                    val at = center + Offset(cos(angle), sin(angle)) * (r * .22f)
                    drawCircle(Brush.radialGradient(listOf(dawn.copy(.9f), haze.copy(.6f), haze.copy(0f)),
                        at, r * .28f), r * .28f, at)
                    drawCircle(dawn.copy(.6f), r * .14f, at, style = Stroke(r * .004f))
                }
                drawCircle(dawn, r * .055f, center)
            }
            repeat(36) {
                val x = rng.nextFloat() * w
                val y = rng.nextFloat() * h
                drawCircle(dawn.copy(.28f + rng.nextFloat() * .4f), r * .0035f, Offset(x,y))
            }
            return@Canvas
        }
        val sun = Offset(w*(if(hero) .72f else .35f + rng.nextFloat()*.32f),h*(if(hero) .31f else .33f))
        val radius = h * (if(hero) .139f else .18f)
        drawRect(Brush.verticalGradient(0f to night, .37f to haze, .63f to dawn, 1f to near))
        drawCircle(Brush.radialGradient(listOf(dawn.copy(.88f),dawn.copy(0f)),sun,h*.68f),h*.68f,sun)
        repeat(if(hero) 68 else 30) {
            val x = w*rng.nextFloat()
            val y = h*rng.nextFloat()*.47f
            drawCircle(Color.White.copy(.13f + rng.nextFloat()*.65f),h*(.001f + rng.nextFloat()*.0035f),Offset(x,y))
        }
        for(i in 1..3) {
            drawCircle(Color.White.copy(.17f/i), radius*(1f+.24f*i),sun,style=Stroke(.65.dp.toPx()))
        }
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFFCEB),dawn),sun.y-radius,sun.y+radius),radius,sun)
        for (j in 0..2) {
            val path = Path().apply { moveTo(0f,h) }
            var last = .5f
            val phase = rng.nextFloat()*6f
            for(i in 0..96) {
                val x = i/96f
                last = .76f*last + .24f*rng.nextFloat()
                val y = .48f + .081f*j + .085f*sin(8f*x+phase) + .036f*cos(19f*x+phase*2) + (last-.5f)*.14f
                path.lineTo(x*w,y*h)
            }
            path.lineTo(w,h)
            path.close()
            drawPath(path,lerp(haze,near,.21f + j*.29f))
        }
        val shore = h*.71f
        drawRect(Brush.verticalGradient(listOf(haze, ridge, near),shore,h),Offset(0f,shore),Size(w,h-shore))
        repeat(100) {
            val x = w*rng.nextFloat()
            val y = shore + rng.nextFloat()*(h-shore)
            val glow = (1f - abs(x-sun.x)/(h*.28f)).coerceAtLeast(0f)
            drawLine(dawn.copy(.09f+glow*.44f),Offset(x,y),Offset(x+rng.nextFloat()*w*.08f,y),.7.dp.toPx())
        }
        fun pine(x:Float,y:Float,t:Float) {
            drawLine(near,Offset(x,y-t),Offset(x,y),t*.025f)
            repeat(4) { k ->
                val y0 = y-t+t*.16f*k
                val r=t*(.076f+.031f*k)
                val tree=Path().apply {
                    moveTo(x,y0);lineTo(x-r,y0+t*.36f);lineTo(x+r,y0+t*.36f);close()
                }
                drawPath(tree,near)
            }
        }
        for(side in 0..1) {
            repeat(38) {
                val u = rng.nextFloat()
                val x = if(side==0) u*.42f else 1f-u*.25f
                val y = .71f + u*.20f
                val t = (.4f-.32f*u)*(.47f+.78f*rng.nextFloat())
                pine(x*w,y*h,t*h)
                drawRect(near,Offset((x-.02f)*w,(y-.022f)*h),Size(.05f*w,h*.4f))
            }
        }
        if (hero) {
            val start = if (p.isDark) Color(0xFF081C32) else Color(0xFFF4FBEF)
            drawRect(Brush.horizontalGradient(0f to start.copy(.97f),.34f to start.copy(.81f),.78f to start.copy(.0f)))
        }
    }
}
