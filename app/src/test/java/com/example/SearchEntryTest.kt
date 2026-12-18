package com.example

import android.content.ComponentName
import android.content.Intent
import com.example.player.PlaybackService
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp")
class SearchEntryTest {
    // Robolectric cannot bind a live playback service. Exercise the share UI with it offline.
    @get:Rule(order = 0) val service = object : ExternalResource() {
        override fun before() {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app).declareComponentUnbindable(ComponentName(app, PlaybackService::class.java))
        }
    }
    @get:Rule(order = 1) val screen = createAndroidComposeRule<MainActivity>()

    @Test fun receivingYouTubeLinkShowsOnlyCompatibleDestinations() {
        screen.runOnUiThread {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(screen.activity, Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "https://youtu.be/abcD1234_-5?si=private"))
        }
        screen.onNodeWithTag("online_query").assertIsDisplayed()
        if (com.example.sources.youtubeProvider != null) {
            screen.onNodeWithTag("yt_play").assertIsDisplayed().assertIsEnabled()
        }
        screen.onNodeWithTag("open_youtube").assertIsEnabled()
        screen.onNodeWithTag("open_newpipe").assertIsEnabled()
        screen.onNodeWithTag("open_spotify").assertDoesNotExist()
        screen.onNodeWithTag("online_query").performTextReplacement("বাংলা গান")
        if (com.example.sources.youtubeProvider != null) {
            screen.onNodeWithTag("yt_search").assertIsEnabled()
            screen.onNodeWithTag("yt_play").assertDoesNotExist()
        }
        screen.onNodeWithTag("open_spotify").assertIsEnabled()
    }
}
