# Focus

Focus is a 100% offline study timer and app blocker for personal Android phones. No Firebase, no accounts, no ads, no analytics, and no internet permission.

## Features

- **Strict Focus Sessions:** Choose `2 min`, `5 min`, or `60 min` presets, or use the **iOS-style Wheel Bottom Sheet** (`0–12 hr` / `00–59 min`, backend supports up to 24 hr).
- **Short Break (`> 5 min` sessions):** Take **1 short break** (`1`, `2`, `5 min`, or `10 min` on `30+ min` sessions) directly from the **`Take a break`** pill inside the timer dial. Apps unlock temporarily while the main study timer keeps running and re-lock automatically when the break ends.
- **App Selection & Saved Groups:** Search launchable apps, filter by **`All / Selected / Safe`**, use **`Select all`** (applies across the full eligible list even while searching), remember your **last selection**, and save reusable **App Groups / Profiles** locally.
- **Live Countdown & Completion Alert:**
  - Large right-aligned native `<Chronometer>` countdown notification (`RemoteViews`), switching cleanly between green (`Study session`), amber (`Break time`), and red (`Blocking is off`).
  - Asks for `POST_NOTIFICATIONS` once on app open; silently skips notifications if denied.
  - Sends a completion notification with vibration when a session finishes.
- **Dedicated Blocked Screen:** Launches a clean reminder screen (`BlockedActivity`) after sending you Home when a locked app opens, with a tabular (`tnum`) countdown and fallback `Toast`.
- **Home Screen Widget:** Lightweight `AppWidgetProvider` showing either a quick-start card or a live countdown chronometer during an active session.
- **Polish & Localization:** Dark theme, animated `TimerDial` sweep, subtle haptics, English + Hindi strings (`values-hi/strings.xml`), and OEM battery-optimization tips (iQOO/vivo/Xiaomi/Realme).

## Privacy & Storage

- **No internet permission, no Firebase, no cloud sync, no usage access, no overlay permission, no screen-content reading, and no usage history.**
- The Accessibility Service uses `TYPE_WINDOW_STATE_CHANGED` only (`canRetrieveWindowContent="false"`) to compare package names during active locked sessions.
- All local files live in private `noBackupFilesDir` (`allowBackup="false"`, excluded from cloud backup and device transfer):
  - `timer` — active session metadata (deleted on expiry)
  - `prefs.json` — onboarding flag, last app selection, and saved app groups
- Uninstalling Focus removes all stored data.

## Build and Verify

Use JDK 17, Android SDK platform 36, and the included Gradle wrapper:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

Debug APK output: [app/build/outputs/apk/debug/app-debug.apk](app/build/outputs/apk/debug/app-debug.apk).

Release builds enable `minifyEnabled` and `shrinkResources` via [app/proguard-rules.pro](app/proguard-rules.pro).

For Play Store distribution, AccessibilityService requires a separate [declaration and review](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en). See [FOCUS-V1-PLAN.md](FOCUS-V1-PLAN.md) for the device test checklist.
