package com.example.truckershiddkeyboard

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.util.Log

object BluetoothHidHelper {

    private const val TAG = "BluetoothHidHelper"

    /**
     * Report ID used by the keyboard report.
     */
    const val REPORT_ID_KEYBOARD = 1

    /**
     * Standard HID keyboard report descriptor (keyboard only).
     *
     * Uses a single 8-byte input report:
     *   byte 0: modifier bitmask (8 bits)
     *   byte 1: reserved (constant 0)
     *   bytes 2..7: up to 6 key codes (8 bits each)
     *
     * No mouse or consumer control reports are defined in this descriptor.
     */
    private val KEYBOARD_REPORT_DESCRIPTOR = byteArrayOf(
        // Usage Page (Generic Desktop)
        0x05, 0x01,

        // Usage (Keyboard)
        0x09, 0x06,

        // Collection (Application)
        0xA1, 0x01,

        //   Report ID (1)
        0x85, REPORT_ID_KEYBOARD.toByte(),

        //   Usage Page (Keyboard/Key Codes)
        0x05, 0x07,

        //   Usage Minimum (Left Control = 0xE0)
        0x19, 0xE0,

        //   Usage Maximum (Right GUI = 0xE7)
        0x29, 0xE7,

        //   Logical Minimum (0)
        0x15, 0x00,

        //   Logical Maximum (1)
        0x25, 0x01,

        //   Report Size (1 bit)
        0x75, 0x01,

        //   Report Count (8)
        0x95, 0x08,

        //   Input (Data, Variable, Absolute) -> modifier byte
        0x81, 0x02,

        //   Report Count (1)
        0x95, 0x01,

        //   Report Size (8 bits)
        0x75, 0x08,

        //   Input (Constant) -> reserved byte
        0x81, 0x01,

        //   Report Count (6)
        0x95, 0x06,

        //   Report Size (8 bits)
        0x75, 0x08,

        //   Logical Minimum (0)
        0x15, 0x00,

        //   Logical Maximum (255)
        0x26, 0xFF.toByte(), 0x00,

        //   Input (Data, Array) -> 6 key codes
        0x81, 0x00,

        // End Collection
        0xC0
    )

    /**
     * Returns the report descriptor to pass to registerApp.
     */
    fun keyboardReportDescriptor(): ByteArray = KEYBOARD_REPORT_DESCRIPTOR

    /**
     * Build an 8-byte keyboard report.
     *
     * @param modifier modifier bitmask (usually one of the MOD_* constants)
     * @param keys up to 6 key codes to include
     * @return 8-byte report (modifier, reserved, keys padded with 0)
     */
    fun buildKeyboardReport(
        modifier: Byte = KeyMapper.MOD_NONE,
        vararg keys: Byte
    ): ByteArray {
        val report = ByteArray(8)
        report[0] = modifier
        report[1] = 0
        val count = minOf(keys.size, 6)
        for (i in 0 until count) {
            report[2 + i] = keys[i]
        }
        // bytes 2..7 beyond count remain 0
        return report
    }

    /**
     * Send a keyboard report to the device.
     *
     * IMPORTANT:
     *   - The `data` argument must NOT include the Report ID. The `id` parameter
     *     is the Report ID; Android sends it separately.
     *   - For modifier-only changes (e.g., shift), send a report with the modifier
     *     and no keys first.
     *   - To release all keys, send an all-zero report.
     */
    fun sendKeyboardReport(
        device: BluetoothDevice,
        hidDevice: BluetoothHidDevice,
        modifier: Byte = KeyMapper.MOD_NONE,
        vararg keys: Byte
    ): Boolean {
        val report = buildKeyboardReport(modifier, *keys)
        val ok = hidDevice.sendReport(device, REPORT_ID_KEYBOARD, report)
        if (!ok) {
            Log.w(TAG, "sendReport failed for report=${report.contentToString().toByteArray().toString(Charsets.UTF_8)} keys=${keys.contentToString()}")
        }
        return ok
    }

    /**
     * Send a key press (down).
     */
    fun keyDown(
        device: BluetoothDevice,
        hidDevice: BluetoothHidDevice,
        keyCode: Byte,
        modifier: Byte = KeyMapper.MOD_NONE
    ) {
        sendKeyboardReport(device, hidDevice, modifier, keyCode)
    }

    /**
     * Send a key release (all-zero report).
     */
    fun keyUp(
        device: BluetoothDevice,
        hidDevice: BluetoothHidDevice
    ) {
        sendKeyboardReport(device, hidDevice, KeyMapper.MOD_NONE)
    }

    /**
     * Release all keys for a given device (sends empty report).
     */
    fun releaseAll(device: BluetoothDevice, hidDevice: BluetoothHidDevice) {
        keyUp(device, hidDevice)
    }
}
