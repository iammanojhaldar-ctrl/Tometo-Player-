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
    PROVIDER_PREVIEW,
    CUSTOM_LLM_PREVIEW
}

private val HubProviders = listOf("Gemini", "ChatGPT", "DeepSeek", "Grok")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubSheet(
    selectedPaletteId: String,
    activePalette: TometoPalette,
    isScanningDevice: Boolean,
    onSelectPalette: (String) -> Unit,
    onOpenVoiceDj: () -> Unit,
    onOpenSearchOnline: () -> Unit,
    onOpenNowPlayingTools: () -> Unit,
    onScanDeviceMusic: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onDismiss: () -> Unit
) {
    var page by remember { mutableStateOf(SettingsModalPage.MAIN) }
    var selectedProvider by remember { mutableStateOf("Gemini") }

    BackHandler {
        when (page) {
            SettingsModalPage.MAIN -> onDismiss()
            SettingsModalPage.MULTI_AI_HUB -> page = SettingsModalPage.MAIN
            SettingsModalPage.PROVIDER_PREVIEW,
            SettingsModalPage.CUSTOM_LLM_PREVIEW -> page = SettingsModalPage.MULTI_AI_HUB
        }
    }

    val palette = LocalTometoPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAutoSelected = selectedPaletteId == TometoPalettes.SYSTEM_AUTO_PALETTE_ID

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.text15
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                                SettingsModalPage.PROVIDER_PREVIEW,
                                SettingsModalPage.CUSTOM_LLM_PREVIEW -> SettingsModalPage.MULTI_AI_HUB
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
                        SettingsModalPage.PROVIDER_PREVIEW -> selectedProvider
                        SettingsModalPage.CUSTOM_LLM_PREVIEW -> "Add Custom LLM"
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

                    // Extra Colour Studio Themes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(TometoPalettes.TomatoLavender, TometoPalettes.VelvetBurgundy).forEach { extra ->
                            val selected = !isAutoSelected && activePalette.id == extra.id
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.hoverWash,
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) palette.accent5 else palette.outlineSubtle,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectPalette(extra.id) }
                                    .testTag("palette_option_${extra.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(extra.background50)
                                            .border(2.dp, extra.accent5, CircleShape)
                                    )
                                    Text(
                                        text = extra.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.text15,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))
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
                                    text = "Choose a provider · Gemini Voice DJ ready",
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
                    HubProviders.forEach { provider ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (provider == "Gemini") {
                                            onDismiss()
                                            onOpenVoiceDj()
                                        } else {
                                            selectedProvider = provider
                                            page = SettingsModalPage.PROVIDER_PREVIEW
                                        }
                                    }
                                    .padding(vertical = 6.dp),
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
                                    Text(
                                        text = provider.take(1),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent5
                                    )
                                }
                                Column {
                                    Text(
                                        text = provider,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.text15
                                    )
                                    if (provider == "Gemini") {
                                        Text(
                                            text = "Live Voice DJ active",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.accent5
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = palette.hoverWash,
                                modifier = Modifier
                                    .border(1.dp, palette.outlineSubtle, CircleShape)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (provider == "Gemini") {
                                            onDismiss()
                                            onOpenVoiceDj()
                                        } else {
                                            selectedProvider = provider
                                            page = SettingsModalPage.PROVIDER_PREVIEW
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (provider == "Gemini") "Launch" else "Configure",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.text15,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = palette.outlineSubtle)
                    }

                    OutlinedButton(
                        onClick = { page = SettingsModalPage.CUSTOM_LLM_PREVIEW },
                        shape = RoundedCornerShape(24.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.textMuted),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.text15)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Custom LLM", color = palette.text15)
                    }
                }

                SettingsModalPage.PROVIDER_PREVIEW,
                SettingsModalPage.CUSTOM_LLM_PREVIEW -> {
                    val isCustom = page == SettingsModalPage.CUSTOM_LLM_PREVIEW
                    val fields = listOf(
                        "Provider Name" to if (isCustom) "Provider Name" else selectedProvider,
                        "Base URL" to "Base URL",
                        "API Key" to "••••••••",
                        "Model Name" to "Model Name"
                    )
                    fields.forEach { (label, placeholder) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.text15
                            )
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = palette.hoverWash,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, palette.outlineSubtle, RoundedCornerShape(13.dp))
                            ) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "UI preview only. Gemini Live Voice DJ runs natively without manual API key entry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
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
