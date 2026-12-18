package com.example.recognition

import android.media.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.*
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.util.UUID
import com.example.ui.components.GeminiApi

@Suppress("MissingPermission")
private suspend fun capture():String {
    val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
    require(min>0)
    val recorder=AudioRecord(MediaRecorder.AudioSource.MIC,16000,AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,maxOf(8192,min*2))
    val pcm=ByteArray(8*32000)
    try {
        recorder.startRecording()
        var n=0
        while(n<pcm.size) {
            currentCoroutineContext().ensureActive()
            val count=recorder.read(pcm,n,minOf(3200,pcm.size-n))
            require(count>0)
            n+=count
        }
    } finally {recorder.release()}
    val signature=ShazamSignatureGenerator.fromI16(pcm)
    pcm.fill(0)
    currentCoroutineContext().ensureActive()
    val now=System.currentTimeMillis()
    val body=JSONObject().put("timestamp",now).put("timezone","UTC")
        .put("signature",JSONObject().put("timestamp",now).put("samplems",8000).put("uri",signature))
    val url="https://amp.shazam.com/discovery/v5/en/IN/android/-/tag/${UUID.randomUUID().toString().uppercase()}/${UUID.randomUUID()}?sync=true&webv3=true&sampling=true&shazamapiversion=v3"
    val response=GeminiApi.json(Request.Builder().url(url)
        .post(body.toString().toRequestBody("application/json".toMediaType())).build())
    val hit=response.optJSONObject("track") ?: return ""
    return listOf(hit.optString("title"),hit.optString("subtitle")).joinToString(" ").trim()
}

@Composable
fun Identify(find:(String)->Unit,pill:Boolean=false) {
    val scope=rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf("") }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ granted ->
        if(!granted) message="Microphone permission is required."
        else if(job==null) job=scope.launch {
            message="Listening for 8 seconds…"
            try {
                val track=withContext(Dispatchers.IO){capture()}
                if(track.isBlank()) message="No match. Try a clearer section."
                else {message=track;find(track)}
            } catch(e:CancellationException) {message="";throw e}
            catch(_:Exception) {message="Recognition unavailable. Try again later."}
            finally {job=null}
        }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { onPauseOrDispose { job?.cancel() } }
    val tap:()->Unit={
        if(job!=null) job?.cancel() else permission.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    val label=if(job==null) "Identify Music" else "Stop listening"
    if(pill) Button(tap,Modifier.testTag("identify_music"),contentPadding=androidx.compose.foundation.layout.PaddingValues(androidx.compose.ui.unit.Dp(10f))) {Text(label)}
    else IconButton(tap,Modifier.testTag("identify_music")) {
        Icon(if(job==null) Icons.Rounded.GraphicEq else Icons.Rounded.Stop,label,
            tint=com.example.ui.theme.LocalTometoPalette.current.accent5)
    }
    val context=androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(message) { if(message.isNotBlank()) android.widget.Toast.makeText(context,message,android.widget.Toast.LENGTH_SHORT).show() }
}
