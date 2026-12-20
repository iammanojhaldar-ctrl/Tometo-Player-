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
        Text("Sign in to sync YouTube likes, playlists and your last 50 songs. Guest history stays on this phone.",style=MaterialTheme.typography.bodySmall)
        OutlinedButton({cloud.showLogin()},enabled=!cloud.busy) { Text("Sign in with email") }
    } else {
        Row {
            TextButton({cloud.manual()},enabled=!cloud.busy) { Text("Sync now") }
            TextButton({cloud.logout()},enabled=!cloud.busy) { Text("Sign out") }
        }
        FamilySharingPanel(cloud,hub)
        if(cloud.status.startsWith("Cloud changed")) TextButton({cloud.manual(true)},enabled=!cloud.busy) { Text("Merge both libraries") }
        TextButton({expanded=!expanded;pass=""}) {
            Text(if(cloud.automatic) "Gemini key backup · On" else "Gemini key backup · Off")
        }
        if(expanded) {
            if(cloud.automatic) {
                Text("Key changes are backed up automatically when online. Keep your recovery phrase for other phones.")
                TextButton({cloud.disableBackup()},enabled=!cloud.busy) { Text("Turn off automatic backup") }
            } else {
                Text("Set a recovery phrase once to back up this key and future changes. This replaces any existing backup. To use an existing key, restore it first.")
                OutlinedTextField(pass,{pass=it.take(256)},Modifier.fillMaxWidth(),singleLine=true,
                    label={Text("Recovery phrase · 12+ characters")},visualTransformation=PasswordVisualTransformation())
                Button({cloud.keyBackup(hub,pass,"Enable");pass=""},enabled=!cloud.busy && pass.length>=12,
                    modifier=Modifier.fillMaxWidth()) { Text("Enable automatic backup") }
                TextButton({cloud.keyBackup(hub,pass,"Restore");pass=""},enabled=!cloud.busy && pass.length>=12) {
                    Text("Restore key")
                }
            }
            TextButton({confirm=true},enabled=!cloud.busy) { Text("Delete cloud backup") }
            if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Remove cloud key?")},
                confirmButton={TextButton({cloud.keyBackup(hub,"","Delete");confirm=false}) {Text("Remove")}},
                dismissButton={TextButton({confirm=false}) {Text("Cancel")}})
        }
    }
    if(cloud.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(cloud.status.isNotBlank()) Text(cloud.status,style=MaterialTheme.typography.bodySmall)
}
