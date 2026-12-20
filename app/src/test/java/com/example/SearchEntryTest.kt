package com.example

import androidx.activity.compose.setContent
import com.example.ai.VoiceSessionState
import com.example.ui.screens.VoiceDjSheet
import android.content.ComponentName
import android.content.Intent
import com.example.player.PlaybackService
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.*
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
    @org.junit.Before fun enterGuest() {
        // Android retains the offline choice across activity launches.
        if (screen.onAllNodesWithTag("continue_guest").fetchSemanticsNodes().isNotEmpty()) {
            screen.onNodeWithTag("continue_guest").performScrollTo().performClick()
        }
        screen.onNodeWithTag("discover").assertIsDisplayed()
    }

    @Test fun playlistMenuRenameAndUndo() {
        screen.onNodeWithTag("nav_library_button").performClick()
        screen.onNodeWithTag("library_tab_playlists").performClick()
        screen.onNodeWithTag("favorites_collection_card").assertDoesNotExist()
        screen.onNodeWithTag("create_playlist_button").performClick()
        screen.onNodeWithTag("playlist_name_input").performTextReplacement("Amber")
        screen.onNodeWithTag("confirm_create_playlist").performClick()
        fun options(name:String) {
            screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Options for "+name).fetchSemanticsNodes().isNotEmpty() }
            screen.onNodeWithContentDescription("Options for "+name).performClick()
        }
        options("Amber")
        screen.onNodeWithText("Rename").performClick()
        screen.onNodeWithTag("playlist_name_input").performTextReplacement("Night drive")
        screen.onNodeWithTag("confirm_create_playlist").performClick()
        options("Night drive")
        screen.onNodeWithText("Delete").performClick()
        screen.onNodeWithTag("confirm_delete_playlist").performClick()
        screen.waitUntil(5000) {
            screen.onAllNodesWithTag("undo_playlist").fetchSemanticsNodes().isNotEmpty() &&
                screen.onAllNodesWithText("Night drive").fetchSemanticsNodes().isEmpty()
        }
        screen.onNodeWithText("Undo").performClick()
        screen.waitUntil(5000) { screen.onAllNodesWithText("Night drive").fetchSemanticsNodes().isNotEmpty() }
        screen.onNodeWithText("Night drive").assertExists()
    }

    @Test fun guestSurvivesRecreationAndCanReturnToEmail() {
        screen.activityRule.scenario.recreate()
        screen.onNodeWithTag("discover").assertIsDisplayed()
        screen.onNodeWithTag("top_bar_settings_button").performClick()
        screen.onNodeWithText("Sign in with email").performScrollTo().performClick()
        screen.onNodeWithTag("account_submit").assertIsNotEnabled()
        screen.onNodeWithTag("password_visibility").performClick()
        screen.onNodeWithContentDescription("Hide password").assertExists()
        screen.onNodeWithTag("password_visibility").performClick()
        screen.onNodeWithText("Forgot password?").performScrollTo().performClick()
        screen.onNodeWithTag("account_password").assertDoesNotExist()
        screen.onNodeWithTag("account_email").performTextReplacement("guest@example.org")
        screen.onNodeWithTag("account_submit").assertIsEnabled()
        screen.onNodeWithText("Back to sign in").performScrollTo().performClick()
        screen.onNodeWithText("Create account").performScrollTo().performClick()
        screen.onNodeWithTag("account_password").performTextReplacement("short")
        screen.onNodeWithTag("account_submit").assertIsNotEnabled()
        screen.onNodeWithTag("continue_guest").performScrollTo().performClick()
        screen.onNodeWithTag("discover").assertIsDisplayed()
    }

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
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithTag("tometo_chat").assertIsDisplayed()
        screen.onNodeWithTag("nav_home_button").performClick()
        screen.onNodeWithTag("identify_music").assertDoesNotExist()
        screen.onNodeWithTag("top_bar_settings_button").performClick()
        screen.onNodeWithTag("section_Appearance").performScrollTo().performClick()
        screen.onNodeWithTag("settings_theme_light").performScrollTo().performClick()
        screen.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
        screen.onNodeWithTag("section_Tometo AI").performScrollTo().performClick()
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

    @Test fun singleToolbarEntryOpensVoiceAndReturnsToChat() {
        screen.onNodeWithTag("nav_library_button").performClick()
        screen.onNodeWithTag("identify_music").assertDoesNotExist()
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithTag("tometo_chat").assertIsDisplayed()
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithContentDescription("Add Gemini API key").assertIsDisplayed()
        screen.onNodeWithTag("type_to_tometo").performScrollTo().performClick()
        screen.onNodeWithTag("tometo_chat").assertIsDisplayed()
        screen.onNodeWithTag("voice_dj_close_button").assertDoesNotExist()
    }

    @Test fun keyboardAndRecognitionAreReachable() {
        screen.onNodeWithTag("nav_tometo_button").assertDoesNotExist()
        screen.onNodeWithTag("nav_search_button").performClick()
        screen.onNodeWithTag("identify_music").assertIsDisplayed().assertIsEnabled()
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithTag("diagnose").assertDoesNotExist()
        screen.onNodeWithTag("chat_play").assertDoesNotExist()
        screen.onNodeWithTag("search_modal_ai_action_button").assertDoesNotExist()
        screen.onNodeWithTag("tometo_chat").performTextReplacement("পরের গান")
        awaitSend()
        screen.onNodeWithTag("chat_reply").assertIsDisplayed()
        screen.onNodeWithTag("identify_music").assertDoesNotExist()
    }

    @Test fun openRouterWithoutKeyNamesTheSelectedProvider() {
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithText("OpenRouter").performClick()
        try {
            screen.onNodeWithTag("tometo_chat").performTextReplacement("hi")
            awaitSend()
            waitReply("OpenRouter API key")
            screen.onNodeWithTag("online_query").assertDoesNotExist()
        } finally { screen.onNodeWithText("Gemini").performClick() }
    }

    @Test fun chatWithoutKeyExplainsSetupAndDoesNotRunCommands() {
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithTag("tometo_chat").performTextReplacement("Gaan khojo")
        awaitSend()
        waitReply("Gemini API key")
        screen.onNodeWithTag("online_query").assertDoesNotExist()
    }

    private fun awaitSend() {
        screen.waitUntil(10000) {
            screen.onAllNodes(hasTestTag("chat_send") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        screen.onNodeWithTag("chat_send").performClick()
    }

    private fun waitReply(text:String) {
        screen.waitUntil(10000) {
            screen.onAllNodes(hasTestTag("chat_reply") and hasText(text, substring=true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun emptyFavoritesOpensSearchAndHidesImport() {
        screen.onNodeWithTag("nav_library_button").performClick()
        screen.onNodeWithTag("library_filter_favorites").performClick()
        screen.onNodeWithTag("library_import_button").assertDoesNotExist()
        screen.onNodeWithTag("library_scan_button").assertDoesNotExist()
        screen.onNodeWithTag("library_empty_action").assertTextContains("Find songs").performClick()
        screen.onNodeWithTag("online_query").assertIsDisplayed()
    }

    @Test fun chatPersistsAcrossTabsAndDiagnosticsAreReachable() {
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithTag("tometo_chat").performTextReplacement("hi")
        awaitSend()
        waitReply("Gemini API key")
        screen.onNodeWithTag("nav_search_button").performClick()
        screen.onNodeWithTag("top_bar_tometo").performClick()
        waitReply("Gemini API key")
        screen.onNodeWithTag("nav_home_button").performClick()
        screen.onNodeWithTag("top_bar_settings_button").performClick()
        screen.onNodeWithTag("section_System").performScrollTo().performClick()
        screen.onNodeWithTag("settings_diagnostics").performScrollTo().performClick()
        screen.onNodeWithTag("diagnostic_report").performScrollTo().assertTextContains("Internet: offline.",substring=true)
        screen.onNodeWithTag("section_Privacy").performScrollTo().performClick()
        screen.onNodeWithTag("delete_chat_history").performScrollTo().performClick()
        screen.onNodeWithTag("confirm_delete_chat").performClick()
        screen.onNodeWithTag("settings_close_button").performScrollTo().performClick()
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.waitUntil(10000){screen.onAllNodesWithTag("chat_reply").fetchSemanticsNodes().isEmpty()}
    }

    @Test fun privateChatDoesNotReplaceSavedConversation() {
        screen.onNodeWithTag("top_bar_tometo").performClick()
        screen.onNodeWithTag("tometo_chat").performTextReplacement("hi")
        awaitSend()
        waitReply("Gemini API key")
        fun changePrivacy() {
            screen.onNodeWithTag("nav_home_button").performClick()
            screen.onNodeWithTag("top_bar_settings_button").performClick()
            screen.onNodeWithTag("section_Privacy").performScrollTo().performClick()
            screen.onNodeWithTag("Private listening").performScrollTo().performClick()
            screen.onNodeWithTag("settings_close_button").performScrollTo().performClick()
            screen.onNodeWithTag("top_bar_tometo").performClick()
        }
        changePrivacy()
        screen.onNodeWithTag("chat_reply").assertDoesNotExist()
        screen.onNodeWithTag("tometo_chat").performTextReplacement("thanks")
        awaitSend()
        waitReply("Gemini API key")
        changePrivacy()
        waitReply("Gemini API key")
        screen.onNodeWithText("thanks").assertDoesNotExist()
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
            screen.onNodeWithTag("yt_search").assertDoesNotExist()
            screen.onNodeWithTag("yt_play").assertDoesNotExist()
        }
        screen.onNodeWithTag("external_toggle").performClick()
        screen.onNodeWithTag("open_spotify").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun livePanelControlsOnSmallScreen() {
        val state = androidx.compose.runtime.mutableStateOf<VoiceSessionState>(VoiceSessionState.Idle)
        var typed = false
        var minimized = false
        screen.runOnUiThread {
            screen.activity.setContent {
                VoiceDjSheet(state.value, emptyList(), keyboard = { typed = true },
                    hasKey = true, configureKey = {}, onStartVoiceSession = {},
                    onStopVoiceSession = { state.value = VoiceSessionState.Idle }, onDismiss = { minimized = true })
            }
        }
        screen.onNodeWithText("Tap to talk").assertIsDisplayed()
        screen.runOnIdle { state.value = VoiceSessionState.Active() }
        screen.onNodeWithContentDescription("Mute").assertIsDisplayed()
        screen.onNodeWithContentDescription("Minimize Live").performClick()
        screen.runOnIdle { check(minimized && state.value is VoiceSessionState.Active) }
        screen.onNodeWithTag("type_to_tometo").performScrollTo().performClick()
        screen.runOnIdle { check(typed && state.value is VoiceSessionState.Active) }
        screen.onNodeWithTag("voice_dj_stop_button").performScrollTo().assertIsDisplayed().performClick()
        screen.onNodeWithText("Tap to talk").assertIsDisplayed()
        screen.onNodeWithTag("type_to_tometo").performScrollTo().performClick()
        screen.runOnIdle { check(typed) }
    }
}
