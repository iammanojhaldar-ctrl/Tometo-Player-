package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.TometoPalettes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tometoDataStore: DataStore<Preferences> by preferencesDataStore(name = "tometo_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val PALETTE_ID = stringPreferencesKey("selected_palette_id")
        val EQ_PRESET = stringPreferencesKey("selected_eq_preset")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val SEEDED_INITIAL_FAVORITE = booleanPreferencesKey("seeded_initial_favorite")
        val PLAYER_VOLUME = floatPreferencesKey("player_volume")
    }

    val selectedPaletteId: Flow<String> = context.tometoDataStore.data.map { prefs ->
        prefs[Keys.PALETTE_ID] ?: TometoPalettes.SYSTEM_AUTO_PALETTE_ID
    }

    val selectedEqPreset: Flow<EqPreset> = context.tometoDataStore.data.map { prefs ->
        val raw = prefs[Keys.EQ_PRESET]
        EqPreset.entries.firstOrNull { it.name == raw } ?: EqPreset.FLAT
    }

    val playbackSpeed: Flow<Float> = context.tometoDataStore.data.map { prefs ->
        prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
    }

    val playerVolume: Flow<Float> = context.tometoDataStore.data.map { prefs ->
        prefs[Keys.PLAYER_VOLUME] ?: 0.68f
    }

    suspend fun hasSeededInitialFavorite(): Boolean {
        return context.tometoDataStore.data.first()[Keys.SEEDED_INITIAL_FAVORITE] ?: false
    }

    suspend fun markInitialFavoriteSeeded() {
        context.tometoDataStore.edit { prefs ->
            prefs[Keys.SEEDED_INITIAL_FAVORITE] = true
        }
    }

    suspend fun setPaletteId(id: String) {
        context.tometoDataStore.edit { prefs ->
            prefs[Keys.PALETTE_ID] = id
        }
    }

    suspend fun setEqPreset(preset: EqPreset) {
        context.tometoDataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = preset.name
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.tometoDataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.75f, 1.5f)
        }
    }

    suspend fun setPlayerVolume(volume: Float) {
        context.tometoDataStore.edit { prefs ->
            prefs[Keys.PLAYER_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }
}
