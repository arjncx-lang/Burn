# Burn

A quiet daily walker for Android. One ring. Your steps. A little science.

Burn is for people who want to walk more — especially older adults — without gyms, workouts, or clutter. Open it, walk, and see how you are doing.

<p align="center">
  <img src="docs/screenshots/steps.png" width="260" alt="Steps screen" />
  <img src="docs/screenshots/history.png" width="260" alt="History screen" />
  <img src="docs/screenshots/settings.png" width="260" alt="Settings screen" />
</p>

<p align="center">
  <a href="https://github.com/arjncx-lang/Burn/releases/latest"><img src="https://img.shields.io/github/v/release/arjncx-lang/Burn?label=release&color=7c3aed" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/android-8.0%2B-111111" alt="Android 8+" />
  <img src="https://img.shields.io/badge/license-personal-555" alt="License" />
</p>

## Why Burn

Most step apps shout. Burn stays small.

- **Steps only.** No workouts, no calendar, no social feed.
- **Keeps counting** in the background, and comes back after a reboot.
- **Pitch-black dark mode** that is easy on the eyes at night.
- **Health lines** written for real worries — heart, blood pressure, sugar, knees, sleep. A new one each time you open the app.
- After **4,000 steps**, it also shows how you compare: *Ahead of 47% of people today.*

## Download

Get the signed release APK from **[Releases](https://github.com/arjncx-lang/Burn/releases/latest)**.

| File | What it is |
|---|---|
| `Burn-1.4.apk` | Universal build — install this on any phone |
| `Burn-1.4-arm64.apk` | Smaller build for most modern phones |

Android may warn that the app is from outside Play Store. That is normal for a direct APK. Allow install from the browser or Files app.

**Needs:** Android 8.0 or newer, a step sensor (almost every phone has one), and permission to recognize activity.

## What’s on the screens

**Steps** — the home screen. A ring to today’s goal, live step count, timer in `HH:MM:SS`, distance and calories. Start walking. Stop and save.

**History** — days, weeks, and months. Totals, best day, daily average.

**Settings** — pitch-black theme, compact play/pause button, export and import a JSON backup.

## How a walk works

1. Tap **Start Walking**.
2. Keep the phone on you. Burn counts in the background.
3. Tap **Stop & Save** when you are done. That session is stored on the device.

Nothing is uploaded. There is no account.

## Build from source

```bash
git clone https://github.com/arjncx-lang/Burn.git
cd Burn
./gradlew :app:assembleRelease
```

Release signing uses a local keystore (not in this repo). Debug builds work without it:

```bash
./gradlew :app:assembleDebug
```

## Privacy

Steps, sessions, and the daily goal live only on the phone. Backup export is a file you choose. No ads, no analytics, no login.

## Author

**Arjun**

Formerly *Bulk*. Same app, simpler name.
