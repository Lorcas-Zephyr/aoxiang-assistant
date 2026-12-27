// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

/**
 * Markdown 排版截图回归，与 src/androidUnitTest/screenshots 里的基准图逐像素比。
 * 有意调整外观后跑 ./gradlew :mochi-markdown:recordRoborazziDebug 重录基准，逐张核对差异再提交。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1400dp-xhdpi")
class MarkdownScreenshotTest {
    private companion object {
        // 抗锯齿在不同机器上差一两个像素不算回归
        val Options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f))

        val Sample = """
            # Notes 2.4

            Released on 20 December. Editing **works offline** and *two* sync problems are fixed.

            ## New

            - Search accepts several keywords
              - Exclude a word, such as `meeting -report`
              - Quote a phrase
            - Export a table as CSV

            9. Titles no longer lose the later change
            10. See the [full notes](https://example.com)

            > Update the server first.
            >
            > The first sync checks every note.

            ```shell
            notes-server backup --output ~/backups/notes-2026-12-20.tar.gz
            notes-server migrate
            ```

            ### Time for the first sync

            | Notes | 2.3 | 2.4 |
            |:--|--:|--:|
            | 500 | 12 s | 3 s |
            | 20000 | 7 min 6 s | 1 min 18 s |

            ---

            - [x] Offline editing on Windows
            - [ ] ~~Empty the trash daily~~ Keep it for 30 days
        """.trimIndent()

        val Rtl = """
            ## ملاحظات الإصدار

            - تحرير دون اتصال
              1. البحث بعدة كلمات

            > حدّث الخادم أولاً.

            | الاسم | العدد |
            |---|---|
            | ملاحظات | 12 |
        """.trimIndent()
    }

    @get:Rule val rule = createComposeRule()

    private fun capture(name: String, text: String, dark: Boolean = false, rtl: Boolean = false, fontScale: Float = 1f) {
        rule.setContent {
            MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    Box(Modifier.fillMaxWidth().background(MochiTheme.colorScheme.surface).padding(16.dp)) {
                        MochiMarkdown(text)
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("src/androidUnitTest/screenshots/$name-${if (dark) "dark" else "light"}.png", Options)
    }

    @Test fun markdownLight() = capture("markdown", Sample)

    @Test fun markdownDark() = capture("markdown", Sample, dark = true)

    @Test fun markdownRtl() = capture("markdown-rtl", Rtl, rtl = true)

    @Test fun markdownLargeFont() = capture("markdown-large-font", Rtl.lines().take(5).joinToString("\n"), rtl = true, fontScale = 1.8f)
}
