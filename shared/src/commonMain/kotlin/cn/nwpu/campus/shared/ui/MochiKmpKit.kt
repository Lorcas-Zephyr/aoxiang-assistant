package cn.nwpu.campus.shared.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusToastModel
import cn.nwpu.campus.shared.MochiGlassBackdrop
import cn.nwpu.campus.shared.MochiGlassMaterial
import cn.nwpu.campus.shared.MochiGlassVariant
import cn.nwpu.campus.shared.MochiHapticKind
import cn.nwpu.campus.shared.PlatformBackHandler
import cn.nwpu.campus.shared.ProvideNoPlatformOverscroll
import cn.nwpu.campus.shared.drawPlatformGlassShape
import cn.nwpu.campus.shared.drawPlatformMetaball
import cn.nwpu.campus.shared.mochiProgressiveTopEdgeBlur
import cn.nwpu.campus.shared.platformSupportsGlassBlur
import cn.nwpu.campus.shared.rememberMochiGlassSurfaceHandle
import cn.nwpu.campus.shared.rememberMochiHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

@Immutable
data class MochiKmpColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceCard: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val error: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
) {
    /** Mochi M3 translucent control fill (MochiDefaults.fill). */
    val controlFill: Color
        get() = onSurface.copy(alpha = if (isDark) 0.22f else 0.10f)

    /** Opaque control fill composited over grouped card surface (for morphing dropdown buttons). */
    val solidControlFillOnCard: Color
        get() = controlFill.compositeOver(surfaceCard)

    /** Mochi M3 dropdown menu panel color (clearly elevated above grouped cards in both light & dark). */
    val dropdownPanel: Color
        get() = if (isDark) surfaceContainerHighest else surfaceContainerLowest
}

private val LocalMochiKmpColors = compositionLocalOf {
    buildMochiKmpColors(Color(0xFF5F7FE8), dark = false)
}

val LocalMochiGlassMaterial = compositionLocalOf { MochiGlassMaterial.Default }
val LocalMochiRootBackdrop = compositionLocalOf<MochiGlassBackdrop?> { null }
val LocalMochiTabBackdrop = compositionLocalOf<MochiGlassBackdrop?> { null }

@Stable
internal class MochiPortalSlot(
    val id: Int,
    initialContent: @Composable () -> Unit,
) {
    var content by mutableStateOf(initialContent)
}

/**
 * Root-level overlay portal host so in-page dialogs and bottom sheets render ABOVE the floating
 * tab bar and OUTSIDE `rootBackdrop` recording, allowing true hardware glass backdrop sampling.
 */
@Stable
class MochiPortalOverlayController {
    private var nextId = 1
    internal val slots = mutableStateListOf<MochiPortalSlot>()

    fun allocateId(): Int = nextId++

    fun upsert(id: Int, content: @Composable () -> Unit) {
        val idx = slots.indexOfFirst { it.id == id }
        if (idx >= 0) {
            slots[idx].content = content
        } else {
            slots.add(MochiPortalSlot(id, content))
        }
    }

    fun remove(id: Int) {
        slots.removeAll { it.id == id }
    }
}

val LocalMochiPortalHost = compositionLocalOf<MochiPortalOverlayController?> { null }

@Composable
fun MochiPortalOverlayHost(
    controller: MochiPortalOverlayController,
    modifier: Modifier = Modifier,
) {
    if (controller.slots.isEmpty()) return
    CompositionLocalProvider(LocalMochiPortalHost provides null) {
        Box(modifier = modifier.fillMaxSize()) {
            controller.slots.forEach { slot ->
                androidx.compose.runtime.key(slot.id) {
                    slot.content()
                }
            }
        }
    }
}

/**
 * Reusable hardware-glass surface container for dialogs, bottom sheets, toasts, and floating pills.
 * - `MochiGlassMaterial.Default` or HarmonyOS: renders standard translucent/opaque M3 Surface.
 * - Android 12+ `Frosted` / Android 13+ `Liquid`: samples & blurs/refracts live backdrop pixels behind the panel.
 */
@Composable
fun MochiKmpGlassPanel(
    cornerRadius: Dp,
    fallbackColor: Color,
    glassTintColor: Color,
    frostedTintColor: Color,
    modifier: Modifier = Modifier,
    variant: MochiGlassVariant = MochiGlassVariant.Regular,
    flatBottom: Boolean = false,
    blurRadiusDp: Float = 18f,
    refractStrengthDp: Float = 16f,
    bevelWidthDp: Float = 20f,
    dispersion: Float = 0.16f,
    saturation: Float = 1.22f,
    rimAlpha: Float = 1.0f,
    shadowElevation: Dp = 18.dp,
    fallbackBorder: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val material = LocalMochiGlassMaterial.current
    val backdrop = LocalMochiRootBackdrop.current
    val shape = remember(cornerRadius, flatBottom) {
        if (flatBottom) {
            RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
        } else {
            RoundedCornerShape(cornerRadius)
        }
    }

    if (material == MochiGlassMaterial.Default || backdrop == null) {
        Surface(
            shape = shape,
            color = fallbackColor,
            shadowElevation = shadowElevation,
            border = fallbackBorder,
            modifier = modifier,
            content = content,
        )
        return
    }

    val handle = rememberMochiGlassSurfaceHandle()
    var windowTopLeft by remember { mutableStateOf(Offset.Zero) }
    val isLiquid = material == MochiGlassMaterial.Liquid
    val activeTint = if (isLiquid) glassTintColor else frostedTintColor
    val activeBlur = if (isLiquid) blurRadiusDp else max(blurRadiusDp, 18f)
    val activeRim = if (isLiquid) rimAlpha else (rimAlpha * 0.90f)
    val activeShadowAlpha = (shadowElevation.value / 24f).coerceIn(0.25f, 0.85f)
    val shadowColor = if (c.isDark) Color.Black.copy(alpha = 0.92f) else Color(0xFF0F172A).copy(alpha = 0.56f)

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                windowTopLeft = coords.positionInWindow()
            }
            .drawBehind {
                val rPx = cornerRadius.toPx().coerceAtMost(min(size.width, size.height) * 0.5f)
                val rect = if (flatBottom) {
                    Rect(0f, 0f, size.width, size.height + rPx)
                } else {
                    Rect(0f, 0f, size.width, size.height)
                }
                val drawn = drawPlatformGlassShape(
                    backdrop = backdrop,
                    handle = handle,
                    material = material,
                    variant = variant,
                    surfaceWindowTopLeft = windowTopLeft,
                    rectA = rect,
                    radiusA = rPx,
                    rectB = rect,
                    radiusB = rPx,
                    fusePx = 0f,
                    tintColor = activeTint,
                    fallbackBackdropColor = c.background,
                    blurRadiusDp = activeBlur,
                    refractStrengthDp = refractStrengthDp,
                    bevelWidthDp = bevelWidthDp,
                    dispersion = dispersion,
                    saturation = if (isLiquid) saturation else 1.15f,
                    rimAlpha = activeRim,
                    pressGlow = 0f,
                    isDark = c.isDark,
                    shadowColor = shadowColor,
                    shadowAlpha = activeShadowAlpha,
                )
                if (!drawn) {
                    drawRoundRect(
                        color = fallbackColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = CornerRadius(rPx, rPx),
                    )
                }
            }
            .clip(shape),
    ) {
        content()
    }
}

object MochiKmpTheme {
    val colors: MochiKmpColors
        @Composable get() = LocalMochiKmpColors.current
}

fun parseHexColorKmp(hex: String?, fallback: Color = Color(0xFF5F7FE8)): Color {
    if (hex.isNullOrBlank()) return fallback
    val cleaned = hex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color(0xFF000000L or parsed)
        8 -> Color(parsed)
        else -> fallback
    }
}

fun colorToHexKmp(color: Color): String {
    val r = (color.red * 255f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f).toInt().coerceIn(0, 255)
    return "#" + r.toString(16).padStart(2, '0').uppercase() +
        g.toString(16).padStart(2, '0').uppercase() +
        b.toString(16).padStart(2, '0').uppercase()
}

/**
 * Material 3 tonal color scheme generator faithfully mirroring `mochi-compose`'s `MochiColorScheme.kt`:
 * - Dark mode follows the MD3 standard surface tone ladder (Lowest 4 / Canvas 6 / Low 10 / Container 12 / High 17 / Highest 22)
 *   subtly tinted by the seed hue so elevated panels (dropdowns, tab bar, dialogs) separate crisply from cards.
 * - Light mode uses Mochi's bright grouped ladder (Lowest 100 white cards / Low 97 / Canvas Container 95 / High 92 / Highest 90).
 * - Selected indicators (tab bar active pill, dropdown selected row) use `secondaryContainer` + `onSecondaryContainer`.
 */
fun buildMochiKmpColors(seed: Color, dark: Boolean): MochiKmpColors {
    return if (dark) {
        val lowest = lerp(Color(0xFF0C0E12), seed, 0.03f)        // Tone 4
        val canvas = lerp(Color(0xFF111318), seed, 0.035f)       // Tone 6
        val low = lerp(Color(0xFF191C22), seed, 0.04f)           // Tone 10
        val container = lerp(Color(0xFF1E2129), seed, 0.045f)    // Tone 12 (grouped cards)
        val high = lerp(Color(0xFF282C36), seed, 0.055f)         // Tone 17 (tab bar / dialogs)
        val highest = lerp(Color(0xFF323744), seed, 0.065f)      // Tone 22 (dropdown panel / menus)
        val primary = lerp(seed, Color.White, 0.30f)             // Tone 80
        val primaryCont = lerp(Color(0xFF1F283D), seed, 0.42f)   // Tone 30
        val onPrimaryCont = lerp(seed, Color.White, 0.78f)       // Tone 90
        val secondaryCont = lerp(Color(0xFF343B4D), seed, 0.30f) // M3 dark secondaryContainer
        val onSecondaryCont = lerp(Color(0xFFE0E5F4), seed, 0.14f)
        MochiKmpColors(
            isDark = true,
            background = canvas,
            surface = canvas,
            surfaceCard = container,
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            primary = primary,
            onPrimary = lerp(Color(0xFF0A1224), seed, 0.22f),
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondaryContainer = secondaryCont,
            onSecondaryContainer = onSecondaryCont,
            onSurface = Color(0xFFE4E6EF),
            onSurfaceVariant = Color(0xFFB3B8C6), // Neutral Tone 76
            outline = Color(0xFF8B909E),
            outlineVariant = Color(0xFF424754),
            error = Color(0xFFFFB4AB),
            inverseSurface = Color(0xFFE4E6EF),
            inverseOnSurface = Color(0xFF181B22),
        )
    } else {
        val lowest = Color.White                                  // Tone 100 (grouped cards & floating panels)
        val low = lerp(Color(0xFFF7F8FC), seed, 0.02f)            // Tone 97
        val container = lerp(Color(0xFFEFF1F7), seed, 0.03f)      // Tone 95 (Mochi groupedBackground)
        val high = lerp(Color(0xFFE6E9F2), seed, 0.04f)           // Tone 92
        val highest = lerp(Color(0xFFDFE3EE), seed, 0.05f)        // Tone 90
        val primary = lerp(seed, Color.Black, 0.06f)              // Tone 40
        val primaryCont = lerp(Color.White, seed, 0.18f)          // Tone 90
        val onPrimaryCont = lerp(seed, Color.Black, 0.36f)        // Tone 10
        val secondaryCont = lerp(Color(0xFFE2E6F2), seed, 0.18f)  // M3 light secondaryContainer
        val onSecondaryCont = lerp(Color(0xFF141824), seed, 0.36f)
        MochiKmpColors(
            isDark = false,
            background = container,
            surface = container,
            surfaceCard = lowest,
            surfaceContainerLowest = lowest,
            surfaceContainerLow = high,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondaryContainer = secondaryCont,
            onSecondaryContainer = onSecondaryCont,
            onSurface = Color(0xFF191C22),
            onSurfaceVariant = Color(0xFF5C6170), // Neutral Tone 40
            outline = Color(0xFF737887),
            outlineVariant = Color(0xFFC5C9D6),
            error = Color(0xFFBA1A1A),
            inverseSurface = Color(0xFF2B2F39),
            inverseOnSurface = Color(0xFFF2F4FA),
        )
    }
}

@Composable
fun MochiKmpThemeProvider(
    seedColor: Color,
    darkMode: Boolean,
    content: @Composable () -> Unit,
) {
    val target = remember(seedColor, darkMode) { buildMochiKmpColors(seedColor, darkMode) }
    val bg by animateColorAsState(target.background, tween(260), label = "bg")
    val card by animateColorAsState(target.surfaceCard, tween(260), label = "card")
    val lowest by animateColorAsState(target.surfaceContainerLowest, tween(260), label = "lowest")
    val containerLow by animateColorAsState(target.surfaceContainerLow, tween(260), label = "containerLow")
    val containerHigh by animateColorAsState(target.surfaceContainerHigh, tween(260), label = "containerHigh")
    val containerHighest by animateColorAsState(target.surfaceContainerHighest, tween(260), label = "containerHighest")
    val primary by animateColorAsState(target.primary, tween(260), label = "primary")
    val primaryContainer by animateColorAsState(target.primaryContainer, tween(260), label = "primaryContainer")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, tween(260), label = "secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, tween(260), label = "onSecondaryContainer")
    val onSurface by animateColorAsState(target.onSurface, tween(260), label = "onSurface")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, tween(260), label = "onSurfaceVariant")
    val outlineVariant by animateColorAsState(target.outlineVariant, tween(260), label = "outlineVariant")
    val animated = target.copy(
        background = bg,
        surface = bg,
        surfaceCard = card,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = containerLow,
        surfaceContainer = card,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        primary = primary,
        primaryContainer = primaryContainer,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        outlineVariant = outlineVariant,
    )
    CompositionLocalProvider(LocalMochiKmpColors provides animated) {
        ProvideNoPlatformOverscroll(content = content)
    }
}

/**
 * Pure Compose Multiplatform critically-damped rubber-band vertical overscroll modifier.
 * Gives LazyColumn / verticalScroll containers single-settle iOS/Mochi elastic bounce (zero double-bounce).
 */
fun Modifier.mochiOverscroll(maxOffsetDp: Dp = 76.dp): Modifier = composed {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tabBackdrop = LocalMochiTabBackdrop.current
    val glassMaterial = LocalMochiGlassMaterial.current
    val maxPx = with(density) { maxOffsetDp.toPx() }
    val offsetY = remember { Animatable(0f) }

    val connection = remember(maxPx, tabBackdrop, glassMaterial) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val cur = offsetY.value
                if (source == NestedScrollSource.Drag && abs(cur) > 0.5f && available.y != 0f) {
                    val pullingBack = (cur > 0f && available.y < 0f) || (cur < 0f && available.y > 0f)
                    if (pullingBack) {
                        val next = if (cur > 0f) (cur + available.y).coerceAtLeast(0f) else (cur + available.y).coerceAtMost(0f)
                        val consumed = next - cur
                        scope.launch { offsetY.snapTo(next) }
                        if (glassMaterial != MochiGlassMaterial.Default) tabBackdrop?.notifyContentMoved()
                        return Offset(0f, consumed)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (glassMaterial != MochiGlassMaterial.Default && (consumed != Offset.Zero || available != Offset.Zero)) {
                    tabBackdrop?.notifyContentMoved()
                }
                if (source == NestedScrollSource.Drag && available.y != 0f) {
                    val cur = offsetY.value
                    val resistance = 0.36f / (1f + abs(cur) / (maxPx * 0.85f))
                    val next = (cur + available.y * resistance).coerceIn(-maxPx, maxPx)
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(offsetY.value) > 0.5f) {
                    scope.launch {
                        offsetY.animateTo(
                            0f,
                            animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (abs(offsetY.value) > 0.5f) {
                    scope.launch {
                        offsetY.animateTo(
                            0f,
                            animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
                        )
                    }
                    return available
                }
                if (abs(available.y) > 350f) {
                    val impulse = (available.y * 0.14f).coerceIn(-maxPx * 6f, maxPx * 6f)
                    scope.launch {
                        offsetY.animateTo(
                            0f,
                            animationSpec = spring(dampingRatio = 1f, stiffness = 320f),
                            initialVelocity = impulse,
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer { translationY = offsetY.value }
}

/**
 * Tactile spring press-scale helper for cards, blocks, and interactive elements.
 */
fun Modifier.mochiPressScale(pressed: Boolean, targetScale: Float = 0.96f): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "mochiPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun MochiKmpSyncIcon(
    spinning: Boolean,
    tint: Color = MochiKmpTheme.colors.onSurface,
    size: Dp = 18.dp,
    contentDescription: String? = null,
) {
    val angle = if (spinning) {
        val inf = rememberInfiniteTransition(label = "syncSpin")
        val a by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "syncSpinAngle",
        )
        a
    } else 0f
    MochiKmpIcon(
        name = "refresh-cw",
        tint = tint,
        size = size,
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer { rotationZ = angle },
    )
}

@Composable
fun MochiKmpCounterText(
    text: String,
    direction: Int = 1,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MochiKmpTheme.colors.onSurface,
) {
    Box(
        modifier = Modifier.animateContentSize(
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 480f),
        ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Hidden sizer commits the target width immediately on frame 0 so adjacent buttons
        // glide smoothly both when expanding and when shrinking.
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = 1,
            modifier = Modifier.graphicsLayer { alpha = 0f },
        )
        MochiKmpBlurCrossfade(
            targetState = text,
            blurRadius = 4.dp,
            hiddenScale = 0.86f,
            slideFraction = 0.40f,
            direction = direction,
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true),
        ) { shown ->
            Text(
                text = shown,
                fontSize = fontSize,
                fontWeight = fontWeight,
                color = color,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun MochiKmpExpandable(
    visible: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        ) + fadeIn(tween(160)),
        exit = shrinkVertically(
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 480f),
        ) + fadeOut(tween(130)),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun MochiKmpSectionCrossfade(
    targetIndex: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    MochiKmpBlurCrossfade(
        targetState = targetIndex,
        modifier = modifier,
        blurRadius = 0.dp,
        hiddenScale = 0.98f,
        contentAlignment = Alignment.TopCenter,
    ) { idx ->
        content(idx)
    }
}

@Composable
fun MochiKmpPullRefreshBox(
    onRefresh: suspend () -> Unit,
    modifier: Modifier = Modifier,
    indicatorTopPadding: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = rememberMochiHaptic()
    val triggerPx = with(density) { 64.dp.toPx() }
    val maxPx = with(density) { 108.dp.toPx() }
    val pullY = remember { Animatable(0f) }
    var refreshing by remember { mutableStateOf(false) }
    var crossed by remember { mutableStateOf(false) }

    val connection = remember(triggerPx, maxPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && pullY.value > 0f && available.y < 0f && !refreshing) {
                    val next = (pullY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - pullY.value
                    scope.launch { pullY.snapTo(next) }
                    if (next < triggerPx) crossed = false
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y > 0f && !refreshing) {
                    val cur = pullY.value
                    val resistance = 0.45f / (1f + cur / (maxPx * 0.9f))
                    val next = (cur + available.y * resistance).coerceIn(0f, maxPx)
                    if (!crossed && next >= triggerPx) {
                        crossed = true
                        haptic(MochiHapticKind.Confirm)
                    }
                    scope.launch { pullY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullY.value > 0f && !refreshing) {
                    if (pullY.value >= triggerPx) {
                        refreshing = true
                        crossed = false
                        pullY.animateTo(triggerPx * 0.72f, spring(dampingRatio = 1f, stiffness = 420f))
                        try {
                            onRefresh()
                        } finally {
                            refreshing = false
                            pullY.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f))
                        }
                    } else {
                        crossed = false
                        pullY.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f))
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val progress = (pullY.value / triggerPx).coerceIn(0f, 1f)
    Box(modifier = modifier.nestedScroll(connection)) {
        Box(modifier = Modifier.fillMaxSize().graphicsLayer { translationY = pullY.value }) {
            content()
        }
        if (pullY.value > 4f || refreshing) {
            val baseOffsetPx = with(density) { indicatorTopPadding.roundToPx() }
            Surface(
                shape = CircleShape,
                color = c.surfaceCard,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, baseOffsetPx + (pullY.value * 0.48f - 12f).roundToInt().coerceAtLeast(4)) }
                    .size(34.dp)
                    .graphicsLayer {
                        val s = if (refreshing) 1f else (0.55f + 0.45f * progress)
                        scaleX = s
                        scaleY = s
                        alpha = if (refreshing) 1f else progress
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (refreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = c.primary,
                        )
                    } else {
                        MochiKmpIcon(
                            name = "refresh-cw",
                            size = 16.dp,
                            tint = if (progress >= 1f) c.primary else c.onSurfaceVariant,
                            modifier = Modifier.graphicsLayer { rotationZ = progress * 240f },
                        )
                    }
                }
            }
        }
    }
}

private val LocalMochiFloatingTopBar = compositionLocalOf { false }

/**
 * Screen scaffold that keeps a single stable composition tree across Default / Frosted / Liquid material switches
 * (preserving LazyColumn scroll state and dropdown anchor identities!), rendering an opaque TopBar in
 * Default/HarmonyOS mode and upgrading seamlessly to an iOS 26 / Mochi progressive variable-blur floating TopBar
 * in Frosted / Liquid Glass mode.
 */
@Composable
fun MochiKmpScreenScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (topPadding: Dp) -> Unit,
) {
    val c = MochiKmpTheme.colors
    val glassMaterial = LocalMochiGlassMaterial.current
    val useProgressiveGlassTopBar = glassMaterial != MochiGlassMaterial.Default && platformSupportsGlassBlur()

    val density = LocalDensity.current
    val initialStatusPx = WindowInsets.statusBars.getTop(density)
    val defaultBarPx = initialStatusPx + with(density) { 64.dp.roundToPx() }
    var topBarHeightPx by remember { mutableIntStateOf(defaultBarPx) }
    var scrollRedrawTick by remember { mutableIntStateOf(0) }
    val scrollRefreshConnection = remember(useProgressiveGlassTopBar) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (useProgressiveGlassTopBar && (consumed.y != 0f || available.y != 0f)) {
                    scrollRedrawTick++
                }
                return Offset.Zero
            }
        }
    }
    val extraFeatherPx = with(density) { 28.dp.toPx() }
    val topPaddingDp = with(density) { topBarHeightPx.toDp() }

    Box(modifier = modifier.fillMaxSize().background(c.background)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollRefreshConnection)
                .mochiProgressiveTopEdgeBlur(
                    bandHeightPx = {
                        @Suppress("UNUSED_VARIABLE")
                        val tick = scrollRedrawTick
                        topBarHeightPx.toFloat() + extraFeatherPx
                    },
                    scrimColor = c.background,
                    isDark = c.isDark,
                    enabled = useProgressiveGlassTopBar,
                ),
        ) {
            content(topPaddingDp)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.height > 0) topBarHeightPx = size.height
                },
        ) {
            CompositionLocalProvider(LocalMochiFloatingTopBar provides useProgressiveGlassTopBar) {
                topBar()
            }
        }
    }
}

@Composable
fun MochiKmpTopBar(
    title: String,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = MochiKmpTheme.colors
    val floating = LocalMochiFloatingTopBar.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (floating) Color.Transparent else c.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    fontSize = if (navigationIcon == null) 22.sp else 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = c.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (actions != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

@Composable
fun MochiKmpBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val glassEnabled = LocalMochiGlassMaterial.current != MochiGlassMaterial.Default && platformSupportsGlassBlur()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 580f),
        label = "btnScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            filled && pressed -> lerp(c.primary, Color.Black, 0.14f)
            filled -> c.primary
            glassEnabled && pressed -> if (c.isDark) c.surfaceContainerHighest.copy(alpha = 0.66f) else Color.White.copy(alpha = 0.78f)
            glassEnabled -> if (c.isDark) c.surfaceContainerHigh.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.54f)
            pressed -> c.outlineVariant.copy(alpha = 0.85f)
            else -> c.surfaceContainerLow
        },
        animationSpec = tween(120),
        label = "btnBg",
    )
    val glassBorderModifier = if (glassEnabled && !filled) {
        val rimBrush = if (c.isDark) {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f)))
        } else {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.90f), Color(0xFF0F172A).copy(alpha = 0.10f)))
        }
        Modifier.border(width = 0.75.dp, brush = rimBrush, shape = CircleShape)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .then(glassBorderModifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun MochiKmpBackButton(onClick: () -> Unit) {
    val c = MochiKmpTheme.colors
    MochiKmpBarIconButton(onClick = onClick) {
        MochiKmpIcon("chevron-left", tint = c.onSurface, size = 20.dp, contentDescription = "返回")
    }
}

@Composable
fun MochiKmpButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val c = MochiKmpTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 580f),
        label = "pillBtn",
    )
    val baseBg = when {
        destructive -> c.error.copy(alpha = if (c.isDark) 0.22f else 0.12f)
        primary -> c.primary
        else -> c.primaryContainer
    }
    val bgColor by animateColorAsState(
        targetValue = if (pressed && enabled) lerp(baseBg, c.onSurface, 0.10f) else baseBg,
        animationSpec = tween(120),
        label = "pillBtnBg",
    )
    val fgColor = when {
        destructive -> c.error
        primary -> c.onPrimary
        else -> c.onPrimaryContainer
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
        )
    }
}

@Composable
fun MochiKmpSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MochiKmpTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = c.surfaceCard,
            border = if (c.isDark) BorderStroke(0.5.dp, c.outlineVariant.copy(alpha = 0.45f))
            else BorderStroke(0.6.dp, c.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                fontSize = 12.sp,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 7.dp, end = 12.dp),
            )
        }
    }
}

@Composable
fun MochiKmpDivider(startIndent: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent, end = 16.dp),
        thickness = 0.6.dp,
        color = MochiKmpTheme.colors.outlineVariant.copy(alpha = 0.65f),
    )
}

@Composable
fun MochiKmpRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    showDivider: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = MochiKmpTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val interactive = onClick != null && enabled
    val pressBg by animateColorAsState(
        targetValue = if (pressed && interactive) c.onSurface.copy(alpha = 0.06f) else Color.Transparent,
        animationSpec = tween(110),
        label = "rowPressBg",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && interactive) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "rowScale",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pressBg)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            enabled = enabled,
                            interactionSource = interaction,
                            indication = null,
                            onClick = onClick,
                        )
                    } else Modifier
                )
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .defaultMinSize(minHeight = 54.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leading != null) {
                Box(contentAlignment = Alignment.Center) { leading() }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) c.onSurface else c.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = c.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!value.isNullOrBlank()) {
                Text(
                    text = value,
                    fontSize = 14.sp,
                    color = c.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = c.primary,
                )
            }
            if (trailing != null) {
                trailing()
            }
            if (chevron && !loading) {
                MochiKmpIcon("chevron-right", size = 16.dp, tint = c.onSurfaceVariant.copy(alpha = 0.6f))
            }
        }
        if (showDivider) {
            MochiKmpDivider(startIndent = if (leading != null) 48.dp else 16.dp)
        }
    }
}

@Composable
fun MochiKmpListButton(
    text: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    centered: Boolean = false,
    showDivider: Boolean = false,
) {
    val c = MochiKmpTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(
        targetValue = if (pressed) c.onSurface.copy(alpha = 0.06f) else Color.Transparent,
        animationSpec = tween(110),
        label = "listBtnBg",
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .mochiPressScale(pressed, 0.98f)
                .defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
        ) {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (destructive) c.error else c.primary,
            )
        }
        if (showDivider) MochiKmpDivider()
    }
}

/**
 * Mochi rubber-band resistance formula (ported from MochiElastic.kt).
 */
internal fun mochiRubberBand(overshoot: Float, dimension: Float, maxPull: Float): Float {
    if (maxPull <= 0f || dimension <= 0f || overshoot == 0f) return 0f
    val f = (1f - 1f / (abs(overshoot) * 0.55f / dimension + 1f)) * dimension
    return sign(overshoot) * f / (1f + f / maxPull)
}

/**
 * Settings-style switch row where tapping anywhere on the row (or tapping/dragging the switch)
 * toggles the value cleanly with Mochi press feedback and tactile haptics, matching MochiKmpListPickerRow.
 */
@Composable
fun MochiKmpSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
) {
    val haptic = rememberMochiHaptic()
    MochiKmpRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        leading = leading,
        trailing = {
            MochiKmpSwitch(
                checked = checked,
                onCheckedChange = { next -> if (enabled) onCheckedChange(next) },
            )
        },
        enabled = enabled,
        showDivider = showDivider,
        onClick = {
            haptic(MochiHapticKind.Click)
            onCheckedChange(!checked)
        },
    )
}

/**
 * Tactile Mochi Switch supporting BOTH tap AND finger drag-to-toggle with live thumb tracking,
 * press thumb elongation (`24.dp -> 29.dp`), outer-track micro rubber-band, and crisp haptics.
 */
@Composable
fun MochiKmpSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var crossedChecked by remember(checked) { mutableStateOf(checked) }
    val trackPullX = remember { Animatable(0f) }
    val trackPx = with(density) { 48.dp.toPx() }
    val maxPullPx = with(density) { 6.dp.toPx() }

    val activeVisual = if (dragging) dragFraction >= 0.5f else checked
    val trackColor by animateColorAsState(
        targetValue = if (activeVisual) c.primary else c.outlineVariant,
        animationSpec = tween(180),
        label = "swTrack",
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed || dragging) 29.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "swWidth",
    )
    val maxOffsetDp = 48.dp - 2.dp - thumbWidth
    val animatedOffset by animateDpAsState(
        targetValue = if (checked) maxOffsetDp else 2.dp,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 460f),
        label = "swThumb",
    )
    val dragOffsetDp = 2.dp + (maxOffsetDp - 2.dp) * dragFraction.coerceIn(0f, 1f)
    val holdScale by animateFloatAsState(
        targetValue = if (pressed || dragging) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "swHoldScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = trackPullX.value
                scaleX = holdScale + abs(trackPullX.value) * 0.008f
                scaleY = holdScale - abs(trackPullX.value) * 0.004f
            }
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .pointerInput(trackPx) {
                detectHorizontalDragGestures(
                    onDragStart = { start ->
                        dragging = true
                        crossedChecked = latestChecked
                        dragFraction = (start.x / trackPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val x = change.position.x
                        dragFraction = (x / trackPx).coerceIn(0f, 1f)
                        val nowChecked = dragFraction >= 0.5f
                        if (nowChecked != crossedChecked) {
                            crossedChecked = nowChecked
                            haptic(MochiHapticKind.Tick)
                        }
                        val over = when {
                            x < 0f -> x
                            x > trackPx -> x - trackPx
                            else -> 0f
                        }
                        scope.launch { trackPullX.snapTo(mochiRubberBand(over, trackPx, maxPullPx)) }
                    },
                    onDragEnd = {
                        val finalChecked = dragFraction >= 0.5f
                        dragging = false
                        scope.launch { trackPullX.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = 420f)) }
                        if (finalChecked != latestChecked) {
                            latestOnCheckedChange(finalChecked)
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        scope.launch { trackPullX.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = 420f)) }
                    },
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptic(MochiHapticKind.Click)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = if (dragging) dragOffsetDp else animatedOffset)
                .size(width = thumbWidth, height = 24.dp)
                .shadow(2.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(Color.White),
        )
    }
}

/**
 * Mochi Segmented Control ported verbatim from `MochiSegmentedControl.kt` + `TabBarState.kt`:
 * - Unclipped outer `track` dynamically expands horizontally around the moving `ind` pill at left/right edges (ZERO boundary clipping!).
 * - Sleek single-capsule trailing stretch (`back = lerp(pos, tail, 0.55f)` + cross-axis thinning) with iOS 26 / Mochi vertical puff on hold.
 * - Tap across items: single crisp `Click` haptic; Drag across items: crisp `Tick` per crossed segment, commits `onSelect` ONLY on release!
 */
@Composable
fun MochiKmpSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val n = items.size
    val safeIndex = selectedIndex.coerceIn(0, n - 1)
    val latestSafeIndex by rememberUpdatedState(safeIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var finger by remember { mutableFloatStateOf(safeIndex.toFloat()) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var settleTarget by remember { mutableStateOf<Int?>(null) }
    var settleFrames by remember { mutableIntStateOf(0) }

    var springPos by remember { mutableFloatStateOf(safeIndex.toFloat()) }
    var springTail by remember { mutableFloatStateOf(safeIndex.toFloat()) }
    var barOffset by remember { mutableStateOf(Offset.Zero) }
    val lift = remember { Animatable(1f) }

    val padPx = with(density) { 3.dp.toPx() }
    val hPx = with(density) { 40.dp.toPx() }
    val maxShiftX = with(density) { 4.dp.toPx() }
    val maxShiftY = with(density) { 2.dp.toPx() }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(n) {
        val posSpring = MochiFollowSpring(0.42f, 0.72f).apply { snapTo(Offset(latestSafeIndex.toFloat(), 0f)) }
        val tailSpring = MochiFollowSpring(0.24f, 0.90f).apply { snapTo(Offset(latestSafeIndex.toFloat(), 0f)) }
        val shiftSpring = MochiFollowSpring(0.30f, 0.62f).apply { snapTo(Offset.Zero) }
        var nearest = latestSafeIndex

        fun resolveTarget(): Float {
            if (held) {
                val clamped = finger.coerceIn(0f, (n - 1).toFloat())
                return clamped + mochiRubberBand(finger - clamped, 1f, 0.35f)
            }
            val s = settleTarget
            if (s != null) {
                if (s == latestSafeIndex || settleFrames <= 0) {
                    settleTarget = null
                } else {
                    settleFrames--
                    return s.toFloat()
                }
            }
            return latestSafeIndex.toFloat()
        }

        while (true) {
            val targetPos = resolveTarget()
            val settled = !held && settleTarget == null &&
                posSpring.isSettled(Offset(targetPos, 0f), 0.001f, 0.01f) &&
                tailSpring.isSettled(Offset(targetPos, 0f), 0.001f, 0.01f) &&
                shiftSpring.isSettled(Offset.Zero, 0.1f, 1f)
            if (settled) {
                if (springPos != targetPos) springPos = targetPos
                if (springTail != targetPos) springTail = targetPos
                if (barOffset != Offset.Zero) barOffset = Offset.Zero
                posSpring.snapTo(Offset(targetPos, 0f))
                tailSpring.snapTo(Offset(targetPos, 0f))
                shiftSpring.snapTo(Offset.Zero)
                nearest = latestSafeIndex
                snapshotFlow { Triple(held, settleTarget, latestSafeIndex) }
                    .first { (h, st, idx) -> h || st != null || idx.toFloat() != targetPos }
                continue
            }
            val dt = posSpring.awaitFrameDelta()
            val liveTarget = resolveTarget()
            posSpring.response = if (held) 0.22f else 0.42f
            posSpring.dampingRatio = if (held) 0.86f else 0.72f
            springPos = posSpring.step(Offset(liveTarget, 0f), dt).x
            tailSpring.response = if (held) 0.16f else 0.24f
            springTail = tailSpring.step(Offset(springPos, 0f), dt).x
            val w = totalWidthPx.coerceAtLeast(1f)
            val shiftTarget = if (held) {
                Offset(
                    mochiRubberBand(dragDelta.x, w, maxShiftX),
                    mochiRubberBand(dragDelta.y, hPx * 4f, maxShiftY),
                )
            } else {
                Offset.Zero
            }
            barOffset = shiftSpring.step(shiftTarget, dt)
            val k = springPos.roundToInt().coerceIn(0, n - 1)
            if (held && dragging && k != nearest) {
                haptic(MochiHapticKind.Tick)
            }
            nearest = k
        }
    }

    val trackColor = if (c.isDark) c.surfaceContainerLow else c.surfaceContainerHigh
    val thumbColor = if (c.isDark) c.surfaceContainerHighest else c.surfaceContainerLowest
    val thumbShadow = if (c.isDark) Color.Black.copy(alpha = 0.28f) else Color(0xFF0F172A).copy(alpha = 0.14f)
    val visualIndex = springPos.roundToInt().coerceIn(0, n - 1)

    BoxWithConstraints(
        modifier = modifier
            .height(40.dp)
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w <= 0f) return@drawBehind
                val segW = ((w - padPx * 2f) / n).coerceAtLeast(1f)
                fun slot(x: Float): Rect = Rect(padPx + x * segW, padPx, padPx + (x + 1f) * segW, h - padPx)

                // Exact MochiSegmentedControl.kt geometry: single sleek stretched capsule + unclipped horizontally wrapping track!
                val lv = lift.value
                val sy = 1f + (lv - 1f) * 0.55f
                val back = mochiLerp(springPos, springTail, 0.55f)
                val head = slot(springPos)
                val tail = slot(back)
                val span = abs(springPos - back)
                val thin = (1f - 0.16f * mochiSmoothstep(0f, 1.2f, span)).coerceIn(0.7f, 1f)
                val ind = Rect(min(head.left, tail.left), head.top, max(head.right, tail.right), head.bottom)
                    .mochiScaleAround(lv, thin * sy)
                    .translate(barOffset)
                // Track ALWAYS encloses `ind` horizontally with concentric `padPx` padding (stretches cleanly past boundaries!)
                val base = Rect(0f, 0f, w, h).translate(barOffset)
                val track = Rect(min(base.left, ind.left - padPx), base.top, max(base.right, ind.right + padPx), base.bottom)

                val trackR = track.height * 0.5f
                drawRoundRect(
                    color = trackColor,
                    topLeft = track.topLeft,
                    size = track.size,
                    cornerRadius = CornerRadius(trackR, trackR),
                )
                val indR = min(ind.width, ind.height) * 0.5f
                drawRoundRect(
                    color = thumbShadow,
                    topLeft = Offset(ind.left, ind.top + 1.5.dp.toPx()),
                    size = ind.size,
                    cornerRadius = CornerRadius(indR, indR),
                )
                drawRoundRect(
                    color = thumbColor,
                    topLeft = ind.topLeft,
                    size = ind.size,
                    cornerRadius = CornerRadius(indR, indR),
                )
            }
            .pointerInput(n, padPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    val segW = ((w - padPx * 2f) / n).coerceAtLeast(1f)
                    fun indexAt(x: Float): Float = (x - padPx - segW * 0.5f) / segW

                    val at = indexAt(down.position.x)
                    val initialTab = at.roundToInt().coerceIn(0, n - 1)
                    val onThumb = abs(at - springPos) < 0.55f
                    if (onThumb) down.consume()
                    val startPos = springPos
                    if (onThumb) {
                        finger = startPos
                        dragDelta = Offset.Zero
                        dragging = false
                        held = true
                        scope.launch { lift.animateTo(1.12f, spring(dampingRatio = 0.65f, stiffness = 500f)) }
                    }
                    var released = false
                    var dragged = false
                    var cancelledByScroll = false
                    var lastPos = down.position
                    val slop = viewConfiguration.touchSlop
                    try {
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                released = true
                                ch.consume()
                                break
                            }
                            lastPos = ch.position
                            val dx = ch.position.x - down.position.x
                            val dy = ch.position.y - down.position.y
                            if (onThumb) {
                                if (!dragged && abs(dx) > slop) {
                                    dragged = true
                                    dragging = true
                                }
                                finger = startPos + (indexAt(ch.position.x) - at)
                                dragDelta = Offset(dx, dy)
                                ch.consume()
                            } else {
                                if (ch.isConsumed || (abs(dy) > slop && abs(dy) > abs(dx))) {
                                    cancelledByScroll = true
                                    break
                                }
                                if (!dragged && abs(dx) > slop && abs(dx) > abs(dy)) {
                                    dragged = true
                                    dragging = true
                                    held = true
                                    scope.launch { lift.animateTo(1.12f, spring(dampingRatio = 0.65f, stiffness = 500f)) }
                                }
                                if (dragged) {
                                    finger = indexAt(ch.position.x)
                                    dragDelta = Offset(dx, dy)
                                    ch.consume()
                                }
                            }
                        }
                    } finally {
                        if (held) {
                            val chosen = if (released) {
                                (if (dragged) finger.roundToInt() else initialTab).coerceIn(0, n - 1)
                            } else {
                                null
                            }
                            held = false
                            dragging = false
                            dragDelta = Offset.Zero
                            if (chosen != null) {
                                settleTarget = chosen
                                settleFrames = 6
                                if (chosen != latestSafeIndex) {
                                    if (!dragged) haptic(MochiHapticKind.Click)
                                    latestOnSelect(chosen)
                                }
                            }
                            scope.launch { lift.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f)) }
                        } else if (released && !cancelledByScroll) {
                            val tapIdx = indexAt(lastPos.x).roundToInt().coerceIn(0, n - 1)
                            if (tapIdx != latestSafeIndex) {
                                settleTarget = tapIdx
                                settleFrames = 6
                                haptic(MochiHapticKind.Click)
                                latestOnSelect(tapIdx)
                            }
                        }
                    }
                }
            },
    ) {
        totalWidthPx = with(density) { maxWidth.toPx() }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .graphicsLayer {
                    translationX = barOffset.x
                    translationY = barOffset.y
                },
        ) {
            items.forEachIndexed { idx, label ->
                val active = idx == visualIndex
                val textColor by animateColorAsState(
                    if (active) c.onSurface else c.onSurfaceVariant,
                    tween(140),
                    label = "segTextColor",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Immutable
data class MochiKmpTabItem(
    val label: String,
    val icon: String,
    val badge: String? = null,
)

/**
 * Mochi Floating Capsule Tab Bar ported verbatim from `MochiTabBar.kt` + `TabBarState.kt`:
 * - Unclipped outer `bar` ALWAYS concentrically wraps the moving `ind` capsule with `padPx` padding — when dragged past left/right edges,
 *   the outer bar itself stretches smoothly around the pill (ZERO clipping or overflow bug!).
 * - Inner indicator + trailing droplet uses exact Mochi `drawTabIndicator` formula (`fuseCap = (ind.h - drop.h)/2 * 0.95f`, zero rest bloat!).
 * - Tap across tabs: single crisp `Click` haptic; Drag across tabs: crisp `Tick` per crossed tab, commits `onSelect` ONLY on release!
 * - Bottom margin equals horizontal margin (`18.dp`), never auto-collapses on scroll.
 */
@Composable
fun MochiKmpFloatingTabBar(
    items: List<MochiKmpTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val n = items.size
    val safeIndex = selectedIndex.coerceIn(0, n - 1)
    val latestSafeIndex by rememberUpdatedState(safeIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var finger by remember { mutableFloatStateOf(safeIndex.toFloat()) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var settleTarget by remember { mutableStateOf<Int?>(null) }
    var settleFrames by remember { mutableIntStateOf(0) }

    var springPos by remember { mutableFloatStateOf(safeIndex.toFloat()) }
    var springTail by remember { mutableFloatStateOf(safeIndex.toFloat()) }
    var springVel by remember { mutableFloatStateOf(0f) }
    var barOffset by remember { mutableStateOf(Offset.Zero) }
    val lift = remember { Animatable(1f) }
    val lensProgress = remember { Animatable(0f) }

    val padPx = with(density) { 4.dp.toPx() }
    val barHeightPx = with(density) { 64.dp.toPx() }
    val maxShiftX = with(density) { 6.dp.toPx() }
    val maxShiftY = with(density) { 3.dp.toPx() }
    val fusePx = with(density) { 22.dp.toPx() }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(n) {
        val posSpring = MochiFollowSpring(0.42f, 0.72f).apply { snapTo(Offset(latestSafeIndex.toFloat(), 0f)) }
        val tailSpring = MochiFollowSpring(0.24f, 0.90f).apply { snapTo(Offset(latestSafeIndex.toFloat(), 0f)) }
        val shiftSpring = MochiFollowSpring(0.30f, 0.62f).apply { snapTo(Offset.Zero) }
        var nearest = latestSafeIndex

        fun resolveTarget(): Float {
            if (held) {
                val clamped = finger.coerceIn(0f, (n - 1).toFloat())
                return clamped + mochiRubberBand(finger - clamped, 1f, 0.35f)
            }
            val s = settleTarget
            if (s != null) {
                if (s == latestSafeIndex || settleFrames <= 0) {
                    settleTarget = null
                } else {
                    settleFrames--
                    return s.toFloat()
                }
            }
            return latestSafeIndex.toFloat()
        }

        while (true) {
            val targetPos = resolveTarget()
            val settled = !held && settleTarget == null &&
                posSpring.isSettled(Offset(targetPos, 0f), 0.001f, 0.01f) &&
                tailSpring.isSettled(Offset(targetPos, 0f), 0.001f, 0.01f) &&
                shiftSpring.isSettled(Offset.Zero, 0.1f, 1f)
            if (settled) {
                if (springPos != targetPos) springPos = targetPos
                if (springTail != targetPos) springTail = targetPos
                if (springVel != 0f) springVel = 0f
                if (barOffset != Offset.Zero) barOffset = Offset.Zero
                posSpring.snapTo(Offset(targetPos, 0f))
                tailSpring.snapTo(Offset(targetPos, 0f))
                shiftSpring.snapTo(Offset.Zero)
                nearest = latestSafeIndex
                snapshotFlow { Triple(held, settleTarget, latestSafeIndex) }
                    .first { (h, st, idx) -> h || st != null || idx.toFloat() != targetPos }
                continue
            }
            val dt = posSpring.awaitFrameDelta()
            val liveTarget = resolveTarget()
            posSpring.response = if (held) 0.22f else 0.42f
            posSpring.dampingRatio = if (held) 0.86f else 0.72f
            springPos = posSpring.step(Offset(liveTarget, 0f), dt).x
            springVel = posSpring.velocity.x
            tailSpring.response = if (held) 0.16f else 0.24f
            springTail = tailSpring.step(Offset(springPos, 0f), dt).x
            val w = totalWidthPx.coerceAtLeast(1f)
            val shiftTarget = if (held) {
                Offset(
                    mochiRubberBand(dragDelta.x, w, maxShiftX),
                    mochiRubberBand(dragDelta.y, barHeightPx * 4f, maxShiftY),
                )
            } else {
                Offset.Zero
            }
            barOffset = shiftSpring.step(shiftTarget, dt)
            val k = springPos.roundToInt().coerceIn(0, n - 1)
            if (held && dragging && k != nearest) {
                haptic(MochiHapticKind.Tick)
            }
            nearest = k
        }
    }

    val barBg = (if (c.isDark) c.surfaceContainerHigh else c.surfaceContainerLowest).copy(alpha = if (c.isDark) 0.97f else 0.98f)
    val barBorder = if (c.isDark) c.outlineVariant.copy(alpha = 0.65f) else c.outlineVariant.copy(alpha = 0.70f)
    val barShadow = if (c.isDark) Color.Black.copy(alpha = 0.85f) else Color(0xFF0F172A).copy(alpha = 0.55f)
    val visualIndex = springPos.roundToInt().coerceIn(0, n - 1)
    val glassMaterial = LocalMochiGlassMaterial.current
    val tabBackdrop = LocalMochiTabBackdrop.current
    val barGlassHandle = rememberMochiGlassSurfaceHandle()
    val pillGlassHandle = rememberMochiGlassSurfaceHandle()
    var barBoxWindowTopLeft by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .onGloballyPositioned { coords ->
                    barBoxWindowTopLeft = coords.positionInWindow()
                }
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f) return@drawBehind
                    val tabW = ((w - padPx * 2f) / n).coerceAtLeast(1f)
                    fun slot(x: Float): Rect = Rect(padPx + x * tabW, padPx, padPx + (x + 1f) * tabW, h - padPx)

                    // Exact MochiTabBar.kt geometry: outer bar ALWAYS wraps `ind` concentrically with `padPx` padding!
                    val s = mochiJellyStretch(springVel) * 0.6f
                    val lv = lift.value
                    val sy = 1f + (lv - 1f) * 0.35f
                    val ind = slot(springPos)
                        .mochiScaleAround((1f + s) * lv, mochiJellyCrossScale(s) * sy)
                        .translate(barOffset)
                    val grow = max(0f, (ind.height - (h - padPx * 2f)) * 0.5f)
                    val base = Rect(-grow, 0f, w + grow, h).translate(barOffset)
                    val bar = Rect(
                        min(base.left, ind.left - padPx),
                        ind.top - padPx,
                        max(base.right, ind.right + padPx),
                        ind.bottom + padPx,
                    )
                    val barR = bar.height * 0.5f

                    // 1. Outer floating pill bar: hardware blurred & AGSL refracted glass when enabled, else M3 metaball container.
                    val raised = ((lv - 1f) / 0.12f).coerceIn(0f, 1f)
                    val isLiquid = glassMaterial == MochiGlassMaterial.Liquid
                    val barGlassDrawn = if (glassMaterial != MochiGlassMaterial.Default) {
                        val barTint = if (isLiquid) {
                            (if (c.isDark) c.surfaceContainerHigh else Color.White).copy(alpha = if (c.isDark) 0.08f else 0.06f)
                        } else {
                            (if (c.isDark) c.surfaceContainerHigh else Color.White).copy(alpha = if (c.isDark) 0.14f else 0.14f)
                        }
                        drawPlatformGlassShape(
                            backdrop = tabBackdrop,
                            handle = barGlassHandle,
                            material = glassMaterial,
                            variant = MochiGlassVariant.Regular,
                            surfaceWindowTopLeft = barBoxWindowTopLeft,
                            rectA = bar,
                            radiusA = barR,
                            rectB = bar,
                            radiusB = barR,
                            fusePx = 0f,
                            tintColor = barTint,
                            fallbackBackdropColor = c.background,
                            blurRadiusDp = if (isLiquid) 7.5f else 18f,
                            refractStrengthDp = 18f,
                            bevelWidthDp = 18f,
                            dispersion = 0.18f,
                            saturation = if (isLiquid) 1.24f else 1.18f,
                            rimAlpha = 1.0f,
                            pressGlow = if (isLiquid) raised * 0.22f else 0f,
                            isDark = c.isDark,
                            shadowColor = barShadow,
                            shadowAlpha = mochiLerp(0.45f, 0.78f, raised),
                        )
                    } else {
                        false
                    }
                    if (!barGlassDrawn) {
                        drawPlatformMetaball(
                            rectA = bar,
                            radiusA = barR,
                            rectB = bar,
                            radiusB = barR,
                            fusePx = 0f,
                            colorA = barBg,
                            colorB = barBg,
                            shadowColor = barShadow,
                            shadowAlpha = mochiLerp(0.45f, 0.78f, raised),
                            merge = 1f,
                        )
                        drawRoundRect(
                            color = barBorder,
                            topLeft = bar.topLeft,
                            size = bar.size,
                            cornerRadius = CornerRadius(barR, barR),
                            style = Stroke(width = 0.8.dp.toPx()),
                        )
                    }

                    // 2. Active capsule slider + trailing droplet:
                    // In Liquid Glass mode while held/dragged, turns into a clear optical refractive water-drop lens!
                    val dropletPos = springPos + mochiRubberBand(springTail - springPos, 1f, 0.5f)
                    val gap = abs(springPos - dropletPos)
                    val indR = min(ind.width, ind.height) * 0.5f
                    val hasDroplet = gap > 0.03f && fusePx > 0f
                    val drop: Rect
                    val dropR: Float
                    val activeFuse: Float
                    if (hasDroplet) {
                        val k = mochiLerp(0.66f, 0.45f, mochiSmoothstep(0.3f, 1.4f, gap))
                        val cell = slot(dropletPos).translate(barOffset)
                        val hw = cell.width * k * 0.5f
                        val hh = ind.height * k * 0.5f
                        drop = Rect(cell.center.x - hw, cell.center.y - hh, cell.center.x + hw, cell.center.y + hh)
                        dropR = min(drop.width, drop.height) * 0.5f
                        val fuseCap = max(0f, ind.height - drop.height) * 0.5f * 0.95f
                        val rawFuse = fusePx * mochiProximityFuse(drop, ind, tabW * 1.1f) * mochiSmoothstep(0.03f, 0.2f, gap)
                        activeFuse = min(rawFuse, fuseCap)
                    } else {
                        drop = ind
                        dropR = indR
                        activeFuse = 0f
                    }

                    val lp = if (barGlassDrawn && isLiquid) lensProgress.value.coerceIn(0f, 1f) else 0f
                    val basePillAlpha = if (barGlassDrawn) {
                        if (isLiquid) (if (c.isDark) 0.44f else 0.40f) else (if (c.isDark) 0.54f else 0.52f)
                    } else {
                        1f
                    }
                    val fadedBaseAlpha = basePillAlpha * (1f - lp)
                    if (fadedBaseAlpha > 0.01f) {
                        val pillColor = c.secondaryContainer.copy(alpha = fadedBaseAlpha)
                        if (hasDroplet) {
                            drawPlatformMetaball(
                                rectA = drop,
                                radiusA = dropR,
                                rectB = ind,
                                radiusB = indR,
                                fusePx = activeFuse,
                                colorA = pillColor,
                                colorB = pillColor,
                                shadowColor = Color.Transparent,
                                shadowAlpha = 0f,
                                merge = 1f,
                            )
                        } else {
                            drawRoundRect(
                                color = pillColor,
                                topLeft = ind.topLeft,
                                size = ind.size,
                                cornerRadius = CornerRadius(indR, indR),
                            )
                        }
                    }

                    if (lp > 0.01f) {
                        val lensTint = c.secondaryContainer.copy(alpha = mochiLerp(0.32f, 0.14f, lp))
                        drawPlatformGlassShape(
                            backdrop = tabBackdrop,
                            handle = pillGlassHandle,
                            material = MochiGlassMaterial.Liquid,
                            variant = MochiGlassVariant.ClearLens,
                            surfaceWindowTopLeft = barBoxWindowTopLeft,
                            rectA = drop,
                            radiusA = dropR,
                            rectB = ind,
                            radiusB = indR,
                            fusePx = activeFuse,
                            tintColor = lensTint,
                            fallbackBackdropColor = c.background,
                            blurRadiusDp = mochiLerp(7f, 2.5f, lp),
                            refractStrengthDp = mochiLerp(12f, 24f, lp),
                            bevelWidthDp = 16f,
                            dispersion = 0.26f * lp,
                            saturation = 1.28f,
                            rimAlpha = lp,
                            pressGlow = lp * 0.55f,
                            isDark = c.isDark,
                            shadowColor = barShadow,
                            shadowAlpha = 0.22f * lp,
                            alpha = lp,
                        )
                    }
                }
                .pointerInput(n, padPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val w = size.width.toFloat()
                        val tabW = ((w - padPx * 2f) / n).coerceAtLeast(1f)
                        fun indexAt(x: Float): Float = (x - padPx - tabW * 0.5f) / tabW

                        val initialTab = indexAt(down.position.x).roundToInt().coerceIn(0, n - 1)
                        finger = initialTab.toFloat()
                        dragDelta = Offset.Zero
                        dragging = false
                        held = true
                        scope.launch { lift.animateTo(1.12f, spring(dampingRatio = 0.65f, stiffness = 500f)) }
                        // Delay clear-lens morph slightly so quick taps slide cleanly with zero flash,
                        // while press-and-hold or dragging smoothly engages the refractive crystal droplet lens!
                        val holdLensJob = scope.launch {
                            delay(115L)
                            lensProgress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 420f))
                        }

                        var released = false
                        var dragged = false
                        val slop = viewConfiguration.touchSlop
                        try {
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    released = true
                                    break
                                }
                                if (!dragged && (ch.position - down.position).getDistance() > slop) {
                                    dragged = true
                                    dragging = true
                                    holdLensJob.cancel()
                                    scope.launch {
                                        lensProgress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 440f))
                                    }
                                }
                                if (dragged) {
                                    finger = indexAt(ch.position.x)
                                    dragDelta = ch.position - down.position
                                }
                                ch.consume()
                            }
                        } finally {
                            holdLensJob.cancel()
                            val chosen = if (released) {
                                (if (dragged) finger.roundToInt() else initialTab).coerceIn(0, n - 1)
                            } else {
                                null
                            }
                            held = false
                            dragging = false
                            dragDelta = Offset.Zero
                            if (chosen != null) {
                                settleTarget = chosen
                                settleFrames = 6
                                if (chosen != latestSafeIndex) {
                                    if (!dragged) haptic(MochiHapticKind.Click)
                                    latestOnSelect(chosen)
                                }
                            }
                            scope.launch { lift.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f)) }
                            scope.launch { lensProgress.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 440f)) }
                        }
                    }
                },
        ) {
            totalWidthPx = with(density) { maxWidth.toPx() }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .graphicsLayer {
                        translationX = barOffset.x
                        translationY = barOffset.y
                    },
            ) {
                items.forEachIndexed { idx, tab ->
                    val active = idx == visualIndex
                    val tint by animateColorAsState(
                        if (active) c.onSecondaryContainer else c.onSurfaceVariant,
                        tween(160),
                        label = "tabTint",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (active) 1.08f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = 460f),
                        label = "tabIconScale",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            ) {
                                MochiKmpIcon(
                                    name = tab.icon,
                                    size = 20.dp,
                                    tint = tint,
                                    filled = active,
                                    contentDescription = tab.label,
                                )
                                if (!tab.badge.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-4).dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(c.error)
                                            .padding(horizontal = 4.dp, vertical = 0.5.dp),
                                    ) {
                                        Text(
                                            text = tab.badge,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MochiKmpToastHost(
    toast: CampusToastModel?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MochiKmpTheme.colors
    val scope = rememberCoroutineScope()
    val toastDragY = remember { Animatable(0f) }
    var retained by remember { mutableStateOf(toast) }
    if (toast != null) retained = toast

    LaunchedEffect(toast?.seq) {
        if (toast != null) {
            toastDragY.snapTo(0f)
            delay(toast.durationMillis)
            onDismiss()
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically(
                initialOffsetY = { -it - 44 },
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
            ) + fadeIn(tween(140)) + scaleIn(
                initialScale = 0.85f,
                animationSpec = spring(dampingRatio = 0.64f, stiffness = 460f),
            ),
            exit = slideOutVertically(
                targetOffsetY = { -it - 30 },
                animationSpec = tween(180, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(140)) + scaleOut(targetScale = 0.90f, animationSpec = tween(150)),
        ) {
            val shown = retained ?: return@AnimatedVisibility
            MochiKmpGlassPanel(
                cornerRadius = 24.dp,
                fallbackColor = c.inverseSurface,
                glassTintColor = c.inverseSurface.copy(alpha = 0.50f),
                frostedTintColor = c.inverseSurface.copy(alpha = 0.64f),
                blurRadiusDp = 12f,
                refractStrengthDp = 14f,
                bevelWidthDp = 16f,
                dispersion = 0.20f,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .offset { IntOffset(0, toastDragY.value.roundToInt()) }
                    .widthIn(max = 340.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                val raw = toastDragY.value + dragAmount
                                val next = if (raw > 0f) mochiRubberBand(raw, 60f, 22f) else raw.coerceAtLeast(-72f)
                                scope.launch { toastDragY.snapTo(next) }
                            },
                            onDragEnd = {
                                if (toastDragY.value < -24f) {
                                    onDismiss()
                                } else {
                                    scope.launch { toastDragY.animateTo(0f, spring(dampingRatio = 0.60f, stiffness = 460f)) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { toastDragY.animateTo(0f, spring(dampingRatio = 0.60f, stiffness = 460f)) }
                            },
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = shown.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.inverseOnSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!shown.subtitle.isNullOrBlank()) {
                        Text(
                            text = shown.subtitle,
                            fontSize = 12.sp,
                            color = c.inverseOnSurface.copy(alpha = 0.84f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MochiKmpChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(if (selected) c.primary else c.surfaceContainerLow, tween(180), label = "chipBg")
    val fg by animateColorAsState(if (selected) c.onPrimary else c.onSurfaceVariant, tween(180), label = "chipFg")
    Box(
        modifier = Modifier
            .mochiPressScale(pressed, 0.92f)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (!selected) haptic(MochiHapticKind.Click)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
fun MochiKmpStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    large: Boolean = false,
    centered: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = MochiKmpTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .mochiPressScale(pressed, 0.94f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                        .padding(6.dp)
                } else Modifier.padding(4.dp)
            ),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            MochiKmpCounterText(
                text = value,
                fontSize = if (large) 42.sp else 23.sp,
                fontWeight = FontWeight.Bold,
                color = c.onSurface,
            )
            if (!unit.isNullOrBlank()) {
                Text(
                    text = unit,
                    fontSize = if (large) 16.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = if (large) 6.dp else 3.dp),
                )
            }
        }
        Text(
            text = label,
            fontSize = 12.sp,
            color = c.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
fun MochiKmpEmptyState(
    title: String,
    message: String? = null,
    iconName: String = "info",
    action: (@Composable () -> Unit)? = null,
) {
    val c = MochiKmpTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MochiKmpIcon(iconName, size = 38.dp, tint = c.onSurfaceVariant.copy(alpha = 0.7f))
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = c.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                fontSize = 13.sp,
                color = c.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(6.dp))
            action()
        }
    }
}

@Composable
fun MochiKmpTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    secure: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 8,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = MochiKmpTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leading != null) leading()
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 15.sp,
                    color = c.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    color = c.onSurface,
                ),
                cursorBrush = SolidColor(c.primary),
                visualTransformation = if (secure) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = keyboardOptions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun MochiKmpAvatar(
    initials: String,
    size: Dp = 40.dp,
) {
    val c = MochiKmpTheme.colors
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(c.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.take(1).ifEmpty { "N" },
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            color = c.onPrimaryContainer,
        )
    }
}

@Composable
fun MochiKmpCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val bg by animateColorAsState(if (checked) c.primary else Color.Transparent, tween(160), label = "cbBg")
    val border by animateColorAsState(if (checked) c.primary else c.outline, tween(160), label = "cbBorder")
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "cbScale",
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(22.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.6.dp, border, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic(MochiHapticKind.Click)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 600f)) + fadeIn(tween(100)),
            exit = scaleOut(tween(100)) + fadeOut(tween(100)),
        ) {
            MochiKmpIcon("check", size = 14.dp, tint = c.onPrimary)
        }
    }
}

@Composable
fun MochiKmpProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val c = MochiKmpTheme.colors
    val anim by animateFloatAsState(
        progress.coerceIn(0f, 1f),
        spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "prog",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(c.surfaceContainerLow),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(anim)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

@Immutable
data class MochiKmpDialogButton(
    val label: String,
    val primary: Boolean = false,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit = {},
)

/**
 * Centered pure-Compose modal dialog with Mochi spring scale-pop entrance, IME-safe centering,
 * and automatic root portal hoisting so it covers the floating tab bar and renders real glass.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MochiKmpDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    buttons: List<MochiKmpDialogButton> = emptyList(),
    dismissOnOutsideTap: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val portalHost = LocalMochiPortalHost.current
    if (portalHost != null) {
        val slotId = remember(portalHost) { portalHost.allocateId() }
        var mounted by remember { mutableStateOf(visible) }
        if (visible && !mounted) mounted = true
        val latestVisible by rememberUpdatedState(visible)
        val latestDismiss by rememberUpdatedState(onDismissRequest)
        val latestTitle by rememberUpdatedState(title)
        val latestMessage by rememberUpdatedState(message)
        val latestButtons by rememberUpdatedState(buttons)
        val latestOutside by rememberUpdatedState(dismissOnOutsideTap)
        val latestContent by rememberUpdatedState(content)
        SideEffect {
            if (mounted) {
                portalHost.upsert(slotId) {
                    MochiKmpDialogImpl(
                        visible = latestVisible,
                        onDismissRequest = latestDismiss,
                        title = latestTitle,
                        message = latestMessage,
                        buttons = latestButtons,
                        dismissOnOutsideTap = latestOutside,
                        content = latestContent,
                    )
                }
            }
        }
        DisposableEffect(portalHost, slotId) {
            onDispose { portalHost.remove(slotId) }
        }
        return
    }
    MochiKmpDialogImpl(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title,
        message = message,
        buttons = buttons,
        dismissOnOutsideTap = dismissOnOutsideTap,
        content = content,
    )
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun MochiKmpDialogImpl(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    buttons: List<MochiKmpDialogButton> = emptyList(),
    dismissOnOutsideTap: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = MochiKmpTheme.colors
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = visible
    PlatformBackHandler(enabled = visible && dismissOnOutsideTap) {
        onDismissRequest()
    }
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.44f))
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (dismissOnOutsideTap) onDismissRequest()
                }
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val dialogSurface = if (c.isDark) c.surfaceContainerHigh else c.surfaceContainerLowest
            MochiKmpGlassPanel(
                cornerRadius = 26.dp,
                variant = MochiGlassVariant.Thick,
                fallbackColor = dialogSurface,
                glassTintColor = dialogSurface.copy(alpha = 0.16f),
                frostedTintColor = dialogSurface.copy(alpha = 0.24f),
                blurRadiusDp = 14f,
                refractStrengthDp = 16f,
                bevelWidthDp = 22f,
                dispersion = 0.14f,
                shadowElevation = 20.dp,
                fallbackBorder = if (c.isDark) BorderStroke(0.8.dp, c.outlineVariant.copy(alpha = 0.6f)) else null,
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.82f,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
                        ) + fadeIn(tween(150)),
                        exit = scaleOut(
                            targetScale = 0.89f,
                            animationSpec = tween(140, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(130)),
                    )
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.onSurface,
                        )
                    }
                    if (!message.isNullOrBlank()) {
                        Text(
                            text = message,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = c.onSurfaceVariant,
                            modifier = Modifier.verticalScroll(rememberScrollState()).weight(1f, fill = false),
                        )
                    }
                    if (content != null) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = content,
                        )
                    }
                    if (buttons.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            buttons.forEach { btn ->
                                MochiKmpButton(
                                    text = btn.label,
                                    onClick = btn.onClick,
                                    primary = btn.primary,
                                    destructive = btn.destructive,
                                    enabled = btn.enabled,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure-Compose bottom sheet overlay with smooth spring slide-up, interactive drag-down to dismiss,
 * and automatic root portal hoisting so it covers the floating tab bar and renders real glass.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MochiKmpBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val portalHost = LocalMochiPortalHost.current
    if (portalHost != null) {
        val slotId = remember(portalHost) { portalHost.allocateId() }
        var mounted by remember { mutableStateOf(visible) }
        if (visible && !mounted) mounted = true
        val latestVisible by rememberUpdatedState(visible)
        val latestDismiss by rememberUpdatedState(onDismissRequest)
        val latestTitle by rememberUpdatedState(title)
        val latestActions by rememberUpdatedState(actions)
        val latestContent by rememberUpdatedState(content)
        SideEffect {
            if (mounted) {
                portalHost.upsert(slotId) {
                    MochiKmpBottomSheetImpl(
                        visible = latestVisible,
                        onDismissRequest = latestDismiss,
                        title = latestTitle,
                        actions = latestActions,
                        content = latestContent,
                    )
                }
            }
        }
        DisposableEffect(portalHost, slotId) {
            onDispose { portalHost.remove(slotId) }
        }
        return
    }
    MochiKmpBottomSheetImpl(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title,
        actions = actions,
        content = content,
    )
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun MochiKmpBottomSheetImpl(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MochiKmpTheme.colors
    val scope = rememberCoroutineScope()
    val dragY = remember { Animatable(0f) }
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = visible

    LaunchedEffect(visible) {
        if (visible) dragY.snapTo(0f)
    }

    PlatformBackHandler(enabled = visible) {
        onDismissRequest()
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(180)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val sheetSurface = if (c.isDark) c.surfaceContainerLow else c.surfaceContainerLowest
            MochiKmpGlassPanel(
                cornerRadius = 28.dp,
                variant = MochiGlassVariant.Thick,
                flatBottom = true,
                fallbackColor = sheetSurface,
                glassTintColor = sheetSurface.copy(alpha = 0.18f),
                frostedTintColor = sheetSurface.copy(alpha = 0.26f),
                blurRadiusDp = 14f,
                refractStrengthDp = 16f,
                bevelWidthDp = 22f,
                dispersion = 0.12f,
                shadowElevation = 22.dp,
                fallbackBorder = if (c.isDark) BorderStroke(0.8.dp, c.outlineVariant.copy(alpha = 0.55f)) else null,
                modifier = Modifier
                    .animateEnterExit(
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = spring(dampingRatio = 0.80f, stiffness = 400f),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { it },
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                        ),
                    )
                    .offset { IntOffset(0, dragY.value.roundToInt()) }
                    .fillMaxWidth()
                    .imePadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { _, delta ->
                                        val raw = dragY.value + delta
                                        val next = if (raw < 0f) {
                                            mochiRubberBand(raw, 220f, 26f)
                                        } else {
                                            raw
                                        }
                                        scope.launch { dragY.snapTo(next) }
                                    },
                                    onDragEnd = {
                                        if (dragY.value > 130f) {
                                            onDismissRequest()
                                        } else {
                                            scope.launch {
                                                dragY.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f))
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            dragY.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f))
                                        }
                                    },
                                )
                            },
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(c.outlineVariant),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MochiKmpBarIconButton(onClick = onDismissRequest) {
                                MochiKmpIcon("x", tint = c.onSurface, size = 18.dp, contentDescription = "关闭")
                            }
                            Text(
                                text = title,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.onSurface,
                            )
                            if (actions != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    content = actions,
                                )
                            } else {
                                Spacer(Modifier.size(38.dp))
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
fun MochiKmpPickerSheet(
    visible: Boolean,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    MochiKmpBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
    ) {
        MochiKmpSection {
            options.forEachIndexed { idx, opt ->
                val selected = idx == selectedIndex
                MochiKmpRow(
                    title = opt,
                    trailing = if (selected) {
                        { MochiKmpIcon("check", tint = c.primary, size = 18.dp) }
                    } else null,
                    showDivider = idx < options.lastIndex,
                    onClick = {
                        haptic(MochiHapticKind.Click)
                        onSelect(idx)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
fun MochiKmpColorPalette(
    colors: List<Color>,
    selected: Color?,
    onSelect: (Color) -> Unit,
    custom: Boolean = false,
) {
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val modalHost = LocalMochiModalHost.current
    val isCustomSelected = selected != null && colors.none { colorToHexKmp(it) == colorToHexKmp(selected) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach { swatch ->
            val isSelected = selected != null && colorToHexKmp(swatch) == colorToHexKmp(selected)
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.12f else 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
                label = "swatchScale",
            )
            Box(
                modifier = Modifier
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .then(
                        if (isSelected) Modifier.border(2.5.dp, c.onSurface, CircleShape)
                        else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic(MochiHapticKind.Click)
                        onSelect(swatch)
                    },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelected,
                    enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 550f)) + fadeIn(tween(100)),
                    exit = scaleOut(tween(100)) + fadeOut(tween(100)),
                ) {
                    MochiKmpIcon("check", size = 14.dp, tint = Color.White)
                }
            }
        }
        if (custom) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (isCustomSelected) selected!! else c.surfaceContainerLow)
                    .border(
                        width = if (isCustomSelected) 2.5.dp else 1.2.dp,
                        color = if (isCustomSelected) c.onSurface else c.outline,
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic(MochiHapticKind.Click)
                        modalHost?.showColorPickerSheet(
                            title = "自定义主题色",
                            initialColor = selected ?: colors.firstOrNull() ?: c.primary,
                            presets = colors,
                            onConfirm = onSelect,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                MochiKmpIcon(
                    name = if (isCustomSelected) "check" else "plus",
                    size = 14.dp,
                    tint = if (isCustomSelected) Color.White else c.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Native iOS / Mochi push-pop parallax navigation container with proper z-ordering.
 */
@Composable
fun MochiKmpNavContainer(
    currentKey: String,
    depth: Int,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    AnimatedContent(
        targetState = depth to currentKey,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val pushing = targetState.first >= initialState.first
            val spec = spring<IntOffset>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 380f,
            )
            if (pushing) {
                val enter = slideInHorizontally(animationSpec = spec) { it }
                val exit = slideOutHorizontally(animationSpec = spec) { -it / 4 } +
                    fadeOut(tween(240), targetAlpha = 0.82f)
                (enter togetherWith exit).apply { targetContentZIndex = targetState.first.toFloat() }
            } else {
                val enter = slideInHorizontally(animationSpec = spec) { -it / 4 } +
                    fadeIn(tween(220), initialAlpha = 0.82f)
                val exit = slideOutHorizontally(animationSpec = spec) { it }
                (enter togetherWith exit).apply { targetContentZIndex = targetState.first.toFloat() }
            }
        },
        label = "mochiKmpNav",
    ) { (_, route) ->
        content(route)
    }
}

/**
 * Fast 120Hz hardware-composited directional crossfade + subtle scale when switching root bottom tabs.
 * Avoids full-screen 2K dual BlurEffect GPU spikes while keeping smooth Mochi spring feel.
 */
@Composable
fun MochiKmpTabContent(
    tabIndex: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    AnimatedContent(
        targetState = tabIndex,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val forward = targetState >= initialState
            val drift = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 460f)
            val enter = slideInHorizontally(animationSpec = drift) { if (forward) it / 16 else -it / 16 } +
                fadeIn(tween(170)) +
                scaleIn(initialScale = 0.985f, animationSpec = tween(170))
            val exit = slideOutHorizontally(animationSpec = tween(130)) { if (forward) -it / 20 else it / 20 } +
                fadeOut(tween(120))
            enter togetherWith exit
        },
        label = "mochiTabContent",
    ) { idx ->
        content(idx)
    }
}
