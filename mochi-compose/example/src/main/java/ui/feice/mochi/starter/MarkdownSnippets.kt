// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:modifier-missing-check")

package ui.feice.mochi.starter

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.markdown.MochiMarkdown
import ui.feice.mochi.markdown.MochiMarkdownDocument
import ui.feice.mochi.markdown.mochiMarkdown
import ui.feice.mochi.markdown.parseMochiMarkdown

// Markdown 文档里的例子取自 snippet 标记之间，由 check_docs.py 核对是否一致。

// snippet: markdown
@Composable
fun ReleaseNotes() {
    MochiMarkdown("## 更新内容\n\n- 修复**同步失败**\n- 查看[完整说明](https://example.com)")
}
// end snippet

// snippet: markdown-lazy
@Composable
fun LicensePage(text: String) {
    val document by produceState<MochiMarkdownDocument?>(null, text) {
        value = withContext(Dispatchers.Default) { parseMochiMarkdown(text) }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        document?.let { mochiMarkdown(it) }
    }
}
// end snippet
