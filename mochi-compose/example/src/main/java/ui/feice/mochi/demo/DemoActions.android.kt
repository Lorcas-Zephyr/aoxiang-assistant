// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import ui.feice.mochi.basic.MochiBrowserState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucide

internal fun elapsedMillis() = SystemClock.elapsedRealtime()

@Composable
internal fun rememberDemoActions(): DemoActions {
    val context = LocalContext.current
    return remember(context) { DemoActions(context) }
}

internal class DemoActions(private val context: Context) {
    val version by lazy {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    @Composable
    fun avatar() = painterResource(R.drawable.avatar_feice)

    fun catalog() = MochiLucide.catalog(context)

    fun vector(name: String, style: MochiIconStyle, weight: FontWeight = FontWeight.Normal) =
        MochiLucide.vector(context, name, style, weight)

    fun copy(text: String): Boolean = try {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Mochi", text))
        clipboard != null
    } catch (_: SecurityException) {
        false
    }

    fun share(url: String, title: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        return runCatching { context.startActivity(Intent.createChooser(send, null)) }.isSuccess
    }

    fun openArticle(browser: MochiBrowserState, url: String, title: String, html: String): Boolean {
        browser.openHtml(html = html, baseUrl = url, title = title)
        return true
    }
}

internal const val SupportsWebPreview = true
