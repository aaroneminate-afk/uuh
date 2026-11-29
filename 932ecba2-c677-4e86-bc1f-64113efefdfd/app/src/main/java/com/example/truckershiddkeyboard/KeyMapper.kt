package com.example.truckershiddkeyboard

/**
 * Mapping from on-screen buttons to HID keyboard reports.
 *
 * Standard 8-byte keyboard report:
 *   byte 0: modifier bitmask
 *   byte 1: reserved (always 0)
 *   bytes 2..7: up to 6 key codes
 *
 * No Report ID byte is included in the data passed to sendReport.
 */
object KeyMapper {

    // ---------- Modifier bits ----------
    const val MOD_NONE: Byte = 0x00
    const val MOD_LCTRL: Byte = 0x01
    const val MOD_LSHIFT: Byte = 0x02
    const val MOD_LALT: Byte = 0x04
    const val MOD_LGUI: Byte = 0x08
    const val MOD_RCTRL: Byte = 0x10
    const val MOD_RSHIFT: Byte = 0x20
    const val MOD_RALT: Byte = 0x40
    const val MOD_RGUI: Byte = 0x80

    // ---------- Key codes (HID) ----------
    // Single stroke keys
    const val KEY_A: Byte = 0x04
    const val KEY_B: Byte = 0x05
    const val KEY_C: Byte = 0x06
    const val KEY_D: Byte = 0x07
    const val KEY_E: Byte = 0x08
    const val KEY_F: Byte = 0x09
    const val KEY_G: Byte = 0x0A
    const val KEY_H: Byte = 0x0B
    const val KEY_I: Byte = 0x0C
    const val KEY_J: Byte = 0x0D
    const val KEY_K: Byte = 0x0E
    const val KEY_L: Byte = 0x0F
    const val KEY_M: Byte = 0x10
    const val KEY_N: Byte = 0x11
    const val KEY_O: Byte = 0x12
    const val KEY_P: Byte = 0x13
    const val KEY_Q: Byte = 0x14
    const val KEY_R: Byte = 0x15
    const val KEY_S: Byte = 0x16
    const val KEY_T: Byte = 0x17
    const val KEY_U: Byte = 0x18
    const val KEY_V: Byte = 0x19
    const val KEY_W: Byte = 0x1A
    const val KEY_X: Byte = 0x1B
    const val KEY_Y: Byte = 0x1C
    const val KEY_Z: Byte = 0x1D

    // Numbers row
    const val KEY_1: Byte = 0x1E
    const val KEY_2: Byte = 0x1F
    const val KEY_3: Byte = 0x20
    const val KEY_4: Byte = 0x21
    const val KEY_5: Byte = 0x22
    const val KEY_6: Byte = 0x23
    const val KEY_7: Byte = 0x24
    const val KEY_8: Byte = 0x25
    const val KEY_9: Byte = 0x26
    const val KEY_0: Byte = 0x27

    // Top row
    const val KEY_ENTER: Byte = 0x28
    const val KEY_ESCAPE: Byte = 0x29
    const val KEY_BACKSPACE: Byte = 0x2A
    const val KEY_TAB: Byte = 0x2B
    const val KEY_SPACE: Byte = 0x2C
    const val KEY_MINUS: Byte = 0x2D
    const val KEY_EQUAL: Byte = 0x2E
    const val KEY_BRACKET_LEFT: Byte = 0x2F
    const val KEY_BRACKET_RIGHT: Byte = 0x30
    const val KEY_BACKSLASH: Byte = 0x31
    const val KEY_SEMICOLON: Byte = 0x33
    const val KEY_QUOTE: Byte = 0x34
    const val KEY_COMMA: Byte = 0x36
    const val KEY_PERIOD: Byte = 0x37
    const val KEY_SLASH: Byte = 0x38
    const val KEY_CAPSLOCK: Byte = 0x39

    // Arrow keys
    const val KEY_ARROW_LEFT: Byte = 0x50
    const val KEY_ARROW_UP: Byte = 0x52
    const val KEY_ARROW_RIGHT: Byte = 0x54
    const val KEY_ARROW_DOWN: Byte = 0x51

    // Numpad
    const val KEY_NUMPAD_0: Byte = 0x5C
    const val KEY_NUMPAD_1: Byte = 0x5D
    const val KEY_NUMPAD_3: Byte = 0x5F
    const val KEY_NUMPAD_5: Byte = 0x61
    const val KEY_NUMPAD_7: Byte = 0x63
    const val KEY_NUMPAD_8: Byte = 0x64
    const val KEY_NUMPAD_9: Byte = 0x65
    const val KEY_NUMPAD_DIV: Byte = 0x54
    const val KEY_NUMPAD_MULT: Byte = 0x55
    const val KEY_NUMPAD_SUB: Byte = 0x56
    const val KEY_NUMPAD_ADD: Byte = 0x57
    const val KEY_NUMPAD_ENTER: Byte = 0x58

    // System
    const val KEY_SCROLLLOCK: Byte = 0x37
    const val KEY_F1: Byte = 0x3A
    const val KEY_F2: Byte = 0x3B
    const val KEY_F3: Byte = 0x3C
    const val KEY_F4: Byte = 0x3D
    const val KEY_F5: Byte = 0x3E
    const val KEY_F6: Byte = 0x3F
    const val KEY_F7: Byte = 0x40
    const val KEY_F8: Byte = 0x41
    const val KEY_F10: Byte = 0x43

    // ---------- Truckers of Europe 2008 bindings ----------
    // Return a pair: (modifier, keycode). Use only one keycode per button for simplicity.
    fun bindFor(buttonId: String): Pair<Byte, Byte> = when (buttonId) {
        // Driving / Vehicle
        "throttle" -> KEY_W to MOD_NONE
        "brake" -> KEY_S to MOD_NONE
        "shiftUp" -> KEY_W to MOD_NONE   // treat shift up as W for tilt, or map to LShift
        "shiftDown" -> KEY_S to MOD_NONE
        "engine" -> KEY_E to MOD_NONE
        "parkingBrake" -> KEY_SPACE to MOD_NONE
        "exhaustBrake" -> KEY_B to MOD_NONE
        "retarderDown" -> KEY_SEMICOLON to MOD_NONE
        "retarderUp" -> KEY_QUOTE to MOD_NONE
        "cruise" -> KEY_C to MOD_NONE
        "dashboard" -> KEY_I to MOD_NONE

        // Shift as modifier (sent as modifier-only report before release)
        // We do NOT normally send shift by itself; instead shift is used as modifier for combos.
        "shiftUpMod" -> KEY_W to MOD_LSHIFT
        "shiftDownMod" -> KEY_S to MOD_RSHIFT

        // Lights / Signals
        "indicatorLeft" -> KEY_BRACKET_LEFT to MOD_NONE
        "indicatorRight" -> KEY_BRACKET_RIGHT to MOD_NONE
        "hazard" -> KEY_F to MOD_NONE
        "lightModes" -> KEY_L to MOD_NONE
        "highBeams" -> KEY_K to MOD_NONE
        "beacon" -> KEY_O to MOD_NONE
        "lightHorn" -> KEY_J to MOD_NONE

        // Horns / Wipers
        "horn" -> KEY_H to MOD_NONE
        "airHorn" -> KEY_N to MOD_NONE
        "wipers" -> KEY_P to MOD_NONE

        // Camera views
        "cam1" -> KEY_1 to MOD_NONE
        "cam2" -> KEY_2 to MOD_NONE
        "cam3" -> KEY_3 to MOD_NONE
        "cam4" -> KEY_4 to MOD_NONE
        "cam5" -> KEY_5 to MOD_NONE
        "cam6" -> KEY_6 to MOD_NONE
        "cam7" -> KEY_7 to MOD_NONE
        "cam8" -> KEY_8 to MOD_NONE
        "cam9" -> KEY_9 to MOD_NONE

        // Rotate camera: right mouse button is not a keyboard key; use numpad 0/.
        // We map rotate to numpad keys for keyboard access.
        "rotateCcw" -> KEY_NUMPAD_DIV to MOD_NONE
        "rotateCw" -> KEY_NUMPAD_MULT to MOD_NONE

        // Numpad helpers
        "numpad0" -> KEY_NUMPAD_0 to MOD_NONE
        "numpad1" -> KEY_NUMPAD_1 to MOD_NONE
        "numpad3" -> KEY_NUMPAD_3 to MOD_NONE
        "numpad5" -> KEY_NUMPAD_5 to MOD_NONE
        "numpad7" -> KEY_NUMPAD_7 to MOD_NONE
        "numpad8" -> KEY_NUMPAD_8 to MOD_NONE
        "numpad9" -> KEY_NUMPAD_9 to MOD_NONE
        "numpadDiv" -> KEY_NUMPAD_DIV to MOD_NONE
        "numpadMult" -> KEY_NUMPAD_MULT to MOD_NONE
        "numpadSub" -> KEY_NUMPAD_SUB to MOD_NONE
        "numpadAdd" -> KEY_NUMPAD_ADD to MOD_NONE

        // Route advisor / Misc
        "f1" -> KEY_F1 to MOD_NONE
        "f2" -> KEY_F2 to MOD_NONE
        "f3" -> KEY_F3 to MOD_NONE
        "f4" -> KEY_F4 to MOD_NONE
        "f5" -> KEY_F5 to MOD_NONE
        "f6" -> KEY_F6 to MOD_NONE
        "f7" -> KEY_F7 to MOD_NONE
        "f8" -> KEY_F8 to MOD_NONE

        "confirm" -> KEY_ENTER to MOD_NONE
        "trailer" -> KEY_T to MOD_NONE
        "audio" -> KEY_R to MOD_NONE
        "worldMap" -> KEY_M to MOD_NONE
        "garage" -> KEY_G to MOD_NONE
        "pause" -> KEY_ESCAPE to MOD_NONE
        "quickSave" -> KEY_SCROLLLOCK to MOD_NONE
        "screenshot" -> KEY_F10 to MOD_NONE

        "esc" -> KEY_ESCAPE to MOD_NONE
        "backspace" -> KEY_BACKSPACE to MOD_NONE
        "enter" -> KEY_ENTER to MOD_NONE

        // Steering: send A/D (or Left/Right arrows) depending on mode; handled by SteeringController.
        "steerLeft" -> KEY_A to MOD_NONE
        "steerRight" -> KEY_D to MOD_NONE
        "steerLeftArrow" -> KEY_ARROW_LEFT to MOD_NONE
        "steerRightArrow" -> KEY_ARROW_RIGHT to MOD_NONE

        else -> KEY_A to MOD_NONE
    }
}
