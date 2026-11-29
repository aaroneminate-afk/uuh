# Build notes for the Truckers HID Keyboard Android project

This is a standard Android Studio / Gradle project. There is no special build script needed.

## Prerequisites (on the machine that builds)

- JDK 17 (used by AGP 8.2 in this project)
- Android SDK with:
  - build-tools for the compileSdk version used in app/build.gradle.kts
  - platform for the compileSdk version
- Environment variable ANDROID_HOME or ANDROID_SDK_ROOT pointing to the SDK
- Gradle 8.x is fine; the project includes a Gradle wrapper in the repository after you generate it

## First-time wrapper generation

If the Gradle wrapper files (gradlew, gradle/wrapper/) are not present, generate them on a machine
that has Gradle installed:

    gradle wrapper

Commit or copy the generated wrapper files into the project, then use ./gradlew on any machine.

## Build commands

Debug APK (unsigned, debuggable):

    ./gradlew assembleDebug

Release APK (requires signing config in app/build.gradle.kts or a signingProperties file):

    ./gradlew assembleRelease

## Output

Debug APK location:

    app/build/outputs/apk/debug/app-debug.apk

Release APK location:

    app/build/outputs/apk/release/app-release.apk

## If Gradle sync fails

Common causes and fixes:

- Missing SDK platforms / build-tools: install them via Android Studio SDK Manager or sdkmanager.
- Outdated wrapper: run gradle wrapper with a recent Gradle version.
- Kotlin/AGP version mismatch: this project pins Kotlin 1.9.22 and AGP 8.2.2; adjust only if you
  have a reason and know the compatibility matrix.

## After building

1. Transfer the APK to the phone.
2. Install it.
3. Open the app.
4. Make the phone discoverable (in-app button or system Bluetooth settings).
5. On Windows: Settings -> Bluetooth & devices -> Add device -> Bluetooth.
6. Select the phone when it appears as a keyboard-style device and pair.
7. The PC should now treat the phone as a keyboard; press buttons on the phone to control Truckers of Europe 2008.

## Signing (optional)

For wider distribution, add a signingConfig to app/build.gradle.kts or use a keystore.properties file.
Do not commit real keystores or passwords to the repository.

## Local environment note

The current workspace (this machine) does not have an Android SDK or Gradle installed, so this project
cannot be built here. Build it on a machine with the Android SDK and Gradle (or in Android Studio), then
transfer the resulting APK to the phone.
