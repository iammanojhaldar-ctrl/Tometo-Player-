package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.CloudAccount

@Composable
fun AccountPanel(cloud:CloudAccount,hub:MusicAI) {
    var expanded by remember { mutableStateOf(false) }
    var pass by remember(cloud.email) { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    Text(cloud.email.ifBlank { "Guest · On this device" },style=MaterialTheme.typography.titleMedium)
    if(cloud.email.isEmpty()) {
        Text("Sign in to sync YouTube likes, playlists and your last 200 songs. This library links to one account.",style=MaterialTheme.typography.bodySmall)
        OutlinedButton({cloud.login()},enabled=!cloud.busy) { Text("Continue with Google") }
    } else {
        Row {
            TextButton({cloud.manual()},enabled=!cloud.busy) { Text("Sync now") }
            TextButton({cloud.logout(hub)},enabled=!cloud.busy) { Text("Sign out") }
        }
        if(cloud.status.startsWith("Cloud changed")) TextButton({cloud.manual(true)},enabled=!cloud.busy) { Text("Merge both libraries") }
        TextButton({expanded=!expanded;pass=""}) { Text("Gemini key backup") }
        if(expanded) {
            Text("Only the encrypted key is uploaded. Keep your recovery phrase. Back up replaces the previous cloud key.",style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(pass,{pass=it.take(256)},Modifier.fillMaxWidth(),singleLine=true,
                label={Text("Recovery phrase · 12+ characters")},visualTransformation=PasswordVisualTransformation())
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                for(mode in listOf("Back up","Restore","Delete")) {
                    TextButton({
                        if(mode=="Delete") confirm=true else { cloud.keyBackup(hub,pass,mode);pass="" }
                    },enabled=!cloud.busy && (mode=="Delete" || pass.length>=12 && (mode!="Back up" || hub.key.isNotBlank()))) { Text(mode) }
                }
            }
            if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Remove cloud key?")},
                confirmButton={TextButton({cloud.keyBackup(hub,"","Delete");confirm=false}) {Text("Remove")}},
                dismissButton={TextButton({confirm=false}) {Text("Cancel")}})
        }
    }
    if(cloud.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(cloud.status.isNotBlank()) Text(cloud.status,style=MaterialTheme.typography.bodySmall)
}
