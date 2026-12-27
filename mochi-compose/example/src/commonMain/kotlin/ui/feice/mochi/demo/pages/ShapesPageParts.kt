// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiContainedMorphIndicator
import ui.feice.mochi.basic.MochiMorphBox
import ui.feice.mochi.basic.MochiMorphIndicator
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.demoSheetPresentation
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.shape.MochiShapeInfo
import ui.feice.mochi.shape.MochiSuperellipse
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape
import ui.feice.mochi.shape.rememberMochiInteractivePolygonShape
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.rememberMochiHaptics

/** 变形加载指示器 */
@Composable
internal fun MorphIndicatorsSection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var progress by rememberSaveable { mutableFloatStateOf(0.35f) }
    val percentStyle = remember(ts.titleMedium) {
        ts.titleMedium.emphasized().copy(fontFeatureSettings = "tnum")
    }

    DemoSection(tr("加载指示器")) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiMorphIndicator(modifier = Modifier.size(26.dp))
            MochiMorphIndicator(modifier = Modifier.size(38.dp), color = cs.tertiary)
            MochiContainedMorphIndicator(modifier = Modifier.size(46.dp))
            MochiContainedMorphIndicator(
                modifier = Modifier.size(52.dp),
                containerShape = IndicatorSuperellipseShape,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiMorphIndicator(progress = { progress }, modifier = Modifier.size(44.dp))
            MochiContainedMorphIndicator(progress = { progress }, modifier = Modifier.size(52.dp))
            Text("${(progress * 100).roundToInt()}%", style = percentStyle, color = cs.onSurface)
        }
    }
    MochiListCard {
        MochiListSliderRow(
            value = progress,
            onValueChange = { progress = it },
            valueRange = 0f..1f,
            title = tr("进度"),
            valueText = "${(progress * 100).roundToInt()}%",
            supportingText = tr("拖动查看各阶段的形状"),
        )
    }
}

/** 按压与选中变形 */
@Composable
internal fun InteractiveShapesSection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val haptics = rememberMochiHaptics()

    DemoSection(tr("选中变形")) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PolygonToggleSpecs.forEachIndexed { index, item ->
                var selected by rememberSaveable(item.iconName) { mutableStateOf(index == 0) }
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val shape = rememberMochiInteractivePolygonShape(
                    pressed = pressed,
                    selected = selected,
                    restShape = item.restShape,
                    pressedShape = MochiExpressiveShapes.Cookie6Sided,
                    selectedShape = item.selectedShape,
                )
                val glow = rememberMochiGlowState()
                val bgColor by animateColorAsState(
                    if (selected) cs.primary else cs.surfaceContainerHighest,
                    ToggleColorSpring,
                    label = "toggleBg",
                )
                val fgColor by animateColorAsState(
                    if (selected) cs.onPrimary else cs.onSurface,
                    ToggleColorSpring,
                    label = "toggleFg",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(60.dp)
                            .mochiPressDeform()
                            .background(bgColor, shape)
                            .mochiPressGlow(glow, shape)
                            .clickable(interactionSource = interactionSource, indication = null) {
                                selected = !selected
                                haptics.tick()
                            }
                            .semantics {
                                role = Role.Checkbox
                                this.selected = selected
                                contentDescription = item.label
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiLucideIcon(
                            item.iconName,
                            style = if (selected) MochiIconStyle.Filled else MochiIconStyle.Outline,
                            tint = fgColor,
                            size = 24.dp,
                        )
                    }
                    Text(item.label, style = ts.footnote, color = cs.onSurfaceVariant)
                }
            }
        }
    }

    var selectedSegment by rememberSaveable { mutableIntStateOf(0) }
    var chipExpanded by rememberSaveable { mutableStateOf(false) }
    val subheadBold = remember(ts.subhead) { ts.subhead.emphasized() }
    DemoSection(
        tr("连接按钮组"),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ConnectedGroupLabels.forEachIndexed { index, title ->
                val isSelected = selectedSegment == index
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val leftRadius = when {
                    pressed -> 12.dp
                    isSelected || index == 0 -> 24.dp
                    else -> 8.dp
                }
                val rightRadius = when {
                    pressed -> 12.dp
                    isSelected || index == ConnectedGroupLabels.lastIndex -> 24.dp
                    else -> 8.dp
                }
                val itemShape = rememberMochiAnimatedCornerShape(
                    topLeft = leftRadius,
                    topRight = rightRadius,
                    bottomRight = rightRadius,
                    bottomLeft = leftRadius,
                )
                val glow = rememberMochiGlowState()
                val bg by animateColorAsState(
                    if (isSelected) cs.primary else cs.surfaceContainerHighest,
                    ToggleColorSpring,
                    label = "connBg",
                )
                val fg by animateColorAsState(
                    if (isSelected) cs.onPrimary else cs.onSurface,
                    ToggleColorSpring,
                    label = "connFg",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .mochiPressDeform()
                        .background(bg, itemShape)
                        .mochiPressGlow(glow, itemShape)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            if (selectedSegment != index) {
                                selectedSegment = index
                                haptics.tick()
                            }
                        }
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title,
                        style = if (isSelected) subheadBold else ts.subhead,
                        color = fg,
                    )
                }
            }
        }
        val singleCornerShape = rememberMochiAnimatedCornerShape(if (chipExpanded) 24.dp else 10.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .mochiPressDeform()
                .background(cs.secondaryContainer, singleCornerShape)
                .mochiBorder(1.dp, cs.secondary.copy(alpha = 0.35f), singleCornerShape)
                .clickable(interactionSource = null, indication = null) {
                    chipExpanded = !chipExpanded
                    haptics.tick()
                },
            contentAlignment = Alignment.Center,
        ) {
            MochiBlurText(
                if (chipExpanded) tr("胶囊圆角（点一下收紧）") else tr("小圆角（点一下展开）"),
                style = ts.footnote,
                color = cs.onSecondaryContainer,
            )
        }
    }
}

/** 多边形生成器 */
@Composable
internal fun PolygonLabSection() {
    var vertices by rememberSaveable { mutableIntStateOf(6) }
    var innerRadius by rememberSaveable { mutableFloatStateOf(0.65f) }
    var rounding by rememberSaveable { mutableFloatStateOf(0.24f) }
    var bounce by remember { mutableIntStateOf(0) }

    val qInner = (innerRadius * 100).roundToInt() / 100f
    val qRounding = (rounding * 100).roundToInt() / 100f
    val isRegular = qInner >= 0.99f
    val customPolygon = remember(vertices, qInner, qRounding) {
        if (isRegular) {
            MochiPolygon.regular(vertices = vertices, rounding = qRounding)
        } else {
            MochiPolygon.star(verticesPerRadius = vertices, innerRadius = qInner, rounding = qRounding)
        }
    }
    val codeLine = remember(vertices, qInner, qRounding, isRegular) {
        if (isRegular) {
            String.format(Locale.US, "MochiPolygon.regular(vertices = %d, rounding = %.2ff)", vertices, qRounding)
        } else {
            String.format(
                Locale.US,
                "MochiPolygon.star(verticesPerRadius = %d, innerRadius = %.2ff, rounding = %.2ff)",
                vertices,
                qInner,
                qRounding,
            )
        }
    }

    DemoSection(tr("多边形生成器")) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            MochiMorphBox(
                shape = customPolygon,
                pressedShape = MochiExpressiveShapes.Circle,
                onClick = { bounce++ },
                modifier = Modifier
                    .size(124.dp)
                    .mochiBounce(bounce.takeIf { it > 0 }),
            ) {}
        }
        Code(codeLine)
    }
    MochiListSection {
        MochiListSliderRow(
            value = vertices.toFloat(),
            onValueChange = { vertices = it.roundToInt().coerceIn(3, 12) },
            valueRange = 3f..12f,
            steps = 8,
            title = tr("顶点数"),
            valueText = "$vertices",
        )
        MochiListSliderRow(
            value = innerRadius,
            onValueChange = { innerRadius = it },
            valueRange = 0.35f..1.0f,
            title = tr("内凹比例"),
            valueText = if (isRegular) tr("1.00（正多边形）") else String.format(Locale.US, "%.2f", qInner),
            supportingText = tr("拉满即为正多边形"),
        )
        MochiListSliderRow(
            value = rounding,
            onValueChange = { rounding = it },
            valueRange = 0f..0.6f,
            title = tr("圆角半径"),
            valueText = String.format(Locale.US, "%.2f", qRounding),
        )
    }
}

/** 形状详情面板 */
@Composable
internal fun ShapeDetailSheet(state: MochiSheetState, info: MochiShapeInfo, onCopy: (String) -> Unit) {
    var codeTab by rememberSaveable { mutableIntStateOf(0) }
    var previewPhase by rememberSaveable(info.id) { mutableIntStateOf(0) }

    MochiSheet(state, presentation = demoSheetPresentation()) {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        val propName = remember(info.id, info.kebabName) { info.kotlinPropertyName() }
        val altFirst = if (info.shape == MochiExpressiveShapes.Circle) {
            MochiExpressiveShapes.VerySunny to "VerySunny"
        } else {
            MochiExpressiveShapes.Circle to "Circle"
        }
        val altSecond = if (info.shape == MochiExpressiveShapes.Sunny) {
            MochiExpressiveShapes.Cookie9Sided to "Cookie9Sided"
        } else {
            MochiExpressiveShapes.Sunny to "Sunny"
        }
        val title = info.localizedTitle
        val first = altFirst.second
        val second = altSecond.second
        val (previewShape, previewHint) = when (previewPhase % 3) {
            0 -> info.shape to tr("$title（点一下看变形）", "$title (tap to morph)", "$title (toca para transformar)")
            1 -> altFirst.first to tr("已变到 $first（再点继续切换）", "Now $first (tap again)", "Ahora: $first (toca de nuevo)")
            else -> altSecond.first to tr("已变到 $second（再点回到原形状）", "Now $second (tap to go back)", "Ahora: $second (toca para volver)")
        }
        val hintStyle = remember(ts.footnote) { ts.footnote.copy(textAlign = TextAlign.Center) }
        val code = remember(propName, codeTab) { buildShapeSnippet(propName, codeTab) }

        MochiSheetScaffold(
            header = {
                MochiSheetHeader(
                    title,
                    actions = {
                        MochiBarIconButton(
                            { state.hide() },
                            Modifier.semantics { contentDescription = tr("关闭", "Close", "Cerrar") },
                        ) { Glyph(DemoIcons.CLOSE, cs.onSurface) }
                    },
                )
            },
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MochiMorphBox(
                    shape = previewShape,
                    pressedShape = altFirst.first,
                    onClick = { previewPhase = (previewPhase + 1) % 3 },
                    modifier = Modifier.size(128.dp),
                ) {}
                MochiBlurText(
                    previewHint,
                    style = hintStyle,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                )
            }
            Text(
                info.description(propName),
                style = ts.subhead,
                color = cs.onSurfaceVariant,
            )
            MochiSegmentedControl(codeTab, { codeTab = it }, CodeModeLabels, Modifier.fillMaxWidth())
            Code(code)
            MochiButton({ onCopy(code) }, Modifier.align(Alignment.CenterHorizontally)) { Text(tr("复制代码")) }
        }
    }
}

internal fun MochiShapeInfo.kotlinPropertyName(): String {
    if ('-' !in id && id.firstOrNull()?.isUpperCase() == true) return id
    val raw = if ('-' in kebabName) kebabName else id
    return raw.split('-', '_').filter { it.isNotEmpty() }.joinToString("") { part ->
        part.replaceFirstChar { it.uppercaseChar() }
    }
}

private fun buildShapeSnippet(propName: String, tab: Int): String = when (tab) {
    0 -> "Box(Modifier.size(64.dp).background(color, MochiExpressiveShapes.$propName))"

    1 ->
        "val shape = rememberMochiMorphShape(\n" +
            "    if (active) MochiExpressiveShapes.$propName else MochiExpressiveShapes.Circle,\n" +
            ")\n" +
            "Box(Modifier.size(72.dp).background(color, shape))"

    else ->
        "MochiMorphBox(\n" +
            "    shape = MochiExpressiveShapes.$propName,\n" +
            "    pressedShape = MochiExpressiveShapes.Sunny,\n" +
            "    onClick = { /* ${tr("处理点击")} */ },\n" +
            "    modifier = Modifier.size(96.dp),\n" +
            ") {\n" +
            "    MochiLucideIcon(\"sparkles\")\n" +
            "}"
}

@Immutable
private class PolygonToggleSpec(val label: String, val iconName: String, val restShape: MochiPolygon, val selectedShape: MochiPolygon)

private val PolygonToggleSpecs get() = listOf(
    PolygonToggleSpec(tr("收藏", "Favorite", "Favorito"), "heart", MochiExpressiveShapes.Circle, MochiExpressiveShapes.Heart),
    PolygonToggleSpec(tr("晴天"), "sun", MochiExpressiveShapes.Squircle, MochiExpressiveShapes.Sunny),
    PolygonToggleSpec(tr("守护"), "shield-check", MochiExpressiveShapes.Squircle, MochiExpressiveShapes.Shield),
    PolygonToggleSpec(tr("四叶"), "leaf", MochiExpressiveShapes.Circle, MochiExpressiveShapes.Clover4Leaf),
)

private val ConnectedGroupLabels get() = listOf(tr("日视图"), tr("周视图"), tr("月视图"))
private val CodeModeLabels get() = persistentListOf(tr("静态"), tr("变形"), tr("容器"))
private val IndicatorSuperellipseShape = MochiSuperellipse(5f)
private val ToggleColorSpring = MochiSprings.smooth<androidx.compose.ui.graphics.Color>(280)
