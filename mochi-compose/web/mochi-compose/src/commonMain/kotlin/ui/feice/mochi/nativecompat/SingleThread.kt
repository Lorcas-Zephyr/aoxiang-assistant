// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** 网页只有一个线程，读文件与解码都排在界面线程上。 */
@Suppress("UnusedReceiverParameter")
public val Dispatchers.IO: CoroutineDispatcher get() = Dispatchers.Default
