package com.hahuboard

import android.content.Context
import com.hahuboard.audio.ReadAloud
import com.hahuboard.audio.Sfx
import com.hahuboard.audio.SoundEffects
import com.hahuboard.audio.SyllablePlayer
import com.hahuboard.data.AppSettings
import com.hahuboard.data.SettingsRepository
import com.hahuboard.speech.SystemSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Hand-wired dependencies, created once by [HahuApplication]. The app is small enough that a
 * DI framework would add more build surface than it removes (see docs/ARCHITECTURE.md).
 */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository = SettingsRepository(app)

    /** Latest settings, always available (defaults until DataStore has loaded). */
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(appScope, SharingStarted.Eagerly, AppSettings())

    private val syllables = SyllablePlayer(app) { settings.value.effectiveVolume }
    val effects = SoundEffects { settings.value.effectsVolume }
    val systemSpeech = SystemSpeech(app)
    val readAloud = ReadAloud(appScope, syllables, systemSpeech) { settings.value.effectiveVolume }

    private var tapJob: Job? = null

    /** Plays the recording of one letter, replacing any letter still sounding. */
    fun playLetter(soundKey: String) {
        tapJob?.cancel()
        tapJob = appScope.launch { syllables.play(soundKey) }
    }

    fun playEffect(sfx: Sfx) = effects.play(sfx)
}
