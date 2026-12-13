# 15-Band Equalizer — Android TV

Native Android TV front-end for the 15-band EQ originally built as a JUCE plugin in
`../15bandeq`. It plays local audio files through ExoPlayer and filters them with a real
15-band peaking-biquad EQ (same frequencies, Q and gain range as the plugin).

The JUCE plugin is untouched; this is a separate Gradle project.

## Open in Android Studio

1. Android Studio (Ladybug or newer) → **Open** → select this `androidtv` folder.
2. Let Gradle sync (Gradle 8.9 wrapper is included; JDK 17 required).
3. Run configuration `app` on an Android TV emulator or device (API 21+).

If the wrapper JAR is missing after cloning, run **File → Sync Project with Gradle Files**
and Android Studio will regenerate it, or run `gradle wrapper --gradle-version 8.9`.

## What it does

- **Real audio EQ.** A custom Media3 `AudioProcessor` (`EqAudioProcessor`) runs 15 RBJ
  peaking biquads per channel on the playback PCM. It is injected into ExoPlayer through a
  custom `DefaultRenderersFactory` (`buildAudioSink` → `DefaultAudioSink` with the processor).
- **Float output stays off** on purpose: Media3 skips the `AudioProcessor` chain when float
  output is enabled, so 16-bit PCM is used and the processor does the filtering.
- **Local files only.** `Open file` uses the system document picker (`audio/*`) and keeps a
  persistable read permission, so no storage permission is required. URL playback is out of
  scope.
- **System-wide EQ is not possible** on Android without root (no global audio effect hook for
  arbitrary apps), so only audio played by this app is affected.
- **Persistence.** Gains, per-band bypass, global bypass and the selected preset are saved
  with DataStore and restored on launch.

Bands: 25, 40, 63, 100, 160, 250, 400, 630, 1k, 1.6k, 2.5k, 4k, 6.3k, 10k, 16k Hz.
Gain range ±12 dB in 0.5 dB steps, Q = 1.0, matching `15bandeq/processor.cpp`.

## Remote / gamepad controls

| Area | Keys |
| --- | --- |
| Left rail | ↑↓ move between buttons, OK activates, → jumps to the band strip, ↓ from last preset jumps to the seek bar |
| Band strip | ←→ select band (← on the first band returns to the rail), ↑↓ ±0.5 dB (accelerates after ~8 repeats), OK toggles band bypass, hold OK (~0.65 s) resets the band to 0 dB |
| Seek bar | ←→ ±5 s, OK play/pause, ↑ back to the bands |

Mouse/pointer also works on the faders and seek bar.

## Layout

```
app/src/main/java/com/audiotools/fifteenbandeq/
  MainActivity.kt            immersive full-screen host
  EqViewModel.kt             ExoPlayer + UI state + persistence wiring
  audio/Biquad.kt            RBJ peaking math + combined response for the graph
  audio/EqSettings.kt        immutable snapshot handed to the engine
  audio/EqAudioProcessor.kt  Media3 AudioProcessor (16-bit + float PCM, per-channel state)
  player/EqRenderersFactory.kt  ExoPlayer audio sink wiring
  data/EqPresets.kt          Flat / Bass boost / Vocal / Treble / Loudness
  data/EqRepository.kt       DataStore JSON persistence
  ui/…                       Compose TV UI (rail, graph, band strip, seek row, theme)
```

## Notes

- `EqAudioProcessor` publishes coefficients through an `AtomicReference`; the audio thread
  never allocates or blocks on UI work.
- The response graph is computed from the same `Biquad` math as the engine, so it matches
  what you hear (48 kHz reference sample rate).
- Both `LEANBACK_LAUNCHER` and `LAUNCHER` categories are declared, so the app appears on TV
  and on phones for quick testing.
- For Play Store distribution you would replace the vector banner/icon with 320×180 and
  512×512 PNG assets and add a signed release build.
