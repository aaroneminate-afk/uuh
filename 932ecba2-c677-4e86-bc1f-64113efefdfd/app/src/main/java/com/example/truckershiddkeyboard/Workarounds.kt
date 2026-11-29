package com.example.truckershiddkeyboard

/**
 * Workaround stubs for build quirks. These are placeholders for the following known issues:
 *
 * 1. Gradle wrapper is not committed in this project; generate it on a machine that has Gradle:
 *      gradle wrapper
 *    Then copy the generated gradlew + gradle/ folder into the project.
 *
 * 2. This machine (the current workspace) does not have an Android SDK or Gradle installed, so
 *    the APK cannot be built here. Build it elsewhere and transfer the APK to the phone.
 *
 * 3. Bluetooth HID Device role requires API 28+; the app is set to minSdk 28.
 *
 * 4. On targetSdk 31+, BLUETOOTH_CONNECT runtime permission is required. The app requests it
 *    before starting the HID service.
 *
 * 5. The report descriptor is keyboard-only. If you need mouse or consumer controls later,
 *    extend BluetoothHidHelper and the descriptor, then re-pair on Windows.
 */
object Workarounds {
    const val GRADLE_WRAPPER_NOT_COMMITTED = "Generate gradle wrapper on a Gradle-enabled machine."
    const val SDK_NOT_AVAILABLE_HERE = "This workspace has no Android SDK; build elsewhere."
}
