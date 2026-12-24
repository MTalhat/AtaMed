# AtaMed Release Checklist (WhatsApp APK → Google Play)

Locked identity: **`AtaMed`** · `applicationId`: **`com.talha.atamed`**

---

## (a) Pre-WhatsApp Real-Device Smoke Test

Run this checklist on a real Android phone (ideally **Xiaomi/Redmi/POCO HyperOS/MIUI** and/or **Samsung OneUI**) using the **signed release APK** (`app/build/outputs/apk/release/app-release.apk`) before sharing it in the group chat.

- [ ] **Airplane Mode cold boot:** Fresh install opens straight into Onboarding with pre-bundled offline schedule (`default_schedule.json`), zero crashes, zero network prompts.
- [ ] **Class & sub-group filtering:**
  - Pick `1TR` → `D`: confirm Dec 24, 2026 shows **`8 ders saati, 08:10–16:50`**, Fizyoloji merged (`10:10–12:00`), Tıbbi Genetik split (`08:10–09:00` / `09:10–10:00`), `60 dakika ara` divider, and `4. kurul` header.
  - Switch to `3TR` → confirm sub-group leaf selection (`A1..D2`) is required; verify `D1` shows `D` + `D1` rows and hides `D2`.
- [ ] **Smart Default Day & dynamic bounds:**
  - Verify before `17:00` selects Today, after `17:00` selects Tomorrow, and Friday after `17:00` / weekend jumps to Monday with a 1-tap `Bugün`/`Today` chip.
  - Verify week arrows stop cleanly at room `minDate` / `maxDate`.
- [ ] **Alarm reliability (locked screen + Doze):**
  - Open Settings → check all 3 OEM steps (Exact Alarm, Full-Screen Intent, vendor Battery/Autostart tip).
  - Arm one card alarm 2 minutes ahead, lock the phone, wait → confirm alarm audio (`USAGE_ALARM`), vibration, room, type, and `Önlük` / `Lab coat` hint appear over the lock screen.
  - Revoke `USE_FULL_SCREEN_INTENT` in Settings and re-test → confirm clean high-priority heads-up notification fallback with working `Dismiss` and `Snooze` actions (no crash).
  - Test `Snooze (+10m)` survives stopping the service / rebooting, and `Dismiss` advances to the next armed class.
  - Let one alarm ring for 5 minutes (optional quick check) → confirm auto-silence + *"Missed class alarm"* notification.
- [ ] **Reboot & in-place APK upgrade:**
  - Reboot device with an armed alarm → verify `BootAndTimeReceiver` re-arms it automatically.
  - Bump `versionCode` (same release keystore!), install over existing app via `adb install -r` → verify `ACTION_MY_PACKAGE_REPLACED` re-arms without wiping alarms, overrides, colors, or absence logs.
- [ ] **WhatsApp `.xlsx` handoff & orphan alarms:**
  - Tap the `.xlsx` file from WhatsApp/Files → `Open with AtaMed` → confirm `ImportPreviewSheet` appears and preserves existing alarms, `İptal`/note overrides, department colors, and absence logs.
  - Confirm importing a modified schedule where an armed slot vanished opens `OrphanAlarmSheet`.
- [ ] **Conflict badges & holidays:**
  - Verify `1TR` (`2027-04-30`), `2TR` (`2027-04-29`, `Yabancı Dil-II`), `1EN` (`2026-05-15`), and `3EN` (`2027-04-23`/`24`) show conflict badges opening side-by-side `ConflictDialog`.
  - Switch preset to `Practicals & exams` / `First class of day` → verify `Yarıyıl Tatili`, `Tıp Bayramı`, `BC`, and `RT` never auto-arm.
- [ ] **Backup/Restore & Debug Info:**
  - Export backup `.json` → Clear App Data → import `.json` → confirm alarms, overrides, colors, and absences restore cleanly (R8 serialization sanity check!).
  - Tap `Copy Debug Info` → verify clipboard contains version/SHA/class/group/permission flags/device info with **zero PII**.
- [ ] **Localization:** Switch `Türkçe` ↔ `English` ↔ `Sistem` (verify no Turkish `I`/`ı`/`İ`/`i` bugs).

---

## (b) Keystore & Signing Backup Verification

> Never commit `*.jks`, `*.keystore`, or `keystore.properties` to Git, and never print or share the keystore password in chat or screenshots.

- [ ] Confirm keystore exists **outside** the repo at `C:\Users\talha\.android\atamed-release.jks`.
- [ ] Confirm `keystore.properties` is listed in `.gitignore` and untracked (`git status` when initializing Git).
- [ ] Record the public certificate fingerprint (safe to keep in docs/Play notes):
  - `SHA-256: 9A:E8:05:3C:BC:31:0B:21:73:CB:CF:1F:68:E6:0F:54:5F:13:1D:9E:FF:A2:76:2B:08:F2:C1:4F:B7:DF:94:AA`
- [ ] Back up **both** `atamed-release.jks` and `keystore.properties` (or store the passwords in a password manager) in **at least 2 independent encrypted offline/cloud locations**. Losing this key prevents in-place WhatsApp upgrades and Play uploads.
- [ ] Verify APK signature before every release:
  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
  ```
- [ ] Confirm permissions stay strictly offline and Play-safe:
  - Must **NOT** contain `android.permission.INTERNET`
  - Must **NOT** contain `android.permission.USE_EXACT_ALARM`

---

## (c) Google Play Console Rollout (Closed Testing → Production)

1. **Host Privacy Policy on GitHub Pages:**
   - Push the repo to GitHub (confirm `keystore.properties`, `local.properties`, and `*.jks` are ignored!).
   - Replace `<github-username>` and `<contact-email>` in `docs/privacy-policy.html`.
   - Enable **Settings → Pages → Deploy from branch → `main` / `/docs`**.
   - Confirm `https://<github-username>.github.io/AtaMed/privacy-policy.html` loads cleanly over HTTPS.
2. **Prepare Play Release Bundle (`.aab`):**
   - Increment `versionCode` (e.g., `2`) and `versionName` (e.g., `1.0.1`) in `app/build.gradle.kts` whenever publishing a new build.
   - Run `.\gradlew.bat :app:bundleRelease --no-daemon` to generate `app/build/outputs/bundle/release/app-release.aab`.
   - Enroll in **Play App Signing** (keep your local `atamed-release.jks` as the upload key — wait: if classmates already installed the WhatsApp APK signed directly with `atamed-release.jks`, Play App Signing uses a Google-managed release key, so remind testers switching from WhatsApp APK → Play Store to export their backup `.json` first if needed!).
3. **Store Listing & Policy Declarations:**
   - State clearly in the title/description that AtaMed is an **independent, unofficial student app** (do not use official university seals, logos, or "official" wording).
   - **Data Safety form:** Select **No data collected** and **No data shared**.
   - **Special Permissions:**
     - `SCHEDULE_EXACT_ALARM`: Explain it schedules user-enabled class and exam wake-up alarms for medical students; explicitly note `USE_EXACT_ALARM` is **not** requested.
     - `USE_FULL_SCREEN_INTENT`: Explain it displays ringing alarms on the lock screen with a heads-up notification fallback when revoked on Android 14+.
     - `FOREGROUND_SERVICE_MEDIA_PLAYBACK`: Explain it plays alarm audio while an alarm is actively ringing and stops on Dismiss/Snooze or 5-minute auto-silence.
   - **Privacy Policy URL:** Paste your live GitHub Pages URL.
4. **Closed Testing Gate (Personal Play Accounts created after Nov 13, 2023):**
   - Create a **Closed Testing** track and add **at least 12 unique testers** (your WhatsApp group classmates).
   - Have all 12+ testers opt in via the Play link and keep the app installed for **14 consecutive days** while gathering feedback and fixing any crashes/bugs.
5. **Apply for Production Access:**
   - After 14 continuous days, submit the Production access questionnaire in Play Console (describe testing feedback and fixes made).
   - Once approved, promote the verified `.aab` to **Production** (optional staged rollout: 20% → 50% → 100%).
