# Iskra Worlds

Iskra Worlds is a premium, offline-first Match-3 game for Android built with Kotlin and Jetpack Compose. The product is designed as a polished, no-ads experience with multiple visual themes, multilingual support, satisfying power-up chains, and responsive gameplay tuned for real mobile devices.

## Highlights

- Premium casual Match-3 experience with no ads and no online requirement
- Multiple switchable themes: Fantasy, Candy, Gems, and Modern Abstract
- Advanced mechanics including line clears, bombs, color bombs, combo multipliers, cascades, reshuffles, and extra special interactions
- Russian, English, and Turkish localization with system-language default and manual override
- Offline leaderboard support with per-level best results and future-ready structure for online expansion
- Adaptive launcher icon and AI-generated visual identity

## Tech Stack

- Kotlin
- Jetpack Compose
- AndroidX Navigation
- DataStore
- Modular project structure with separate engine and UI modules

## Project Modules

- `app` — Android application, navigation, screens, settings, persistence, and integration
- `game-engine` — Match-3 rules, board logic, level data, scoring, cascades, and special-piece resolution
- `game-ui` — Reusable board rendering and game presentation layer

## Build Notes

### Debug build

```powershell
.\gradlew.bat :app:assembleDebug
```

### Release build

The release build expects a local signing file at `keystore/keystore.properties`.
Copy `keystore/keystore.properties.example` and provide your own keystore path and passwords before running:

```powershell
.\gradlew.bat :app:assembleRelease
```

## Included APK

The repository tracks the current signed release build at:

- `APK/IskraWorlds-1.0.0-release.apk`

## Product Identity

- App name: `Iskra Worlds`
- Russian localized name: `Искра: Миры`
- Positioning: premium visual quality, satisfying effects, strong theme consistency, zero ads

## Repository Policy

- Source code, resources, and generated art are tracked
- Local signing keys, passwords, and transient build outputs are excluded from version control
