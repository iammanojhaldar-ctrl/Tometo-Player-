package com.example

import android.content.Intent
import com.example.sources.ExternalPlayers
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerIntentTest {
    @Test fun newPipeReceivesExactlyOneSanitizedLink() {
        val outgoing = ExternalPlayers.newPipeIntent("https://youtu.be/abcD1234_-5?si=remove")!!
        assertEquals(Intent.ACTION_SEND, outgoing.action)
        assertEquals("text/plain", outgoing.type)
        assertEquals("org.schabi.newpipe", outgoing.`package`)
        assertEquals("https://www.youtube.com/watch?v=abcD1234_-5", outgoing.getStringExtra(Intent.EXTRA_TEXT))
    }
}
