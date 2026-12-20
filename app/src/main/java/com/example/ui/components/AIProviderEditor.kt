package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun OpenRouterKeyEditor(hub:MusicAI) {
    var input by remember { mutableStateOf("") }
    var model by remember(hub.openRouterModel) { mutableStateOf(hub.openRouterModel) }
    Text("OpenRouter",style=MaterialTheme.typography.titleMedium)
    Text(if(hub.openRouterKey.isBlank()) "Add your OpenRouter API key." else if(hub.openRouterPersistent) "OpenRouter key saved securely on this phone." else "Key active for this session.")
    OutlinedTextField(input,{input=it.trim().take(512)},Modifier.fillMaxWidth(),singleLine=true,
        label={Text("OpenRouter API key")},visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
    Button({hub.saveOpenRouter(input);input=""},enabled=input.matches(Regex("[A-Za-z0-9_-]{16,512}"))) {Text("Save OpenRouter key")}
    if(hub.openRouterKey.isNotBlank()) TextButton({hub.forgetOpenRouter();input=""}) {Text("Remove OpenRouter key")}
    OutlinedTextField(model,{model=it.trim().take(181)},Modifier.fillMaxWidth(),singleLine=true,label={Text("OpenRouter text model ID")})
    Row {
        TextButton({hub.saveOpenRouterModel("openrouter/free");model="openrouter/free"}) {Text("Use free router")}
        TextButton({hub.saveOpenRouterModel(model)},enabled=OpenRouterApi.validModel(model)) {Text("Save model")}
    }
    var languageMenu by remember { mutableStateOf(false) }
    val languages=listOf("" to "Phone default","bn-IN" to "Bengali","hi-IN" to "Hindi","en-IN" to "English (India)")
    Box {
        TextButton({languageMenu=true}) {Text("Voice language: "+languages.first { it.first==hub.openRouterVoiceLocale }.second)}
        DropdownMenu(expanded=languageMenu,onDismissRequest={languageMenu=false}) {
            languages.forEach { (tag,label) ->
                DropdownMenuItem(text={Text(label)},onClick={hub.selectVoiceLocale(tag);languageMenu=false})
            }
        }
    }
    Text("The free router may be rate-limited. A manually selected model may incur charges. Voice uses phone speech recognition and text-to-speech; the transcript goes to OpenRouter.")
}
@Composable
fun AIProviderEditor(hub:MusicAI) {
    Text("Default chat provider",style=MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(selected=hub.activeProvider=="gemini",onClick={hub.selectProvider("gemini")},label={Text("Gemini")},enabled=hub.job==null)
        FilterChip(selected=hub.activeProvider=="openrouter",onClick={hub.selectProvider("openrouter")},label={Text("OpenRouter")},enabled=hub.job==null)
    }
    Text("Gemini Live remains available separately. To talk with OpenRouter, choose it and tap the microphone in Tometo chat.")
    GeminiKeyEditor(hub)
    HorizontalDivider()
    OpenRouterKeyEditor(hub)
}
