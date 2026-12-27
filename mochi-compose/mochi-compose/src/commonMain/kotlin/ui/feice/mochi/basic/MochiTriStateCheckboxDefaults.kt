// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.unit.Dp
import ui.feice.mochi.basic.parts.MinTouchTarget

/** 三态勾选圈和 [MochiCheckbox] 共用图形尺寸与 [MochiCheckboxDefaults.colors]。 */
public object MochiTriStateCheckboxDefaults {
    /** 独立操作时预留的最小触控区域。 */
    public val TouchSize: Dp = MinTouchTarget
}
