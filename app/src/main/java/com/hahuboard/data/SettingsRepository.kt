package com.hahuboard.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hahuboard.domain.game.Difficulty
import com.hahuboard.domain.game.LetterPool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hahuboard_settings")

/** Sound and game preferences the user can change. */
data class AppSettings(
    /** Master volume, 0..1, applied to syllable recordings and sound effects. */
    val volume: Float = 0.8f,
    val muted: Boolean = false,
    val effectsEnabled: Boolean = true,
    val pronounceCleared: Boolean = true,
) {
    /** Volume actually used for playback: 0 while muted. */
    val effectiveVolume: Float get() = if (muted) 0f else volume.coerceIn(0f, 1f)

    /** Volume for sound effects: 0 while muted or when effects are switched off. */
    val effectsVolume: Float get() = if (effectsEnabled) effectiveVolume else 0f
}

/** Preferences backed by DataStore: sound settings and per-mode best scores. */
class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            volume = p[VOLUME] ?: 0.8f,
            muted = p[MUTED] ?: false,
            effectsEnabled = p[EFFECTS] ?: true,
            pronounceCleared = p[PRONOUNCE] ?: true,
        )
    }

    suspend fun setVolume(value: Float) = context.dataStore.edit { it[VOLUME] = value.coerceIn(0f, 1f) }
    suspend fun setMuted(value: Boolean) = context.dataStore.edit { it[MUTED] = value }
    suspend fun setEffectsEnabled(value: Boolean) = context.dataStore.edit { it[EFFECTS] = value }
    suspend fun setPronounceCleared(value: Boolean) = context.dataStore.edit { it[PRONOUNCE] = value }

    /** Best score for one speed and letter set. */
    fun bestScore(difficulty: Difficulty, pool: LetterPool): Flow<Int> =
        context.dataStore.data.map { it[bestKey(difficulty, pool)] ?: 0 }

    suspend fun recordScore(difficulty: Difficulty, pool: LetterPool, score: Int) {
        context.dataStore.edit { p ->
            val key = bestKey(difficulty, pool)
            if (score > (p[key] ?: 0)) p[key] = score
        }
    }

    private fun bestKey(difficulty: Difficulty, pool: LetterPool) =
        intPreferencesKey("best_${difficulty.name}_${pool.name}")

    private companion object {
        val VOLUME = floatPreferencesKey("volume")
        val MUTED = booleanPreferencesKey("muted")
        val EFFECTS = booleanPreferencesKey("effects")
        val PRONOUNCE = booleanPreferencesKey("pronounce")
    }
}
