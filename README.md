# Drum Homework — metronome for drum practice

Android app for practicing drum homework: enter the exercise from the notebook, save it, play it with a metronome.

## Build

Arch / CachyOS, Ubuntu, Debian, Fedora, openSUSE (all x86_64) and macOS.

```bash
./build.sh            # gets a JDK (17-21), Gradle and Android SDK if needed, builds dist/drum-homework.apk
./build.sh --install  # same + adb install to a USB-connected phone (USB debugging on)
```

The first run downloads around 1 GB (SDK + Gradle dependencies). The SDK goes to `~/Android/Sdk` on Linux, `~/Library/Android/sdk` on macOS (or `$ANDROID_HOME`).
If the system has no suitable JDK package, a portable one is downloaded to `.tools/`.
The APK is debug-signed. Install it on the phone and allow "install unknown apps".

### Windows

```bat
build.cmd
build.cmd --install
```

No admin rights needed. The JDK and Gradle go to `.tools\`, the Android SDK to `%LOCALAPPDATA%\Android\Sdk` (or `%ANDROID_HOME%`).
Keep the project in a path with English letters only. Some phones need the maker's USB driver for `--install`, and installing a driver does need admin rights; you can copy the APK to the phone instead.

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

All strokes use the same "thock" sound. Strokes split the beat evenly, and the first stroke of each beat is louder.
Each cell shows what to say aloud: та, та-ка, та-ки-та, та-ка-ди-ми.

A quiet high click marks the beats (slightly louder on the first beat of each row) and optionally the "&".

**Groups** (off by default): plays the strokes of a cell close together in the middle of its beat. It helps to hear the count, but the rhythm is then not exact.

## Player

- ▶ / ■ start and stop. ⏮ jumps to the start. ▲/▼ row move to the previous or next row (works while playing, applied on the next beat).
- Tap any cell to start from it, or to jump to it while playing.
- Tempo: −5/−1/+1/+5 and slider. The tempo is saved with the exercise when you leave the player.
- Loop, Count-in (two clicks), Groups, Click: off / beats / beats + &.
- The screen stays on while playing.

Programs are stored in the app's `programs.json`. On first launch, 5 sample exercises are added.

To delete exercises, long-press one, tap others to add them, then press Delete. ✕ Cancel or Back clears the selection.

## Import and export

Long-press an exercise, pick more (or press All), then Export: share the TOML file or save it. To import, use ⋮ → Import; a preview shows what is new before anything is saved. Exercises with the same strokes are not duplicated.

```toml
version = 1

[[program]]
name = "Ta Ta Ta-Ka"   # optional
bpm = 75               # optional, 60 by default
pattern = """
R R RR RR
L L LL LL
"""
```
