# Drum Homework — metronome for drum practice

Android app for practicing drum homework: enter the exercise from the notebook, save it, play it with a metronome.

## Build (Arch Linux / CachyOS)

```bash
./build.sh            # installs JDK 17, Gradle and Android SDK if needed, builds dist/drum-homework.apk
./build.sh --install  # same + adb install to a USB-connected phone (USB debugging on)
```

The first run downloads around 1 GB (SDK + Gradle dependencies). The SDK goes to `~/Android/Sdk` (or `$ANDROID_HOME`).
The APK is debug-signed. Install it on the phone and allow "install unknown apps".

## Notation

One line = one row of the notebook grid. Spaces separate beats (cells). Any row length works; 4 is typical.

| Cell | Meaning | Sound |
|---|---|---|
| `R` `L` `F` | one stroke (F = flam) | tuk |
| `RR` `RL` `LR` `FF` | two even strokes in the beat | tuk-tuk |
| `LLL` `RLR` | three strokes | tuk-tuk-tuk |
| `.` (or `-`) | rest | — |

Example:
```
R . . .
. L . .
R . L .
R L R L
```

All strokes use the same "thock" sound. Only the number of strokes per beat matters.
An optional quiet click marks the beats (accent on the first beat of each row) and optionally the "&".

## Player

- ▶ / ■ start and stop. ⏮ jumps to the start. ▲/▼ row move to the previous or next row (works while playing, applied on the next beat).
- Tap any cell to start from it, or to jump to it while playing.
- Tempo: −5/−1/+1/+5 and slider. The tempo is saved with the exercise when you leave the player.
- Loop, Count-in (one row of clicks), Click: off / beats / beats + &.
- The screen stays on while playing.

Programs are stored in the app's `programs.json`. On first launch, 4 samples from the notebook photos are added.
