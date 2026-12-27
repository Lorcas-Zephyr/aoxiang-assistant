// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.onEach
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.ios.iosControlPalette
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.navigation.MochiNavigationPlacement
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.nothing.nothingControlPalette
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.DefaultKeyColor
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.isDark
import ui.feice.mochi.theme.mochiGlassMaterials

internal enum class DemoStyle { Mochi, Ios }

internal val SmallestWidthRange = 320..1920

internal enum class DemoLayout {
    Phone,
    Tablet,
    ;

    val title: String
        get() = when (this) {
            Phone -> tr("手机", "Phone", "Teléfono")
            Tablet -> tr("平板", "Tablet", "Tableta")
        }
}

private val topBarOptions
    get() = listOf(
        tr("毛玻璃") to MochiTopBarStyle.Frosted,
        tr("渐变模糊") to MochiTopBarStyle.GradientBlur,
        tr("实色渐隐") to MochiTopBarStyle.SolidFade,
        tr("半透明渐隐") to MochiTopBarStyle.TranslucentFade,
    )

private val topBarLabels get() = topBarOptions.map { it.first }.toImmutableList()

@Composable
internal fun TopBarStyleRow(style: MochiTopBarStyle, onSelect: (MochiTopBarStyle) -> Unit) {
    MochiListPickerRow(
        tr("顶栏样式"),
        topBarLabels,
        topBarOptions.indexOfFirst { it.second == style },
        { onSelect(topBarOptions[it].second) },
    )
}

internal enum class NothingMode { System, Light, Dark }

/** iOS 外观的「模式」此刻是不是深色 */
internal fun NothingMode.isDark(systemDark: Boolean): Boolean = when (this) {
    NothingMode.Light -> false
    NothingMode.Dark -> true
    NothingMode.System -> systemDark
}

@Stable
internal class DemoAppearance(private val prefs: DemoSettings) {
    // null 表示跟随实际窗口，首次启动和旧版升级均自动识别。
    var layoutOverride by mutableStateOf(DemoLayout.entries.firstOrNull { it.name == prefs.getString("layoutOverride", null) })
        private set

    var widthOverride by mutableStateOf(prefs.getInt("smallestWidthDp", 0).takeIf { it in SmallestWidthRange })
        private set

    fun selectWidth(width: Int?) {
        if (width == widthOverride || (width != null && width !in SmallestWidthRange)) return
        layoutChanged = true
        widthOverride = width
        prefs.edit().putInt("smallestWidthDp", width ?: 0).apply()
    }

    /** null 表示按窗口宽度自动选 */
    var navigationPlacement by mutableStateOf(
        MochiNavigationPlacement.entries.firstOrNull { it.name == prefs.getString("navigationPlacement", null) },
    )
        private set

    fun selectNavigation(placement: MochiNavigationPlacement?) {
        navigationPlacement = placement
        prefs.edit().putString("navigationPlacement", placement?.name.orEmpty()).apply()
    }

    var layoutChanged = false
        private set

    /** 窗口跨过手机与平板的分界时，换上来的那套导航从这里接着显示 */
    var lastRoute: String? = null

    fun selectLayout(layout: DemoLayout?) {
        if (layoutOverride == layout) return
        layoutChanged = true
        layoutOverride = layout
        prefs.edit().putString("layoutOverride", layout?.name.orEmpty()).apply()
    }

    var style by mutableStateOf(enumValue(prefs.getString("style", null), DemoStyle.Mochi))
    var nothingPalette by mutableStateOf(prefs.getBoolean("nothingPalette", false))
    var frosted by mutableStateOf(prefs.getBoolean("frostedGlass", false))
    var nothingMode by mutableStateOf(enumValue(prefs.getString("nothingMode", null), NothingMode.System))

    // 未显式设置时按当前外观给默认值（iOS 默认开纯黑，Mochi 与 Nothing 默认关）；用户拨动开关后以用户选择为准并持久化
    private var pureBlackOverride by mutableStateOf<Boolean?>(
        if (prefs.contains("pureBlackDark")) prefs.getBoolean("pureBlackDark", false) else null,
    )
    val pureBlackDark: Boolean
        get() = pureBlackOverride ?: (style == DemoStyle.Ios)

    fun setPureBlackDark(enabled: Boolean) {
        pureBlackOverride = enabled
        controller.pureBlackDark = enabled
    }

    // 旧版本其他键里的玻璃开关（或用的是 iOS 外观）沿用为打开
    private val wasIos = prefs.getString("style", null) == DemoStyle.Ios.name
    var glass by mutableStateOf(prefs.getBoolean("glass", prefs.getBoolean("mochiGlass", prefs.getBoolean("liquidGlass", wasIos))))

    /** 栏和控件的玻璃；选择列表、警告框用库默认的厚实玻璃（见 mochiGlassMaterials） */
    val glassMaterial: MochiGlass get() = if (frosted) FrostedBarGlass else MochiGlassDefaults.Regular
    var predictiveBack by mutableStateOf(prefs.getBoolean("predictiveBack", true))

    var topBarStyle by mutableStateOf(
        enumValue(
            prefs.getString("topBarStyle", null),
            if (prefs.getBoolean("topBarBlur", true)) MochiTopBarStyle.Frosted else MochiTopBarStyle.SolidFade,
        ),
    )

    var serif by mutableStateOf(prefs.getBoolean("mochiSerif", false))

    // 走完或跳过引导才记下；没走完下次启动还会弹出
    var onboarded by mutableStateOf(prefs.getBoolean("onboarded", false))

    /** 引导现在是否盖在 App 上面（不持久化） */
    var onboarding by mutableStateOf(!onboarded)

    var hideNotice by mutableStateOf(prefs.getBoolean("hideNotice", false))

    /** 整套换装（主题、明暗）的揭开转场，MainActivity 在最外层接上 */
    var reveal: MochiThemeRevealState? = null

    fun finishOnboarding() {
        onboarded = true
        onboarding = false
    }

    private val initialMode = enumValue(prefs.getString("mochiMode", null), ColorSchemeMode.MonetSystem).let {
        if (supportsWallpaperColors) it else it.withoutWallpaper()
    }

    val controller = ThemeController(
        initialMode,
        Color(prefs.getInt("mochiSeed", DefaultKeyColor.toArgb())),
        enumValue(prefs.getString("mochiPalette", null), PaletteStyle.TonalSpot),
        Double.fromBits(prefs.getLong("mochiContrastBits", 0L)),
        pureBlackDark = pureBlackDark,
    )

    /** 当前主题在指定明暗下的配色，供根部主题与预览使用 */
    @Composable
    fun colorScheme(dark: Boolean, preview: DemoStyle = style): MochiColorScheme {
        val pureBlack = pureBlackOverride ?: (preview == DemoStyle.Ios)
        return when (preview) {
            DemoStyle.Ios -> iosColorScheme(dark, pureBlackDark = pureBlack)

            DemoStyle.Mochi -> if (nothingPalette) {
                nothingColorScheme(dark, pureBlackDark = pureBlack)
            } else {
                controller.colorScheme(dark, pureBlackDark = pureBlack)
            }
        }
    }

    /** 当前主题的控件配色；Mochi 用组件默认 */
    fun controlPalette(dark: Boolean, preview: DemoStyle = style): MochiControlPalette? = when (preview) {
        DemoStyle.Ios -> if (dark) IosDarkControlPalette else IosLightControlPalette

        DemoStyle.Mochi -> if (nothingPalette) {
            if (dark) NothingDarkControlPalette else NothingLightControlPalette
        } else {
            null
        }
    }

    fun snapshot(): List<Any> = listOf(
        style,
        nothingMode,
        nothingPalette,
        pureBlackOverride ?: "auto",
        frosted,
        glass,
        predictiveBack,
        topBarStyle,
        serif,
        onboarded,
        hideNotice,
        controller.colorSchemeMode,
        controller.keyColor,
        controller.paletteStyle,
        controller.contrastLevel,
    )

    private var dirty = false

    init {
        if (LegacyPrefKeys.any { prefs.contains(it) }) {
            val editor = prefs.edit()
            for (k in LegacyPrefKeys) editor.remove(k)
            editor.apply()
        }
    }

    fun markDirty() {
        dirty = true
    }

    fun persist() {
        if (!dirty) return
        dirty = false
        val editor = prefs.edit()
            .putString("style", style.name)
            .putString("nothingMode", nothingMode.name)
            .putBoolean("predictiveBack", predictiveBack)
            .putBoolean("glass", glass)
            .putBoolean("nothingPalette", nothingPalette)
            .putBoolean("frostedGlass", frosted)
            .putString("topBarStyle", topBarStyle.name)
            .putBoolean("onboarded", onboarded)
            .putBoolean("hideNotice", hideNotice)
            .putBoolean("mochiSerif", serif)
            .putString("mochiMode", controller.colorSchemeMode.name)
            .putInt("mochiSeed", controller.keyColor.toArgb())
            .putString("mochiPalette", controller.paletteStyle.name)
            .putLong("mochiContrastBits", controller.contrastLevel.toBits())
        val explicitPureBlack = pureBlackOverride
        if (explicitPureBlack != null) {
            editor.putBoolean("pureBlackDark", explicitPureBlack)
        } else {
            editor.remove("pureBlackDark")
        }
        editor.apply()
    }
}

private val IosLightControlPalette by lazy { iosControlPalette(isDark = false) }
private val IosDarkControlPalette by lazy { iosControlPalette(isDark = true) }
private val NothingLightControlPalette by lazy { nothingControlPalette(isDark = false) }
private val NothingDarkControlPalette by lazy { nothingControlPalette(isDark = true) }

private val FrostedBarGlass = MochiGlass(style = MochiGlassStyle.Frosted)

private val LegacyPrefKeys = arrayOf(
    "liquidStyle",
    "liquidTint",
    "liquidAdaptive",
    "mochiGlassPresets",
    "glassBlurOnly",
    "glassTint",
    "glass27Tint",
    "glassStyle",
    "glass27LightBrightness",
    "glass27DarkBrightness",
    "hdrMode",
    "hdrStrength",
    "hapticProfile",
    "hapticIntensity",
    "hapticLiquidTension",
    "hapticContinuousTexture",
    "hapticBackend",
    "soundEnabled",
    "soundVolume",
    "subpixelText",
)

private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

internal val LocalDemoAppearance = staticCompositionLocalOf<DemoAppearance?> { null }

@OptIn(FlowPreview::class)
@Composable
internal fun rememberDemoAppearance(): DemoAppearance {
    val prefs = rememberDemoSettings("appearance")
    val appearance = remember(prefs) { DemoAppearance(prefs) }
    LaunchedEffect(appearance) {
        snapshotFlow { appearance.snapshot() }
            .drop(1)
            .onEach { appearance.markDirty() }
            .debounce(200)
            .collect { appearance.persist() }
    }
    DisposableEffect(appearance) {
        onDispose { appearance.persist() }
    }
    return appearance
}

@Composable
internal fun DemoTheme(appearance: DemoAppearance, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = if (appearance.style == DemoStyle.Ios) {
        appearance.nothingMode.isDark(systemDark)
    } else {
        appearance.controller.colorSchemeMode.isDark(systemDark)
    }
    // 揭开转场进行中一步到位：洞里露出来的必须已经是最终颜色
    val revealing = appearance.reveal?.isRevealing == true
    val colors = animateMochiColorScheme(
        appearance.colorScheme(dark),
        animate = !revealing,
    )
    val serif = appearance.serif
    val textStyles = remember(serif) {
        demoTextStyles(serif)
    }
    val controlPalette = remember(appearance.style, appearance.nothingPalette, dark) { appearance.controlPalette(dark) }
    CompositionLocalProvider(
        LocalDemoAppearance provides appearance,
        LocalMochiControlPalette provides controlPalette,
    ) {
        // 内容只在一处调用，切换外观时保留导航和滚动状态
        val glass = appearance.glassMaterial
        val phone = (appearance.layoutOverride ?: detectedLayout(appearance.widthOverride ?: systemSmallestWidth())) == DemoLayout.Phone
        val materials = remember(appearance.glass, appearance.topBarStyle, glass, phone) { demoMaterials(appearance, phone) }
        MochiTheme(
            colors = colors,
            textStyles = textStyles,
            materials = materials,
            content = content,
        )
    }
}

/** 演示当前的材质 */
internal fun demoMaterials(appearance: DemoAppearance, phone: Boolean): MochiMaterials {
    val edge = MochiScrollEdge.of(appearance.topBarStyle)
    if (!appearance.glass) return MochiMaterials(scrollEdge = edge)
    val glass = appearance.glassMaterial
    if (phone) return mochiGlassMaterials(glass, scrollEdge = edge)
    // 平板布局的栏在顶部，上方没有可供采样的内容，模拟视口的上方还是黑边，因此栏和按钮沿用应用明暗。
    val controls = glass.copy(adaptive = false)
    return mochiGlassMaterials(glass, scrollEdge = edge).copy(bar = controls, control = controls)
}

internal fun ColorSchemeMode.withoutWallpaper() = when (this) {
    ColorSchemeMode.MonetSystem -> ColorSchemeMode.System
    ColorSchemeMode.MonetLight -> ColorSchemeMode.Light
    ColorSchemeMode.MonetDark -> ColorSchemeMode.Dark
    else -> this
}
