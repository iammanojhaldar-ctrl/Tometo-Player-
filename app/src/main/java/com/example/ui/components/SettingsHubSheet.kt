package com.example.ui.components

import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTometoPalette
import com.example.ui.theme.TometoPalette
import com.example.ui.theme.TometoPalettes

private enum class SettingsModalPage {
    MAIN,
    MULTI_AI_HUB
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubSheet(
    hub:MusicAI,
    openHub:Boolean,
    diagnostic:()->String,
    selectedPaletteId: String,
    activePalette: TometoPalette,
    onSelectPalette: (String) -> Unit,
    backup:()->Unit,
    restore:()->Unit,
    privateMode: Boolean,
    onPrivate: (Boolean) -> Unit,
    roaming: Boolean,
    onRoaming: (Boolean) -> Unit,
    showPet: Boolean,
    onPet: (Boolean) -> Unit,
    onOpenNowPlayingTools: () -> Unit,
    onDismiss: () -> Unit,
    family: @Composable () -> Unit,
    account: @Composable () -> Unit = {}
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableStateOf(if(openHub) SettingsModalPage.MULTI_AI_HUB else SettingsModalPage.MAIN) }

    BackHandler {
        when (page) {
            SettingsModalPage.MAIN -> onDismiss()
            SettingsModalPage.MULTI_AI_HUB -> page = SettingsModalPage.MAIN
        }
    }

    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAutoSelected = selectedPaletteId == TometoPalettes.SYSTEM_AUTO_PALETTE_ID

    if(confirmDelete) androidx.compose.material3.AlertDialog(
        onDismissRequest={confirmDelete=false},
        title={Text("Delete saved chat history?")},
        text={Text("This removes Tometo's saved conversations from this phone. Music, likes and listening history stay unchanged.")},
        confirmButton={TextButton(onClick={confirmDelete=false;hub.clearSavedChat()},modifier=Modifier.testTag("confirm_delete_chat")) {Text("Delete")}},
        dismissButton={TextButton(onClick={confirmDelete=false}) {Text("Cancel")}}
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated.copy(alpha = .955f),
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.runtime.key(page) { rememberScrollState() })
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Modal header bar (.panelHead)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (page != SettingsModalPage.MAIN) {
                    IconButton(
                        onClick = {
                            page = when (page) {
                                SettingsModalPage.MULTI_AI_HUB -> SettingsModalPage.MAIN
                                SettingsModalPage.MAIN -> SettingsModalPage.MAIN
                            }
                        },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.text15
                        )
                    }
                }
                Text(
                    text = when (page) {
                        SettingsModalPage.MAIN -> "Settings"
                        SettingsModalPage.MULTI_AI_HUB -> "AI Providers"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.text15,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.textMuted
                    )
                }
            }

            when (page) {
                SettingsModalPage.MAIN -> {
                    GlassGroup("Account") {
                        account()
                    }
                    GlassGroup("Appearance") {
                        // Dark / Light side-by-side swatches (.themeTabs)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemeModeCard(
                                label = "Dark",
                                isDarkCard = true,
                                isSelected = !isAutoSelected && activePalette.id == TometoPalettes.NightCyanDark.id,
                                onClick = { onSelectPalette(TometoPalettes.NightCyanDark.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_dark")
                            )
                            ThemeModeCard(
                                label = "Light",
                                isDarkCard = false,
                                isSelected = !isAutoSelected && activePalette.id == TometoPalettes.MintForestLight.id,
                                onClick = { onSelectPalette(TometoPalettes.MintForestLight.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_light")
                            )
                        }

                        // Follow System Dark/Light toggle
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.hoverWash,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectPalette(TometoPalettes.SYSTEM_AUTO_PALETTE_ID) }
                                .testTag("palette_option_system_auto")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent5.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BrightnessAuto,
                                        contentDescription = null,
                                        tint = palette.accent5,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto (System Dark / Light)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.text15
                                    )
                                    Text(
                                        text = "Matches phone theme · Active: ${activePalette.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                if (isAutoSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = palette.accent5,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        PreferenceSwitch("Show Tometo","Tap to wake or drag to move.",showPet,onPet)
                        if(showPet) PreferenceSwitch("Roam freely","Rest in place when turned off.",roaming,onRoaming)
                    }
                    GlassGroup("Audio") {
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenNowPlayingTools()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent5,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min=48.dp)
                                .testTag("settings_open_eq_tools_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Playback speed & equalizer")
                        }
                    }
                    GlassGroup("Tometo AI") {
                        // Multi-AI Hub Link (.settingLink)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.hoverWash,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { page = SettingsModalPage.MULTI_AI_HUB }
                                .testTag("settings_multi_ai_hub_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent5.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = palette.accent5,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Providers",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.text15
                                    )
                                    Text(
                                        text = "Gemini Live · OpenRouter voice & chat",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    }
                    GlassGroup("Privacy") {
                        PreferenceSwitch("Private listening","Hide listening and chat history; do not save new plays or chats.",privateMode,onPrivate)
                        Text("The last 100 chat exchanges are stored on this phone.",style=MaterialTheme.typography.bodySmall,color=palette.textSecondary)
                        if(hub.savedCount>0) TextButton(onClick={confirmDelete=true},enabled=hub.ready,modifier=Modifier.testTag("delete_chat_history")) { Text("Delete saved chat history") }
                        if(hub.historyError) Text("Chat storage could not be read or written.",color=palette.textSecondary)
                        family()
                    }
                    GlassGroup("Storage") {
                        Text("Save likes, playlists and the last 20 plays in a plain JSON file. Private mode skips history. Audio files, imports and keys are excluded. Restore matches available songs and skips existing playlists.",
                            style=MaterialTheme.typography.bodySmall,color=palette.textSecondary)
                        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            TextButton(onClick=backup,modifier=Modifier.testTag("library_export")) { Text("Export library") }
                            TextButton(onClick=restore,modifier=Modifier.testTag("library_restore")) { Text("Restore from file") }
                        }
                    }
                    GlassGroup("System") {
                        Text(com.example.BuildConfig.VERSION_NAME, color=palette.textSecondary)
                        TextButton(onClick={report=diagnostic()},modifier=Modifier.testTag("settings_diagnostics")) { Text("Check app status") }
                        report?.let { status ->
                            Text(status,style=MaterialTheme.typography.bodyMedium,color=palette.text15,modifier=Modifier.testTag("diagnostic_report"))
                            TextButton(onClick={report=null}) { Text("Hide status") }
                        }
                    }
                }

                SettingsModalPage.MULTI_AI_HUB -> {
                    AIProviderEditor(hub)
                }
            }
        }
    }
}

@Composable
private fun ThemeModeCard(
    label: String,
    isDarkCard: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTometoPalette.current
    val swatchBg = if (isDarkCard) Color(0xFF071527) else Color(0xFFF7FAF3)
    val swatchFg = if (isDarkCard) Color(0xFF3DF2E0) else Color(0xFF11522E)

    Surface(
        shape = RoundedCornerShape(17.dp),
        color = palette.hoverWash,
        modifier = modifier
            .height(64.dp)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) palette.accent5 else palette.outlineSubtle,
                shape = RoundedCornerShape(17.dp)
            )
            .clip(RoundedCornerShape(17.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(swatchBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDarkCard) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = null,
                    tint = swatchFg,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.text15,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Active",
                    tint = palette.accent5,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PreferenceSwitch(title:String, detail:String, checked:Boolean, change:(Boolean)->Unit) {
    val p=LocalTometoPalette.current
    Row(Modifier.fillMaxWidth().liquid(p,20.dp).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end=10.dp)) {
            Text(title,style=MaterialTheme.typography.titleSmall,color=p.text15)
            Text(detail,style=MaterialTheme.typography.bodySmall,color=p.textSecondary)
        }
        androidx.compose.material3.Switch(checked,change,modifier=Modifier.testTag(title))
    }
}

@Composable
private fun GlassGroup(title:String, body:@Composable ()->Unit) {
    val p=LocalTometoPalette.current
    var expanded by rememberSaveable(title) { mutableStateOf(title=="Account") }
    Column(Modifier.fillMaxWidth().liquid(p,22.dp)) {
        Row(Modifier.fillMaxWidth().testTag("section_"+title)
            .semantics { stateDescription=if(expanded) "Expanded" else "Collapsed" }
            .clickable { expanded=!expanded }.heightIn(min=56.dp).padding(horizontal=16.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,color=p.text15)
            Icon(if(expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null,tint=p.accent5)
        }
        androidx.compose.animation.AnimatedVisibility(visible=expanded) {
            Column(Modifier.padding(start=14.dp,end=14.dp,bottom=14.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) { body() }
        }
    }
}
