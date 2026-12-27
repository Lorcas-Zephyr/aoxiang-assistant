// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.runtime.Composable
import ui.feice.mochi.R as AndroidR

@Composable
internal actual fun stringResource(id: MochiString, vararg args: Any): String {
    val resource = when (id) {
        MochiString.Back -> AndroidR.string.mochi_back
        MochiString.Search -> AndroidR.string.mochi_search
        MochiString.Clear -> AndroidR.string.mochi_clear
        MochiString.Cancel -> AndroidR.string.mochi_cancel
        MochiString.Done -> AndroidR.string.mochi_done
        MochiString.PreviousField -> AndroidR.string.mochi_previous_field
        MochiString.NextField -> AndroidR.string.mochi_next_field
        MochiString.HidePassword -> AndroidR.string.mochi_hide_password
        MochiString.ShowPassword -> AndroidR.string.mochi_show_password
        MochiString.RemoveLabel -> AndroidR.string.mochi_remove_label
        MochiString.MoreActions -> AndroidR.string.mochi_more_actions
        MochiString.DismissTip -> AndroidR.string.mochi_dismiss_tip
        MochiString.Index -> AndroidR.string.mochi_index
        MochiString.PageOf -> AndroidR.string.mochi_page_of
        MochiString.Hours -> AndroidR.string.mochi_hours
        MochiString.Minutes -> AndroidR.string.mochi_minutes
        MochiString.Seconds -> AndroidR.string.mochi_seconds
        MochiString.Color -> AndroidR.string.mochi_color
        MochiString.CustomThemeColor -> AndroidR.string.mochi_custom_theme_color
        MochiString.CustomColor -> AndroidR.string.mochi_custom_color
        MochiString.ThemeColor -> AndroidR.string.mochi_theme_color
        MochiString.Close -> AndroidR.string.mochi_close
        MochiString.Grid -> AndroidR.string.mochi_grid
        MochiString.Spectrum -> AndroidR.string.mochi_spectrum
        MochiString.Sliders -> AndroidR.string.mochi_sliders
        MochiString.Opacity -> AndroidR.string.mochi_opacity
        MochiString.Hue -> AndroidR.string.mochi_hue
        MochiString.Saturation -> AndroidR.string.mochi_saturation
        MochiString.Chroma -> AndroidR.string.mochi_chroma
        MochiString.Lightness -> AndroidR.string.mochi_lightness
        MochiString.Red -> AndroidR.string.mochi_red
        MochiString.Green -> AndroidR.string.mochi_green
        MochiString.Blue -> AndroidR.string.mochi_blue
        MochiString.RecentColor -> AndroidR.string.mochi_recent_color
        MochiString.RevertInitialColor -> AndroidR.string.mochi_revert_initial_color
        MochiString.HexColorValue -> AndroidR.string.mochi_hex_color_value
        MochiString.PreviousMonth -> AndroidR.string.mochi_previous_month
        MochiString.NextMonth -> AndroidR.string.mochi_next_month
        MochiString.DismissToast -> AndroidR.string.mochi_dismiss_toast
        MochiString.BackOneLevel -> AndroidR.string.mochi_back_one_level
        MochiString.CloseRadialMenu -> AndroidR.string.mochi_close_radial_menu
        MochiString.BackToParentMenu -> AndroidR.string.mochi_back_to_parent_menu
        MochiString.CloseMenu -> AndroidR.string.mochi_close_menu
        MochiString.Menu -> AndroidR.string.mochi_menu
        MochiString.Submenu -> AndroidR.string.mochi_submenu
    }
    return androidx.compose.ui.res.stringResource(resource, *args)
}
