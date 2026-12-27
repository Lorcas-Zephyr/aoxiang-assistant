// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestFile
import com.android.tools.lint.checks.infrastructure.TestLintResult
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.checks.infrastructure.TestMode
import com.android.tools.lint.detector.api.Issue
import org.junit.Test

class MochiShadowDetectorTest {
    private fun check(vararg files: TestFile, issues: Array<Issue>): TestLintResult = lint()
        .files(*MochiStubs.all, *MochiStubs.surfaces, *MochiStubs.shadows, *files)
        .issues(*issues)
        .testModes(TestMode.DEFAULT)
        .allowMissingSdk()
        .run()

    @Test
    fun unauthorizedShadow_flagsNonAllowlistedLibraryAndAppComponents() {
        check(
            kotlin(
                "src/ui/feice/mochi/navigation/MochiNavigationRail.kt",
                """
                package ui.feice.mochi.navigation

                import androidx.compose.ui.graphics.Color
                import androidx.compose.ui.graphics.drawscope.DrawScope
                import ui.feice.mochi.effect.shadow.drawMochiShadow
                import ui.feice.mochi.theme.MochiTheme

                fun DrawScope.drawRailIndicator(rect: Any) {
                    val s = MochiTheme.shadows.contact.resolve(this, false)
                    drawMochiShadow(rect, 12f, s, Color(0xFF000000))
                }
                """,
            ).indented(),
            kotlin(
                "src/ui/feice/mochi/basic/MochiSegmentedControl.kt",
                """
                package ui.feice.mochi.basic

                import androidx.compose.ui.graphics.Color
                import androidx.compose.ui.graphics.drawscope.DrawScope
                import ui.feice.mochi.effect.shadow.drawMochiShadow
                import ui.feice.mochi.theme.MochiTheme

                fun DrawScope.drawSegmentThumb(rect: Any) {
                    val s = MochiTheme.shadows.contact.resolve(this, false)
                    drawMochiShadow(rect, 12f, s, Color(0xFF000000))
                }
                """,
            ).indented(),
            kotlin(
                "src/app/FeatureScreen.kt",
                """
                package app

                import androidx.compose.runtime.Composable
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.draw.shadow
                import ui.feice.mochi.list.MochiListCard

                @Composable
                fun FeatureScreen() {
                    MochiListCard(modifier = Modifier.shadow(6f)) {}
                }
                """,
            ).indented(),
            issues = arrayOf(MochiShadowDetector.UNAUTHORIZED_SHADOW),
        ).expectWarningCount(3).expectContains("MochiUnauthorizedShadow")
    }

    @Test
    fun unauthorizedShadow_allowsWhitelistedFloatingAndThumbFiles() {
        check(
            kotlin(
                "src/ui/feice/mochi/basic/MochiTabBar.kt",
                """
                package ui.feice.mochi.basic

                import androidx.compose.ui.graphics.Color
                import androidx.compose.ui.graphics.drawscope.DrawScope
                import ui.feice.mochi.effect.shadow.drawMochiShadow
                import ui.feice.mochi.theme.MochiTheme

                fun DrawScope.drawOuterPlate(rect: Any) {
                    drawMochiShadow(rect, 32f, MochiTheme.shadows.raised.resolve(this, false), Color(0xFF000000))
                }
                """,
            ).indented(),
            kotlin(
                "src/ui/feice/mochi/basic/parts/MochiThumb.kt",
                """
                package ui.feice.mochi.basic.parts

                import androidx.compose.ui.graphics.Color
                import androidx.compose.ui.graphics.drawscope.DrawScope
                import ui.feice.mochi.effect.shadow.drawMochiShadow
                import ui.feice.mochi.theme.MochiTheme

                fun DrawScope.drawKnob(rect: Any) {
                    drawMochiShadow(rect, 12f, MochiTheme.shadows.contact.resolve(this, false), Color(0xFF000000))
                }
                """,
            ).indented(),
            kotlin(
                "src/ui/feice/mochi/basic/ButtonGroupState.kt",
                """
                package ui.feice.mochi.basic

                import androidx.compose.ui.graphics.drawscope.DrawScope
                import ui.feice.mochi.effect.metaball.MochiMetaballShadow
                import ui.feice.mochi.effect.metaball.drawMochiMetaball

                fun DrawScope.drawMorphingGroup(r: Any, f: Any, c: Any) {
                    drawMochiMetaball(r, f, c)
                    drawMochiMetaball(r, f, c, shadow = MochiMetaballShadow.None)
                }
                """,
            ).indented(),
            issues = arrayOf(MochiShadowDetector.UNAUTHORIZED_SHADOW, MochiShadowDetector.HARDCODED_SHADOW),
        ).expectClean()
    }

    @Test
    fun hardcodedShadow_flagsInlineConstructorsRoundRectShadowAndShadowElevation() {
        check(
            kotlin(
                "src/ui/feice/mochi/basic/MochiReactionBar.kt",
                """
                package ui.feice.mochi.basic

                import androidx.compose.ui.Modifier
                import androidx.compose.ui.graphics.Color
                import androidx.compose.ui.graphics.drawscope.DrawScope
                import androidx.compose.ui.graphics.graphicsLayer
                import ui.feice.mochi.effect.metaball.MochiMetaballShadow
                import ui.feice.mochi.effect.shadow.drawMochiShadow
                import ui.feice.mochi.effect.shadow.drawRoundRectShadow
                import ui.feice.mochi.theme.MochiShadowLevel

                fun DrawScope.customShadow(rect: Any) {
                    val s = MochiMetaballShadow(4f, 11f, 0.24f, 1.5f, 3.5f, 0.14f, 1f)
                    val level = MochiShadowLevel(4f, 12f, 2f, 0.08f, 0.16f, 1f, 3f, 0.02f, 0.04f)
                    drawMochiShadow(rect, 20f, s, Color(0xFF000000))
                    drawRoundRectShadow(rect, 14f, 2f, 0f, Color(0x1A000000))
                    val m1 = Modifier.graphicsLayer { shadowElevation = 24f }
                    val m2 = Modifier.graphicsLayer(shadowElevation = 12f)
                    val clean = Modifier.graphicsLayer { shadowElevation = 0f }
                }
                """,
            ).indented(),
            issues = arrayOf(MochiShadowDetector.HARDCODED_SHADOW),
        ).expectWarningCount(5).expectContains("MochiHardcodedShadow")
    }

    @Test
    fun hardcodedShadow_allowsThemeTokenDefinitionsAndShadowInternals() {
        check(
            kotlin(
                "src/ui/feice/mochi/theme/MochiShadows.kt",
                """
                package ui.feice.mochi.theme

                import ui.feice.mochi.effect.metaball.MochiMetaballShadow

                val DefaultContact = MochiShadowLevel(2f, 6f, 1f, 0.05f, 0.08f, 1f, 2.5f, 0.03f, 0.045f)
                fun toMetaball(): MochiMetaballShadow = MochiMetaballShadow(2f, 6f, 0.05f, 1f, 2.5f, 0.03f, 1f)
                """,
            ).indented(),
            kotlin(
                "src/ui/feice/mochi/effect/shadow/MochiShadow.kt",
                """
                package ui.feice.mochi.effect.shadow

                import androidx.compose.ui.graphics.Color
                import androidx.compose.ui.graphics.drawscope.DrawScope

                fun DrawScope.internalPass(rect: Any) {
                    drawRoundRectShadow(rect, 12f, 4f, 2f, Color(0xFF000000))
                }
                """,
            ).indented(),
            issues = arrayOf(MochiShadowDetector.HARDCODED_SHADOW, MochiShadowDetector.UNAUTHORIZED_SHADOW),
        ).expectClean()
    }

    @Test
    fun unauthorizedBorder_flagsLibraryComponentsAndAppCardBarModifiers() {
        check(
            kotlin(
                "src/ui/feice/mochi/basic/MochiComposerBarDefaults.kt",
                """
                package ui.feice.mochi.basic

                import androidx.compose.ui.Modifier
                import androidx.compose.ui.graphics.Color
                import ui.feice.mochi.shape.mochiBorder

                fun solidPlatter(shape: Any): Modifier = Modifier.mochiBorder(0.5f, Color(0x33000000), shape)
                """,
            ).indented(),
            kotlin(
                "src/app/SettingsScreen.kt",
                """
                package app

                import androidx.compose.foundation.border
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.graphics.Color
                import ui.feice.mochi.basic.MochiSegmentedControl
                import ui.feice.mochi.list.MochiListCard
                import ui.feice.mochi.navigation.MochiNavigationRail
                import ui.feice.mochi.shape.mochiBorder

                @Composable
                fun SettingsScreen(shape: Any) {
                    val hairline = Modifier.mochiBorder(0.5f, Color(0x22000000), shape)
                    MochiListCard(modifier = hairline) {}
                    MochiSegmentedControl(0, {}, listOf("A", "B"), modifier = Modifier.border(1f, Color(0x22000000)))
                    MochiNavigationRail(0, {}, emptyList(), modifier = Modifier.mochiBorder(1f, Color(0x22000000), shape))
                }
                """,
            ).indented(),
            issues = arrayOf(MochiShadowDetector.UNAUTHORIZED_BORDER),
        ).expectWarningCount(4).expectContains("MochiUnauthorizedBorder")
    }

    @Test
    fun unauthorizedBorder_allowsOutlinedButtonsColorSwatchesAndCustomAppShapes() {
        check(
            kotlin(
                "src/ui/feice/mochi/basic/MochiBarButtons.kt",
                """
                package ui.feice.mochi.basic

                import androidx.compose.ui.Modifier
                import androidx.compose.ui.graphics.Color
                import ui.feice.mochi.shape.mochiBorder

                fun outlinedButton(shape: Any): Modifier = Modifier.mochiBorder(1f, Color(0x44000000), shape)
                """,
            ).indented(),
            kotlin(
                "src/app/ShapePreview.kt",
                """
                package app

                import androidx.compose.foundation.layout.Box
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.graphics.Color
                import ui.feice.mochi.shape.mochiBorder

                @Composable
                fun ShapePreview(shape: Any) {
                    Box(Modifier.mochiBorder(1.5f, Color(0xFF2B8A6E), shape)) {}
                }
                """,
            ).indented(),
            issues = arrayOf(MochiShadowDetector.UNAUTHORIZED_BORDER),
        ).expectClean()
    }
}
