package com.example.sources

import androidx.core.net.toUri

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Android hand-off only. Never fetch another app's media, cookies or account credentials. */
object ExternalPlayers {
    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun open(context: Context, input: String, service: MusicLinks.Service): Boolean {
        val uri = (MusicLinks.destination(input, service) ?: return false).toUri()
        val app = when (service) {
            MusicLinks.Service.SPOTIFY -> "com.spotify.music"
            MusicLinks.Service.YOUTUBE -> "com.google.android.apps.youtube.music"
        }
        return start(context, Intent(Intent.ACTION_VIEW, uri).setPackage(app)) ||
            start(context, Intent(Intent.ACTION_VIEW, uri))
    }

    fun newPipeIntent(input: String): Intent? {
        val text = MusicLinks.newPipeText(input) ?: return null
        return Intent(Intent.ACTION_SEND).apply {
            setPackage("org.schabi.newpipe")
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
    }

    fun openNewPipe(context: Context, input: String): Boolean =
        newPipeIntent(input)?.let { start(context, it) } ?: false

    fun showProject(context: Context) = start(
        context, Intent(Intent.ACTION_VIEW, ("https://github.com/TeamNewPipe/NewPipe").toUri())
    )
}
