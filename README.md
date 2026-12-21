# Focus

Focus is an offline study timer for personal Android phones. Pick the apps that interrupt you, confirm a duration from one minute to 24 hours, and start a strict session. Focus has no in-app pause, early unlock, or edit action during a session.

## Try a session

1. Install the debug APK on Android 8.0 or newer.
2. Read the accessibility disclosure. If you agree, enable **Focus** in Android's accessibility settings and return to the app.
3. Choose **Apps to lock**. Select individual apps or use **Select all** and uncheck your study tools. Select all applies to the full eligible list even while searching.
4. Pick a preset or enter hours and minutes under **Custom**. For a first test, choose one minute and one nonessential app.
5. Review the list and tap **Start strict session**. Opening a selected app should return you to Home with a remaining-time message. When time runs out, open the app normally.

Focus follows the device theme by default. The moon or sun button changes the appearance for the current app process.

## What the lock does

An Android accessibility service receives window-state events for selected packages during a session. It requests the Home action when a matching app appears. Focus does not request screen content, overlays, usage history, broad package visibility or internet access.

This is a self-control tool. A target app may briefly appear. Disabling accessibility, force stopping Focus, clearing its storage, or uninstalling it can interrupt blocking. After a reboot, blocking resumes only once Android reconnects the service. The timer uses elapsed time on one boot and the wall clock for recovery across reboots. Changing the clock across reboots can affect recovery.

Focus excludes itself, launcher and system settings handlers, dialers, the input method and essential system components. Selection is a snapshot of launchable apps in the current profile. Websites, background audio, notification actions, other profiles, newly installed apps and floating windows can remain accessible.

## Privacy

There are no accounts, ads, usage logs, analytics or external services. The only application record written to disk is the active package selection and timer metadata in private no-backup storage. It is cleared on expiry or the next check if Android suspended the process. Uninstalling removes the record.

## Build and verify

Use JDK 17, Android SDK platform 36 and the included Gradle wrapper. Set `ANDROID_HOME` or use Android Studio's local SDK configuration. The first build and Robolectric tests need network access to fetch dependencies.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

On macOS or Linux, use `./gradlew` instead. The APK is written to [app/build/outputs/apk/debug/app-debug.apk](app/build/outputs/apk/debug/). Build artifacts and signing keys are excluded from source control.

The automated suite exercises timing, storage, the accessibility callback and Compose screens. Robolectric simulates Android. Verify real transitions, lock-screen recovery, battery saver, reboot, accessibility revocation, calls and uninstall/reinstall on representative devices before distribution. Follow the [device checklist and V1 plan](FOCUS-V1-PLAN.md).

Google Play distribution requires a separate [AccessibilityService declaration and review](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en).
