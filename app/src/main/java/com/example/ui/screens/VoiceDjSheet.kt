package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.VoiceEventLog
import com.example.ai.VoiceSessionState
import com.example.ui.theme.LocalTometoPalette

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
    val palette = LocalTometoPalette.current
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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        permissionDeniedExplicitly = !granted
        if (granted) {
            onStartVoiceSession()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated.copy(alpha = .955f),
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.action_voice_dj),
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.text15
                    )
                    Text(
                        text = stringResource(R.string.voice_dj_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("voice_dj_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Tometo",
                        tint = palette.textMuted
                    )
                }
            }

            androidx.compose.material3.TextButton(onClick=keyboard,modifier=Modifier.testTag("type_to_tometo")) { Text("Keyboard  ·  Type or identify a song") }
            if (!hasKey) {
                Text("Add your Google AI Studio API key to talk to Tometo.",color=palette.text15)
                Button(onClick=configureKey, modifier=Modifier.fillMaxWidth()) { Text("Add Gemini API key") }
            }
            // Animated Voice Orb
            VoiceLiveOrb(
                sessionState = sessionState,
                onClick = {
                    if (sessionState is VoiceSessionState.Active || sessionState is VoiceSessionState.Connecting) {
                        onStopVoiceSession()
                    } else if (!hasKey) {
                        configureKey()
                    } else if (hasMicPermission) {
                        onStartVoiceSession()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )

            // Status Message
            when (sessionState) {
                is VoiceSessionState.Idle -> {
                    Text(
                        text = if (!hasMicPermission && permissionDeniedExplicitly) {
                            stringResource(R.string.voice_dj_permission_needed)
                        } else {
                            stringResource(R.string.voice_dj_tap_to_start)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text15,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceSessionState.Connecting -> {
                    Text(
                        text = "Connecting to Tometo...",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.accent5
                    )
                }
                is VoiceSessionState.Active -> {
                    Text(
                        text = sessionState.lastAction,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.accent5,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onStopVoiceSession,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.secondary10,
                            contentColor = palette.text15
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("voice_dj_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.voice_dj_end_session))
                    }
                }
                is VoiceSessionState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primary20.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.accent5, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = palette.accent5
                            )
                            Text(
                                text = sessionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.text15,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (!hasMicPermission) {
                Button(
                    onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent5,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("voice_dj_grant_mic_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.voice_dj_grant_mic))
                }
            }

            // Helpful Prompt Suggestions
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.background50.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outlineSubtle, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Try saying in English or Bengali:",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.text15
                    )
                    Text(
                        text = "\"Play a Bengali song\" · \"Next track please\" · \"Set a 15 minute sleep timer\" · \"Switch theme to Light Mint\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }

            // Tool Execution Log
            if (eventLogs.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(eventLogs, key = { "${it.id}_${it.title}" }) { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.background50.copy(alpha = 0.6f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(log.title, style = MaterialTheme.typography.labelLarge, color = palette.accent5)
                            Text(log.detail, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceLiveOrb(
    sessionState: VoiceSessionState,
    onClick: () -> Unit
) {
    val palette = LocalTometoPalette.current
    val isActive = sessionState is VoiceSessionState.Active
    val isConnecting = sessionState is VoiceSessionState.Connecting

    val pulse = if (isActive || isConnecting) {
        val transition = rememberInfiniteTransition(label = "voice_orb_pulse")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_ripple"
        )
        value
    } else {
        0f
    }

    Box(
        modifier = Modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.34f
            if (isActive || isConnecting) {
                val r1 = baseRadius + (size.minDimension * 0.16f * pulse)
                val r2 = baseRadius + (size.minDimension * 0.16f * ((pulse + 0.5f) % 1f))
                drawCircle(
                    color = palette.accent5.copy(alpha = (1f - pulse) * 0.45f),
                    radius = r1
                )
                drawCircle(
                    color = palette.primary20.copy(alpha = (1f - ((pulse + 0.5f) % 1f)) * 0.45f),
                    radius = r2
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = palette.accent5,
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(palette.accent5, palette.primary20)
                    )
                )
                .clickable(onClick = onClick)
                .testTag("voice_dj_orb_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isConnecting -> {
                        CircularProgressIndicator(
                            color = palette.onAccent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    isActive -> {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Voice session active",
                            tint = palette.onAccent,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Start voice conversation",
                            tint = palette.onAccent,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }
        }
    }
}
