# Flappy Bird Clone (Android / Kotlin)

A retro arcade **Flappy Bird** clone built in Kotlin for Android using custom `SurfaceView` + `Canvas` rendering, a pure-Kotlin physics & collision engine, procedural `AudioTrack` sound synthesis, and local high-score persistence.

---

## Features

- **Smooth 60 FPS Game Loop**: Dedicated render thread on `SurfaceView` with clamped delta-time physics (`dt <= 0.05s`) so gameplay stays consistent across devices and frame drops.
- **Resolution-Independent World Space**: Fixed 1000-unit logical vertical coordinate system that scales cleanly to any phone, foldable, or tablet aspect ratio.
- **Classic Gameplay Phases**:
  - `READY`: Bobbing idle animation and tap-to-start prompt.
  - `PLAYING`: Responsive flap impulse, gravity, parallax clouds/skyline/bushes, scrolling turf, random pipe gaps, and live score counter.
  - `DYING`: Screen flash and nose-down tumble when hitting a pipe mid-air.
  - `GAME_OVER`: Scoreboard card with Medal (`Bronze >= 10`, `Silver >= 20`, `Gold >= 30`, `Platinum >= 40`), Best Score, `NEW` badge, and accidental-tap restart cooldown.
- **Procedural Retro Sound Effects**: In-memory 16-bit PCM waveforms (`flap`, `score`, `hit`, `die`) played via `AudioTrack` with a top-right mute toggle—no external audio asset files required.
- **Persistent High Score & Preferences**: Saved locally via `SharedPreferences`.
- **Unit-Tested Core Engine**: Pure-Kotlin simulation verified with JVM JUnit tests.

---

## Tech Stack & Requirements

- **Language**: Kotlin
- **Android Gradle Plugin**: `9.4.1` (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`)
- **Gradle Wrapper**: `9.6.0`
- **JDK**: Java 11+ (configured in Android Studio / `compileOptions`)

---

## How to Run a Demo

### Option 1: Run from Android Studio (Recommended)

1. Open **Android Studio** and choose **Open** -> select this project folder (`FlappyBird`).
2. Wait for **Gradle Sync** to finish.
3. Select a run target in the top device dropdown:
   - An **Android Emulator** (e.g., Pixel API 24–37 via **Device Manager**), or
   - A physical Android device with **USB Debugging** enabled.
4. Click the **Run (`▶`)** button (or press `Shift + F10` on Windows/Linux, `Ctrl + R` on macOS).
5. Once the app launches:
   - **Tap anywhere** on the screen (or press `Space` / `Enter` on a keyboard/emulator) to start and flap.
   - **Tap the speaker icon** in the top-right corner to mute/unmute sound effects.

### Option 2: Build and Install from the Command Line

Ensure an Android emulator is running or a device is connected (`adb devices`), then run:

**Windows (PowerShell / CMD):**
```powershell
.\gradlew.bat installDebug
adb shell am start -n com.example.flappybird/.MainActivity
```

**macOS / Linux:**
```bash
./gradlew installDebug
adb shell am start -n com.example.flappybird/.MainActivity
```

To build only the debug APK without installing:
```powershell
.\gradlew.bat assembleDebug
```
The output APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Running Unit Tests

Run the local JVM unit tests for the game engine:

```powershell
.\gradlew.bat testDebugUnitTest
```

---

## Project Structure & What Each Part Serves

```text
app/src/
├── main/
│   ├── AndroidManifest.xml
│   ├── java/com/example/flappybird/
│   │   ├── MainActivity.kt
│   │   ├── audio/
│   │   │   └── SoundEffects.kt
│   │   ├── data/
│   │   │   └── ScoreRepository.kt
│   │   ├── game/
│   │   │   ├── GameConfig.kt
│   │   │   ├── GameEngine.kt
│   │   │   └── GameModels.kt
│   │   └── ui/
│   │       ├── FlappyBirdView.kt
│   │       └── GameRenderer.kt
│   └── res/
│       └── layout/
│           └── activity_main.xml
└── test/
    └── java/com/example/flappybird/
        └── GameEngineTest.kt
```

### Detailed Module Breakdown

#### 1. Entry Point & Layout
- **`app/src/main/java/com/example/flappybird/MainActivity.kt`**
  - Hosts `FlappyBirdView` as the single screen of the app.
  - Enables edge-to-edge display and configures `WindowInsetsControllerCompat` to hide system navigation/status bars for an immersive fullscreen arcade experience.
  - Forwards Android lifecycle hooks (`onResume`, `onPause`, `onDestroy`) to `FlappyBirdView` so the game thread stops when backgrounded and audio resources are released on exit.
- **`app/src/main/res/layout/activity_main.xml`**
  - Root `FrameLayout` with `android:keepScreenOn="true"` containing the full-screen `FlappyBirdView`.

#### 2. Game Logic (`com.example.flappybird.game`) — Pure Kotlin, Zero Android Dependencies
- **`GameConfig.kt`**
  - Centralizes all physics constants (`GRAVITY`, `FLAP_VELOCITY`, `MAX_FALL_SPEED`), geometry (`WORLD_HEIGHT = 1000f`, `GROUND_HEIGHT`, `PIPE_WIDTH`, `PIPE_GAP`, `PIPE_SPACING`), parallax scroll speeds, state timers (`HIT_FLASH_DURATION`, `RESTART_COOLDOWN`), medal thresholds, and the `GameColors` arcade palette.
- **`GameModels.kt`**
  - `GamePhase`: State machine enum (`READY`, `PLAYING`, `DYING`, `GAME_OVER`).
  - `Medal`: Medal tier enum (`NONE`, `BRONZE`, `SILVER`, `GOLD`, `PLATINUM`) with `Medal.fromScore(score)`.
  - `BirdState`: Holds the bird's position `(x, y)`, vertical velocity, pitch rotation angle, and wing animation phase.
  - `PipePair`: Represents an upper/lower pipe obstacle pair (`x`, `gapCenterY`, `gapHeight`, `scored`) and computes `topPipeBottomY` / `bottomPipeTopY`.
  - `Cloud`: Parallax sky cloud position and scale.
  - `GameEventListener`: Callback interface (`onFlap`, `onScore`, `onHit`, `onDie`, `onNewBestScore`) decoupling simulation events from Android audio and storage.
- **`GameEngine.kt`**
  - Drives the complete simulation in `update(rawDtSeconds)`:
    - Clamps frame delta time (`MAX_FRAME_DT = 0.05f`) to prevent physics tunneling after pauses.
    - Integrates gravity, applies ceiling clamping, and pitches the bird nose-up on flap and nose-down while diving.
    - Spawns and recycles `PipePair` instances with randomized `gapCenterY` within safe vertical margins.
    - Awards a point the moment the bird's horizontal center passes a pipe's center, updating `bestScore` and `isNewBest` immediately.
    - Performs **circle-vs-AABB collision detection** (`circleIntersectsRect`) against each pipe's shaft and overhanging cap, plus ground impact detection.
    - Enforces a `RESTART_COOLDOWN` in `GAME_OVER` so rapid tapping right as the bird crashes does not accidentally skip the scoreboard.

#### 3. Rendering & View Threading (`com.example.flappybird.ui`)
- **`GameRenderer.kt`**
  - Stateless `Canvas` renderer that scales uniformly by `canvas.height / engine.worldHeight` so everything draws in logical world coordinates.
  - Draws layered visuals back-to-front: sky gradient, drifting clouds, parallax city skyline and bushes, 3D-highlighted pipes with caps, scrolling striped turf and ground dirt, rotated bird with animated wing/beak/eye, white impact flash, top-right mute button (updating `muteButtonBounds` for accurate hit-testing), and phase-specific HUD overlays (`READY` prompt, live score, and `GAME_OVER` scoreboard card with medal and `NEW` badge).
- **`FlappyBirdView.kt`**
  - Custom `SurfaceView` implementing `SurfaceHolder.Callback`.
  - Runs a dedicated `GameLoopThread` synchronized with `SurfaceHolder.lockCanvas()` / `unlockCanvasAndPost()` targeting ~60 FPS.
  - Queues touch and keyboard (`Space`, `Enter`, `D-Pad Center`) events on a thread-safe `ConcurrentLinkedQueue` drained on the game thread under `engineLock`, avoiding race conditions between the UI thread and simulation thread.
  - Checks touch coordinates against `renderer.muteButtonBounds` so tapping the mute button toggles audio without triggering a flap.

#### 4. Audio & Persistence
- **`audio/SoundEffects.kt`**
  - Synthesizes four retro 16-bit mono PCM waveforms (`22050 Hz`) in memory at startup:
    - *Flap*: Rising sine chirp.
    - *Score*: Two-tone square-wave coin chime (`B5 -> E6`).
    - *Hit*: Low-frequency thud mixed with short noise burst.
    - *Die*: Descending pitch whistle.
  - Plays each effect on a single-thread `ExecutorService` using `AudioTrack` (`MODE_STATIC`) so audio playback never stalls the render loop.
- **`data/ScoreRepository.kt`**
  - Thin `SharedPreferences` (`flappy_bird_prefs`) wrapper that reads and persists `best_score` and `is_muted`.

#### 5. Automated Tests
- **`app/src/test/java/com/example/flappybird/GameEngineTest.kt`**
  - Verifies `READY` bobbing behavior, first-tap transition to `PLAYING`, gravity integration, single-count pipe scoring & high-score callbacks, ground and mid-air pipe collision transitions (`DYING` -> `GAME_OVER`), restart cooldown enforcement, and `Medal.fromScore` thresholds.
