# AtaMed

Offline-first Android schedule, exam, attendance, and alarm app for Atatürk University Faculty of Medicine students (`1TR–3TR`, `1EN–3EN`).

> Independent, unofficial student application. All data is processed locally on your device — **zero `INTERNET` permission** is declared.

## Features

- **Daily Timeline (`Günlük`)** — Smooth horizontal day swiping backed by a 21-day sliding cache, color-coded subject squircle icons on a continuous timeline rail, break duration pills, active-class progress bar, and one-tap alarm toggles.
- **Weekly Overview (`Haftalık`)** — Clean week range header, weekday strip bar, and tap-to-expand day cards with a quick jump to the Daily view.
- **Exams & Attendance (`Sınavlar` / `Devamsızlık`)** — Contextual countdown and absence summary bar, side-by-side comparison dialogs for Excel schedule discrepancies, per-committee theoretical/practical absence meters, and undoable absence log deletion.
- **Block Editing** — Single bottom sheet to customize a lecture's alarm (lead time, fixed clock time, label), override room/time/cancellation/notes, log absences, and pick from 12 harmonized department colors.
- **Offline Alarms** — Exact alarm scheduling via `setAlarmClock()`, lock-screen ring screen with snooze/dismiss, automatic rescheduling after reboot or time-zone changes, and an in-app OEM battery checklist.
- **Updates & Backups** — Native on-device `.xlsx` schedule importer that preserves user alarms, overrides, colors, and absence logs, plus `.json` user backup export/import.
- **Theme & Language** — Warm alabaster Light / obsidian Dark theme with terracotta accents, optional Material You dynamic chrome (keeping department colors invariant), and automatic TR/EN language resolution (`1TR–3TR` → Turkish, `1EN–3EN` → English) with manual override.

## Tech Stack

- **Language:** Kotlin 2.1
- **UI:** Jetpack Compose, Material 3 (Compose BOM `2025.02.00`), Plus Jakarta Sans
- **Data:** Room 2.7, DataStore Preferences, `kotlinx.serialization`
- **Parsing:** Native OOXML `.xlsx` parser (zero external spreadsheet libraries)
- **SDK / Java:** `minSdk 26`, `targetSdk 35`, `compileSdk 35`, Java 17
- **APK Footprint:** ~2.0 MB R8-minified release build (`isMinifyEnabled = true`, `isShrinkResources = true`)

## Project Structure

```text
app/src/main/java/com/talha/atamed/
  alarm/    Alarm scheduling, receivers, foreground service, and lock-screen activity
  data/     Room database, DAOs, entities, DataStore prefs, repository, and .xlsx parser
  domain/   Merge engine, slot keys, group matching, palette, and icon mapping
  ui/       MainViewModel, day cache, theme tokens, reusable components, and screens
docs/       UI design specification, privacy policy, and release checklist
tools/      Python schedule parsing audit scripts and fixtures
```

## Build & Test

Run with the Gradle wrapper (`gradlew.bat` on Windows, `./gradlew` on macOS/Linux):

```bash
# Unit tests
./gradlew testDebugUnitTest

# Android Lint
./gradlew lintDebug

# Debug APK
./gradlew assembleDebug

# R8 release APK (signs automatically if keystore.properties is present)
./gradlew assembleRelease
```

### Release Signing

`keystore.properties` and `local.properties` are excluded in `.gitignore`. To sign release builds locally, create `keystore.properties` in the project root with:

```properties
storeFile=path/to/your.jks
storePassword=...
keyAlias=...
keyPassword=...
```

## Privacy

AtaMed declares no `INTERNET` permission and sends no telemetry or analytics. See [docs/privacy-policy.html](docs/privacy-policy.html) for details.
