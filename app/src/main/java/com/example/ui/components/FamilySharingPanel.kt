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

private fun providerLabel(provider:String)=if(provider=="openrouter") "OpenRouter" else "Gemini"
private data class SharingConsent(val recipient:FamilyRecipient,val provider:String,val key:String)

@Composable
fun FamilySharingPanel(cloud:CloudAccount,hub:MusicAI) {
    var expanded by remember(cloud.email) { mutableStateOf(false) }
    var confirm by remember(cloud.email) { mutableStateOf<SharingConsent?>(null) }
    var revoke by remember(cloud.email) { mutableStateOf<String?>(null) }
    val state=cloud.family
    val router=cloud.familyOpenRouter
    fun currentKey(provider:String)=if(provider=="openrouter") hub.openRouterKey else hub.key
    DisposableEffect(cloud) { onDispose { cloud.clearFamilyReveal() } }
    TextButton({
        expanded=!expanded;cloud.clearFamilyReveal()
        if(expanded) cloud.openFamily()
    },enabled=!cloud.busy) { Text("Family Key Sharing") }
    if(expanded) {
        Text("Optional. Each API key stays private unless you explicitly share it. Declining does not affect music or AI.")
        TextButton({cloud.openFamily()},enabled=!cloud.busy) {Text("Refresh sharing status")}
        if(state==null || router==null) Text("Sharing status not loaded.")
        else {
            if(state.admin) {
                Text("Super Admin",style=MaterialTheme.typography.titleMedium)
                if(state.recipient==null) {
                    Text("Register this phone as the admin device. Only this device can decrypt voluntarily shared keys.")
                    Button({cloud.registerFamilyDevice()},enabled=!cloud.busy) {Text("Register admin device")}
                } else {
                    Text("Admin device registered. Shared keys can only be opened on that device.")
                    if(state.shares.isEmpty() && router.shares.isEmpty()) Text("No keys have been shared with you.")
                    listOf("gemini" to state,"openrouter" to router).forEach { (provider,info) ->
                        info.shares.forEach { share ->
                            Text(providerLabel(provider)+" · "+share.email,style=MaterialTheme.typography.bodyMedium)
                            TextButton({cloud.revealFamilyKey(share.sender,provider)},enabled=!cloud.busy) {Text("Reveal shared "+providerLabel(provider)+" key")}
                        }
                    }
                }
            }
            if(!state.admin) listOf("gemini" to state,"openrouter" to router).forEach { (provider,info) ->
                Text(providerLabel(provider),style=MaterialTheme.typography.titleMedium)
                if(info.shared) {
                    Text("Shared. New keys are NOT shared automatically.")
                    info.lastReveal?.let {Text("Last recorded admin reveal: "+it,style=MaterialTheme.typography.bodySmall)}
                    TextButton({revoke=provider},enabled=!cloud.busy) {Text("Revoke "+providerLabel(provider)+" sharing")}
                } else Text("Not shared")
                val recipient=info.recipient
                if(recipient!=null) {
                    Button({confirm=SharingConsent(recipient,provider,currentKey(provider))},
                        enabled=!cloud.busy && currentKey(provider).length in 16..512,modifier=Modifier.fillMaxWidth()) {
                        Text(if(info.shared) "Share current "+providerLabel(provider)+" key again" else "Share "+providerLabel(provider)+" API Key with Admin")
                    }
                    if(currentKey(provider).isBlank()) Text("Add your "+providerLabel(provider)+" key in Settings first.")
                } else Text("The admin has not registered a device yet.")
            }
        }
    }
    confirm?.let { consent ->
        val label=providerLabel(consent.provider)
        AlertDialog(onDismissRequest={confirm=null},
            title={Text("Share your "+label+" API key with the admin?")},
            text={Text("Your full "+label+" API key will be encrypted for the registered Tometo Music administrator ("+consent.recipient.label+"). The administrator can view and use it, and charges may apply to your provider account. Sharing is optional. You can revoke access later, but cannot undo a key already seen or copied. Rotate it with your provider if necessary.")},
            confirmButton={TextButton({
                if(currentKey(consent.provider)==consent.key && consent.key.isNotBlank()) cloud.shareFamilyKey(consent.recipient,consent.key,consent.provider)
                confirm=null
            },enabled=currentKey(consent.provider)==consent.key && !cloud.busy) {Text("Yes, share my key")}},
            dismissButton={TextButton({confirm=null}) {Text("No, keep private")}})
    }
    revoke?.let { provider ->
        AlertDialog(onDismissRequest={revoke=null},title={Text("Revoke "+providerLabel(provider)+" sharing?")},
            text={Text("The admin will no longer be able to retrieve this key. Rotate it with your provider if it has already been seen or copied.")},
            confirmButton={TextButton({cloud.revokeFamilyKey(provider);revoke=null},enabled=!cloud.busy) {Text("Revoke sharing")}},
            dismissButton={TextButton({revoke=null}) {Text("Cancel")}})
    }
    cloud.familyRevealed?.let { secret ->
        LaunchedEffect(secret) {delay(30000);cloud.clearFamilyReveal()}
        AlertDialog(onDismissRequest={cloud.clearFamilyReveal()},title={Text("Shared "+providerLabel(cloud.familyRevealProvider)+" API key")},
            text={Text(secret)},confirmButton={TextButton({cloud.clearFamilyReveal()}) {Text("Hide")}},
            properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn))
    }
}
