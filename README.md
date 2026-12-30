# DraftForge — Free Open-Source MLBB Live Draft Counter

A native Android (**Kotlin + Jetpack Compose**) companion app for Mobile Legends: Bang Bang inspired by ML Counter — completely free, local-first, and open source.

## Features
- **Automated MLBB Database Builder (`tools/build_mlbb_db.py`):** Pulls 134 heroes (with official portraits & skills), Mythic 7-day win/pick/ban rates, counter & synergy matrices (automatically inverting counters so `counteredBy` shows who beats each enemy), and 102 equipment items with smart counter-threat tags.
- **Draft Assistant (`Draft` tab):** Pick enemy/ally teams and bans to get ranked counter-picks (statistical win-rate deltas + tactical tags like *Anti-Dash*, *Anti-Heal*, *CC Cleanse*, *Tank Buster*), team advantage gauge, open-role warnings, and role-filtered **Counter Items**.
- **Item Database (`Items` tab):** Searchable, category-filtered equipment catalog with gold costs, stats, passives, actives, and counter-threat tags.
- **Hero Mastery & Optional Google Cloud Sync (`Mastery` tab):** Star your mastered heroes and preferred lanes so recommendations prioritize champions you actually play. Works 100% offline with DataStore; optionally link Firebase for Google Sign-In + Firestore sync (see [`docs/FIREBASE_SETUP.md`](docs/FIREBASE_SETUP.md)).
- **Live Draft Overlay (`Overlay` tab):** Read-only `MediaProjection` floating HUD that scans the 5 enemy draft slots during ranked drafting using portrait signature matching (no game memory reading, no accessibility service, no file modification). Includes Blue/Red side presets and live slot calibration sliders.

## Rebuild the Database Anytime
```bash
python3 tools/build_mlbb_db.py
```
You can also tap **Refresh Live Data** inside the app's **Overlay** tab.

## Build & Run
```bash
./gradlew testDebugUnitTest assembleDebug
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
To install on a connected Android phone with USB debugging enabled:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Attribution
Data from [MLBB Meta Analyser](https://github.com/lnsdeep/MLBB-Meta-Analyser), [MLBBDex](https://mlbbdex.com), and [Rone Arena API](https://arena.rone.dev). Game data © Moonton. Unofficial fan-made utility.
