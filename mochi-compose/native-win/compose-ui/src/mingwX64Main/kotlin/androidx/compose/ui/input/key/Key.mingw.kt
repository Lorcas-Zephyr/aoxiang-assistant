// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.ui.input.key

/**
 * Windows (Win32 Virtual-Key) implementation of [Key] for `mingwX64`.
 *
 * Uses standard Win32 `VK_*` codes for mapped hardware keys and negative sentinel IDs
 * for Android/TV-only keys that have no Win32 equivalent.
 */
actual value class Key(val keyCode: Long) {
    actual companion object {
        actual val Unknown: Key = Key(-1)

        @Deprecated(
            "`Key.Home` was mapped to the keyboard \"Home\" key in error. It is meant to be the" +
                " \"system\" home key on Android, and should never be delivered to applications. " +
                "For the keyboard \"Home\" key use `Key.MoveHome`. For the Android system " +
                "\"Home\" key (unlikely to be needed), use `Key.SystemHome`",
            level = DeprecationLevel.ERROR,
        )
        actual val Home: Key = Key(0x24) // VK_HOME
        actual val SystemHome: Key = Key(-1000000207)

        // Directional arrows
        actual val DirectionUp: Key = Key(0x26) // VK_UP
        actual val DirectionDown: Key = Key(0x28) // VK_DOWN
        actual val DirectionLeft: Key = Key(0x25) // VK_LEFT
        actual val DirectionRight: Key = Key(0x27) // VK_RIGHT

        // Top-row digits '0'..'9'
        actual val Zero: Key = Key(0x30)
        actual val One: Key = Key(0x31)
        actual val Two: Key = Key(0x32)
        actual val Three: Key = Key(0x33)
        actual val Four: Key = Key(0x34)
        actual val Five: Key = Key(0x35)
        actual val Six: Key = Key(0x36)
        actual val Seven: Key = Key(0x37)
        actual val Eight: Key = Key(0x38)
        actual val Nine: Key = Key(0x39)

        actual val Minus: Key = Key(0xBD) // VK_OEM_MINUS
        actual val Equals: Key = Key(0xBB) // VK_OEM_PLUS

        // Letters 'A'..'Z'
        actual val A: Key = Key(0x41)
        actual val B: Key = Key(0x42)
        actual val C: Key = Key(0x43)
        actual val D: Key = Key(0x44)
        actual val E: Key = Key(0x45)
        actual val F: Key = Key(0x46)
        actual val G: Key = Key(0x47)
        actual val H: Key = Key(0x48)
        actual val I: Key = Key(0x49)
        actual val J: Key = Key(0x4A)
        actual val K: Key = Key(0x4B)
        actual val L: Key = Key(0x4C)
        actual val M: Key = Key(0x4D)
        actual val N: Key = Key(0x4E)
        actual val O: Key = Key(0x4F)
        actual val P: Key = Key(0x50)
        actual val Q: Key = Key(0x51)
        actual val R: Key = Key(0x52)
        actual val S: Key = Key(0x53)
        actual val T: Key = Key(0x54)
        actual val U: Key = Key(0x55)
        actual val V: Key = Key(0x56)
        actual val W: Key = Key(0x57)
        actual val X: Key = Key(0x58)
        actual val Y: Key = Key(0x59)
        actual val Z: Key = Key(0x5A)

        // Punctuation & modifiers
        actual val Comma: Key = Key(0xBC) // VK_OEM_COMMA
        actual val Period: Key = Key(0xBE) // VK_OEM_PERIOD
        actual val AltLeft: Key = Key(0xA4) // VK_LMENU
        actual val AltRight: Key = Key(0xA5) // VK_RMENU
        actual val ShiftLeft: Key = Key(0xA0) // VK_LSHIFT
        actual val ShiftRight: Key = Key(0xA1) // VK_RSHIFT
        actual val Tab: Key = Key(0x09) // VK_TAB
        actual val Spacebar: Key = Key(0x20) // VK_SPACE
        actual val Enter: Key = Key(0x0D) // VK_RETURN
        actual val Backspace: Key = Key(0x08) // VK_BACK
        actual val Delete: Key = Key(0x2E) // VK_DELETE
        actual val Escape: Key = Key(0x1B) // VK_ESCAPE
        actual val CtrlLeft: Key = Key(0xA2) // VK_LCONTROL
        actual val CtrlRight: Key = Key(0xA3) // VK_RCONTROL
        actual val CapsLock: Key = Key(0x14) // VK_CAPITAL
        actual val ScrollLock: Key = Key(0x91) // VK_SCROLL
        actual val MetaLeft: Key = Key(0x5B) // VK_LWIN
        actual val MetaRight: Key = Key(0x5C) // VK_RWIN
        actual val PrintScreen: Key = Key(0x2C) // VK_SNAPSHOT
        actual val Insert: Key = Key(0x2D) // VK_INSERT
        actual val Grave: Key = Key(0xC0) // VK_OEM_3
        actual val LeftBracket: Key = Key(0xDB) // VK_OEM_4
        actual val RightBracket: Key = Key(0xDD) // VK_OEM_6
        actual val Slash: Key = Key(0xBF) // VK_OEM_2
        actual val Backslash: Key = Key(0xDC) // VK_OEM_5
        actual val Semicolon: Key = Key(0xBA) // VK_OEM_1
        actual val Apostrophe: Key = Key(0xDE) // VK_OEM_7
        actual val PageUp: Key = Key(0x21) // VK_PRIOR
        actual val PageDown: Key = Key(0x22) // VK_NEXT

        // Function keys
        actual val F1: Key = Key(0x70)
        actual val F2: Key = Key(0x71)
        actual val F3: Key = Key(0x72)
        actual val F4: Key = Key(0x73)
        actual val F5: Key = Key(0x74)
        actual val F6: Key = Key(0x75)
        actual val F7: Key = Key(0x76)
        actual val F8: Key = Key(0x77)
        actual val F9: Key = Key(0x78)
        actual val F10: Key = Key(0x79)
        actual val F11: Key = Key(0x7A)
        actual val F12: Key = Key(0x7B)

        // Numpad
        actual val NumLock: Key = Key(0x90) // VK_NUMLOCK
        actual val NumPad0: Key = Key(0x60)
        actual val NumPad1: Key = Key(0x61)
        actual val NumPad2: Key = Key(0x62)
        actual val NumPad3: Key = Key(0x63)
        actual val NumPad4: Key = Key(0x64)
        actual val NumPad5: Key = Key(0x65)
        actual val NumPad6: Key = Key(0x66)
        actual val NumPad7: Key = Key(0x67)
        actual val NumPad8: Key = Key(0x68)
        actual val NumPad9: Key = Key(0x69)
        actual val NumPadDivide: Key = Key(0x6F) // VK_DIVIDE
        actual val NumPadMultiply: Key = Key(0x6A) // VK_MULTIPLY
        actual val NumPadSubtract: Key = Key(0x6D) // VK_SUBTRACT
        actual val NumPadAdd: Key = Key(0x6B) // VK_ADD
        actual val NumPadDot: Key = Key(0x6E) // VK_DECIMAL
        actual val NumPadEnter: Key = Key(0x1000D) // Extended VK_RETURN

        actual val MoveHome: Key = Key(0x24) // VK_HOME
        actual val MoveEnd: Key = Key(0x23) // VK_END

        // Media & Browser keys mapped to Win32 VK_* where available
        actual val VolumeUp: Key = Key(0xAF) // VK_VOLUME_UP
        actual val VolumeDown: Key = Key(0xAE) // VK_VOLUME_DOWN
        actual val VolumeMute: Key = Key(0xAD) // VK_VOLUME_MUTE
        actual val MediaNext: Key = Key(0xB0) // VK_MEDIA_NEXT_TRACK
        actual val MediaPrevious: Key = Key(0xB1) // VK_MEDIA_PREV_TRACK
        actual val MediaStop: Key = Key(0xB2) // VK_MEDIA_STOP
        actual val MediaPlayPause: Key = Key(0xB3) // VK_MEDIA_PLAY_PAUSE
        actual val Menu: Key = Key(0x5D) // VK_APPS
        actual val Help: Key = Key(0x2F) // VK_HELP
        actual val Sleep: Key = Key(0x5F) // VK_SLEEP
        actual val Clear: Key = Key(0x0C) // VK_CLEAR
        actual val Break: Key = Key(0x13) // VK_PAUSE

        // Non-Win32 / Android / TV sentinel keys
        actual val SoftLeft: Key = Key(-1000000001)
        actual val SoftRight: Key = Key(-1000000002)
        actual val Back: Key = Key(-1000000003)
        actual val NavigatePrevious: Key = Key(-1000000004)
        actual val NavigateNext: Key = Key(-1000000005)
        actual val NavigateIn: Key = Key(-1000000006)
        actual val NavigateOut: Key = Key(-1000000007)
        actual val SystemNavigationUp: Key = Key(-1000000008)
        actual val SystemNavigationDown: Key = Key(-1000000009)
        actual val SystemNavigationLeft: Key = Key(-1000000010)
        actual val SystemNavigationRight: Key = Key(-1000000011)
        actual val Call: Key = Key(-1000000012)
        actual val EndCall: Key = Key(-1000000013)
        actual val DirectionCenter: Key = Key(-1000000014)
        actual val DirectionUpLeft: Key = Key(-1000000015)
        actual val DirectionDownLeft: Key = Key(-1000000016)
        actual val DirectionUpRight: Key = Key(-1000000017)
        actual val DirectionDownRight: Key = Key(-1000000018)
        actual val Power: Key = Key(-1000000021)
        actual val Camera: Key = Key(-1000000022)
        actual val Symbol: Key = Key(-1000000024)
        actual val Browser: Key = Key(-1000000025)
        actual val Envelope: Key = Key(-1000000026)
        actual val Function: Key = Key(-1000000027)
        actual val Number: Key = Key(-1000000031)
        actual val HeadsetHook: Key = Key(-1000000032)
        actual val Focus: Key = Key(-1000000033)
        actual val Notification: Key = Key(-1000000035)
        actual val Search: Key = Key(-1000000036)
        actual val PictureSymbols: Key = Key(-1000000037)
        actual val SwitchCharset: Key = Key(-1000000038)
        actual val ButtonA: Key = Key(-1000000039)
        actual val ButtonB: Key = Key(-1000000040)
        actual val ButtonC: Key = Key(-1000000041)
        actual val ButtonX: Key = Key(-1000000042)
        actual val ButtonY: Key = Key(-1000000043)
        actual val ButtonZ: Key = Key(-1000000044)
        actual val ButtonL1: Key = Key(-1000000045)
        actual val ButtonR1: Key = Key(-1000000046)
        actual val ButtonL2: Key = Key(-1000000047)
        actual val ButtonR2: Key = Key(-1000000048)
        actual val ButtonThumbLeft: Key = Key(-1000000049)
        actual val ButtonThumbRight: Key = Key(-1000000050)
        actual val ButtonStart: Key = Key(-1000000051)
        actual val ButtonSelect: Key = Key(-1000000052)
        actual val ButtonMode: Key = Key(-1000000053)
        actual val Button1: Key = Key(-1000000054)
        actual val Button2: Key = Key(-1000000055)
        actual val Button3: Key = Key(-1000000056)
        actual val Button4: Key = Key(-1000000057)
        actual val Button5: Key = Key(-1000000058)
        actual val Button6: Key = Key(-1000000059)
        actual val Button7: Key = Key(-1000000060)
        actual val Button8: Key = Key(-1000000061)
        actual val Button9: Key = Key(-1000000062)
        actual val Button10: Key = Key(-1000000063)
        actual val Button11: Key = Key(-1000000064)
        actual val Button12: Key = Key(-1000000065)
        actual val Button13: Key = Key(-1000000066)
        actual val Button14: Key = Key(-1000000067)
        actual val Button15: Key = Key(-1000000068)
        actual val Button16: Key = Key(-1000000069)
        actual val Forward: Key = Key(-1000000070)
        actual val MediaPlay: Key = Key(-1000000071)
        actual val MediaPause: Key = Key(-1000000072)
        actual val MediaRecord: Key = Key(-1000000075)
        actual val MediaRewind: Key = Key(-1000000078)
        actual val MediaFastForward: Key = Key(-1000000079)
        actual val MediaClose: Key = Key(-1000000080)
        actual val MediaAudioTrack: Key = Key(-1000000081)
        actual val MediaEject: Key = Key(-1000000082)
        actual val MediaTopMenu: Key = Key(-1000000083)
        actual val MediaSkipForward: Key = Key(-1000000084)
        actual val MediaSkipBackward: Key = Key(-1000000085)
        actual val MediaStepForward: Key = Key(-1000000086)
        actual val MediaStepBackward: Key = Key(-1000000087)
        actual val MicrophoneMute: Key = Key(-1000000088)
        actual val Info: Key = Key(-1000000090)
        actual val ChannelUp: Key = Key(-1000000091)
        actual val ChannelDown: Key = Key(-1000000092)
        actual val ZoomIn: Key = Key(-1000000093)
        actual val ZoomOut: Key = Key(-1000000094)
        actual val Tv: Key = Key(-1000000095)
        actual val Window: Key = Key(-1000000096)
        actual val Guide: Key = Key(-1000000097)
        actual val Dvr: Key = Key(-1000000098)
        actual val Bookmark: Key = Key(-1000000099)
        actual val Captions: Key = Key(-1000000100)
        actual val Settings: Key = Key(-1000000101)
        actual val TvPower: Key = Key(-1000000102)
        actual val TvInput: Key = Key(-1000000103)
        actual val SetTopBoxPower: Key = Key(-1000000104)
        actual val SetTopBoxInput: Key = Key(-1000000105)
        actual val AvReceiverPower: Key = Key(-1000000106)
        actual val AvReceiverInput: Key = Key(-1000000107)
        actual val ProgramRed: Key = Key(-1000000108)
        actual val ProgramGreen: Key = Key(-1000000109)
        actual val ProgramYellow: Key = Key(-1000000110)
        actual val ProgramBlue: Key = Key(-1000000111)
        actual val AppSwitch: Key = Key(-1000000112)
        actual val LanguageSwitch: Key = Key(-1000000113)
        actual val MannerMode: Key = Key(-1000000114)
        actual val Toggle2D3D: Key = Key(-1000000125)
        actual val Contacts: Key = Key(-1000000126)
        actual val Calendar: Key = Key(-1000000127)
        actual val Music: Key = Key(-1000000128)
        actual val Calculator: Key = Key(-1000000129)
        actual val ZenkakuHankaru: Key = Key(-1000000130)
        actual val Eisu: Key = Key(-1000000131)
        actual val Muhenkan: Key = Key(-1000000132)
        actual val Henkan: Key = Key(-1000000133)
        actual val KatakanaHiragana: Key = Key(-1000000134)
        actual val Yen: Key = Key(-1000000135)
        actual val Ro: Key = Key(-1000000136)
        actual val Kana: Key = Key(-1000000137)
        actual val Assist: Key = Key(-1000000138)
        actual val BrightnessDown: Key = Key(-1000000139)
        actual val BrightnessUp: Key = Key(-1000000140)
        actual val WakeUp: Key = Key(-1000000142)
        actual val SoftSleep: Key = Key(-1000000143)
        actual val Pairing: Key = Key(-1000000144)
        actual val LastChannel: Key = Key(-1000000145)
        actual val TvDataService: Key = Key(-1000000146)
        actual val VoiceAssist: Key = Key(-1000000147)
        actual val TvRadioService: Key = Key(-1000000148)
        actual val TvTeletext: Key = Key(-1000000149)
        actual val TvNumberEntry: Key = Key(-1000000150)
        actual val TvTerrestrialAnalog: Key = Key(-1000000151)
        actual val TvTerrestrialDigital: Key = Key(-1000000152)
        actual val TvSatellite: Key = Key(-1000000153)
        actual val TvSatelliteBs: Key = Key(-1000000154)
        actual val TvSatelliteCs: Key = Key(-1000000155)
        actual val TvSatelliteService: Key = Key(-1000000156)
        actual val TvNetwork: Key = Key(-1000000157)
        actual val TvAntennaCable: Key = Key(-1000000158)
        actual val TvInputHdmi1: Key = Key(-1000000159)
        actual val TvInputHdmi2: Key = Key(-1000000160)
        actual val TvInputHdmi3: Key = Key(-1000000161)
        actual val TvInputHdmi4: Key = Key(-1000000162)
        actual val TvInputComposite1: Key = Key(-1000000163)
        actual val TvInputComposite2: Key = Key(-1000000164)
        actual val TvInputComponent1: Key = Key(-1000000165)
        actual val TvInputComponent2: Key = Key(-1000000166)
        actual val TvInputVga1: Key = Key(-1000000167)
        actual val TvAudioDescription: Key = Key(-1000000168)
        actual val TvAudioDescriptionMixingVolumeUp: Key = Key(-1000000169)
        actual val TvAudioDescriptionMixingVolumeDown: Key = Key(-1000000170)
        actual val TvZoomMode: Key = Key(-1000000171)
        actual val TvContentsMenu: Key = Key(-1000000172)
        actual val TvMediaContextMenu: Key = Key(-1000000173)
        actual val TvTimerProgramming: Key = Key(-1000000174)
        actual val StemPrimary: Key = Key(-1000000175)
        actual val Stem1: Key = Key(-1000000176)
        actual val Stem2: Key = Key(-1000000177)
        actual val Stem3: Key = Key(-1000000178)
        actual val AllApps: Key = Key(-1000000179)
        actual val Refresh: Key = Key(-1000000180)
        actual val ThumbsUp: Key = Key(-1000000181)
        actual val ThumbsDown: Key = Key(-1000000182)
        actual val ProfileSwitch: Key = Key(-1000000183)
        actual val Plus: Key = Key(-1000000185)
        actual val Multiply: Key = Key(-1000000186)
        actual val Pound: Key = Key(-1000000187)
        actual val Cut: Key = Key(-1000000188)
        actual val Copy: Key = Key(-1000000189)
        actual val Paste: Key = Key(-1000000190)
        actual val At: Key = Key(-1000000192)
        actual val NumPadComma: Key = Key(-1000000194)
        actual val NumPadEquals: Key = Key(-1000000195)
        actual val NumPadLeftParenthesis: Key = Key(-1000000196)
        actual val NumPadRightParenthesis: Key = Key(-1000000197)
        actual val NumPadDirectionUp: Key = Key(-1000000198)
        actual val NumPadDirectionDown: Key = Key(-1000000199)
        actual val NumPadDirectionLeft: Key = Key(-1000000200)
        actual val NumPadDirectionRight: Key = Key(-1000000201)
        actual val NumPadMoveHome: Key = Key(-1000000202)
        actual val NumPadMoveEnd: Key = Key(-1000000203)
        actual val NumPadPageUp: Key = Key(-1000000204)
        actual val NumPadPageDown: Key = Key(-1000000205)
        actual val NumPadInsert: Key = Key(-1000000206)
        actual val NumPadDelete: Key = Key(-1000000208)
    }

    actual override fun toString(): String = "Key keyCode: $keyCode"
}
