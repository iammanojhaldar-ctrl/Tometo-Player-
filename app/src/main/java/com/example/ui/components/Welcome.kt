package com.example.ui.components

import androidx.compose.foundation.layout.height
import com.example.ui.components.liquid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.example.data.CloudAccount
import com.example.ui.theme.LocalTometoPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Welcome(cloud: CloudAccount) {
    val palette = LocalTometoPalette.current
    val reset = cloud.recovering
    var mode by remember(reset) { mutableStateOf("login") }
    var email by remember { mutableStateOf("") }
    var password by remember(mode,reset) { mutableStateOf("") }
    var reveal by remember(mode,reset) { mutableStateOf(false) }
    val valid = (reset || android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) &&
        (if(reset || mode=="signup") password.length>=8 else mode=="recover" || password.isNotEmpty())
    val submit = {
        if(valid && !cloud.busy) {
            if(reset) cloud.resetPassword(password) else cloud.authenticate(email,password,mode)
            password="";reveal=false
        }
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
        TometoOceanBackdrop()
        Column(Modifier.safeDrawingPadding().imePadding().widthIn(max=440.dp).fillMaxWidth()
            .verticalScroll(rememberScrollState()).padding(12.dp).liquid(palette,28.dp).padding(20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().height(112.dp).liquid(palette,24.dp),contentAlignment=Alignment.CenterStart) {
                SleeveScene(3,Modifier.matchParentSize(),hero=true)
                TometoBrandLogo(tint=palette.accent5,modifier=Modifier.padding(start=18.dp).size(76.dp))
            }
            Text("Tometo Music", style=MaterialTheme.typography.headlineMedium,color=palette.text15)
            Text(if(reset) "Choose a new password" else "Sync your YouTube library across devices.",
                color=palette.textSecondary,style=MaterialTheme.typography.bodyMedium)
            if(!reset) OutlinedTextField(email,{email=it.take(254)},Modifier.fillMaxWidth().testTag("account_email"),
                enabled=!cloud.busy,label={Text("Email")},singleLine=true,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email,
                    imeAction=if(mode=="recover") ImeAction.Done else ImeAction.Next),
                keyboardActions=KeyboardActions(onDone={submit()}))
            if(reset || mode!="recover") OutlinedTextField(password,{password=it},
                Modifier.fillMaxWidth().testTag("account_password"),enabled=!cloud.busy,
                label={Text(if(reset || mode=="signup") "Password · 8+ characters" else "Password")},
                singleLine=true,visualTransformation=if(reveal) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon={ IconButton({reveal=!reveal},Modifier.testTag("password_visibility")) {
                    Icon(if(reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,if(reveal) "Hide password" else "Show password")
                } },
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,imeAction=ImeAction.Done),
                keyboardActions=KeyboardActions(onDone={submit()}))
            if(cloud.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(cloud.status.isNotBlank()) Text(cloud.status,color=palette.text15)
            Button(submit,Modifier.fillMaxWidth().heightIn(min=50.dp).testTag("account_submit"),
                enabled=valid && !cloud.busy) {
                Text(when { reset -> "Update password"; mode=="signup" -> "Create account"
                    mode=="recover" -> "Send reset link"; else -> "Sign in" })
            }
            if(mode=="login" && !reset) {
                FlowRow(horizontalArrangement=Arrangement.Center) {
                    TextButton({mode="signup"},enabled=!cloud.busy) { Text("Create account") }
                    TextButton({mode="recover"},enabled=!cloud.busy) { Text("Forgot password?") }
                }
            } else TextButton({cloud.showLogin();mode="login"},enabled=!cloud.busy) { Text("Back to sign in") }
            OutlinedButton(cloud::continueOffline,Modifier.fillMaxWidth().heightIn(min=50.dp)
                .testTag("continue_guest"),enabled=!cloud.busy) { Text("Continue as Guest") }
            Text("Guest library and chats stay on this phone.",style=MaterialTheme.typography.bodySmall,
                color=palette.textSecondary)
        }
    }
}
