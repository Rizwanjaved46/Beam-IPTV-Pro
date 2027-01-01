<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="app/src/main/res/drawable-nodpi/cine_wordmark_dark.png">
    <img alt="Cine IPTV" src="app/src/main/res/drawable-nodpi/cine_wordmark_light.png" width="420">
  </picture>
</p>

<h1 align="center">Cine IPTV</h1>

<p align="center">
  A premium <strong>Liquid Glass</strong> Xtream Codes player for
  <strong>Android phones, tablets, and Android TV</strong> — landscape-first,
  fast, and built natively in Kotlin + Jetpack Compose.
</p>

<p align="center"><em>Design and created by Rizwan Javed</em></p>

> Formerly Beam-IPTV Pro. The app was renamed to **Cine IPTV** with a new
> electric-blue ribbon play logo; the repository, applicationId, signing key
> and update source are unchanged, so existing installs update in place.

## What's new in v1.1.0

- **Renamed to Cine IPTV** with the electric-blue ribbon play logo, smaller
  centred launcher icon, blank landscape launch into the logo animation,
  and landing on **Home**.
- **Animated Liquid Glass nav** — locked capsule, single hovering lens,
  custom animated icons, selected-label / icons-only modes, Live-red.
- **Live TV** — one-line channel + EPG header, frosted EPG dropdown over a
  bigger borderless 16:9 player, compact category/channel panel.
- **Movies & Series** — Category + Search header, Default provider order,
  two full rows of five proper posters with names at the bottom, faster
  Series poster loading (sized decode, prefetch, larger cache).
- **Player** — round seek dot, compact frosted Audio / Subtitles / Quality
  menus.
- **Home** — compact welcome strip, Continue Watching shifted up.
- Six glass themes, expiry pill, and a no-behaviour-change code cleanup.

---

## Features

- **Live TV, Movies & Series (Xtream Codes)**
  - MPEG-TS live streaming with Grid & Split View, favorites, and inline
    EPG with catch-up support where your provider offers it.
  - Live channel panel with a one-line channel + EPG header and a frosted
    programme dropdown that floats over the player — the video never shrinks.
  - Movies and Series catalogs with a one-line Category pill + Search
    header in **Default provider order**,
    two full rows of five posters with names at the bottom.
  - Continue Watching, smart search, favorites (Favs), and a personalized
    home greeting with your profile name.
  - Subscription expiry pill in the header (turns red in the final 7 days).
- **Animated Liquid Glass navigation**
  - Locked, centred glass capsule with a single hovering lens, dot indicator
    and custom animated icons — Home, Live TV, Movies, Series, Favs,
    Settings, Refresh and Profile.
  - Selected-label or icons-only modes; Live glows red when selected.
  - Six glass themes (Graphite, Frosted, Silk, Ceramic, Velvet, Liquid
    Chrome) over an Aurora backdrop, light and dark, with accent colours.
  - Camera-notch / pill-cutout aware in both landscape rotations.
- **Cinematic player**
  - Round-dot seek bar with played / buffered / remaining sections, compact
    frosted Audio, Subtitles, Quality and Aspect menus.
  - Borderless brightness (left edge) and volume (right edge) swipe bars,
    double-tap ±10s seek with ripple feedback, gestures and PiP.
  - Subtitle and audio-track switching, quality selection, aspect modes
    (`Fit` / `Fill` / `Zoom`), and smart auto-recovery across alternate
    stream paths, containers and player User-Agents.
- **Android TV ready**
  - Leanback launcher banner, full D-pad navigation, channel up/down,
    seek and play/pause remote shortcuts, and a weak-TV glass tier so
    low-end boxes stay smooth.
- **Private by design**
  - Credentials are encrypted locally with the hardware-backed
    **Android Keystore (AES-256-GCM)** and never leave your device except to
    your own provider.
  - Catalog database and preferences are excluded from cloud backup and
    device transfer.
  - Only three permissions: `INTERNET`, `ACCESS_NETWORK_STATE` and
    `WAKE_LOCK` — no storage, location, camera, microphone or overlay.
- **Built-in updates**
  - Checks [GitHub Releases](https://github.com/Rizwanjaved46/Beam-IPTV-Pro/releases)
    on launch or manually via **Settings → Check for Updates**, and opens
    verified HTTPS release links in your browser/downloader.

---

## Installation

1. Download the latest `.apk` from the
   [Releases page](https://github.com/Rizwanjaved46/Beam-IPTV-Pro/releases)
   (if you downloaded a `.zip`, extract the `.apk` first).
2. Install it on your Android phone, tablet, or Android TV device. You may
   need to allow installs from your browser/file manager once.
3. Launch **Cine IPTV**, enter your profile name and your Xtream Codes
   server credentials, and let the first catalog sync finish.
4. Updating: install the new APK over the old one — your login, favorites
   and watch history are kept.

## Requirements

- **Android 7.0 (API 24)** or higher (phone, tablet, or Android TV)
- A valid Xtream Codes IPTV account from your own provider — Cine IPTV
  does **not** provide, host, or include any channels, movies, or playlists

---

## Tech Stack

- **Kotlin** & **Jetpack Compose** (Material Design 3), landscape-first
- **Media3 ExoPlayer** for Live/VOD playback
- **OkHttp** (IPv4-first DNS, dedicated Live TV & pooled VOD clients)
- **Room** local database for offline catalog browsing & EPG caching
- **DataStore Preferences** + **Android Keystore (AES-256-GCM)**
- **Coil** for poster & channel-logo loading

## Building from Source

```bash
git clone https://github.com/Rizwanjaved46/Beam-IPTV-Pro.git
cd Beam-IPTV-Pro
./gradlew assembleDebug
```

On Windows use `.\gradlew.bat assembleDebug`. Release builds are signed
with the maintainer's upload key (supplied via environment variables, never
committed), so a self-built release will not install over the official one.

---

## Disclaimer

Cine IPTV is strictly a media player application. It does not supply,
endorse, or stream any media content. Users must provide their own legally
authorized IPTV subscription or server credentials.

---

## Credits

Design and created by **Rizwan Javed**
