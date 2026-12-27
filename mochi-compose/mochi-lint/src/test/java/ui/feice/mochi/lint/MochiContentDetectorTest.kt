// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintResult
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.detector.api.Issue
import org.junit.Test

class MochiContentDetectorTest {
    private fun check(source: String, issue: Issue): TestLintResult = lint()
        .files(*MochiStubs.all, *MochiStubs.animations, kotlin(source).indented())
        .issues(issue)
        .allowMissingSdk()
        .run()

    @Test
    fun instantIcon_flagsDirectAndSingleStatementBranches() {
        check(
            """
            package app
            import androidx.compose.material3.Icon
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.icons.MochiLucideIcon

            @Composable
            fun Play(playing: Boolean, play: String, pause: String) {
                if (playing) Icon(pause) else Icon(play)
                if (playing) {
                    MochiLucideIcon("pause")
                } else {
                    MochiLucideIcon("play")
                }
            }
            """,
            MochiContentDetector.INSTANT_ICON,
        ).expectWarningCount(2).expectContains("MochiInstantIcon")
    }

    @Test
    fun instantIcon_skipsMixedContentSameGlyphAndTransitions() {
        check(
            """
            package app
            import androidx.compose.animation.Crossfade
            import androidx.compose.material3.Icon
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.Text
            import ui.feice.mochi.effect.content.MochiMorphIcon

            @Composable
            fun Play(playing: Boolean) {
                MochiMorphIcon(if (playing) "pause" else "play")
                if (playing) Icon("pause") else Text("Play")
                if (playing) { Icon("pause"); Text("Stop") } else Icon("play")
                if (playing) Icon("play", "Start") else Icon("play", "Resume")
                Crossfade(playing) { if (it) Icon("pause") else Icon("play") }
            }
            """,
            MochiContentDetector.INSTANT_ICON,
        ).expectClean()
    }

    @Test
    fun instantIcon_ignoresOtherIconFunctions() {
        check(
            """
            package app

            fun Icon(id: Int) {}
            fun draw(on: Boolean) {
                if (on) Icon(1) else Icon(2)
            }
            """,
            MochiContentDetector.INSTANT_ICON,
        ).expectClean()
    }

    @Test
    fun instantCounter_flagsIntegerReferencesInText() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.Text

            @Composable
            fun Count(count: Int, total: Long) {
                Text(count.toString())
                androidx.compose.material3.Text(text = total.toString())
            }
            """,
            MochiContentDetector.INSTANT_COUNTER,
        ).expectWarningCount(2).expectContains("MochiInstantCounter")
    }

    @Test
    fun instantCounter_skipsLiteralsFormattingAndOtherTypes() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import ui.feice.mochi.basic.Text
            import ui.feice.mochi.effect.content.MochiCounterText

            const val LIMIT = 5

            @Composable
            fun Count(count: Int, enabled: Boolean, name: String) {
                MochiCounterText(count.toLong())
                Text(42.toString())
                Text(LIMIT.toString())
                Text(name.toString())
                Text(enabled.toString())
                Text("Total " + count.toString())
                Text(count.toString(16))
            }
            """,
            MochiContentDetector.INSTANT_COUNTER,
        ).expectClean()
    }

    @Test
    fun instantCounter_skipsExistingTransitionAndUnrelatedText() {
        check(
            """
            package app
            import androidx.compose.animation.Crossfade
            import androidx.compose.runtime.Composable

            fun Text(text: String) {}
            @Composable
            fun Count(count: Int) {
                Text(count.toString())
                Crossfade(count) { androidx.compose.material3.Text(count.toString()) }
            }
            """,
            MochiContentDetector.INSTANT_COUNTER,
        ).expectClean()
    }

    @Test
    fun doubleSizeAnimation_flagsTextModifierAndOnlyChild() {
        check(
            """
            package app
            import androidx.compose.animation.animateContentSize
            import androidx.compose.foundation.layout.Box
            import androidx.compose.foundation.layout.Column
            import androidx.compose.foundation.layout.padding
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.effect.content.MochiBlurText
            import ui.feice.mochi.effect.content.MochiCounterText

            @Composable
            fun Count(count: Long) {
                Box(Modifier.animateContentSize().padding(4)) { MochiCounterText(count) }
                Column(modifier = Modifier.animateContentSize()) { MochiBlurText("Hello") }
                MochiCounterText(count, modifier = Modifier.padding(8).animateContentSize())
            }
            """,
            MochiContentDetector.DOUBLE_SIZE_ANIMATION,
        ).expectWarningCount(3).expectContains("MochiDoubleSizeAnimation")
    }

    @Test
    fun doubleSizeAnimation_skipsSiblingsAndNestedLayouts() {
        check(
            """
            package app
            import androidx.compose.animation.animateContentSize
            import androidx.compose.foundation.layout.Box
            import androidx.compose.foundation.layout.Column
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.basic.Text
            import ui.feice.mochi.effect.content.MochiBlurText
            import ui.feice.mochi.effect.content.MochiCounterText

            @Composable
            fun Count(count: Long) {
                Box { MochiCounterText(count) }
                Column(Modifier.animateContentSize()) {
                    Text("Unread")
                    MochiCounterText(count)
                }
                Box(Modifier.animateContentSize()) { Box { MochiBlurText("Hello") } }
                Text("Total", modifier = Modifier.animateContentSize())
            }
            """,
            MochiContentDetector.DOUBLE_SIZE_ANIMATION,
        ).expectClean()
    }

    @Test
    fun doubleSizeAnimation_ignoresUnrelatedModifier() {
        check(
            """
            package app
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.effect.content.MochiBlurText

            fun Modifier.animateContentSize(): Modifier = this

            @Composable
            fun Name() {
                MochiBlurText("Name", modifier = Modifier.animateContentSize())
            }
            """,
            MochiContentDetector.DOUBLE_SIZE_ANIMATION,
        ).expectClean()
    }

    @Test
    fun contentChecks_handleValueClassMangledBytecodeNames() {
        val mangledStubs = arrayOf(
            kotlin(
                """
                package ui.feice.mochi.icons
                import androidx.compose.runtime.Composable

                @JvmName("MochiLucideIcon-abc1234")
                @Composable
                fun MochiLucideIcon(name: String, tint: Long) {}
                """,
            ).indented(),
            kotlin(
                """
                package ui.feice.mochi.basic
                import androidx.compose.runtime.Composable

                @JvmName("Text-EHcNGM8")
                @Composable
                fun Text(text: String, color: Long) {}
                """,
            ).indented(),
            kotlin(
                """
                package ui.feice.mochi.effect.content
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.Modifier

                @JvmName("MochiCounterText-FU0evQE")
                @Composable
                fun MochiCounterText(value: Long, color: Long, modifier: Modifier = Modifier) {}
                """,
            ).indented(),
        )
        lint()
            .files(
                *MochiStubs.all,
                *MochiStubs.animations,
                *mangledStubs,
                kotlin(
                    """
                    package app
                    import androidx.compose.animation.animateContentSize
                    import androidx.compose.runtime.Composable
                    import androidx.compose.ui.Modifier
                    import ui.feice.mochi.basic.Text
                    import ui.feice.mochi.effect.content.MochiCounterText
                    import ui.feice.mochi.icons.MochiLucideIcon

                    @Composable
                    fun Status(playing: Boolean, count: Int) {
                        if (playing) MochiLucideIcon("pause", 0L) else MochiLucideIcon("play", 0L)
                        Text(count.toString(), 0L)
                        MochiCounterText(count.toLong(), 0L, modifier = Modifier.animateContentSize())
                    }
                    """,
                ).indented(),
            )
            .issues(
                MochiContentDetector.INSTANT_ICON,
                MochiContentDetector.INSTANT_COUNTER,
                MochiContentDetector.DOUBLE_SIZE_ANIMATION,
            )
            .allowMissingSdk()
            .run()
            .expectWarningCount(3)
            .expectContains("MochiInstantIcon")
            .expectContains("MochiInstantCounter")
            .expectContains("MochiDoubleSizeAnimation")
    }
}
