package com.example

import android.app.NotificationManager
import com.example.ai.LiveService
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class LiveControlsTest {
    @Test fun staleCommandsCannotStopNewSession() {
        val controller = Robolectric.buildService(LiveService::class.java).create()
        val service = controller.get()
        var starts = 0
        val ends = mutableListOf<Boolean>()
        fun session(): LiveService.Session {
            lateinit var owner: LiveService.Session
            owner = LiveService.Session({ starts++ }, { ends.add(it); LiveService.detach(owner) })
            LiveService.register(owner)
            return owner
        }
        try {
            val a = session()
            fun send(s: LiveService.Session, command: String) {
                service.onStartCommand(s.command(service,command),0,1)
            }
            send(a,"start")
            send(a,"start")
            assertEquals(1, starts)
            val manager = service.getSystemService(NotificationManager::class.java)
            fun notification() = shadowOf(manager).getNotification(701)
            assertEquals(LiveService.OPEN, shadowOf(notification().contentIntent).savedIntent.action)
            fun tap(index:Int) {
                val intent = shadowOf(notification().actions[index].actionIntent).savedIntent
                service.onStartCommand(intent,0,2)
            }
            tap(0)
            assertTrue(LiveService.muted)
            assertEquals("Unmute",notification().actions[0].title.toString())
            tap(0)
            assertFalse(LiveService.muted)
            tap(1)
            assertEquals(listOf(false),ends)
            val b = session()
            send(a,"stop")
            send(a,"mute")
            assertFalse(LiveService.muted)
            assertSame(b,LiveService.current)
            controller.destroy()
            assertSame(b,LiveService.current)
            assertEquals(listOf(false),ends)
        } finally { LiveService.current?.let { LiveService.detach(it) } }
    }
}
