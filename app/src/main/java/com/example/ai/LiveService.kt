package com.example.ai

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity

class LiveService : Service() {
    companion object {
        var begin: (() -> Unit)? = null
        var end: (() -> Unit)? = null
        val micMuted = androidx.compose.runtime.mutableStateOf(false)
        var muted: Boolean
            get() = micMuted.value
            set(value) { micMuted.value = value }
        private const val CHANNEL = "tometo_voice"
    }
    override fun onBind(intent: Intent): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop" || end == null) {
            end?.invoke()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == "mute") muted = !muted
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL,"Tometo Live",NotificationManager.IMPORTANCE_LOW))
        fun command(action: String) = PendingIntent.getService(this,0,
            Intent(this,LiveService::class.java).setAction(action),PendingIntent.FLAG_IMMUTABLE)
        val notice = NotificationCompat.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true)
            .setContentTitle("Tometo Live").setContentText(if (muted) "Microphone muted" else "Voice session active")
            .setContentIntent(PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE))
            .addAction(0,if (muted) "Unmute" else "Mute",command("mute"))
            .addAction(0,"Stop Live",command("stop")).build()
        try {
            startForeground(701,notice)
            if (intent?.action == "start") begin?.invoke()
        } catch (_: Exception) { end?.invoke(); stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        end?.invoke()
        super.onDestroy()
    }
}
