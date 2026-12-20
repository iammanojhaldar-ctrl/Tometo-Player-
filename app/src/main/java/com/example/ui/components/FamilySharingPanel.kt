package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.data.CloudAccount
import com.example.data.FamilyRecipient
import kotlinx.coroutines.delay

@Composable
fun FamilySharingPanel(cloud:CloudAccount,hub:MusicAI) {
    var expanded by remember(cloud.email) { mutableStateOf(false) }
    var confirm by remember(cloud.email) { mutableStateOf<FamilyRecipient?>(null) }
    var keyForConsent by remember(cloud.email) { mutableStateOf("") }
    var revoke by remember(cloud.email) { mutableStateOf(false) }
    val state=cloud.family
    DisposableEffect(cloud) { onDispose { cloud.clearFamilyReveal() } }
    TextButton({
        expanded=!expanded
        cloud.clearFamilyReveal()
        if(expanded) cloud.openFamily()
    },enabled=!cloud.busy) { Text("Family Key Sharing") }
    if(expanded) {
        Text("Optional. Your Gemini key stays private unless you explicitly share it. Declining does not affect music or AI.")
        TextButton({cloud.openFamily()},enabled=!cloud.busy) { Text("Refresh sharing status") }
        if(state==null) Text("Sharing status not loaded.")
        else {
            if(state.admin) {
                Text("Super Admin",style=MaterialTheme.typography.titleMedium)
                if(state.recipient==null) {
                    Text("Register this phone as the admin device. Only this device can decrypt keys voluntarily shared with you.")
                    Button({cloud.registerFamilyDevice()},enabled=!cloud.busy) { Text("Register admin device") }
                } else {
                    Text("Admin device is registered. Shared keys can only be opened on that device.")
                    if(state.shares.isEmpty()) Text("No keys have been shared with you.")
                    state.shares.forEach { share ->
                        Text(share.email,style=MaterialTheme.typography.bodyMedium)
                        TextButton({cloud.revealFamilyKey(share.sender)},enabled=!cloud.busy) { Text("Reveal shared Gemini key") }
                    }
                }
            }
            if(state.shared) {
                Text("Your key is shared with the admin. New keys are NOT shared automatically.")
                state.lastReveal?.let { Text("Last recorded admin reveal: "+it,style=MaterialTheme.typography.bodySmall) }
                TextButton({revoke=true},enabled=!cloud.busy) { Text("Revoke sharing") }
            } else Text("Your key is not shared.")
            val recipient=state.recipient
            if(recipient!=null && !state.admin) {
                Button({
                    keyForConsent=hub.key
                    confirm=recipient
                },enabled=!cloud.busy && hub.key.length in 16..512,modifier=Modifier.fillMaxWidth()) {
                    Text(if(state.shared) "Share current key again" else "Share API Key with Admin")
                }
                if(hub.key.isBlank()) Text("Add your Gemini key in Settings first.")
            } else if(recipient==null && !state.admin) Text("The admin has not registered a device yet.")
        }
    }
    confirm?.let { recipient ->
        AlertDialog(onDismissRequest={confirm=null;keyForConsent=""},
            title={Text("Share your API key with the admin?")},
            text={Text("Your full Gemini API key will be encrypted for the registered Tometo Music administrator (${recipient.label}). The administrator can view and use the key, and charges may apply to your provider account. Sharing is optional. You can revoke access later, but you cannot undo a key that was already seen or copied. Rotate it with your provider if necessary.")},
            confirmButton={TextButton({
                if(hub.key==keyForConsent && keyForConsent.isNotBlank()) cloud.shareFamilyKey(recipient,keyForConsent)
                confirm=null;keyForConsent=""
            },enabled=hub.key==keyForConsent && !cloud.busy) {Text("Yes, share my key")}},
            dismissButton={TextButton({confirm=null;keyForConsent=""}) {Text("No, keep private")}})
    }
    if(revoke) AlertDialog(onDismissRequest={revoke=false},title={Text("Revoke key sharing?")},
        text={Text("The admin will no longer be able to retrieve this shared key. Rotate your key with your provider if it has already been seen or copied.")},
        confirmButton={TextButton({cloud.revokeFamilyKey();revoke=false},enabled=!cloud.busy) {Text("Revoke sharing")}},
        dismissButton={TextButton({revoke=false}) {Text("Cancel")}})
    cloud.familyRevealed?.let { secret ->
        LaunchedEffect(secret) { delay(30000);cloud.clearFamilyReveal() }
        AlertDialog(onDismissRequest={cloud.clearFamilyReveal()},title={Text("Shared Gemini API key")},
            text={Text(secret)},
            confirmButton={TextButton({cloud.clearFamilyReveal()}) {Text("Hide")}},
            properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn))
    }
}
