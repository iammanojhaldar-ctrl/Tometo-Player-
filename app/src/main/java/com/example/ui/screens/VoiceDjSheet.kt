package com.example.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.net.toUri

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.*
import com.example.ai.LiveService
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.VoiceEventLog
import com.example.ai.VoiceSessionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceDjSheet(
    sessionState: VoiceSessionState,
    eventLogs: List<VoiceEventLog>,
    keyboard:()->Unit,
    hasKey: Boolean,
    configureKey: () -> Unit,
    onStartVoiceSession: () -> Unit,
    onStopVoiceSession: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }

    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        hasMicPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission) permissionDeniedExplicitly = false
        onPauseOrDispose { }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        permissionDeniedExplicitly = !granted
        if (granted) {
            onStartVoiceSession()
        }
    }

    val active = sessionState is VoiceSessionState.Active
    val connecting = sessionState is VoiceSessionState.Connecting
    val muted = active && LiveService.micMuted.value
    val failed = sessionState is VoiceSessionState.Error
    val denied = permissionDeniedExplicitly && !hasMicPermission
    val status = when {
        connecting -> "Connecting…"
        muted -> "Microphone muted"
        active -> (sessionState as VoiceSessionState.Active).lastAction
        !hasKey -> "Connect Gemini"
        denied -> "Microphone access needed"
        failed -> "Connection interrupted"
        else -> "Tap to talk"
    }
    val hint = when {
        connecting -> "Tap the centre to cancel"
        active -> "Mute or stop Live from your notifications."
        !hasKey -> "Add your AI Studio key to use voice."
        denied -> "Allow microphone access in App settings, then return."
        sessionState is VoiceSessionState.Error -> sessionState.message
        else -> "Live stays on when you switch apps."
    }
    val action = when {
        active -> if (muted) "Unmute" else "Mute"
        connecting -> "Cancel connection"
        !hasKey -> "Add Gemini API key"
        denied -> "Open app settings"
        failed -> "Retry"
        else -> "Start Live"
    }
    val icon = when {
        connecting -> Icons.Rounded.Close
        muted -> Icons.Rounded.MicOff
        failed -> Icons.Rounded.Refresh
        else -> Icons.Rounded.Mic
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
        containerColor = Void.copy(alpha=.92f), contentColor = Color.White,
        scrimColor = Void.copy(.72f), dragHandle = null,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Cyan.copy(.065f), Color.Transparent, Cyan.copy(.022f))))
            .navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom=20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top=10.dp).size(38.dp,4.dp)
                .background(Color.White.copy(.25f),CircleShape))
            Row(Modifier.fillMaxWidth().padding(start=22.dp,end=14.dp,top=10.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq,null,Modifier.size(26.dp),tint=Cyan)
                Spacer(Modifier.width(10.dp))
                Text("Tometo Live",modifier=Modifier.weight(1f),maxLines=2,fontSize=21.sp,fontWeight=FontWeight.SemiBold,color=Color.White)
                IconButton(onDismiss,Modifier.testTag("voice_dj_close_button")
                    .background(Color.White.copy(.065f),CircleShape)) {
                    if(active || connecting) Icon(Icons.Rounded.KeyboardArrowDown,"Minimize Live",tint=Color.White)
                    else Icon(Icons.Rounded.Close,"Close",tint=Color.White)
                }
            }
            Resonance(active && !muted,connecting) {
                Box(Modifier.size(94.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color.White,Cyan,Cyan.copy(.76f))))
                    .border(1.dp,Color.White.copy(.64f),CircleShape)
                    .testTag(if(!hasMicPermission && hasKey) "voice_dj_grant_mic_button" else "voice_orb")
                    .clickable(role=Role.Button,onClickLabel=action) {
                        when {
                            connecting -> onStopVoiceSession()
                            active -> LiveService.toggle(context)
                            !hasKey -> configureKey()
                            ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED -> {
                                hasMicPermission=true
                                onStartVoiceSession()
                            }
                            denied -> context.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                ("package:"+context.packageName).toUri()))
                            else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },contentAlignment=Alignment.Center) {
                    Icon(icon,action,Modifier.size(40.dp),tint=Void)
                }
            }
            Text(status,color=Color.White,fontSize=23.sp,lineHeight=28.sp,fontWeight=FontWeight.SemiBold,
                modifier=Modifier.padding(horizontal=18.dp),textAlign=TextAlign.Center)
            Text(hint,color=Color.White.copy(.74f),style=MaterialTheme.typography.bodyMedium,
                modifier=Modifier.padding(horizontal=24.dp,vertical=7.dp),textAlign=TextAlign.Center)
            if(active) eventLogs.lastOrNull()?.let {
                Text(it.detail, color=Cyan,style=MaterialTheme.typography.bodySmall,
                    modifier=Modifier.padding(horizontal=24.dp),textAlign=TextAlign.Center)
            }
            Row(Modifier.padding(horizontal=20.dp,vertical=12.dp).widthIn(max=440.dp).fillMaxWidth(),
                horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Button(keyboard,modifier=Modifier.weight(1f).heightIn(min=50.dp).testTag("type_to_tometo"),
                    colors=ButtonDefaults.buttonColors(containerColor=Color.White.copy(.085f),contentColor=Color.White)) {
                    Icon(Icons.Rounded.Keyboard,null,Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Keyboard")
                }
                if(active) Button(onStopVoiceSession,
                    modifier=Modifier.weight(1f).heightIn(min=50.dp).testTag("voice_dj_stop_button"),
                    colors=ButtonDefaults.buttonColors(containerColor=Cyan,contentColor=Void)) {
                    Icon(Icons.Rounded.Stop,null,Modifier.size(20.dp))
                    Text("End Live")
                }
            }
        }
    }
}

// Colour Designer 3-116. The motion represents session state, not measured volume.
private val Void = Color(0xFF0B0F14)
private val Cyan = Color(0xFF3DF2E0)

@Composable
private fun Resonance(active:Boolean, connecting:Boolean, content:@Composable ()->Unit) {
    val volume = if(active) LiveService.inputLevel.collectAsStateWithLifecycle() else null
    val phase = if(active || connecting) rememberInfiniteTransition(label="Live").animateFloat(
        0f, (2*PI).toFloat(),infiniteRepeatable(tween(if(connecting) 1800 else 3200,
            easing=LinearEasing),RepeatMode.Restart),label="Signal") else null
    Box(Modifier.fillMaxWidth().height(222.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val angle=phase?.value ?: 0f
            val r=size.minDimension*(.36f + .05f*((volume?.value ?: 0f)*7f).coerceAtMost(1f))
            val tau=2f*PI.toFloat()
            drawCircle(Brush.radialGradient(listOf(Cyan.copy(.34f),Cyan.copy(.09f),Color.Transparent),
                center=center,radius=r*1.25f),radius=r*1.25f)
            // Sweep follows session state, without a second microphone capture.
            repeat(3) { ring ->
                val radius=r*(1.04f+ring*.085f)
                drawArc(Cyan.copy(.55f-ring*.12f),angle*57.296f*(if(ring==1) -1 else 1)+ring*115f,
                    if(active) 156f else 76f,false,
                    topLeft=center-androidx.compose.ui.geometry.Offset(radius,radius),
                    size=androidx.compose.ui.geometry.Size(radius*2,radius*2),style=Stroke(1.5.dp.toPx()))
            }
            val wave=Path()
            for(i in 0..8) {
                wave.reset()
                for(j in 0..144) {
                    val t=j/144f
                    val a=t*tau
                    val y=center.y+r*(.11f+.26f*sin(a*.5f).pow(2))*sin(a*3+angle+i*.23f)*sin(a*.5f)
                    if(j==0) wave.moveTo(0f,y) else wave.lineTo(t*size.width,y)
                }
                drawPath(wave,Cyan.copy(.11f),style=Stroke(.85.dp.toPx()))
            }
            drawCircle(Void.copy(.82f),r*.93f)
            repeat(15) { layer ->
                wave.reset()
                for(j in 0..144) {
                    val t=tau*j/144
                    val u=layer/14f
                    val radius=r*(.76f+.17f*u + (.052f+if(active) .04f else 0f)*
                        sin(3*t+angle+u*3.6f)+.044f*cos(5*t-angle*2+u*4))
                    val x=center.x+radius*cos(t)
                    val y=center.y+radius*sin(t)
                    if(j==0) wave.moveTo(x,y) else wave.lineTo(x,y)
                }
                wave.close()
                drawPath(wave,Cyan.copy(.18f+.44f*abs(2*layer/14f-1)),style=Stroke(.85.dp.toPx()))
            }
            repeat(72) { i ->
                val a=tau*i/72+angle
                val dir=Offset(cos(a),sin(a))
                drawLine(Cyan.copy(if(i%6==0) .58f else .22f),center+dir*(r*1.13f),
                    center+dir*(r*if(i%6==0) 1.19f else 1.15f),1.dp.toPx())
            }
        }
        content()
    }
}
