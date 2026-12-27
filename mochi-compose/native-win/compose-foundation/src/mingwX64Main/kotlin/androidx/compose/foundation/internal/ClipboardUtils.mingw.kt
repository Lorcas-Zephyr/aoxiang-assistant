// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package androidx.compose.foundation.internal

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.AnnotatedString

internal actual suspend fun ClipEntry.readText(): String? = getPlainText()

internal actual suspend fun ClipEntry.readAnnotatedString(): AnnotatedString? = getPlainText()?.let(::AnnotatedString)

internal actual fun AnnotatedString?.toClipEntry(): ClipEntry? = this?.let { ClipEntry.withPlainText(it.text) }

internal actual fun ClipEntry?.hasText(): Boolean = this?.getPlainText() != null

internal actual fun Clipboard.isReadSupported(): Boolean = true

internal actual fun Clipboard.isWriteSupported(): Boolean = true
