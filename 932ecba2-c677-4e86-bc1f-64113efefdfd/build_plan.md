# Truckers of Europe 2008 — Android Bluetooth driving keyboard

## Plan

Generate the full Android project here, plus build notes, because the current workspace does not have
an Android SDK or Gradle. The project can be built on a machine with the Android SDK and Gradle (or in
Android Studio) and then the APK transferred to the phone.

## What was created

- Android project structure: build.gradle.kts (project + app), settings.gradle.kts, gradle.properties,
  AndroidManifest.xml, ProGuard rules placeholder.
- Kotlin sources: MainActivity.kt, HidKeyboardService.kt, BluetoothHidHelper.kt, KeyMapper.kt,
  plus a few placeholder/stub files for clarity.
- Resources: landscape layout, grouped button layouts, drawables, strings, colors, themes, dimens,
  launcher icon placeholders, values-night placeholder, menu placeholder.
- Build notes and README with pairing/usage instructions.

## Next steps for the user

1. Open the project in Android Studio (or use Gradle + SDK on another machine).
2. Generate the Gradle wrapper if it is not present: `gradle wrapper`.
3. Build the debug APK: `./gradlew assembleDebug`.
4. Transfer the APK to the phone and install it.
5. Make the phone discoverable, pair from Windows Bluetooth settings, and use the layout to drive
   Truckers of Europe 2008.

## Notes

- The current workspace has no Android SDK or Gradle, so the APK cannot be built here.
- minSdk 28 is required for BluetoothHidDevice.
- BLUETOOTH_CONNECT permission is requested at runtime for targetSdk 31+.
- The report descriptor is keyboard-only; sendReport does not include the Report ID in the data.
