<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="92" alt="TingYu Icon" />

# TingYu · 听屿

**A calm, eye-friendly local audiobook player for Android**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-3d6b56.svg)](LICENSE.md)
[![Version](https://img.shields.io/badge/Version-v2.0.0-4a6278.svg)](https://github.com/paxordo/TingYu/releases)
[![Platform](https://img.shields.io/badge/Android-10%2B-6b7c6e.svg)](#download--install)

[简体中文](README.md) · English

</div>

---

**TingYu (听屿)** is a minimalist local audiobook player for Android with no ads, no tracking, and no account required. Forked from [Clio Audiobook Player](https://github.com/mryx007/clio-audiobook-player) (originally based on Paul Woitaschek's [Voice](https://github.com/PaulWoitaschek/Voice)), it has been redesigned around quiet visual comfort, smooth everyday playback, and reliable multi-device backup.

## Screenshots

<p align="center">
  <img src="screenshots/en-player-light.jpg" width="30%" alt="Player - Light Cover Mist" />
  &nbsp;
  <img src="screenshots/en-listening-light.jpg" width="30%" alt="Listening - Light Mode" />
  &nbsp;
  <img src="screenshots/en-summary-light.jpg" width="30%" alt="Summary - Light Mode" />
</p>
<p align="center">
  <img src="screenshots/en-library-dark.jpg" width="30%" alt="Library - Dark Mode" />
  &nbsp;
  <img src="screenshots/en-settings-dark.jpg" width="30%" alt="Settings and Cloud Sync" />
  &nbsp;
  <img src="screenshots/en-widget-dark.jpg" width="30%" alt="4x2 Home Screen Widget" />
</p>

## Highlights

### Eye-Friendly Design & Calm Navigation
- **Decoupled Light & Dark Themes**: 3 paper-inspired light surfaces and 4 low-glare non-pure-black dark surfaces paired freely with 5 restrained accent palettes, plus follow-system and scheduled dark hours.
- **Cover Mist Player**: Subtle cover-tinted ambient glow on the playback screen with smooth swipe-down dismissal to the floating mini-player.
- **4-Tab Minimal Shell**: Listening, Library, Summary, and Settings stay alive in memory for flicker-free switching.

### Thoughtful Audiobook Playback
- **Per-Book Controls**: Independent playback speed per book (or follow global default) and per-chapter intro/outro skip seconds with short-chapter protection and manual-seek override.
- **Sleep Timer**: Stop by minutes or remaining chapters, with auto-start on play, shake to extend, and smooth volume fade-out.
- **Precision Controls**: Separate forward/rewind intervals, auto-rewind on pause, tactile chapter scrubber with bookmark markers, plus built-in audio tuning (equalizer, gain boost, skip silence).

### Library, Listening Summary & System Integration
- **Smart Library**: Automatic folder-based categories and custom categories, 1/2/3-column grid toggle, status filters, and automatic cover change detection.
- **Listening Summary**: Natural-day and 24-hour listening rhythm charts with 7-day / 30-day / yearly / all-time ranges, single-day drill-down, and per-book duration rankings.
- **Home Widgets & 5-Button Media Controls**: 4×2 card and 4×1 compact widgets with native day/night theme adaptation, plus symmetric 5-button lock screen & notification controls.

### Local Backup & Cloud Sync
- **Portable JSON Snapshots**: Export and smart-merge restore for book progress, bookmarks, per-book speed/skip settings, categories, statistics, and preferences—even preserving progress of removed books so you can resume later.
- **WebDAV & PocketBase Sync**: Manual and silent scheduled auto-backup with local hardware-backed credential encryption (credentials are never written into backup payloads).
- **Bilingual UI**: Complete Simplified Chinese and English localization with instant in-app language switching.

## Download & Install

- Download the signed `TingYu-v2.0.0.apk` from [GitHub Releases](https://github.com/paxordo/TingYu/releases).
- Application ID: `app.tingyu.audiobook` (installs alongside upstream Voice / Clio).
- Requires Android 10 (API 29) or higher.

## Building Locally

Requirements: JDK 17+ and Android SDK.

```bash
# Run all unit tests
./gradlew voiceUnitTest

# Build the free debug APK
./gradlew :app:assembleFreeDebug

# Build the free release APK (automatically signed if signing/signing.properties and signing/signing.keystore exist)
./gradlew :app:assembleFreeRelease
```

## Credits & Acknowledgements

TingYu builds upon the work of:
- [Voice](https://github.com/PaulWoitaschek/Voice) by **Paul Woitaschek**
- [Clio Audiobook Player](https://github.com/mryx007/clio-audiobook-player) by **mryx007**

See [NOTICE.md](NOTICE.md) for full upstream attribution and modification details.

## License

This project is licensed under the [GNU General Public License v3.0 (GPLv3)](LICENSE.md).
