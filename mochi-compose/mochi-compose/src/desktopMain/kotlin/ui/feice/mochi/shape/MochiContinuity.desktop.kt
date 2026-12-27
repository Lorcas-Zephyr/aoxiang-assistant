// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

// Skia 可从多个线程请求轮廓，统一使用带锁的缓存。
internal actual fun isOutlineCacheOwner(): Boolean = false
