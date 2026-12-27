// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiStepper
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.symbol.MochiDiscreteSymbolEffect
import ui.feice.mochi.effect.symbol.MochiIndefiniteSymbolEffect
import ui.feice.mochi.effect.symbol.MochiSymbol
import ui.feice.mochi.effect.symbol.MochiSymbolBounceDirection
import ui.feice.mochi.effect.symbol.MochiSymbolEffect
import ui.feice.mochi.effect.symbol.MochiSymbolEffectOptions
import ui.feice.mochi.effect.symbol.MochiSymbolReplaceStyle
import ui.feice.mochi.effect.symbol.MochiSymbolRotateDirection
import ui.feice.mochi.effect.symbol.MochiSymbolScaleDirection
import ui.feice.mochi.effect.symbol.MochiSymbolVisibility
import ui.feice.mochi.effect.symbol.MochiSymbolWiggleDirection
import ui.feice.mochi.effect.symbol.MochiVariableColorStyle
import ui.feice.mochi.effect.symbol.MochiVariableColorSymbol
import ui.feice.mochi.effect.symbol.mochiSymbolEffect
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 符号效果 */
@Composable
fun SymbolEffectPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var speedIndex by rememberSaveable { mutableIntStateOf(1) }
    var repeatCount by rememberSaveable { mutableIntStateOf(1) }
    val speed = SpeedValues[speedIndex]
    val options = remember(repeatCount, speed) { MochiSymbolEffectOptions(repeatCount = repeatCount, speed = speed) }

    var recording by rememberSaveable { mutableStateOf(false) }
    var syncing by rememberSaveable { mutableStateOf(false) }
    var indexing by rememberSaveable { mutableStateOf(false) }
    var pinned by rememberSaveable { mutableStateOf(false) }

    DemoPanelsPage(entry, modifier) {
        panel(key = "discrete") {
            DemoSection(
                title = tr("点按触发"),
                container = false,
                cards = true,
            ) {
                DiscreteEffectGrid(options)
            }
        }
        panel(key = "options") {
            DemoSettingsSection(
                title = tr("播放设置"),
            ) {
                Toggles(tr("速度"), SpeedOptions, speedIndex) { speedIndex = it }
                MochiListRow(
                    title = tr("重复次数"),
                    trailing = { MochiStepper(value = repeatCount, onValueChange = { repeatCount = it }, range = 1..4) },
                )
            }
        }
        panel(key = "indefinite") {
            val cs = MochiTheme.colorScheme
            MochiListSection(
                header = tr("持续状态"),
            ) {
                MochiListRow(
                    title = tr("语音录制"),
                    subtitle = tr("呼吸"),
                    leading = {
                        IndefiniteSymbolLeading(
                            iconName = "mic",
                            filled = recording,
                            effect = remember { MochiSymbolEffect.Breathe(pulse = true) },
                            isActive = recording,
                            options = options,
                            tint = if (recording) cs.error else LocalContentColor.current,
                        )
                    },
                    trailing = { MochiSwitch(checked = recording, onCheckedChange = { recording = it }) },
                )
                MochiListRow(
                    title = tr("云端同步"),
                    subtitle = tr("闪烁"),
                    leading = {
                        IndefiniteSymbolLeading(
                            iconName = "cloud-upload",
                            filled = false,
                            effect = MochiSymbolEffect.Pulse,
                            isActive = syncing,
                            options = options,
                        )
                    },
                    trailing = { MochiSwitch(checked = syncing, onCheckedChange = { syncing = it }) },
                )
                MochiListRow(
                    title = tr("后台索引"),
                    subtitle = tr("旋转"),
                    leading = {
                        IndefiniteSymbolLeading(
                            iconName = "cog",
                            filled = false,
                            effect = remember { MochiSymbolEffect.Rotate() },
                            isActive = indexing,
                            options = options,
                        )
                    },
                    trailing = { MochiSwitch(checked = indexing, onCheckedChange = { indexing = it }) },
                )
                MochiListRow(
                    title = tr("会话置顶"),
                    subtitle = tr("放大"),
                    leading = {
                        IndefiniteSymbolLeading(
                            iconName = "pin",
                            filled = pinned,
                            effect = remember { MochiSymbolEffect.Scale(MochiSymbolScaleDirection.Up) },
                            isActive = pinned,
                            options = options,
                        )
                    },
                    trailing = { MochiSwitch(checked = pinned, onCheckedChange = { pinned = it }) },
                )
            }
        }
        panel(key = "replace") {
            ReplaceAndVisibilitySection()
        }
        panel(key = "variable-color") {
            VariableColorSection(options)
        }
    }
}

@Composable
private fun DiscreteEffectGrid(options: MochiSymbolEffectOptions) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (r in 0 until DiscreteSpecs.size step 2) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DiscreteEffectTile(
                    spec = DiscreteSpecs[r],
                    options = options,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                DiscreteEffectTile(
                    spec = DiscreteSpecs[r + 1],
                    options = options,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun DiscreteEffectTile(spec: DiscreteTileSpec, options: MochiSymbolEffectOptions, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val labelStyle = remember(ts.subhead) { ts.subhead.copy(textAlign = TextAlign.Center) }
    val glow = rememberMochiGlowState()
    var count by rememberSaveable { mutableIntStateOf(0) }
    val tint = when (spec.tintRole) {
        TileTintRole.Primary -> cs.primary
        TileTintRole.Secondary -> cs.secondary
        TileTintRole.Tertiary -> cs.tertiary
        TileTintRole.Neutral -> cs.onSurface
    }
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 96.dp)
            .mochiPressDeform()
            .background(MochiDefaults.groupedContainer(), DiscreteTileShape)
            .mochiPressGlow(glow, DiscreteTileShape)
            .clickable(interactionSource = null, indication = null) { count++ }
            .semantics { role = Role.Button }
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        MochiSymbol(
            imageVector = symbolVector(spec.iconName, filled = spec.filled),
            contentDescription = null,
            tint = tint,
            size = 30.dp,
            modifier = Modifier.mochiSymbolEffect(
                effect = spec.effect,
                trigger = count.takeIf { it > 0 },
                options = options,
                transformOrigin = spec.origin,
            ),
        )
        Text(spec.label, style = labelStyle, color = cs.onSurface)
    }
}

@Composable
private fun IndefiniteSymbolLeading(
    iconName: String,
    filled: Boolean,
    effect: MochiIndefiniteSymbolEffect,
    isActive: Boolean,
    options: MochiSymbolEffectOptions,
    tint: Color = LocalContentColor.current,
) {
    MochiSymbol(
        imageVector = symbolVector(iconName, filled = filled),
        contentDescription = null,
        tint = tint,
        size = 22.dp,
        replace = MochiSymbolReplaceStyle.DownUp,
        modifier = Modifier.mochiSymbolEffect(effect = effect, isActive = isActive, options = options),
    )
}

@Composable
private fun ReplaceAndVisibilitySection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var styleIndex by rememberSaveable { mutableIntStateOf(0) }
    var iconStep by rememberSaveable { mutableIntStateOf(0) }
    var visible by rememberSaveable { mutableStateOf(true) }
    val replaceStyle = ReplaceStyles[styleIndex]

    DemoSection(
        title = tr("显隐与替换"),
        footer = tr("上方隐藏后仍占住位置；下方隐藏后文字会往左收拢。"),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiSymbol(
                imageVector = symbolVector(VolumeIcons[iconStep]),
                contentDescription = tr("音量状态"),
                tint = cs.primary,
                size = 36.dp,
                visible = visible,
                replace = replaceStyle,
            )
            MochiSymbol(
                imageVector = symbolVector(WeatherIcons[iconStep], filled = true),
                contentDescription = tr("天气状态"),
                tint = cs.tertiary,
                size = 36.dp,
                visible = visible,
                replace = replaceStyle,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainerLow, MochiConcentric.shape())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiSymbolVisibility(visible = visible, size = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MochiLucideIcon("shield-check", style = MochiIconStyle.Filled, tint = cs.primary, size = 20.dp)
                    Spacer(Modifier.width(8.dp))
                }
            }
            Text(tr("连接受保护"), style = ts.body, color = cs.onSurface)
        }
        MochiSegmentedControl(
            selectedIndex = styleIndex,
            onSelect = { styleIndex = it },
            items = ReplaceStyleNames,
            modifier = Modifier.fillMaxWidth(),
        )
        MochiButtonGroup(Modifier.fillMaxWidth()) {
            MochiButton(
                onClick = { iconStep = (iconStep + 1) % VolumeIcons.size },
                modifier = Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) { Text(tr("切换图标")) }
            MochiButton(
                onClick = { visible = !visible },
                modifier = Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) { MochiBlurText(if (visible) tr("隐藏图标") else tr("显示图标")) }
        }
    }
}

@Composable
private fun VariableColorSection(options: MochiSymbolEffectOptions) {
    val cs = MochiTheme.colorScheme
    var strength by rememberSaveable { mutableFloatStateOf(0.67f) }
    var modeIndex by rememberSaveable { mutableIntStateOf(0) }
    var reversing by rememberSaveable { mutableStateOf(false) }
    var hideInactive by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var triggerCount by rememberSaveable { mutableIntStateOf(0) }

    val style = remember(modeIndex, reversing, hideInactive) {
        MochiVariableColorStyle(
            cumulative = modeIndex == 1,
            reversing = reversing,
            hideInactiveLayers = hideInactive,
        )
    }

    DemoSection(title = tr("可变色")) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiVariableColorSymbol(
                layers = SignalBarLayers,
                contentDescription = tr("信号格数"),
                tint = cs.primary,
                size = 52.dp,
                value = strength,
                trigger = triggerCount.takeIf { it > 0 },
                isActive = searching,
                style = style,
                options = options,
            )
            MochiVariableColorSymbol(
                layers = SignalWaveLayers,
                contentDescription = tr("无线信号"),
                tint = cs.primary,
                size = 52.dp,
                value = strength,
                trigger = triggerCount.takeIf { it > 0 },
                isActive = searching,
                style = style,
                options = options,
            )
        }
        MochiButton(
            onClick = { triggerCount++ },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            enabled = !searching,
            style = MochiButtonStyle.Tonal,
        ) { Text(tr("点亮一次")) }
    }
    DemoSettingsSection(
        title = null,
        footer = tr("按层改变透明度，常用于信号和音量。"),
    ) {
        MochiListSliderRow(
            value = strength,
            onValueChange = { strength = it },
            title = tr("强度"),
            valueText = "${(strength * 100).roundToInt()}%",
        )
        Toggles(tr("点亮方式"), VariableModeOptions, modeIndex) { modeIndex = it }
        MochiListRow(
            title = tr("往返复原"),
            trailing = { MochiSwitch(checked = reversing, onCheckedChange = { reversing = it }) },
        )
        MochiListRow(
            title = tr("隐藏未亮层"),
            trailing = { MochiSwitch(checked = hideInactive, onCheckedChange = { hideInactive = it }) },
        )
        MochiListRow(
            title = tr("持续搜索"),
            subtitle = tr("循环点亮信号格"),
            trailing = { MochiSwitch(checked = searching, onCheckedChange = { searching = it }) },
        )
    }
}

@Composable
private fun symbolVector(name: String, filled: Boolean = false): ImageVector = checkNotNull(
    rememberMochiLucideIcon(name, if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline),
) { name }

private enum class TileTintRole { Primary, Secondary, Tertiary, Neutral }

@Immutable
private class DiscreteTileSpec(
    val label: String,
    val iconName: String,
    val filled: Boolean,
    val tintRole: TileTintRole,
    val effect: MochiDiscreteSymbolEffect,
    val origin: TransformOrigin = TransformOrigin.Center,
)

private val DiscreteSpecs get() = listOf(
    DiscreteTileSpec(tr("上弹"), "heart", true, TileTintRole.Primary, MochiSymbolEffect.Bounce(MochiSymbolBounceDirection.Up)),
    DiscreteTileSpec(tr("下弹"), "download", false, TileTintRole.Neutral, MochiSymbolEffect.Bounce(MochiSymbolBounceDirection.Down)),
    DiscreteTileSpec(
        label = tr("摇铃"),
        iconName = "bell",
        filled = true,
        tintRole = TileTintRole.Tertiary,
        effect = MochiSymbolEffect.Wiggle(MochiSymbolWiggleDirection.Clockwise),
        origin = TransformOrigin(0.5f, 0.1f),
    ),
    DiscreteTileSpec(tr("轻晃"), "lock", false, TileTintRole.Neutral, MochiSymbolEffect.Wiggle(MochiSymbolWiggleDirection.Left)),
    DiscreteTileSpec(tr("旋转"), "refresh-cw", false, TileTintRole.Primary, MochiSymbolEffect.Rotate(MochiSymbolRotateDirection.Clockwise)),
    DiscreteTileSpec(tr("放大"), "star", true, TileTintRole.Secondary, MochiSymbolEffect.Scale(MochiSymbolScaleDirection.Up)),
    DiscreteTileSpec(tr("脉冲"), "radio", false, TileTintRole.Neutral, MochiSymbolEffect.Pulse),
    DiscreteTileSpec(tr("呼吸"), "leaf", true, TileTintRole.Primary, MochiSymbolEffect.Breathe(pulse = true)),
)

private val SpeedOptions = listOf("0.5×" to 0, "1×" to 1, "2×" to 2)
private val SpeedValues = floatArrayOf(0.5f, 1f, 2f)

private val VolumeIcons = listOf("volume-2", "volume-1", "volume-x")
private val WeatherIcons = listOf("sun", "cloud-sun", "moon")
private val ReplaceStyleNames get() = persistentListOf(tr("缩小升起"), tr("放大升起"), tr("直接升起"), tr("笔画变形"))
private val ReplaceStyles = listOf(
    MochiSymbolReplaceStyle.DownUp,
    MochiSymbolReplaceStyle.UpUp,
    MochiSymbolReplaceStyle.OffUp,
    MochiSymbolReplaceStyle.Magic,
)

private val VariableModeOptions get() = listOf(tr("逐层") to 0, tr("累积") to 1)

private val DiscreteTileShape = MochiRoundedRectangle(22.dp)

private val VectorBrush = SolidColor(Color.Black)

private fun buildLayerVector(name: String, pathData: String, strokeWidth: Float = 0f): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    builder.addPath(
        pathData = PathParser().parsePathString(pathData).toNodes(),
        fill = if (strokeWidth == 0f) VectorBrush else null,
        stroke = if (strokeWidth > 0f) VectorBrush else null,
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
    return builder.build()
}

private val SignalBarLayers: ImmutableList<ImageVector> by lazy {
    persistentListOf(
        buildLayerVector("signal.bar.1", "M6,19L6,14", strokeWidth = 3f),
        buildLayerVector("signal.bar.2", "M12,19L12,10", strokeWidth = 3f),
        buildLayerVector("signal.bar.3", "M18,19L18,5", strokeWidth = 3f),
    )
}

private val SignalWaveLayers: ImmutableList<ImageVector> by lazy {
    persistentListOf(
        buildLayerVector("signal.wave.0", "M12,15.9A1.6,1.6 0 1,1 12,19.1A1.6,1.6 0 1,1 12,15.9Z"),
        buildLayerVector("signal.wave.1", "M7.76,13.26A6,6 0 0,1 16.24,13.26", strokeWidth = 2.4f),
        buildLayerVector("signal.wave.2", "M4.58,10.08A10.5,10.5 0 0,1 19.42,10.08", strokeWidth = 2.4f),
    )
}
