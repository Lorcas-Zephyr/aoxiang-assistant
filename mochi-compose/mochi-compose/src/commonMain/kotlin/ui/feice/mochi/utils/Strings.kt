// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.runtime.Composable

internal enum class MochiString {
    Back,
    Search,
    Clear,
    Cancel,
    Done,
    PreviousField,
    NextField,
    HidePassword,
    ShowPassword,
    RemoveLabel,
    MoreActions,
    DismissTip,
    Index,
    PageOf,
    Hours,
    Minutes,
    Seconds,
    Color,
    CustomThemeColor,
    CustomColor,
    ThemeColor,
    Close,
    Grid,
    Spectrum,
    Sliders,
    Opacity,
    Hue,
    Saturation,
    Chroma,
    Lightness,
    Red,
    Green,
    Blue,
    RecentColor,
    RevertInitialColor,
    HexColorValue,
    PreviousMonth,
    NextMonth,
    DismissToast,
    BackOneLevel,
    CloseRadialMenu,
    BackToParentMenu,
    CloseMenu,
    Menu,
    Submenu,
}

@Composable
internal expect fun stringResource(id: MochiString, vararg args: Any): String
