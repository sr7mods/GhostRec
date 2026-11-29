<div align="center">

# 👻 GhostRec

**Silent background recording. Live wireless audio. Total stealth.**

A native Android app that records video in the background, streams live microphone audio straight to your Bluetooth/wireless headset, and disappears into a disguised launcher icon whenever you need it to.

[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#)
[![Language](https://img.shields.io/badge/kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](#)
[![Min SDK](https://img.shields.io/badge/minSdk-26-orange?style=for-the-badge)](#)
[![License](https://img.shields.io/badge/license-MIT-black?style=for-the-badge)](#-license)

[Features](#-features) • [Screens](#-app-structure) • [Tech Stack](#%EF%B8%8F-tech-stack) • [Setup](#-getting-started) • [Architecture](#-project-architecture) • [Credits](#-developer)

</div>

---

## 🧭 What is GhostRec?

**GhostRec** is a privacy-first Android utility built around two core capabilities:

- 🎥 **Silent background video recording** — keeps capturing even when the screen is off or the app is minimized.
- 🎙️ **Live audio transmission** — routes your phone's microphone in near real-time to any connected Bluetooth / wireless headset, with an optional save-to-file session recorder.

Everything is wrapped in a **Material 3 "liquid glass" UI**, controllable straight from the **Quick Settings shade**, and backed by a **stealth mode** that lets the app hide behind an everyday icon like Notes, Calendar, Calculator, or Files.

> ⚠️ **Responsible use notice:** GhostRec is built for personal privacy, security, and self-recording use cases (e.g. personal safety logs, dash-cam style capture, accessibility/communication aid). Recording other people without consent may be illegal in your jurisdiction — you are responsible for complying with local laws.

---

## ✨ Features

### 🎥 Cam — Background Video Recording
- Start/stop recording from a glowing, pulse-animated glass record button
- Front / back camera toggle
- Configurable resolution, FPS, and bitrate
- Optional on-video timestamp watermark
- Segmented/chunked recording with configurable max duration per file
- Foreground service keeps recording alive with the screen off or app backgrounded
- Built-in recordings gallery — thumbnails, duration, size, date, play / share / delete

### 🎙️ Rec — Live Wireless Audio Link
- Real-time animated audio visualizer reacting to live mic input
- One-tap start/stop for live transmission
- Bluetooth/A2DP device picker — pulls currently available and connected audio devices
- Smart audio routing via `AudioManager` for near-real-time playback on your headset
- In-UI latency notice (Bluetooth A2DP ≈150–250ms — low-latency codecs recommended)
- Optional session recording to a local file, with full session history (device used, duration, date)

### ⚙️ Settings — Control Center
- Theme control: Dark / Light / Dynamic color (Material You)
- Default video quality & audio session behavior
- Storage management & cache clearing
- **Stealth Mode**
  - Disguise the launcher icon & app name as **Notes**, **Calendar**, **Calculator**, or **Files**
  - Implemented via Android `<activity-alias>` — swapped at runtime, one active at a time
  - Instant **Panic Hide** toggle
- **App Lock** — PIN / Biometric (`BiometricPrompt`) gate in front of the real GhostRec UI, even from a disguised icon
- **About / Credits** card with developer info and project links

### 🧩 Quick Settings Tiles
Control GhostRec without even opening it — straight from the notification shade:

| Tile | Action |
|---|---|
| 📷 Front Cam | Instantly starts/stops background recording on the front camera |
| 📷 Rear Cam | Instantly starts/stops background recording on the rear camera |
| 🎧 Audio Link | Instantly starts/stops the live wireless audio session |

A dedicated **Session Coordinator** manages conflicts under the hood — it prevents both cameras from fighting over hardware at once, lets camera + mic sessions run concurrently where safe, and recovers gracefully instead of crashing if a device is busy.

---

## 🖼️ App Structure

```
┌───────────────────────────────┐
│          Live Preview         │
│        (Cam / Rec screen)     │
│                                │
│     ╭──────────────────────╮  │
│     │  🏠  Cam   Rec  ⚙️   │  │   ← floating frosted-glass
│     ╰──────────────────────╯  │     pill navigation bar
└───────────────────────────────┘
```

Three destinations, one floating frosted-glass pill nav bar, smooth spring animations between tabs — no flat full-width bottom bars here.

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | **Kotlin** (100%) |
| UI Toolkit | **Jetpack Compose** + **Material 3** |
| Architecture | **MVVM** with unidirectional state (`StateFlow`) |
| DI | **Dagger Hilt** |
| Camera | **CameraX** (Core, Camera2, Lifecycle, Video, View) |
| Audio | `AudioRecord` / `AudioTrack` + `AudioManager` routing |
| Persistence | **Jetpack DataStore** (Preferences) |
| Background work | **Foreground Services** + **WorkManager** |
| Navigation | **Navigation-Compose** |
| Security | **BiometricPrompt**, `activity-alias` stealth switching |
| Build | Gradle (Kotlin DSL), AGP 9.1.1, Kotlin 2.4.21, Compose BOM 2024.09 |

---

## 📂 Project Architecture

```
com.ghostcam.rec
├── audio/            → LiveAudioService, BluetoothAudioRouter
├── camera/           → BackgroundCameraService
├── coordinator/       → SessionCoordinator (cross-feature conflict handling)
├── data/              → DataStore, media repository, recording maintenance worker
├── di/                → Hilt modules
├── navigation/        → Nav graph / routes
├── settings/          → AppLockManager, StealthAliasManager
├── tiles/             → FrontCamTileService, BackCamTileService, MicTileService
└── ui/
    ├── cam/           → Cam tab + recordings gallery
    ├── rec/           → Rec tab (live audio)
    ├── settings/      → Settings tab
    ├── components/    → Liquid-glass UI kit, permission & app-lock gates
    └── theme/         → Material 3 theme, color, typography
```

---

## 🚀 Getting Started

### Prerequisites
- [Android Studio](https://developer.android.com/studio) (latest stable)
- JDK 11+
- An Android device/emulator running **API 26 (Android 8.0)** or higher

### Build & Run

```bash
# Clone the repo
git clone https://www.github.com/sr7mods/GhostRec.git
cd GhostRec
```

1. Open the project in **Android Studio**.
2. Let Gradle sync and resolve dependencies.
3. Connect a physical device (recommended, for Camera/Bluetooth testing) or start an emulator.
4. Hit **Run ▶**.

On first launch, GhostRec will request Camera, Microphone, Bluetooth, and Notification permissions as each feature is used — all with clear in-app rationale before the system prompt.

> **Note:** Quick Settings tiles are opt-in by the user — after install, open your notification shade's **Edit Tiles** and drag in **Front Cam**, **Rear Cam**, and **Audio Link**, just like you would for Flashlight or Wi-Fi.

---

## 🗺️ Roadmap

- [ ] Scheduled & geofence-triggered auto-recording
- [ ] AES-256 encrypted local storage for recordings
- [ ] Motion/sound-triggered auto-record
- [ ] Noise suppression for live audio sessions
- [ ] Dual front+back simultaneous recording (device-dependent)
- [ ] Export with embedded GPS/metadata log

Have an idea? Open an issue — contributions and suggestions are welcome.

---

## 🤝 Contributing

Pull requests are welcome! For major changes, please open an issue first to discuss what you'd like to change.

```bash
# Fork, then:
git checkout -b feature/your-feature
git commit -m "Add your feature"
git push origin feature/your-feature
```

---

## 📜 License

This project is licensed under the **MIT License** — feel free to use, modify, and distribute with attribution.

---

## 👨‍💻 Developer

<div align="center">

### 𝐒𝐑𝟕 𝐌𝐨𝐝𝐬

[![Portfolio](https://img.shields.io/badge/Portfolio-sr7mods.github.io-black?style=for-the-badge&logo=githubpages&logoColor=white)](https://sr7mods.github.io/about-dev/)
[![Repo](https://img.shields.io/badge/GhostRec-Repository-181717?style=for-the-badge&logo=github&logoColor=white)](https://www.github.com/sr7mods/GhostRec)

*Built with Kotlin, Jetpack Compose, and a little bit of stealth.*

</div>

</div>
