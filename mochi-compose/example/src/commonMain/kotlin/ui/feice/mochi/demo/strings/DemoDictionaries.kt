// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.strings

// 键是中文原文。英文与西班牙文两边的键必须一致，加词条时放进同名的一对文件。
internal val englishStrings by lazy {
    demoStringsCore + demoStringsControls + demoStringsEffects + demoStringsLists +
        demoStringsNavigation + demoStringsInputs + demoStringsAbout + demoStringsAdditions +
        demoStringsPagesA + demoStringsPagesB + demoStringsPagesC
}

internal val spanishStrings by lazy {
    spanishStringsCore + spanishStringsControls + spanishStringsEffects + spanishStringsLists +
        spanishStringsNavigation + spanishStringsInputs + spanishStringsAbout + spanishStringsAdditions +
        spanishStringsPagesA + spanishStringsPagesB + spanishStringsPagesC
}
