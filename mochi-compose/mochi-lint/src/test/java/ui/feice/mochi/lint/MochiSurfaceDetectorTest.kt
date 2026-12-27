// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintResult
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.detector.api.Issue
import org.junit.Test

class MochiSurfaceDetectorTest {
    private fun check(source: String, issue: Issue): TestLintResult = lint()
        .files(*MochiStubs.all, *MochiStubs.surfaces, kotlin(source).indented())
        .issues(issue)
        .allowMissingSdk()
        .run()

    @Test
    fun circularCorner_flagsShapeFactoryConstructorAndDrawing() {
        check(
            """
            package app
            import androidx.compose.foundation.shape.RoundedCornerShape
            import androidx.compose.ui.graphics.drawscope.DrawScope

            fun DrawScope.panel() {
                val pill = RoundedCornerShape(50)
                val card = RoundedCornerShape(12f)
                drawRoundRect(16f)
            }
            """,
            MochiSurfaceDetector.CIRCULAR_CORNER,
        ).expectWarningCount(3).expectContains("MochiCircularCorner")
    }

    @Test
    fun circularCorner_ignoresCirclesContinuousCornersAndUnrelatedFunctions() {
        check(
            """
            package app
            import androidx.compose.foundation.shape.CircleShape
            import ui.feice.mochi.shape.MochiRoundedRectangle

            fun drawRoundRect() {}
            fun RoundedCornerShape() {}
            fun panel() {
                val avatar = CircleShape
                val card = MochiRoundedRectangle(12f)
                drawRoundRect()
                RoundedCornerShape()
            }
            """,
            MochiSurfaceDetector.CIRCULAR_CORNER,
        ).expectClean()
    }

    @Test
    fun circularCorner_skipsSharedSamplesAndIconDrawing() {
        check(
            """
            package app
            import androidx.compose.foundation.shape.RoundedCornerShape
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.graphics.drawscope.DrawScope
            import ui.feice.mochi.theme.MochiIcon

            private val sample = RoundedCornerShape(36f)

            @Composable
            fun DrawScope.folder() {
                MochiIcon("folder") { drawRoundRect(2f) }
            }
            """,
            MochiSurfaceDetector.CIRCULAR_CORNER,
        ).expectClean()
    }

    @Test
    fun circularCorner_allowsShadowImplementation() {
        check(
            """
            package ui.feice.mochi.effect.shadow
            import androidx.compose.foundation.shape.RoundedCornerShape
            import androidx.compose.ui.graphics.drawscope.DrawScope

            fun DrawScope.shadow() {
                val mask = RoundedCornerShape(12f)
                drawRoundRect(12f)
            }
            """,
            MochiSurfaceDetector.CIRCULAR_CORNER,
        ).expectClean()
    }

    @Test
    fun defaultClickable_checksEachChainSeparately() {
        check(
            """
            package app
            import androidx.compose.foundation.clickable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.effect.glow.mochiPressGlow

            fun controls(state: Any, shape: Any) {
                Modifier.mochiPressGlow(state, shape)
                Modifier.clickable { Modifier.mochiPressGlow(state, shape) }
                Modifier.clickable(onClick = {})
            }
            """,
            MochiSurfaceDetector.DEFAULT_CLICKABLE,
        ).expectWarningCount(2).expectContains("MochiDefaultClickable")
    }

    @Test
    fun defaultClickable_acceptsExplicitIndicationAndPressFeedbackOnEitherSide() {
        check(
            """
            package app
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.indication
            import androidx.compose.foundation.layout.padding
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.effect.glow.mochiPressGlow
            import ui.feice.mochi.effect.glow.mochiPressIndication

            fun controls(state: Any, shape: Any) {
                Modifier.clickable(interactionSource = null, indication = null) {}
                Modifier.clickable(state, mochiPressIndication()) {}
                Modifier.clickable(state, null) {}
                Modifier.mochiPressGlow(state, shape).padding(8).clickable {}
                Modifier.clickable {}.mochiPressGlow(state, shape)
                Modifier.indication(state, mochiPressIndication()).clickable {}
            }
            """,
            MochiSurfaceDetector.DEFAULT_CLICKABLE,
        ).expectClean()
    }

    @Test
    fun defaultClickable_skipsDisabledAndUnrelatedClicks() {
        check(
            """
            package app
            import androidx.compose.foundation.clickable
            import androidx.compose.ui.Modifier

            class Link { fun clickable(block: () -> Unit) {} }
            fun controls() {
                Link().clickable {}
                Modifier.clickable(enabled = false) {}
            }
            """,
            MochiSurfaceDetector.DEFAULT_CLICKABLE,
        ).expectClean()
    }

    @Test
    fun surfaceChecks_handleValueClassMangledBytecodeNames() {
        val mangledStubs = arrayOf(
            kotlin(
                """
                package androidx.compose.foundation
                import androidx.compose.ui.Modifier

                @JvmName("clickable-O2vRcR0")
                fun Modifier.clickable(role: Int, enabled: Boolean = true, onClick: () -> Unit): Modifier = this
                """,
            ).indented(),
            kotlin(
                """
                package androidx.compose.foundation.shape

                @JvmName("RoundedCornerShape-0680j_4")
                fun RoundedCornerShape(size: Float): Any = Any()
                """,
            ).indented(),
            kotlin(
                """
                package ui.feice.mochi.effect.glow
                import androidx.compose.ui.Modifier

                @JvmName("mochiPressGlow-FafqE4s")
                fun Modifier.mochiPressGlow(state: Any): Modifier = this
                """,
            ).indented(),
        )
        lint()
            .files(
                *MochiStubs.all,
                *mangledStubs,
                kotlin(
                    """
                    package app
                    import androidx.compose.foundation.clickable
                    import androidx.compose.foundation.shape.RoundedCornerShape
                    import androidx.compose.ui.Modifier
                    import ui.feice.mochi.effect.glow.mochiPressGlow

                    fun screen(state: Any) {
                        val card = RoundedCornerShape(16f)
                        Modifier.clickable(0) {}
                        Modifier.mochiPressGlow(state).clickable(0) {}
                    }
                    """,
                ).indented(),
            )
            .issues(MochiSurfaceDetector.CIRCULAR_CORNER, MochiSurfaceDetector.DEFAULT_CLICKABLE)
            .allowMissingSdk()
            .run()
            .expectWarningCount(2)
            .expectContains("MochiCircularCorner")
            .expectContains("MochiDefaultClickable")
    }

    @Test
    fun listRowPress_flagsIndicatedClickableSelectableAndToggleableModifiers() {
        check(
            """
            package app
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.selection.selectable
            import androidx.compose.foundation.selection.toggleable
            import androidx.compose.foundation.selection.triStateToggleable
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.effect.glow.mochiPressIndication
            import ui.feice.mochi.list.MochiListButton
            import ui.feice.mochi.list.MochiListRow
            import ui.feice.mochi.list.MochiListSection

            @Composable
            fun settings(state: Any) {
                val indirect = Modifier.selectable(selected = true, indication = mochiPressIndication()) {}
                MochiListSection {
                    MochiListRow(title = "320 kbps", modifier = indirect)
                    MochiListRow(
                        title = "Select all",
                        modifier = Modifier.triStateToggleable(state = state, indication = mochiPressIndication()) {},
                    )
                    MochiListRow(
                        title = "Offline",
                        modifier = Modifier.toggleable(value = true, indication = mochiPressIndication()) {},
                    )
                    MochiListButton(
                        text = "Reset",
                        onClick = {},
                        modifier = Modifier.clickable(interactionSource = null, indication = mochiPressIndication()) {},
                    )
                }
            }
            """,
            MochiSurfaceDetector.LIST_ROW_PRESS,
        ).expectWarningCount(4).expectContains("MochiListRowPress")
    }

    @Test
    fun listRowPress_allowsBuiltInRowCallbacksAndNullIndication() {
        check(
            """
            package app
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.padding
            import androidx.compose.foundation.selection.selectable
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier
            import ui.feice.mochi.list.MochiListRow
            import ui.feice.mochi.list.MochiListSection

            @Composable
            fun settings() {
                MochiListSection {
                    MochiListRow(title = "320 kbps", onClick = {}, selected = true)
                    MochiListRow(title = "Offline", onClick = {}, toggleableState = Any())
                    MochiListRow(title = "Inset", modifier = Modifier.padding(4))
                    MochiListRow(title = "NoIndication", modifier = Modifier.selectable(selected = false, indication = null) {})
                    MochiListRow(title = "Disabled", modifier = Modifier.clickable(enabled = false) {})
                }
            }
            """,
            MochiSurfaceDetector.LIST_ROW_PRESS,
        ).expectClean()
    }
}
