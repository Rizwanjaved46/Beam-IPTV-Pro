# Beam-IPTV Pro

A modern, fast **Liquid Glass** IPTV player built natively for **Android phones, tablets, and Android TV**.

> **Design and created by Rizwan Javed**

---

## Features

- **Live TV, Movies & Series (Xtream Codes)**
  - MPEG-TS live streaming with Grid & Split View modes, favorites, and expandable inline EPG (with catch-up support where provided).
  - Movies and Series catalogs with **latest-first sorting**, upload date filters (`24h`, `7d`, `30d`, `This Year`), and Netflix/Prime prioritization.
  - First-time login screen with custom profile name, animated catalog sync, and personalized home greeting.
- **Smooth, Netflix-Style Player**
  - Borderless vertical brightness (left edge) and volume (right edge) swipe bars that auto-hide smoothly.
  - Double-tap left/right to rewind or fast-forward ±10s with expanding ripple feedback and cumulative counter.
  - Smart auto-recovery for Live TV and VOD across alternate stream paths, HTTP engines, container formats, and player User-Agents.
  - Subtitles, audio track switching, video quality selection, aspect ratio modes (`Fit` / `Fill` / `Zoom`), and native **Picture-in-Picture (PiP)**.
- **Liquid Glass UI & Android TV Ready**
  - Pre-blurred Aurora Glass wallpaper with theme-aware Dark, Midnight Glass, AMOLED, Light, and System modes plus accent swatches.
  - Fluid transitions across navigation rail, category sidebars, tabs, detail views, and fullscreen player.
  - Full **Android TV Leanback** support with TV banner and **D-pad remote** navigation (including channel up/down, seek, and play/pause shortcuts).
- **Security & Minimal Permissions**
  - Login credentials (`serverUrl`, `username`, `password`) are encrypted locally using the hardware-backed **Android Keystore (AES-256-GCM)**.
  - Saved preferences and the local catalog database (channels, favorites, watch history) are excluded from Android cloud backups and device transfers.
  - Requests only `INTERNET` and `ACCESS_NETWORK_STATE` — no storage, location, camera, microphone, or overlay permissions.
- **Built-In GitHub Releases Updates**
  - Automatically checks [Rizwanjaved46/Beam-IPTV-Pro Releases](https://github.com/Rizwanjaved46/Beam-IPTV-Pro/releases) on launch or manually via **Settings → Check for Updates**.
  - Supports both `.apk` and `.zip` release assets and opens verified HTTPS GitHub links safely in your browser/system downloader.

---

## Installation

1. Download the latest release from the [Releases page](https://github.com/Rizwanjaved46/Beam-IPTV-Pro/releases).
2. If downloading a `.zip` file, extract it first to get the `.apk`.
3. Install the `.apk` on your Android phone, tablet, or Android TV device.
4. Launch **Beam-IPTV Pro**, enter your profile name and Xtream Codes server credentials, and wait for the initial catalog sync to finish.

---

## Requirements

- **Android 7.0 (API 24)** or higher
- Valid Xtream Codes IPTV account (Beam IPTV does **not** provide, host, or include any channels, movies, or playlists)

---

## Tech Stack

- **Kotlin** & **Jetpack Compose** (Material Design 3)
- **Media3 ExoPlayer** for video/audio playback
- **OkHttp** (IPv4-first DNS, dedicated Live TV & pooled VOD clients)
- **Room** local database for fast offline catalog browsing & EPG caching
- **DataStore Preferences** + **Android Keystore (AES-256-GCM)**
- **Coil** for poster & channel logo loading

---

## Building from Source

```bash
git clone https://github.com/Rizwanjaved46/Beam-IPTV-Pro.git
cd Beam-IPTV-Pro
./gradlew assembleDebug
```

---

## Disclaimer

Beam IPTV is strictly a media player application. It does not supply, endorse, or stream any media content. Users must provide their own legally authorized IPTV subscription or server credentials.

---

## Credits

Design and created by **Rizwan Javed**
