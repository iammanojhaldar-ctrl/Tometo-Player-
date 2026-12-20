package com.example.ai

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity

class LiveService : Service() {
    // All commands run on the main thread. Each notification belongs to just one session.
    internal class Session(val begin: () -> Unit, val end: (Boolean) -> Unit) {
        val id = java.util.UUID.randomUUID().toString()
        var started = false
        fun command(context: Context, action: String) =
            Intent(context, LiveService::class.java).setAction(action).putExtra(SESSION, id)
    }

    companion object {
        private const val SESSION = "tometo.live.session"
        const val OPEN = "com.example.OPEN_TOMETO_LIVE"
        private const val CHANNEL = "tometo_voice"
        internal var current: Session? = null
            private set
        internal val inputLevel = kotlinx.coroutines.flow.MutableStateFlow(0f)
        val micMuted = androidx.compose.runtime.mutableStateOf(false)
        val muted get() = micMuted.value

        internal fun register(session: Session) {
            check(current == null)
            current = session
            micMuted.value = false
        }

        internal fun detach(session: Session): Boolean {
            if (current !== session) return false
            current = null
            micMuted.value = false
            return true
        }

        fun toggle(context: Context) {
            val owner = current ?: return
            try { context.startService(owner.command(context, "mute")) }
            catch (_: IllegalStateException) { owner.end(true) }
            catch (_: SecurityException) { owner.end(true) }
        }
    }

    private var owner: Session? = null
    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = current
        if (session == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent == null || intent.getStringExtra(SESSION) != session.id) return START_NOT_STICKY
        owner = session
        when (intent.action) {
            "stop" -> {
                session.end(false)
                stopSelf(startId)
                return START_NOT_STICKY
            }
            "mute" -> micMuted.value = !muted
            "start" -> Unit
            else -> return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Tometo Live", NotificationManager.IMPORTANCE_LOW))
            fun command(action: String) = PendingIntent.getService(this, session.id.hashCode(),
                session.command(this, action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val open = Intent(this, MainActivity::class.java).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val notice = NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true)
                .setContentTitle("Tometo Live").setContentText(if (muted) "Microphone muted" else "Voice session active")
                .setContentIntent(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE))
                .addAction(0, if (muted) "Unmute" else "Mute", command("mute"))
                .addAction(0, "Stop Live", command("stop")).build()
            startForeground(701, notice)
            if (intent.action == "start" && !session.started) {
                session.started = true
                session.begin()
            }
        } catch (_: Exception) {
            session.end(true)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        owner?.takeIf { it === current }?.end(true)
        super.onDestroy()
    }
}
