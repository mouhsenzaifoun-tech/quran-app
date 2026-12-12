# Quran Offline (Warsh) — personal app, stage 1b

Offline reader (surah list, verses, font size, bookmarks, last position in Room).

## First run (needs internet ONCE)
The app opens a setup screen:
1. **Download Warsh font** — from QUL's public CDN.
2. **Download Quran text (Warsh)** — tries QUL directly. QUL says downloads need a free account, so if it asks
   for login: sign in at qul.tarteel.ai in your browser, download "Quran Script (Warsh) – Word by Word" JSON,
   then tap **Import JSON file**.
Every file is verified before use (114 surahs, 6,214 verses, contiguous numbering, Arabic-only text).
A file that fails is rejected and never shown. After setup the app works in airplane mode.

Note: the APK keeps the INTERNET permission (only the setup screen uses it). QUL lists the licence as
"not yet confirmed" — fine for personal use, check before sharing the app.

## Build the APK on GitHub
Push to a private repo → Actions → "Build APK" → download `quran-offline-apk` → install `app-debug.apk`.
Optional: you can still bundle the JSON/font in `app/src/main/assets/` (see `tools/verify_quran.py`).

## Not built yet
Audio, recitation recognition, memorization, tajweed, dashboard, surah names.
