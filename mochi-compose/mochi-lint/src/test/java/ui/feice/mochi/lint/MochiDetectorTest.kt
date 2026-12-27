// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintResult
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.Severity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MochiDetectorTest {
    private fun check(source: String, vararg issues: Issue): TestLintResult = lint()
        .files(*MochiStubs.all, kotlin(source).indented())
        .issues(*issues)
        .allowMissingSdk()
        .run()

    private fun TestLintResult.expectOnly(id: String, count: Int, severity: Severity): TestLintResult = expectCount(count, severity)
        .expectContains(id)

    // 1. MochiNestedCard

    @Test
    fun nestedCard_flagsCardInsideCard() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListCard
            import ui.feice.mochi.list.MochiListSection
            import ui.feice.mochi.list.MochiListRow

            @Composable
            fun Screen() {
                MochiListSection(header = "Account") {
                    MochiListCard {
                        MochiListRow(title = "Name")
                    }
                }
            }
            """,
            MochiLayoutDetector.NESTED_CARD,
        ).expectOnly("MochiNestedCard", 1, Severity.WARNING)
    }

    @Test
    fun nestedCard_flagsCardInsideLazySection() {
        check(
            """
            package app
            import androidx.compose.foundation.lazy.LazyColumn
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListCard
            import ui.feice.mochi.list.mochiListSection

            @Composable
            fun Screen() {
                LazyColumn {
                    mochiListSection(key = "a") {
                        row("x") { MochiListCard { } }
                    }
                }
            }
            """,
            MochiLayoutDetector.NESTED_CARD,
        ).expectOnly("MochiNestedCard", 1, Severity.WARNING)
    }

    @Test
    fun nestedCard_siblingCardsAreClean() {
        check(
            """
            package app
            import androidx.compose.foundation.layout.Column
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListCard
            import ui.feice.mochi.list.MochiListSection

            @Composable
            fun Screen() {
                Column {
                    MochiListSection(header = "Account") { }
                    MochiListCard { }
                }
            }
            """,
            MochiLayoutDetector.NESTED_CARD,
        ).expectClean()
    }

    @Test
    fun nestedCard_suppressed() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListCard

            @Suppress("MochiNestedCard")
            @Composable
            fun Screen() {
                MochiListCard { MochiListCard { } }
            }
            """,
            MochiLayoutDetector.NESTED_CARD,
        ).expectClean()
    }

    // 2. MochiMultipleHeroButtons

    @Test
    fun multipleHero_flagsSecondHero() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.MochiHeroIconButton

            @Composable
            fun Player() {
                MochiHeroIconButton(onClick = {}) { }
                MochiHeroIconButton(onClick = {}) { }
            }
            """,
            MochiLayoutDetector.MULTIPLE_HERO_BUTTONS,
        ).expectOnly("MochiMultipleHeroButtons", 1, Severity.WARNING)
    }

    @Test
    fun multipleHero_singleHeroIsClean() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.MochiHeroIconButton
            import ui.feice.mochi.basic.MochiIconButton

            @Composable
            fun Player() {
                MochiIconButton(onClick = {}) { }
                MochiHeroIconButton(onClick = {}) { }
                MochiIconButton(onClick = {}) { }
            }
            """,
            MochiLayoutDetector.MULTIPLE_HERO_BUTTONS,
        ).expectClean()
    }

    // 3. MochiTooManyCards

    @Test
    fun tooManyCards_flagsFiveCards() {
        check(
            """
            package app
            import androidx.compose.foundation.layout.Column
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListCard
            import ui.feice.mochi.list.MochiListSection

            @Composable
            fun Dashboard() {
                Column {
                    MochiListSection(header = "A") { }
                    MochiListSection(header = "B") { }
                    MochiListCard { }
                    MochiListCard { }
                    MochiListCard { }
                }
            }
            """,
            MochiLayoutDetector.TOO_MANY_CARDS,
        ).expectOnly("MochiTooManyCards", 1, Severity.INFORMATIONAL)
    }

    @Test
    fun tooManyCards_fourCardsAreClean() {
        check(
            """
            package app
            import androidx.compose.foundation.layout.Column
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListCard

            @Composable
            fun Dashboard() {
                Column {
                    MochiListCard { }
                    MochiListCard { }
                    MochiListCard { }
                    MochiListCard { }
                }
            }
            """,
            MochiLayoutDetector.TOO_MANY_CARDS,
        ).expectClean()
    }

    // 4. MochiDotJoinedText

    @Test
    fun dotJoined_flagsMiddleDotInMochiAndTextCalls() {
        check(
            """
            package app
            import androidx.compose.material3.Text
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListRow

            @Composable
            fun Row(count: Int) {
                MochiListRow(title = "${'$'}count items · updated today")
                Text("Wi-Fi • Connected • 5G")
            }
            """,
            MochiTextDetector.DOT_JOINED_TEXT,
        ).expectOnly("MochiDotJoinedText", 2, Severity.WARNING)
    }

    @Test
    fun dotJoined_cleanWhenSplitOrNotMochi() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.list.MochiListRow

            fun log(message: String) {}

            @Composable
            fun Row(count: Int) {
                MochiListRow(title = "Downloads", value = "${'$'}count")
                log("a · b")
            }
            """,
            MochiTextDetector.DOT_JOINED_TEXT,
        ).expectClean()
    }

    // 5. MochiEmojiText

    @Test
    fun emoji_flagsEmojiInMochiText() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.Text
            import ui.feice.mochi.list.MochiListRow

            @Composable
            fun Header() {
                Text("Welcome back 👋")
                MochiListRow(title = "Done ✅")
            }
            """,
            MochiTextDetector.EMOJI_TEXT,
        ).expectOnly("MochiEmojiText", 2, Severity.WARNING)
    }

    @Test
    fun emoji_plainTextIsClean() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.Text

            @Composable
            fun Header() {
                Text("欢迎回来")
                Text("Storage: 12 GB of 64 GB")
            }
            """,
            MochiTextDetector.EMOJI_TEXT,
        ).expectClean()
    }

    // 6. MochiGradientBackground

    @Test
    fun gradient_flagsDirectAndLocalBrush() {
        check(
            """
            package app
            import androidx.compose.foundation.background
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Brush
            import androidx.compose.ui.graphics.Color
            import ui.feice.mochi.basic.Text

            fun direct(): Modifier = Modifier.background(Brush.verticalGradient(listOf(Color(0), Color(1))))

            fun viaLocal(): Modifier {
                val brush = Brush.linearGradient(listOf(Color(0), Color(1)))
                return Modifier.background(brush)
            }
            """,
            MochiGradientDetector.GRADIENT_BACKGROUND,
        ).expectOnly("MochiGradientBackground", 2, Severity.WARNING)
    }

    @Test
    fun gradient_cleanForSolidColorOrNonMochiFile() {
        check(
            """
            package app
            import androidx.compose.foundation.background
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color
            import ui.feice.mochi.basic.Text

            fun solid(): Modifier = Modifier.background(Color(0))
            """,
            MochiGradientDetector.GRADIENT_BACKGROUND,
        ).expectClean()
        check(
            """
            package app
            import androidx.compose.foundation.background
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Brush
            import androidx.compose.ui.graphics.Color

            fun noMochi(): Modifier = Modifier.background(Brush.verticalGradient(listOf(Color(0))))
            """,
            MochiGradientDetector.GRADIENT_BACKGROUND,
        ).expectClean()
    }

    // 7. MochiFullWidthButton

    @Test
    fun fullWidth_flagsFillMaxWidthModifier() {
        check(
            """
            package app
            import androidx.compose.foundation.layout.fillMaxWidth
            import androidx.compose.foundation.layout.padding
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.basic.MochiButton
            import ui.feice.mochi.basic.Text

            @Composable
            fun Save() {
                MochiButton(onClick = {}, modifier = Modifier.padding(16).fillMaxWidth()) { Text("Save track") }
            }
            """,
            MochiButtonDetector.FULL_WIDTH_BUTTON,
        ).expectOnly("MochiFullWidthButton", 1, Severity.INFORMATIONAL)
    }

    @Test
    fun fullWidth_naturalWidthIsClean() {
        check(
            """
            package app
            import androidx.compose.foundation.layout.fillMaxWidth
            import androidx.compose.foundation.layout.padding
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.basic.MochiButton
            import ui.feice.mochi.basic.MochiIconButton
            import ui.feice.mochi.basic.Text

            @Composable
            fun Save() {
                MochiButton(onClick = {}, modifier = Modifier.padding(16)) { Text("Save track") }
                MochiIconButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { }
            }
            """,
            MochiButtonDetector.FULL_WIDTH_BUTTON,
        ).expectClean()
    }

    // 8. MochiIconTextButton

    @Test
    fun iconText_flagsIconPlusText() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.MochiButton
            import ui.feice.mochi.basic.Text
            import ui.feice.mochi.icons.MochiLucideIcon

            @Composable
            fun Share() {
                MochiButton(onClick = {}) {
                    MochiLucideIcon("share")
                    Text("Share")
                }
            }
            """,
            MochiButtonDetector.ICON_TEXT_BUTTON,
        ).expectOnly("MochiIconTextButton", 1, Severity.INFORMATIONAL)
    }

    @Test
    fun iconText_textOnlyAndIconButtonAreClean() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.MochiButton
            import ui.feice.mochi.basic.MochiIconButton
            import ui.feice.mochi.basic.Text
            import ui.feice.mochi.icons.MochiLucideIcon

            @Composable
            fun Share() {
                MochiButton(onClick = {}) { Text("Export logs") }
                MochiIconButton(onClick = {}) { MochiLucideIcon("share", contentDescription = "Share") }
            }
            """,
            MochiButtonDetector.ICON_TEXT_BUTTON,
        ).expectClean()
    }

    @Test
    fun emojiDetection_codePoints() {
        assertTrue(MochiTextDetector.containsEmoji("🚀 Launch"))
        assertTrue(MochiTextDetector.containsEmoji("❤️"))
        assertFalse(MochiTextDetector.containsEmoji("中文 abc 123 → ©"))
        assertTrue(MochiTextDetector.isDotJoined("a · b"))
        assertFalse(MochiTextDetector.isDotJoined("a-b"))
    }
}
