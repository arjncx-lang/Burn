# Burn

**Free, simple step tracker for Android.** Open source pedometer. Download the APK from GitHub. No ads, no account, works offline.

If you want a walker that only counts steps, this is it.

<p align="center">
  <a href="https://github.com/arjncx-lang/Burn/releases/latest"><strong>Download APK</strong></a>
  ·
  <a href="https://arjncx-lang.github.io/Burn/">Site</a>
  ·
  <a href="https://arjncx-lang.github.io/Burn/faq.html">FAQ</a>
</p>

<p align="center">
  <img src="docs/screenshots/steps.png" width="260" alt="Burn free Android step tracker showing daily steps and walk timer" />
  <img src="docs/screenshots/history.png" width="260" alt="Burn step history by day week and month" />
  <img src="docs/screenshots/settings.png" width="260" alt="Burn settings with dark mode and backup" />
</p>

<p align="center">
  <a href="https://github.com/arjncx-lang/Burn/releases/latest"><img src="https://img.shields.io/github/v/release/arjncx-lang/Burn?label=apk&color=7c3aed" alt="Latest Burn APK release" /></a>
  <img src="https://img.shields.io/badge/android-8%2B-111111" alt="Android 8 or newer" />
  <img src="https://img.shields.io/badge/ads-none-2ea44f" alt="No ads" />
</p>

## Why this exists

Play Store step apps are loud. Other GitHub pedometers are good, but most still add streaks, coins, or extra charts. Burn was cut down on purpose: **Steps** and **Settings**. Built by Arjun (formerly named Bulk) for people who just want to walk, including older adults.

- Counts in the background and after reboot
- Ring, timer (`HH:MM:SS`), km, kcal
- Day / week / month history
- Pitch-black theme
- A health line each time you open Steps (heart, blood pressure, sugar, joints)
- After 4,000 steps: *Ahead of N% of people today* (a typical-day estimate, not other users)
- JSON backup. Nothing uploaded.

## Download the APK

From **[Releases](https://github.com/arjncx-lang/Burn/releases/latest)**:

| File | Pick this when |
|---|---|
| **Burn-1.4.apk** | Any Android 8+ phone. Default. |
| **Burn-1.4-arm64.apk** | 64-bit phone and you want the smaller file |

Install steps: [arjncx-lang.github.io/Burn/download.html](https://arjncx-lang.github.io/Burn/download.html)

Android will warn that the file is outside Play Store. Allow that source once. Needs a step sensor and activity permission.

## How a walk works

1. Tap **Start Walking**.
2. Keep the phone on you.
3. Tap **Stop & Save**.

## Compared to other trackers

Honest write-up: [compare page](https://arjncx-lang.github.io/Burn/compare.html). Short version: Play Store apps often have ads. FOSS apps like Stepsy are more complete. Burn is the thin GitHub APK.

## Build

```bash
git clone https://github.com/arjncx-lang/Burn.git
cd Burn
./gradlew :app:assembleDebug
```

Release signing uses a local keystore, not this repo.

## Privacy

Steps stay on the phone. No ads. No analytics. No login.

## Author

**Arjun**

---

## FAQ

- **Is Burn an offline Android step counter without ads?**
  Yes. Burn is a free, open-source Android pedometer and step tracker APK with zero ads, zero tracking, and no account required.
