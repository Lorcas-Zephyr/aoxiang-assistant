// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 包内部传递，不对外公开

package ui.feice.mochi.anim

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt

/**
 * 组件动画的统一档位。自己写动画时也从这里挑，和库里的组件一起变化时节奏才一致。
 *
 * 同一次变化里的元素使用同一档，才会同时开始、同时停下。位置和大小用弹簧档位，透明度用 [Fade] 和 [FadeOut]。
 */
public object MochiMotionTokens {
    private const val ProgressThreshold = 0.0005f

    /** 页面级：侧推、标签页切换、侧栏、进度值。临界阻尼，response 0.42s */
    public val Page: FiniteAnimationSpec<Float> = token(0.42f, 1f)

    /** 浮层出现：面板升起、Toast、标签栏搜索展开。response 0.42s，阻尼比 0.86（约 1% 的过冲） */
    public val Present: FiniteAnimationSpec<Float> = token(0.42f, 0.86f)

    /** 小浮层弹出：对话框、索引气泡、日历弹层，从略大或略小弹到位。response 0.36s，阻尼比 0.78 */
    public val Pop: FiniteAnimationSpec<Float> = token(0.36f, 0.78f)

    /** 控件位移：滑动行吸附、拖动排序、取消按钮、编辑态切换、手势取消弹回。response 0.34s，阻尼比 0.86 */
    public val Control: FiniteAnimationSpec<Float> = controlSpring(ProgressThreshold)

    // 日历的坐标单位是一个格子，阈值随单位调整，位移曲线与其他控件相同。
    internal fun controlSpring(visibilityThreshold: Float): SpringSpec<Float> = token(0.34f, 0.86f, visibilityThreshold)

    /**
     * 收起与落定：关闭、消失、高度变化、展开箭头、勾选。临界阻尼，response 0.28s。
     * 卡片高度和展开箭头同用这一档，同一次展开 / 收起同时停
     */
    public val Settle: FiniteAnimationSpec<Float> = token(0.28f, 1f)

    /** 快速收束：短距离退场、镜片复位。临界阻尼，response 0.16s */
    public val QuickSettle: FiniteAnimationSpec<Float> = token(0.16f, 1f)

    internal val bounceSpring: SpringSpec<Float> = token(0.34f, 0.55f)

    /** 明显回弹：角标冒出、选中框、弹一下。response 0.34s，阻尼比 0.55 */
    public val Bounce: FiniteAnimationSpec<Float> = bounceSpring

    /** 按下：稳稳压下去。response 0.22s，阻尼比 0.62 */
    public val PressDown: FiniteAnimationSpec<Float> = token(0.22f, 0.62f)

    /** 松开：带回弹地回到原样。response 0.38s，阻尼比 0.62 */
    public val PressRelease: FiniteAnimationSpec<Float> = token(0.38f, 0.62f)

    /** 透明度淡入，时长 150 毫秒。 */
    public val Fade: FiniteAnimationSpec<Float> = fadeIn(1f)

    /** 透明度淡出：120ms，比淡入短，旧内容先让开 */
    public val FadeOut: FiniteAnimationSpec<Float> = fadeOut(1f)

    // 折叠行中途反向时只走剩余时长。淡出还受卡片展开比例限制，最后统一取整到毫秒。
    internal fun fadeIn(remaining: Float): TweenSpec<Float> =
        tween((150f * remaining).roundToInt().coerceAtLeast(0), easing = FastOutSlowInEasing)

    internal fun fadeOut(remaining: Float, expansion: Float = 1f): TweenSpec<Float> =
        tween((120f * remaining * expansion).roundToInt().coerceAtLeast(0), easing = FastOutLinearInEasing)

    // 列表行与输入框按下后的高亮。取消与松手用相同缓动，取消时缩短时长。
    private val highlightRelease = tween<Float>(350)
    private val highlightCancel = tween<Float>(120)
    internal fun highlightFade(released: Boolean): TweenSpec<Float> = if (released) highlightRelease else highlightCancel

    // 验证码焦点描边和列表分隔线。
    internal val lineFade: TweenSpec<Float> = tween(160)

    // 输入框底色、按住操作取消和日期终点收起。Compose 按值类型给出默认阈值。
    internal fun <T> controlReset(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 500f)

    // 校验失败给一次速度冲量。低阻尼让输入框在原点两边摆动。
    internal val inputShake: SpringSpec<Float> = spring(dampingRatio = 0.16f, stiffness = 1100f)

    private fun token(response: Float, damping: Float, visibilityThreshold: Float = ProgressThreshold): SpringSpec<Float> =
        spring(dampingRatio = damping, stiffness = MochiMotions.stiffnessFor(response), visibilityThreshold = visibilityThreshold)
}

/**
 * 一次界面变化使用的动画组合。父布局用 [ProvideMochiTransition] 提供，子组件读取 [MochiTransition.current]，整块内容就能同步变化。
 *
 * @property spatial 位置和大小的动画。
 * @property fadeIn 内容出现时透明度的动画。
 * @property fadeOut 内容消失时透明度的动画。
 */
@Immutable
public class MochiTransition(
    /** 位置和大小的动画。 */
    public val spatial: FiniteAnimationSpec<Float>,
    /** 内容出现时透明度的动画。 */
    public val fadeIn: FiniteAnimationSpec<Float> = MochiMotionTokens.Fade,
    /** 内容消失时透明度的动画。 */
    public val fadeOut: FiniteAnimationSpec<Float> = MochiMotionTokens.FadeOut,
) {
    /** 提供默认转场和组合树当前使用的转场。 */
    public companion object {
        /** 列表、卡片里的高度与展开：[MochiMotionTokens.Settle] + 短淡入淡出 */
        public val Default: MochiTransition = MochiTransition(MochiMotionTokens.Settle)

        /** 当前位置应使用的动画组合。外层没有提供时返回 [Default]。 */
        public val current: MochiTransition
            @Composable @ReadOnlyComposable
            get() = LocalMochiTransition.current
    }
}

/**
 * 让 [content] 里的组件在同一次变化中使用相同的动画。例如卡片展开时，高度、箭头和新出现的控件会同步完成。
 *
 * @param transition 要使用的动画组合。
 */
@Composable
public fun ProvideMochiTransition(transition: MochiTransition, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMochiTransition provides transition, content = content)
}

internal val LocalMochiTransition = staticCompositionLocalOf { MochiTransition.Default }
