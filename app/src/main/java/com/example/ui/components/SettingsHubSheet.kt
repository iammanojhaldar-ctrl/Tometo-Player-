package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Language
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
    MULTI_AI_HUB,
    PROVIDER_FORM,
    CUSTOM_LLM_FORM
}

private val HubProviders = listOf("Gemini", "ChatGPT", "DeepSeek", "Grok")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubSheet(
    hub:MusicAI,
    openHub:Boolean,
    useSearch:()->Unit,
    selectedPaletteId: String,
    activePalette: TometoPalette,
    isScanningDevice: Boolean,
    onSelectPalette: (String) -> Unit,
    backup:()->Unit,
    restore:()->Unit,
    privateMode: Boolean,
    onPrivate: (Boolean) -> Unit,
    roaming: Boolean,
    onRoaming: (Boolean) -> Unit,
    showPet: Boolean,
    onPet: (Boolean) -> Unit,
    onOpenVoiceDj: () -> Unit,
    onOpenSearchOnline: () -> Unit,
    onOpenNowPlayingTools: () -> Unit,
    onScanDeviceMusic: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onDismiss: () -> Unit
) {
    var page by remember { mutableStateOf(if(openHub) SettingsModalPage.MULTI_AI_HUB else SettingsModalPage.MAIN) }
    var selectedProvider by remember { mutableStateOf("Gemini") }

    BackHandler {
        when (page) {
            SettingsModalPage.MAIN -> onDismiss()
            SettingsModalPage.MULTI_AI_HUB -> page = SettingsModalPage.MAIN
            SettingsModalPage.PROVIDER_FORM,
            SettingsModalPage.CUSTOM_LLM_FORM -> page = SettingsModalPage.MULTI_AI_HUB
        }
    }

    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAutoSelected = selectedPaletteId == TometoPalettes.SYSTEM_AUTO_PALETTE_ID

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
                                SettingsModalPage.PROVIDER_FORM,
                                SettingsModalPage.CUSTOM_LLM_FORM -> SettingsModalPage.MULTI_AI_HUB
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
                        SettingsModalPage.MULTI_AI_HUB -> "Multi-AI Hub"
                        SettingsModalPage.PROVIDER_FORM -> selectedProvider
                        SettingsModalPage.CUSTOM_LLM_FORM -> "Add Custom LLM"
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
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text15
                    )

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
                            .border(
                                width = if (isAutoSelected) 1.5.dp else 1.dp,
                                color = if (isAutoSelected) palette.accent5 else palette.outlineSubtle,
                                shape = RoundedCornerShape(16.dp)
                            )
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

                    Text("Tometo",style=MaterialTheme.typography.titleMedium,color=palette.text15)
                    PreferenceSwitch("Show Tometo","Tap for a music suggestion or drag to move.",showPet,onPet)
                    if(showPet) PreferenceSwitch("Roam freely","Rest in place when turned off.",roaming,onRoaming)
                    Text("Guest · On this device",style=MaterialTheme.typography.titleMedium,color=palette.text15)
                    PreferenceSwitch("Private listening","Skip play history and recent picks on this phone.",privateMode,onPrivate)
                    Text("Save likes, playlists and the last 20 plays in a plain JSON file. Private mode skips history. Audio files, imports and keys are excluded. Restore matches available songs and skips existing playlists.",
                        style=MaterialTheme.typography.bodySmall,color=palette.textSecondary)
                    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick=backup,modifier=Modifier.testTag("library_export")) { Text("Export library") }
                        TextButton(onClick=restore,modifier=Modifier.testTag("library_restore")) { Text("Restore from file") }
                    }
                    Text(
                        text = "Music discovery",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text15
                    )

                    // Multi-AI Hub Link (.settingLink)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.hoverWash,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.outlineSubtle, RoundedCornerShape(18.dp))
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
                                    .background(palette.accent5.copy(alpha = 0.14f))
                                    .border(1.dp, palette.outlineSubtle, CircleShape),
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
                                    text = "Multi-AI Hub",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.text15
                                )
                                Text(
                                    text = "Voice DJ and music search",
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

                    // Online Search Row (.menuItem)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onOpenSearchOnline()
                            }
                            .testTag("settings_online_search_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Online search",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.text15
                            )
                        }
                    }

                    // Playback & Local Audio Tools
                    HorizontalDivider(color = palette.outlineSubtle)
                    Text(
                        text = "Audio & library",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text15
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onScanDeviceMusic,
                            enabled = !isScanningDevice,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_scan_device_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                tint = palette.accent5,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isScanningDevice) "Scanning..." else "Scan Device",
                                color = palette.text15
                            )
                        }
                        OutlinedButton(
                            onClick = onImportAudioFiles,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_import_audio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = palette.text15,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Import Audio", color = palette.text15)
                        }
                    }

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
                            .height(48.dp)
                            .testTag("settings_open_eq_tools_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Equalizer, Speed & Sleep Timer")
                    }
                }

                SettingsModalPage.MULTI_AI_HUB -> {
                    Text("Music search", style=MaterialTheme.typography.titleMedium,color=palette.text15)
                    (HubProviders + "Custom").forEach { slot ->
                        val active = hub.active == slot
                        val profile = hub.profiles[slot]
                        val name = profile?.name ?: if(slot=="Custom") "Add Custom LLM" else slot
                        Row(Modifier.fillMaxWidth().liquid(palette,18.dp)
                            .clickable {
                                selectedProvider=slot
                                page=if(slot=="Custom") SettingsModalPage.CUSTOM_LLM_FORM else SettingsModalPage.PROVIDER_FORM
                            }.testTag("config_"+slot).padding(15.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(palette.hoverWash),
                                contentAlignment=Alignment.Center) {
                                Text(if(slot=="Custom") "+" else slot.take(1), color=palette.accent5,fontWeight=FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                                Text(name,style=MaterialTheme.typography.titleMedium,color=palette.text15)
                                Text(if(active) "Selected · "+profile?.model else profile?.model ?: "Configure",
                                    style=MaterialTheme.typography.bodySmall,color=palette.textSecondary)
                            }
                            Icon(androidx.compose.material.icons.Icons.Rounded.ChevronRight,null,tint=palette.textSecondary)
                        }
                    }
                    if(hub.active.isNotBlank()) Button(onClick=useSearch,modifier=Modifier.fillMaxWidth()) { Text("Open AI Search") }
                    TextButton(onClick={onDismiss();onOpenVoiceDj()}) {Text("Gemini Voice DJ")}
                }
                SettingsModalPage.PROVIDER_FORM,
                SettingsModalPage.CUSTOM_LLM_FORM -> {
                    ProviderEditor(hub,selectedProvider) {page=SettingsModalPage.MULTI_AI_HUB}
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
                    .background(swatchBg)
                    .border(
                        width = if (isDarkCard) 0.dp else 1.dp,
                        color = Color(0x3011522E),
                        shape = CircleShape
                    ),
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
