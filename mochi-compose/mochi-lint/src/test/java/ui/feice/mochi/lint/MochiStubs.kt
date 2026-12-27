// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestFile

/** Minimal Compose and Mochi signatures (mirroring mochi-compose / mochi-icons) for the lint tests. */
internal object MochiStubs {
    private val compose: TestFile = kotlin(
        """
        package androidx.compose.runtime

        annotation class Composable
        """,
    ).indented()

    private val ui: TestFile = kotlin(
        """
        package androidx.compose.ui

        interface Modifier {
            companion object : Modifier
        }
        """,
    ).indented()

    private val graphics: TestFile = kotlin(
        """
        package androidx.compose.ui.graphics

        class Color(val value: Long)

        abstract class Brush {
            companion object {
                fun linearGradient(colors: List<Color>): Brush = TODO()
                fun verticalGradient(colors: List<Color>): Brush = TODO()
                fun horizontalGradient(colors: List<Color>): Brush = TODO()
                fun radialGradient(colors: List<Color>): Brush = TODO()
                fun sweepGradient(colors: List<Color>): Brush = TODO()
            }
        }
        """,
    ).indented()

    private val foundation: TestFile = kotlin(
        """
        package androidx.compose.foundation

        import androidx.compose.ui.Modifier
        import androidx.compose.ui.graphics.Brush
        import androidx.compose.ui.graphics.Color

        fun Modifier.background(color: Color): Modifier = this
        fun Modifier.background(brush: Brush, alpha: Float = 1f): Modifier = this
        fun Modifier.clickable(enabled: Boolean = true, onClick: () -> Unit): Modifier = this
        fun Modifier.clickable(interactionSource: Any?, indication: Any?, onClick: () -> Unit): Modifier = this
        fun Modifier.indication(interactionSource: Any, indication: Any): Modifier = this
        """,
    ).indented()

    private val layout: TestFile = kotlin(
        """
        package androidx.compose.foundation.layout

        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        interface RowScope
        fun Modifier.fillMaxWidth(fraction: Float = 1f): Modifier = this
        fun Modifier.padding(all: Int): Modifier = this

        @Composable
        fun Column(modifier: Modifier = Modifier, content: @Composable () -> Unit) {}

        @Composable
        fun Box(modifier: Modifier = Modifier, content: @Composable () -> Unit) {}
        """,
    ).indented()

    private val lazy: TestFile = kotlin(
        """
        package androidx.compose.foundation.lazy

        import androidx.compose.runtime.Composable

        interface LazyListScope {
            fun item(key: Any? = null, content: @Composable () -> Unit)
        }

        @Composable
        fun LazyColumn(content: LazyListScope.() -> Unit) {}
        """,
    ).indented()

    private val material: TestFile = kotlin(
        """
        package androidx.compose.material3

        import androidx.compose.runtime.Composable

        @Composable
        fun Text(text: String) {}

        @Composable
        fun Icon(imageVector: String, contentDescription: String? = null) {}
        """,
    ).indented()

    private val mochiBasic: TestFile = kotlin(
        """
        package ui.feice.mochi.basic

        import androidx.compose.foundation.layout.RowScope
        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiButton(
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
            enabled: Boolean = true,
            content: @Composable RowScope.() -> Unit,
        ) {}

        @Composable
        fun MochiIconButton(
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
            enabled: Boolean = true,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun MochiHeroIconButton(
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
            enabled: Boolean = true,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun Text(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {}
        """,
    ).indented()

    private val mochiList: TestFile = kotlin(
        """
        package ui.feice.mochi.list

        import androidx.compose.foundation.lazy.LazyListScope
        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiListSection(
            modifier: Modifier = Modifier,
            header: String? = null,
            footer: String? = null,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun MochiListCard(
            modifier: Modifier = Modifier,
            showDividers: Boolean = true,
            content: @Composable () -> Unit,
        ) {}

        @Composable
        fun MochiListRow(
            title: String,
            modifier: Modifier = Modifier,
            onClick: (() -> Unit)? = null,
            subtitle: String? = null,
            value: String? = null,
            selected: Boolean? = null,
            toggleableState: Any? = null,
            role: Any? = null,
        ) {}

        @Composable
        fun MochiListButton(
            text: String,
            onClick: () -> Unit,
            modifier: Modifier = Modifier,
        ) {}

        @Composable
        fun MochiSwipeRow(
            actions: List<Any>,
            modifier: Modifier = Modifier,
            content: @Composable () -> Unit,
        ) {}

        interface MochiListSectionScope {
            fun row(key: Any, content: @Composable () -> Unit)
        }

        fun LazyListScope.mochiListSection(
            key: Any,
            header: String? = null,
            footer: String? = null,
            content: MochiListSectionScope.() -> Unit,
        ) {}
        """,
    ).indented()

    private val mochiTheme: TestFile = kotlin(
        """
        package ui.feice.mochi.theme

        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiIcon(
            key: String,
            modifier: Modifier = Modifier,
            contentDescription: String? = null,
            fallback: @Composable (Modifier) -> Unit,
        ) {}
        """,
    ).indented()

    private val mochiIcons: TestFile = kotlin(
        """
        package ui.feice.mochi.icons

        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier

        @Composable
        fun MochiLucideIcon(name: String, modifier: Modifier = Modifier, contentDescription: String? = null) {}

        @Composable
        fun MochiIonicon(name: String, modifier: Modifier = Modifier, contentDescription: String? = null) {}
        """,
    ).indented()

    val surfaces = arrayOf(
        kotlin(
            """
            package androidx.compose.foundation.shape

            class RoundedCornerShape(val radius: Float)
            fun RoundedCornerShape(percent: Int): RoundedCornerShape = TODO()
            val CircleShape: RoundedCornerShape = TODO()
            """,
        ).indented(),
        kotlin(
            """
            package androidx.compose.ui.graphics.drawscope

            interface DrawScope {
                fun drawRoundRect(radius: Float)
            }
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.shape

            fun MochiRoundedRectangle(radius: Float) = Any()
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.effect.glow

            import androidx.compose.ui.Modifier

            fun Modifier.mochiPressGlow(state: Any, shape: Any): Modifier = this
            fun mochiPressIndication(): Any = Any()
            """,
        ).indented(),
        kotlin(
            """
            package androidx.compose.foundation.selection

            import androidx.compose.ui.Modifier

            fun Modifier.selectable(
                selected: Boolean,
                interactionSource: Any? = null,
                indication: Any? = Any(),
                enabled: Boolean = true,
                role: Any? = null,
                onClick: () -> Unit,
            ): Modifier = this

            fun Modifier.toggleable(
                value: Boolean,
                interactionSource: Any? = null,
                indication: Any? = Any(),
                enabled: Boolean = true,
                role: Any? = null,
                onValueChange: (Boolean) -> Unit,
            ): Modifier = this

            fun Modifier.triStateToggleable(
                state: Any,
                interactionSource: Any? = null,
                indication: Any? = Any(),
                enabled: Boolean = true,
                role: Any? = null,
                onClick: () -> Unit,
            ): Modifier = this
            """,
        ).indented(),
    )

    val animations = arrayOf(
        kotlin(
            """
            package androidx.compose.animation

            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier

            fun Modifier.animateContentSize(): Modifier = this
            @Composable
            fun <T> Crossfade(targetState: T, content: @Composable (T) -> Unit) {}
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.effect.content

            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier

            @Composable
            fun MochiCounterText(value: Long, modifier: Modifier = Modifier) {}
            @Composable
            fun MochiBlurText(text: String, modifier: Modifier = Modifier) {}
            @Composable
            fun MochiMorphIcon(icon: String) {}
            """,
        ).indented(),
        kotlin(
            """
            package androidx.compose.animation.core

            class Spec<T>
            val LinearEasing = Any()
            fun <T> spring(): Spec<T> = Spec()
            fun <T> tween(durationMillis: Int, easing: Any = Any()): Spec<T> = Spec()
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.anim

            object MochiMotionTokens { val Control = Any() }
            """,
        ).indented(),
    )

    val shadows = arrayOf(
        kotlin(
            """
            package androidx.compose.ui.draw

            import androidx.compose.ui.Modifier

            fun Modifier.shadow(elevation: Float, shape: Any = Any(), clip: Boolean = false): Modifier = this
            fun Modifier.dropShadow(shape: Any, shadow: Any): Modifier = this
            """,
        ).indented(),
        kotlin(
            """
            package androidx.compose.ui.graphics

            import androidx.compose.ui.Modifier

            interface GraphicsLayerScope {
                var shadowElevation: Float
            }

            fun Modifier.graphicsLayer(shadowElevation: Float = 0f): Modifier = this
            fun Modifier.graphicsLayer(block: GraphicsLayerScope.() -> Unit): Modifier = this
            """,
        ).indented(),
        kotlin(
            """
            package androidx.compose.foundation

            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color

            fun Modifier.border(width: Float, color: Color, shape: Any = Any()): Modifier = this
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.shape

            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color

            fun Modifier.mochiBorder(width: Float, color: Color, shape: Any): Modifier = this
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.effect.metaball

            import androidx.compose.ui.graphics.drawscope.DrawScope

            data class MochiMetaballShadow(
                val ambientOffset: Float,
                val ambientSigma: Float,
                val ambientAlpha: Float,
                val keyOffset: Float,
                val keySigma: Float,
                val keyAlpha: Float,
                val ambientInset: Float = 0f,
            ) {
                companion object {
                    val None: MochiMetaballShadow = TODO()
                    fun elevated(density: Any, elevation: Float, dark: Boolean, visibility: Float = 1f): MochiMetaballShadow = None
                }
            }

            fun DrawScope.drawMochiMetaball(
                renderer: Any,
                frame: Any,
                colors: Any,
                shadow: MochiMetaballShadow = MochiMetaballShadow.None,
            ) {}
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.effect.shadow

            import androidx.compose.ui.graphics.Color
            import androidx.compose.ui.graphics.drawscope.DrawScope
            import ui.feice.mochi.effect.metaball.MochiMetaballShadow

            fun DrawScope.drawMochiShadow(rect: Any, cornerRadius: Float, shadow: MochiMetaballShadow, color: Color) {}
            fun DrawScope.drawRoundRectShadow(rect: Any, cornerRadius: Float, sigma: Float, dy: Float, color: Color) {}
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.theme

            import ui.feice.mochi.effect.metaball.MochiMetaballShadow

            data class MochiShadowLevel(
                val ambientOffset: Float,
                val ambientBlur: Float,
                val ambientInset: Float,
                val ambientAlpha: Float,
                val ambientAlphaDark: Float,
                val keyOffset: Float,
                val keyBlur: Float,
                val keyAlpha: Float,
                val keyAlphaDark: Float,
            ) {
                fun resolve(density: Any, dark: Boolean, visibility: Float = 1f): MochiMetaballShadow = MochiMetaballShadow.None
            }

            class MochiShadows(
                val contact: MochiShadowLevel,
                val raised: MochiShadowLevel,
                val floating: MochiShadowLevel,
            )

            object MochiTheme {
                val shadows: MochiShadows = TODO()
            }
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.basic

            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier

            @Composable
            fun MochiSegmentedControl(selectedIndex: Int, onSelect: (Int) -> Unit, items: List<String>, modifier: Modifier = Modifier) {}

            @Composable
            fun MochiCardStack(
                items: List<String>,
                expanded: Boolean,
                onExpandedChange: (Boolean) -> Unit,
                modifier: Modifier = Modifier,
            ) {}

            @Composable
            fun MochiTabBar(selectedIndex: Int, onSelect: (Int) -> Unit, items: List<Any>, modifier: Modifier = Modifier) {}
            """,
        ).indented(),
        kotlin(
            """
            package ui.feice.mochi.navigation

            import androidx.compose.runtime.Composable
            import androidx.compose.ui.Modifier

            @Composable
            fun MochiNavigationRail(selectedIndex: Int, onSelect: (Int) -> Unit, items: List<Any>, modifier: Modifier = Modifier) {}
            """,
        ).indented(),
    )

    val all: Array<TestFile> = arrayOf(
        compose,
        ui,
        graphics,
        foundation,
        layout,
        lazy,
        material,
        mochiBasic,
        mochiList,
        mochiTheme,
        mochiIcons,
    )
}
