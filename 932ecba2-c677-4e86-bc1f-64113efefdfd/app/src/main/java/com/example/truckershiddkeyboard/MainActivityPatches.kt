// MainActivity patches / notes:
// - Uses viewBinding; ensure buildFeatures.viewBinding=true in app/build.gradle.kts
// - BluetoothHidDevice requires API 28
// - Bluetooth connect permission needed for targetSdk 31+
// - Touch events on steering panel use onTouchListener
