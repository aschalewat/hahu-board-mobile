# HahuBoard Mobile

Android version of [HahuBoard 2](https://github.com/aschalewat/hahu-board), the desktop app for learning and
using the Amharic (Ethiopic, *fidel*) script. Kotlin, Jetpack Compose, Material 3.

| Screen | What it does |
| :-- | :-- |
| **Board** | The full chart (2 blocks × 17 consonant families × 7 vowel orders = 238 letters), colour-coded by vowel order. Tap a letter to hear it and add it to the text line; read the line back aloud. |
| **Read aloud** | Paste, type or open a UTF-8 text file; the letter being spoken is highlighted. Voices: the 203 recorded syllables (always available) and the phone's own Amharic voice when one is installed. Speed slider. |
| **Letter Fall** | The learning game: letters fall, you give the *sound* by tapping one of four choices or typing it. Missed letters pile up; a pile reaching the red line ends the game. Speeds (Relaxed / Normal / Fast), four letter sets, best scores remembered per mode. |
| **Settings** | Master volume, mute, sound effects on/off, "pronounce letters I clear". |

Scoring is the same as on the desktop: 10 points per right answer plus 2 per consecutive right answer (capped at +20);
a wrong answer resets the streak but costs no points; every 8 cleared letters the level rises.

## Sound

* The 203 syllable recordings of the original HahuBoard are bundled (`app/src/main/assets/audio/`).
* **Sound effects** are synthesised in code at start-up (`SoundEffects.kt`), so there are no extra audio files:
  tap, start, correct, wrong, landing, level-up, game-over, pause.
* One master volume and one mute switch (also the speaker icon at the top of every screen) apply to recordings,
  effects and the system voice. Effects can additionally be switched off on their own.

## Responsive layout

The layout adapts to the window, not to a device list, so it follows rotation, split-screen, foldables and tablets.

| Window | Navigation | Board | Letter Fall | Read aloud |
| :-- | :-- | :-- | :-- | :-- |
| Phone portrait (< 600 dp wide) | bottom bar | chart fills the screen, compact text line below | stats, field scaled to the free space, answer buttons below | text, then controls |
| Phone landscape / small tablet | side rail | chart left, selected letter and text line right | field left, stats and answers right | text left, controls right |
| Large tablet (≥ 700 dp chart area) | side rail | both chart blocks side by side | as above | as above |

The game field keeps its 10 : 12 shape and is scaled to whatever space is left, so it is always fully visible. Touch
targets are at least 48 dp, and the app supports font scaling and edge-to-edge display.

## Build

Requires JDK 17+ and the Android SDK (compileSdk 36). Create `local.properties` with `sdk.dir=/path/to/sdk`
(it is git-ignored) or set `ANDROID_HOME`, then:

```bash
./gradlew testDebugUnitTest   # 24 JVM unit tests: chart, transliteration, game rules, read-aloud planning
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug
./gradlew assembleRelease     # R8-minified, unsigned: signing is done outside the repo
```

Or open the folder in Android Studio. Release signing is intentionally not configured in the repository.

## What is verified

Run in the build environment for this commit: unit tests (24 pass), debug and release builds, Android Lint (no errors).
**Not verified:** running the app on a device or emulator (none was available), so layouts, sound output and the
system voice path have not been seen or heard yet; please try it on a phone and a tablet and report anything off.

## Project layout

```
app/src/main/java/com/hahuboard/
  domain/chart   Fidel, FidelChart (the data), Romanization (labels and typed answers)
  domain/game    GameEngine, GameConfig/Difficulty/LetterPool, ChoiceGenerator (pure Kotlin, no Android)
  domain/speech  AmharicText: text -> syllable cues with pauses
  audio          SyllablePlayer, SoundEffects (synthesised), ReadAloud
  speech         SystemSpeech (Android TextToSpeech, Amharic if present)
  data           SettingsRepository (DataStore): volume, mute, effects, best scores
  ui             Compose screens: board, reader, game, settings; theme
app/src/main/assets/audio/   203 syllable recordings (he.wav, lu.wav, ...)
app/src/main/res/font/       Abyssinica SIL
docs/                        architecture notes, font licence
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the Java app was mapped and why.

## Credits

* Letter chart, 203 recordings and the idea: the original HahuBoard.
* Abyssinica SIL © SIL Global, SIL Open Font License 1.1 (`docs/OFL-AbyssinicaSIL.txt`).
