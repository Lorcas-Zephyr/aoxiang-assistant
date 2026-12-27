// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

/** Lucide 图标的描边 / 实心两种样式：图标块和选中标签用实心，菜单、工具栏和未选中标签用描边（同 iOS）。 */
@Immutable
class DemoIcon(val name: String, val optical: Boolean = true) {
    @Composable
    internal fun vector(filled: Boolean = false): ImageVector =
        checkNotNull(rememberMochiLucideIcon(name, if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline, optical)) { name }
}

/** 演示 app 用到的图标（语义名 → Lucide） */
internal object DemoIcons {
    // 通用
    val SHARE = DemoIcon("share")
    val WIFI = DemoIcon("wifi")
    val USER = DemoIcon("user")
    val PIN = DemoIcon("pin")
    val LOCK = DemoIcon("lock")
    val NOTE = DemoIcon("file-text")
    val FOLDER = DemoIcon("folder")
    val MOON = DemoIcon("moon")
    val HEART = DemoIcon("heart")
    val STAR = DemoIcon("star")
    val BELL = DemoIcon("bell")
    val TRASH = DemoIcon("trash")
    val CAMERA = DemoIcon("camera")
    val VOLUME_HIGH = DemoIcon("volume-2")
    val VOLUME_LOW = DemoIcon("volume-1")
    val SEARCH = DemoIcon("search")
    val FILTER = DemoIcon("funnel")
    val SCAN = DemoIcon("scan")
    val PLUS = DemoIcon("plus", optical = false)
    val PLANE = DemoIcon("plane")
    val MIC = DemoIcon("mic")
    val LINK = DemoIcon("link")
    val HOME = DemoIcon("house")
    val EDIT = DemoIcon("square-pen")
    val COPY = DemoIcon("copy")
    val FLAG = DemoIcon("flag")
    val BLUETOOTH = DemoIcon("bluetooth")
    val LAPTOP = DemoIcon("laptop")
    val PHONE = DemoIcon("smartphone")
    val DESKTOP = DemoIcon("monitor")
    val SUN = DemoIcon("sun")
    val SNOW = DemoIcon("snowflake")
    val PULSE = DemoIcon("activity")
    val SIDEBAR = DemoIcon("equal")
    val PANEL_LEFT = DemoIcon("panel-left")
    val FLAME = DemoIcon("flame")

    // 下面几个跟着文字的字面大小走，不做光学归一
    val BACK = DemoIcon("chevron-left", optical = false)
    val CHEVRON_RIGHT = DemoIcon("chevron-right", optical = false)
    val CLOSE = DemoIcon("x", optical = false)
    val CHECK = DemoIcon("check", optical = false)
    val ARROW_UP = DemoIcon("arrow-up", optical = false)

    val CHAT = DemoIcon("messages-square")
    val IMAGE = DemoIcon("image")
    val FILM = DemoIcon("film")
    val TRANSITION = DemoIcon("expand")
    val QR_CODE = DemoIcon("qr-code")
    val BARCODE = DemoIcon("barcode")
    val SEND = DemoIcon("send")

    // 目录：组件（每项一个，不重复）
    val CUSTOM_CONTROLS = DemoIcon("blocks")
    val RADIO_BUTTON = DemoIcon("circle-check")
    val TOOLTIP = DemoIcon("message-square-text")
    val LOG_VIEW = DemoIcon("square-terminal")
    val TAB_ROW = DemoIcon("panel-top")
    val NAVIGATION_RAIL = DemoIcon("panel-left")
    val WIDE_SCREEN = DemoIcon("columns-2")
    val COLOR_MIGRATION = DemoIcon("swatch-book")
    val BUTTON = DemoIcon("circle-dot")
    val CHIP = DemoIcon("tags")
    val SEGMENTED = DemoIcon("arrow-left-right")
    val SWITCH = DemoIcon("toggle-right")
    val M3_SELECTION = DemoIcon("list-checks")
    val MARKDOWN = DemoIcon("scroll-text")
    val SLIDER = DemoIcon("sliders-horizontal")
    val STEPPER = DemoIcon("circle-plus")
    val TEXT_INPUT = DemoIcon("a-large-small")
    val COMPOSER_BAR = DemoIcon("send")
    val KEYBOARD = DemoIcon("grip")
    val DROPDOWN = DemoIcon("circle-chevron-down")
    val CONTEXT = DemoIcon("layers")
    val EDIT_MENU = DemoIcon("scissors")
    val POPOVER = DemoIcon("info")
    val SHARE_SHEET = DemoIcon("share-2")
    val DIALOG = DemoIcon("circle-exclamation-point")
    val TOAST = DemoIcon("message-circle-more")
    val LIST = DemoIcon("list")
    val LIST_EDIT = DemoIcon("check-check")
    val INDEX_BAR = DemoIcon("users")
    val REFRESH = DemoIcon("rotate-cw")
    val TOOLBAR = DemoIcon("wrench")
    val LOADING = DemoIcon("hourglass")
    val PICKER = DemoIcon("clock")
    val CALENDAR = DemoIcon("calendar")
    val COLOR = DemoIcon("pipette")
    val CAROUSEL = DemoIcon("images")
    val CARD_STACK = DemoIcon("layers-2")
    val BADGE = DemoIcon("bell")
    val AVATAR = DemoIcon("circle-user")
    val GAUGE = DemoIcon("gauge")
    val CHART = DemoIcon("chart-no-axes-column-increasing")
    val ICONS = DemoIcon("shapes")
    val SHAPES = DemoIcon("sparkles")

    // 目录：导航
    val NAVBAR = DemoIcon("compass")
    val SHARED_BAR = DemoIcon("git-merge")
    val PUSH = DemoIcon("circle-arrow-right")
    val TYPED_NAV = DemoIcon("route")
    val TABBAR = DemoIcon("gallery-vertical-end")
    val SHEET = DemoIcon("book-open-text")
    val BROWSER = DemoIcon("globe")
    val SIDEBAR_ENTRY = DemoIcon("menu")

    // 目录：效果
    val GLOW = DemoIcon("lightbulb")
    val ELASTIC = DemoIcon("maximize-2")
    val METABALL = DemoIcon("droplet")
    val CONTENT = DemoIcon("shuffle")
    val SYMBOL_EFFECT = DemoIcon("wand-sparkles")
    val BOUNCE = DemoIcon("arrow-up-down")
    val SCROLL_EFFECTS = DemoIcon("chevrons-up-down")
    val MASK = DemoIcon("contrast")
    val CORNERS = DemoIcon("square")
    val VIBRANCY = DemoIcon("blend")
    val BLUR_FX = DemoIcon("aperture")

    // 首页标签
    val GRID = DemoIcon("layout-grid")
    val EFFECTS = DemoIcon("pyramid")
    val NAVIGATION = DemoIcon("navigation")
    val PALETTE = DemoIcon("palette")

    // 关于页
    val GITHUB = DemoIcon("git-branch")
    val BILIBILI = DemoIcon("tv")
    val GROUP = DemoIcon("users")
    val GIFT = DemoIcon("gift")
}

/** 图标，默认 22dp = 17sp 正文旁的符号框（iOS body）。 */
@Composable
internal fun Glyph(icon: DemoIcon, tint: Color, modifier: Modifier = Modifier, size: Int = 22, filled: Boolean = false) {
    MochiLucideIcon(
        icon.name,
        modifier,
        style = if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline,
        tint = tint,
        size = size.dp,
        optical = icon.optical,
    )
}

/** 图标块色调，取主题容器色；大部分行用 [Neutral]，同类用同一色调。 */
enum class Tone { Primary, Secondary, Tertiary, Neutral }

@Composable
internal fun Tone.tile(): IconColors {
    val cs = MochiTheme.colorScheme
    val container: Color
    val content: Color
    when (this) {
        Tone.Primary -> {
            container = cs.primaryContainer
            content = cs.onPrimaryContainer
        }

        Tone.Secondary -> {
            container = cs.secondaryContainer
            content = cs.onSecondaryContainer
        }

        Tone.Tertiary -> {
            container = cs.tertiaryContainer
            content = cs.onTertiaryContainer
        }

        Tone.Neutral -> {
            container = cs.surfaceContainerHighest
            content = cs.onSurfaceVariant
        }
    }
    return remember(container, content) { IconColors(container, content) }
}

@Composable
internal fun DemoIcon.tab(label: String): MochiTabItem {
    val outline = vector()
    val filled = vector(filled = true)
    return remember(label, outline, filled) { MochiTabItem(label, outline, filled, size = 22.dp) }
}
