package com.example

import android.content.ComponentName
import android.content.Intent
import com.example.player.PlaybackService
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
            shadowOf(app.getSystemService(android.net.ConnectivityManager::class.java)).setActiveNetworkInfo(null)
            shadowOf(app).declareComponentUnbindable(ComponentName(app, PlaybackService::class.java))
        }
    }
    @get:Rule(order = 1) val screen = createAndroidComposeRule<MainActivity>()

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun smallScreenNavigationAndSettings() {
        screen.onNodeWithTag("discover").assertIsDisplayed()
        screen.onNodeWithTag("nav_files_button").assertDoesNotExist()
        screen.onNodeWithTag("nav_library_button").performClick()
        screen.onNodeWithTag("library_scan_button").assertIsDisplayed()
        screen.onNodeWithTag("library_import_button").assertIsDisplayed()
        screen.onNodeWithTag("library_filter_imported").performClick()
        screen.onNodeWithTag("library_screen").assertIsDisplayed()
        screen.onNodeWithTag("library_tab_history").performClick()
        screen.onNodeWithTag("library_tab_tracks").performClick()
        screen.onNodeWithTag("nav_home_button").performClick()
        screen.onNodeWithTag("tomato_mascot_button").performClick()
        screen.onNodeWithTag("tometo_chat").assertIsDisplayed()
        screen.onNodeWithTag("nav_home_button").performClick()
        screen.onNodeWithTag("identify_music").assertIsDisplayed()
        screen.onNodeWithTag("top_bar_settings_button").performClick()
        screen.onNodeWithTag("settings_theme_light").performScrollTo().performClick()
        screen.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
        screen.onNodeWithTag("settings_multi_ai_hub_button").performScrollTo().performClick()
        screen.onNodeWithTag("gemini_key").performScrollTo().assertIsDisplayed()
        screen.onNodeWithTag("save_provider").performScrollTo().assertIsDisplayed()
    }

    @Test fun onlineSearchHasNoLanguagePickerOrPresetTracks() {
        screen.onNodeWithTag("nav_search_button").performClick()
        screen.onNodeWithTag("search_tab_online").assertDoesNotExist()
        screen.onNodeWithTag("online_query").assertIsDisplayed()
        screen.onNodeWithTag("language_Bengali").assertDoesNotExist()
        screen.onNodeWithTag("language_All").assertDoesNotExist()
        screen.onNodeWithTag("track_row_web_ggbn").assertDoesNotExist()
    }

    @Test fun keyboardAndRecognitionAreReachable() {
        screen.onNodeWithTag("nav_search_button").performClick()
        screen.onNodeWithTag("nav_tometo_button").performClick()
        screen.onNodeWithTag("diagnose").assertDoesNotExist()
        screen.onNodeWithTag("chat_play").assertDoesNotExist()
        screen.onNodeWithTag("search_modal_ai_action_button").assertDoesNotExist()
        screen.onNodeWithTag("tometo_chat").performTextReplacement("পরের গান")
        screen.onNodeWithTag("chat_send").performClick()
        screen.onNodeWithTag("chat_reply").assertIsDisplayed()
        screen.onNodeWithTag("identify_music").assertIsDisplayed().assertIsEnabled()
    }

    @Test fun chatSearchFromScreenshotWithoutKey() {
        screen.onNodeWithTag("nav_tometo_button").performClick()
        fun send(text:String) {
            screen.onNodeWithTag("tometo_chat").performTextReplacement(text)
            screen.onNodeWithTag("chat_send").performClick()
        }
        send("hi")
        screen.onNodeWithTag("chat_reply").assertTextContains("হাই",substring=true)
        send("Gaan khojo")
        screen.onNodeWithTag("chat_reply").assertTextContains("কোন গান",substring=true)
        send("mon mane na gaan")
        screen.onNodeWithTag("online_query").assertTextContains("mon mane na")
        if(com.example.sources.youtubeProvider!=null)
            screen.onNodeWithTag("yt_status").assertTextContains("Offline",substring=true)
        screen.onNodeWithTag("search_tab_ai_search").assertDoesNotExist()
    }

    @Test fun receivingYouTubeLinkShowsOnlyCompatibleDestinations() {
        screen.runOnUiThread {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(screen.activity, Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "https://youtu.be/abcD1234_-5?si=private"))
        }
        screen.onNodeWithTag("online_query").assertIsDisplayed()
        if (com.example.sources.youtubeProvider != null) {
            screen.onNodeWithTag("yt_play").assertIsDisplayed().assertIsEnabled()
        }
        screen.onNodeWithTag("open_youtube").assertDoesNotExist()
        screen.onNodeWithTag("external_toggle").performClick()
        screen.onNodeWithTag("open_youtube").assertIsEnabled()
        screen.onNodeWithTag("open_newpipe").assertDoesNotExist()
        screen.onNodeWithTag("open_spotify").assertDoesNotExist()
        screen.onNodeWithTag("online_query").performTextReplacement("বাংলা গান")
        if (com.example.sources.youtubeProvider != null) {
            screen.onNodeWithTag("yt_search").assertIsEnabled()
            screen.onNodeWithTag("yt_play").assertDoesNotExist()
        }
        screen.onNodeWithTag("external_toggle").performClick()
        screen.onNodeWithTag("open_spotify").assertIsEnabled()
    }
}
