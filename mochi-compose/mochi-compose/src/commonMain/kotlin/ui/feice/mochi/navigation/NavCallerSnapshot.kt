// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.atan2
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 窄来源卡片展开时源卡片退出终点与目标页进入起点：对齐 0.3.0 的早期进入时间窗，且任一帧两套内容零重叠 */
internal const val CallerRevealSwitch = 0.24f

/** 来源宽度超过屏幕宽度该比例时算宽卡片（对齐 0.3.0 WideSourceFrom = 0.6f） */
internal const val WideSourceFrom = 0.6f

/** 宽卡片仅在容器高度接近原卡片高度的 14% 区间内显出卡片画面（对齐 0.3.0 WideCardShowWithin = 0.14f） */
internal const val WideCardShowWithin = 0.14f

/** 宽卡片展开时目标页淡入进度区间（对齐 0.3.0 WidePageFadeFrom..WidePageFadeTo = 0.15f..0.60f，与 0..0.14 源卡严格零重叠） */
internal const val WidePageFadeFrom = 0.15f
internal const val WidePageFadeTo = 0.60f

/** 窄卡片展开时源卡片淡出起点与目标页淡入终点（对齐 0.3.0 CardFadeFrom = 0.04f、PageFadeTo = 0.50f） */
internal const val NarrowCardFadeFrom = 0.04f
internal const val NarrowPageFadeTo = 0.50f

/** 关闭时 150ms 淡化时钟前半程目标页完全退场（对齐 0.3.0 CloseCoverTo = 0.50f），后半程窄卡片淡入，全程零重叠 */
internal const val ClosePageOutTo = 0.50f
internal const val CloseCardInFrom = 0.50f

/** 退场最后 25% 距离内激活 2D 仿射逆矩阵实时跟随 */
internal const val CallerDefaultFollowDistance = 0.25f

/** 原卡片已滚出视口时冻结当前容器形状，转为水平侧滑退场 */
@Stable
internal class CallerSideExit(val moveProgress: Float, val scaleProgress: Float, val clipProgress: Float) {
    val progress = Animatable(0f)
}

internal class NavCallerPresentation(val position: Offset, val scaleX: Float, val scaleY: Float, val rotationZ: Float)

private class NavCallerFollowing(val bounds: Rect, val scaleProgress: Float, val clipProgress: Float, val hostToCaller: Matrix)

/**
 * 来源卡片快照与容器变形控制器（移植自 Cirro `NavigationCallerSnapshot`）：
 * - 独立位图固化 `freezeBitmap`（首帧未完成前无缝回退 `liveHandle?.layer`）；
 * - 左上角 `(0, 0)` 锚定等比宽度缩放 + 独立底边揭露 `revealFrame`（退场微回弹 `< 0f` 时底边不反掀）；
 * - `beginReturn` / `resumeOpen` 原地零跳变掉头；
 * - 最后 25% 距离内 `1024f` 正交基 2D 仿射逆矩阵实时跟随底层滚动或弹性拉伸项。
 */
@Stable
internal class NavCallerSnapshot(
    val initialBounds: Rect,
    val cornerRadiusPx: Float,
    val backgroundColor: Color,
    var liveHandle: SourceHandle? = null,
    private val hostCoordsProvider: () -> LayoutCoordinates? = { null },
    internal var liveBoundsOverride: (() -> Rect?)? = null,
    internal var liveTransformOverride: ((Matrix) -> Boolean)? = null,
) {
    var frozenLayer: GraphicsLayer? by mutableStateOf(null)
        private set

    private var frozenContext: GraphicsContext? = null
    private var freezing = false
    private var disposed = false

    private var lastKnownBounds: Rect = initialBounds
    private var origin by mutableStateOf(initialBounds.topLeft)
    private var returnOrigin by mutableStateOf<Offset?>(null)
    private var returnCorrection: Offset = Offset.Zero
    private var returnStartProgress: Float = 1f
    private var following by mutableStateOf<NavCallerFollowing?>(null)
    private val callerToHost = Matrix()

    val followsCaller: Boolean get() = following != null

    val hasReturnAnchor: Boolean get() = returnOrigin != null

    val activeLayer: GraphicsLayer?
        get() = liveHandle?.layer ?: frozenLayer

    val activeLayerSize: Size
        get() {
            val live = liveHandle
            if (live?.layer != null && live.size.width > 0f && live.size.height > 0f) {
                return live.size
            }
            val frozen = frozenLayer
            if (frozen != null && frozen.size.width > 0 && frozen.size.height > 0) {
                return frozen.size.toSize()
            }
            if (live != null && live.size.width > 0f && live.size.height > 0f) {
                return live.size
            }
            return initialBounds.size
        }

    suspend fun freezeBitmap(graphicsContext: GraphicsContext, density: Density, direction: LayoutDirection) {
        if (disposed || frozenLayer != null || freezing) return
        val srcLayer = liveHandle?.layer ?: return
        if (srcLayer.size.width <= 0 || srcLayer.size.height <= 0) return
        freezing = true
        try {
            val image = srcLayer.toImageBitmap()
            if (disposed || image.width <= 0 || image.height <= 0) return
            val recording = graphicsContext.createGraphicsLayer()
            recording.record(density, direction, IntSize(image.width, image.height)) {
                drawImage(image)
            }
            if (disposed) {
                graphicsContext.releaseGraphicsLayer(recording)
                return
            }
            frozenContext = graphicsContext
            frozenLayer = recording
        } catch (_: Throwable) {
            // 软件渲染或未就绪环境无法导出硬件位图时保留 liveHandle?.layer 回退
        } finally {
            freezing = false
        }
    }

    fun dispose(graphicsContext: GraphicsContext? = frozenContext) {
        disposed = true
        following = null
        val layer = frozenLayer
        frozenLayer = null
        val ctx = graphicsContext ?: frozenContext
        frozenContext = null
        if (layer != null && ctx != null) {
            ctx.releaseGraphicsLayer(layer)
        }
    }

    fun targetBounds(): Rect? {
        liveBoundsOverride?.let { return it() }
        val h = liveHandle?.takeIf { it.shown() && it.placed } ?: return null
        h.livePosInRoot
        val coords = h.coords?.takeIf { it.isAttached } ?: return null
        val host = hostCoordsProvider()?.takeIf { it.isAttached } ?: return null
        val box = host.localBoundingBoxOf(coords, clipBounds = false)
        return box.takeIf { it.width > 0f && it.height > 0f }
    }

    fun currentOrInitialBounds(): Rect {
        if (returnOrigin == null && following == null) return initialBounds
        return targetBounds()?.also { lastKnownBounds = it } ?: lastKnownBounds
    }

    fun hasVisibleCaller(hostSize: Size): Boolean {
        if (hostSize.width <= 0f || hostSize.height <= 0f) return false
        val viewport = Rect(Offset.Zero, hostSize)
        liveBoundsOverride?.let { override ->
            val rect = override() ?: return false
            val clipped = rect.intersect(viewport)
            return !clipped.isEmpty && clipped.width > 0.5f && clipped.height > 0.5f
        }
        val h = liveHandle?.takeIf { it.shown() && it.placed } ?: return false
        h.livePosInRoot
        val coords = h.coords?.takeIf { it.isAttached } ?: return false
        val host = hostCoordsProvider()?.takeIf { it.isAttached } ?: return false
        val clipped = host.localBoundingBoxOf(coords, clipBounds = true).intersect(viewport)
        return !clipped.isEmpty && clipped.width > 0.5f && clipped.height > 0.5f
    }

    private fun currentPosition(): Offset {
        following?.let { return it.bounds.topLeft }
        targetBounds()?.let {
            lastKnownBounds = it
            return it.topLeft
        }
        return lastKnownBounds.topLeft
    }

    fun animatedPosition(moveProgress: Float): Offset {
        val fraction = moveProgress.coerceAtMost(1f)
        val anchor = returnOrigin
        val follow = if (anchor != null) currentPosition() - anchor else Offset.Zero
        val correction = if (anchor != null) {
            returnCorrection * (fraction / returnStartProgress)
        } else {
            Offset.Zero
        }
        return origin * (1f - fraction) + follow + correction
    }

    fun beginReturn(progress: Float, currentVisualTopLeft: Offset? = null) {
        if (returnOrigin != null) return
        val clamped = progress.coerceAtMost(1f)
        val visualPos = currentVisualTopLeft ?: animatedPosition(clamped)
        val anchor = currentPosition()
        origin = anchor
        if (abs(clamped) > 1e-4f) {
            returnCorrection = visualPos - anchor * (1f - clamped)
            returnStartProgress = clamped
        } else {
            returnCorrection = Offset.Zero
            returnStartProgress = 1f
        }
        returnOrigin = anchor
    }

    fun resumeOpen(progress: Float) {
        if (returnOrigin == null && following == null) return
        val clamped = progress.coerceAtMost(1f)
        val animPos = animatedPosition(clamped)
        val visualPos = presentation(animPos)?.position ?: animPos
        val remaining = 1f - clamped
        origin = if (abs(remaining) > 1e-4f) visualPos / remaining else initialBounds.topLeft
        returnOrigin = null
        returnCorrection = Offset.Zero
        following = null
    }

    fun followCaller(scaleProgress: Float, clipProgress: Float, hostSize: Size) {
        if (following != null || !hasVisibleCaller(hostSize)) return
        val target = targetBounds() ?: return
        callerToHost.reset()
        val ok = liveTransformOverride?.invoke(callerToHost) ?: run {
            val coords = liveHandle?.coords?.takeIf { it.isAttached } ?: return
            val host = hostCoordsProvider()?.takeIf { it.isAttached } ?: return
            host.transformFrom(coords, callerToHost)
            true
        }
        if (!ok) return
        val inverse = Matrix(callerToHost.values.copyOf()).also { it.invert() }
        following = NavCallerFollowing(
            bounds = target,
            scaleProgress = scaleProgress.coerceAtMost(1f),
            clipProgress = clipProgress.coerceIn(0f, 1f),
            hostToCaller = inverse,
        )
    }

    fun presentation(position: Offset): NavCallerPresentation? {
        val fol = following ?: return null
        val override = liveTransformOverride
        if (override != null) {
            callerToHost.reset()
            override(callerToHost)
        } else {
            val coords = liveHandle?.coords?.takeIf { it.isAttached }
            val host = hostCoordsProvider()?.takeIf { it.isAttached }
            if (coords != null && host != null) {
                callerToHost.reset()
                host.transformFrom(coords, callerToHost)
            }
        }
        return navCallerPresentation(position, fol.hostToCaller, callerToHost)
    }

    fun frame(pageSize: Size, moveProgress: Float, scaleProgress: Float = moveProgress, forClip: Boolean = false): Rect {
        val moveFrac = moveProgress.coerceAtMost(1f)
        val scaleFrac = scaleProgress.coerceAtMost(1f)
        val fol = following
        val targetSize = fol?.bounds?.size ?: lastKnownBounds.size
        val startProg = if (forClip) fol?.clipProgress else fol?.scaleProgress
        return Rect(
            animatedPosition(moveFrac),
            navCallerFrameSize(initialBounds.size, targetSize, pageSize, scaleFrac, startProg),
        )
    }

    fun revealFrame(pageSize: Size, moveProgress: Float, scaleProgress: Float, clipProgress: Float): Rect {
        val main = frame(pageSize, moveProgress, scaleProgress, forClip = false)
        val clampedClip = clipProgress.coerceIn(0f, 1f)
        val fol = following
        val targetSize = fol?.bounds?.size ?: lastKnownBounds.size
        val clipHeight = navCallerFrameSize(initialBounds.size, targetSize, pageSize, clampedClip, fol?.clipProgress).height
        return Rect(
            left = main.left,
            top = main.top,
            right = main.right,
            bottom = main.top + maxOf(clipHeight, 1f),
        )
    }
}

internal fun navCallerPresentation(position: Offset, hostToCaller: Matrix, callerToHost: Matrix): NavCallerPresentation {
    fun map(point: Offset): Offset = callerToHost.map(hostToCaller.map(point))
    val origin = map(position)
    // 1024f 正交长基向量抑制大屏幕偏移下的单精度浮点舍入抖动
    val horizontal = (map(position + Offset(1024f, 0f)) - origin) / 1024f
    val vertical = (map(position + Offset(0f, 1024f)) - origin) / 1024f
    val orientation = if (horizontal.x * vertical.y - horizontal.y * vertical.x < 0f) -1f else 1f
    return NavCallerPresentation(
        position = origin,
        scaleX = horizontal.getDistance(),
        scaleY = vertical.getDistance() * orientation,
        rotationZ = Math.toDegrees(atan2(horizontal.y, horizontal.x).toDouble()).toFloat(),
    )
}

internal fun navCallerFrameSize(original: Size, target: Size, page: Size, progress: Float, followProgress: Float?): Size {
    val correction = if (followProgress != null && followProgress != 0f) {
        (1f - followProgress) * progress / followProgress
    } else {
        0f
    }
    return Size(
        (lerp(target.width, page.width, progress) + (original.width - target.width) * correction).coerceAtLeast(1f),
        (lerp(target.height, page.height, progress) + (original.height - target.height) * correction).coerceAtLeast(1f),
    )
}

internal fun navCallerWithinFollowDistance(frame: Rect, target: Rect, distance: Float = CallerDefaultFollowDistance): Boolean = maxOf(
    abs(frame.left - target.left),
    abs(frame.top - target.top),
    abs(frame.right - target.right),
    abs(frame.bottom - target.bottom),
) <= minOf(target.width, target.height) * distance

internal fun navCallerSourceAlpha(fadeProgress: Float, wide: Boolean = false, heightRatio: Float = fadeProgress): Float = if (wide) {
    1f - smoothstep(0f, WideCardShowWithin, heightRatio.coerceIn(0f, 1f))
} else {
    1f - smoothstep(NarrowCardFadeFrom, CallerRevealSwitch, fadeProgress.coerceIn(0f, 1f))
}

internal fun navCallerPageAlpha(fadeProgress: Float, wide: Boolean = false): Float = if (wide) {
    smoothstep(WidePageFadeFrom, WidePageFadeTo, fadeProgress.coerceIn(0f, 1f))
} else {
    smoothstep(CallerRevealSwitch, NarrowPageFadeTo, fadeProgress.coerceIn(0f, 1f))
}

internal fun navCallerBgMix(pageAlpha: Float): Float = pageAlpha.coerceIn(0f, 1f)
