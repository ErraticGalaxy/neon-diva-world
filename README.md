# Super Miku Girls (Android Phone & Tablet)

A 16-bit retro pixel-art Super Mario Bros.-style platformer built natively for Android phones and tablets, starring Hatsune Miku, Kasane Teto, and the female Vocaloid/UTAU/SynthV lineup — complete with a real-time chiptune synthesizer, Splash Screen, living Start Screen, Character Select, Settings, and GitHub Releases Auto-Updater.

## Features
- **8 Playable Female Characters** (each with distinct 16-bit pixel art sprites, stats, signature projectiles, and unique platforming perks):
  - **Hatsune Miku** — Balanced classic Mario physics + bouncing Leek throws
  - **Kasane Teto** — Twin-Drill Mid-Air Double Jump + Baguette shots
  - **Kagamine Rin** — Extra-high jump & springy enemy stomp bounce + Orange Notes
  - **Megurine Luka** — Hold Jump to Air-Glide gracefully + Soundwaves
  - **MEIKO** — Starts stages in Super form + Stomp Shockwave + Crimson Beats
  - **GUMI** — Zippy dash speed + Rapid-Fire Carrot Lasers
  - **IA** — Low-gravity Starlight Hover + Star Beams
  - **Akita Neru** — Fastest top sprint speed + snappy traction + Spark Bolts
- **4 Handcrafted Super Mario Bros.-style Worlds**:
  - **World 1-1: Melody Meadow** (Classic Overworld with pipes, ?-blocks, hidden 1-UP, stairs, flagpole)
  - **World 1-2: Neon Underground** (Synth cavern, Beat-Shell kick alleys, moving platforms)
  - **World 1-3: Sky Synthway** (Cloud bridges, vertical lifts, athletic coin-guided jumps)
  - **World 1-4: Diva Castle** (Lava fortress & the Glitch-Diva Mech Boss + Golden Axe switch)
- **Full Screen Suite**:
  - Animated 16-bit **Splash Screen** with equalizer bars, boot chime, and silent update check
  - Living **Start Screen** with live attract-mode background gameplay & update alert banner
  - Interactive **Character Select** in the menu with crisp pixel sprites & stat bars
  - **World Select** with completion stars & best scores
  - **Settings** (Music/SFX/Mute, Classic D-Pad vs Touch Joystick, Raised Stage Clear View, Button Size & Opacity for phones/tablets, Haptics, CRT Scanlines, FPS counter, Classic/Casual difficulty, one-tap GitHub Auto-Update check)
- **GitHub Releases Auto-Updater**:
  - Queries `https://api.github.com/repos/{owner}/{repo}/releases/latest`
  - Compares semver tags against `versionName`, displays release notes, streams APK download with progress bar, and launches Android's PackageInstaller via `FileProvider`.
  - Includes `.github/workflows/release-apk.yml` to automatically build & publish APKs whenever you push a `v*.*.*` git tag.

## Build & Install
```bash
./gradlew testDebugUnitTest assembleDebug
```
The built APK is output to `app/build/outputs/apk/debug/app-debug.apk`.
