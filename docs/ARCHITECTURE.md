# Architecture and port notes

## Mapping from the Java desktop app

| Java (`hahuboard.*`) | Kotlin (`com.hahuboard.*`) | Notes |
| :-- | :-- | :-- |
| `chart.Fidel`, `FidelChart`, `Romanization` | `domain.chart` | Same data and rules; ported 1:1 and covered by tests. |
| `game.GameEngine`, `GameConfig`, `Difficulty`, `LetterPool`, `ChoiceGenerator`, `AnswerResult`, `GameListener` | `domain.game` | Same rules and constants (speeds, pile limits, 10 + 2×combo scoring, level every 8). Time is still supplied by the caller through `tick`. |
| `speech.AmharicText`, `Pacing`, `SampleText`, `audio.Cue` | `domain.speech` | Same planning of syllables and pauses. |
| `audio.SoundBank` / `AudioPlayer` (javax.sound) | `audio.SyllablePlayer` (MediaPlayer from assets) | Recordings are stored uncompressed (`noCompress += "wav"`) so they can be opened as asset file descriptors. |
| `speech.SystemSpeechEngine` (PowerShell/SAPI, espeak-ng) | `speech.SystemSpeech` (Android `TextToSpeech`) | Offered only when the engine reports Amharic as available. Not tested against a real Amharic voice. |
| `speech.SyllableSpeechEngine`, `ui.ReadAloudService` | `audio.ReadAloud` | One coroutine walks the cues; used by both Board and Read aloud. |
| Swing `ui.*`, FlatLaf dark theme | Compose `ui.*`, Material 3 dark scheme | Same palette (Ethiopian flag colours on dark surfaces) and the same vowel-order colours. |
| `java.util.prefs` best scores | DataStore | Per speed and letter set. |

## New in the mobile version

* Responsive layouts (see README) driven by `BoxWithConstraints` thresholds.
* Sound effects (`audio.SoundEffects`) and a master volume / mute (`data.SettingsRepository`).
* Multiple choice is the default answer mode (typing stays available): there is no physical keyboard.
* The game pauses automatically when the app goes to the background.

## Decisions

* **Single module, layered packages.** `domain` has no Android imports (checked by review, testable on the JVM);
  `data`, `audio`, `speech` and `ui` depend on it, never the reverse. A multi-module split would not pay off at this size.
* **Manual dependency wiring** (`AppContainer`, created by `HahuApplication`) instead of Hilt: five singletons,
  three ViewModels. Hilt can be added later without touching `domain`.
* **Dark theme only**, like the desktop app.
* **Synthesised sound effects** instead of recorded files: nothing to license, a few KB of code, and the volume
  control applies uniformly.
* **No speech recognition**, for the same reasons as the desktop app (no offline Amharic recogniser; cloud ones
  would send the learner's voice to a third party).
* **Dependency versions** are the newest set that builds with AGP 8.13 / compileSdk 36. Newer AndroidX releases
  require AGP 9.1+ and compileSdk 37; upgrading is a separate, mechanical step.
