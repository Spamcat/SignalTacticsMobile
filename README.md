# SignalTacticsMobile

An Android app that listens passively to Bluetooth Low Energy (BLE) signals
around you and shows what nearby devices are *doing* — not just that they
exist.

## What it does

- **Sees nearby Bluetooth devices** without connecting to any of them.
  It only listens. Nothing is paired, nothing is interrogated.
- **Decodes their state**: a Samsung TV shows `SCREEN ON / ACTIVE` or
  `STANDBY / SCREEN OFF`; an Apple Watch shows `ON WRIST / OFF WRIST`; an
  iPhone shows `LOCKED / UNLOCKED`; Apple Find My trackers are shown
  separately.
- **Estimates distance** from the signal strength, smoothed over time.
- **Keeps a history** on the phone: when a device changed state, and a
  snapshot of what was seen.
- **Works offline**. No account, no cloud, no telemetry. Everything
  stays on the phone.

## What it is not

- Not a tracker and not for spying. It only reads advertisements that
  devices broadcast openly, and it is meant for your own home and your
  own devices.
- Not a replacement for the desktop SignalTactics (see below).

## Made with AI

This app was built with AI assistance (planning, code, and testing) by a
human, using the desktop SignalTactics project as the reference.

## Credit

The decoders and the distance model are a Kotlin port of
**[SignalTactics](https://github.com/KjetilTeigen/SignalTactics)** by
**Kjetil Teigen Hansen**. This app is licensed under **AGPL-3.0**,
as is the original. See `LICENSE` and `NOTICE.md`.

## Build target

Tested on a **Xiaomi 2306EPN60G (aristotle), Android 16 / HyperOS 2**.
Minimum supported Android version: 8.0 (API 26). Newer Xiaomi/HyperOS
devices need special care: BLE scanning there requires the location
permission, and the scan session silently stops after a few minutes,
so the app restarts it on a watchdog.

## Install

Download `app-release.apk` from the
[Releases](https://github.com/Spamcat/SignalTacticsMobile/releases)
page, allow installing from unknown sources, and open it. On first
launch, grant Bluetooth and location permission.

## Build from source

Requirements: JDK 21, Android SDK (platform 36, build-tools 36).

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/Android
./gradlew :app:assembleRelease
```

The signed release APK is written to
`app/build/outputs/apk/release/app-release.apk`.

## How it works, in one paragraph

The phone scans BLE advertisements. Each advertisement is decoded by a
small set of ported decoders (Samsung TV, LG TV, Apple Continuity,
Quest, Chromecast, plus a fallback). The app keeps one smoothed signal
strength per device, converts it to a distance with the same model as
the desktop project, and shows state changes as they happen. A
foreground service keeps scanning while the app is in the background.

## Version

Initial public version: **0.1.0** (December 2026).

## Screenshots

<img src="docs/screenshots/device-list.png" width="300" alt="Device list">

<img src="docs/screenshots/device-detail.png" width="300" alt="Device detail">
