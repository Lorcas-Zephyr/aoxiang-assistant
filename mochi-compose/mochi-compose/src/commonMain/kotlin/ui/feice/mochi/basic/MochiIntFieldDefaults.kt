// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

/** [MochiIntField] 的取值范围。 */
public object MochiIntFieldDefaults {
    /** 默认允许整个有符号 32 位整数范围。 */
    public val ValueRange: IntRange = Int.MIN_VALUE..Int.MAX_VALUE
}
