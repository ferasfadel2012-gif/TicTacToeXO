# X · O Classic (Tic-Tac-Toe for Android)

A classic single-player **Tic-Tac-Toe (X · O)** Android app built with **Kotlin** and **Jetpack Compose**.

## Features
- **Single-player vs. AI** with three difficulty levels:
  - **Easy** — casual, beginner-friendly moves
  - **Medium** — always takes wins/blocks with mixed strategy
  - **Hard** — unbeatable alpha-beta Minimax AI (verified with exhaustive unit tests)
- **Play as X or O** (`X` always goes first)
- **Animated board & marks** — sequential diagonal stroke drawing for `X`, sweeping arc for `O`, golden winning strike-through line, and subtle winning cell pulse
- **Persistent scoreboard** — tracks wins, draws, and losses with animated number roll transitions and a reset button (saved in `SharedPreferences`)
- **Synthesized sound effects & haptics** — lightweight `AudioTrack` PCM chimes with a mute toggle (no external audio assets required)

## Install on Your Android Phone
1. Tap to download [`releases/app-debug.apk`](https://github.com/ferasfadel2012-gif/TicTacToeXO/raw/main/releases/app-debug.apk) directly on your Android phone.
2. Open the downloaded file in your phone's **Files / Downloads** app.
3. If prompted, allow **Install unknown apps** for your browser or file manager.
4. Launch **Tic Tac Toe** from your app drawer.

## Build from Source
Open the project in Android Studio (JDK 17, Android SDK 35) or build from the command line:

```bash
gradle testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
