# X · O Classic (Tic-Tac-Toe for Android)

A classic **Tic-Tac-Toe (X · O)** Android app built with **Kotlin** and **Jetpack Compose**, featuring both **Single-player vs. AI** and **2-Player Online** (powered by Firebase Realtime Database).

## Features
- **Single-player vs. AI** with three difficulty levels:
  - **Easy** — casual, beginner-friendly moves
  - **Medium** — always takes wins/blocks with mixed strategy
  - **Hard** — unbeatable alpha-beta Minimax AI (verified with exhaustive unit tests)
- **2-Player Online** (Quick Match + Private Rooms):
  - **Find Random Player** — instant random matchmaking with atomic queue pairing and one-tap **New Opponent**
  - **Private rooms** — create a 5-character room code and **Copy** or **Share** it with a friend
  - Real-time move syncing using atomic Firebase Realtime Database transactions
  - Presence / disconnect detection (`onDisconnect`)
  - Fair **Rematch** handshake that alternates who goes first each round
- **Play as X or O** (`X` always goes first in AI mode)
- **Animated board & marks** — sequential diagonal stroke drawing for `X`, sweeping arc for `O`, golden winning strike-through line, and subtle winning cell pulse
- **Scoreboard** — tracks wins, draws, and losses with animated number roll transitions (AI scores persisted in `SharedPreferences`)
- **Synthesized sound effects & haptics** — lightweight `AudioTrack` PCM chimes with a mute toggle (no external audio assets required)

## Enable 2-Player Online Mode (Firebase Setup)
The app compiles and runs **vs. AI** out of the box. To activate real-time **Online** rooms:

1. Create a free project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name `com.example.tictactoexo`.
3. Download **`google-services.json`** and place it at `app/google-services.json` (Gradle enables the Google Services plugin automatically when that file exists).
4. In Firebase Console:
   - Go to **Authentication → Sign-in method** and enable **Anonymous**.
   - Go to **Realtime Database → Create Database** and paste the rules from [`database.rules.json`](database.rules.json) into the **Rules** tab, then publish.
5. Rebuild the APK and install it on both phones.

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
