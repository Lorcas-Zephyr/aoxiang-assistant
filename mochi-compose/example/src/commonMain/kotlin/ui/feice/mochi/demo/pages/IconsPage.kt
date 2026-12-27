// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.basic.rememberSaveableMochiSheetState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.GalleryReflow
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.rememberGalleryListState
import ui.feice.mochi.demo.common.rememberGalleryReflow
import ui.feice.mochi.demo.copyFeedback
import ui.feice.mochi.demo.demoSheetPresentation
import ui.feice.mochi.demo.rememberDemoActions
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiDrawIcon
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.icons.MochiIconInfo
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.LocalMochiListItemSpacing
import ui.feice.mochi.list.MochiIndexBar
import ui.feice.mochi.list.MochiIndexBarDefaults
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 内置图标：mochi-icons 的全套 Lucide 图标，可搜索、按分类筛选、按字母跳转。 */
@Composable
fun IconsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val safe = WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Horizontal)
    BoxWithConstraints(modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).windowInsetsPadding(safe)) {
        val width = minOf(maxWidth, LocalMochiContentMaxWidth.current)
        IconsContent(entry, width - MochiDefaults.PageHorizontalPadding * 2)
    }
}

@Composable
private fun IconsContent(entry: CatalogEntry, bodyWidth: Dp) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val actions = rememberDemoActions()
    val scope = rememberCoroutineScope()
    val toast = rememberMochiToastState()
    val sheet = rememberSaveableMochiSheetState()

    // 目录第一次读资源要几十毫秒，放到后台
    var catalog by remember { mutableStateOf<List<MochiIconInfo>?>(null) }
    LaunchedEffect(Unit) { catalog = withContext(Dispatchers.IO) { actions.catalog() } }

    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableIntStateOf(0) }
    var gridStyle by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf("heart") }

    val catalogByName = remember(catalog) { catalog?.associateBy { it.name }.orEmpty() }
    val results = remember(catalog, query, category) {
        val selected = Categories[category]
        val all = catalog.orEmpty().filter { selected.matches(it.name) }
        MochiLucide.search(all, query)
    }
    val sections = remember(results, query) {
        if (query.isNotBlank()) {
            listOf(tr("结果") to results)
        } else {
            results.groupBy { it.name.first().uppercase() }.toList()
        }
    }
    val indexWidth = if (query.isBlank()) MochiIndexBarDefaults.Width else 0.dp
    val columns = ((bodyWidth - indexWidth) / 68.dp).toInt().coerceIn(4, 10)
    val movement = rememberGalleryReflow(columns)
    val sectionRows = remember(sections, columns) {
        sections.map { (title, icons) -> Triple(title, icons.size, icons.chunked(columns)) }
    }
    // 网格之前有标题、试一试、搜索与筛选。目录未到时不能让短列表截断已保存的位置。
    val gridStart = 3
    val list = if (catalog == null) {
        rememberLazyListState()
    } else {
        rememberGalleryListState(gridStart, columns, sections.map { it.second.size })
    }
    val headerIndex = remember(sectionRows) {
        var i = gridStart
        sectionRows.map { (_, _, rows) -> i.also { i += 1 + rows.size } }
    }
    val letters = remember(sections) { sections.map { it.first }.toImmutableList() }
    val showIndex by remember(query, list) { derivedStateOf { query.isBlank() && list.firstVisibleItemIndex >= gridStart - 1 } }
    val cellLabelStyle = remember(ts.labelSmall) { ts.labelSmall.copy(textAlign = TextAlign.Center) }
    val onPickIcon = remember(sheet) {
        { name: String ->
            picked = name
            sheet.show()
        }
    }

    DemoPage(
        entry,
        Modifier.mochiSheetBackdrop(sheet),
        list = list,
        overlay = {
            MochiBlurVisibility(showIndex && letters.size > 1, Modifier.align(Alignment.CenterEnd)) {
                MochiIndexBar(letters, onSelect = { i -> scope.launch { list.scrollToItem(headerIndex[i]) } })
            }
        },
    ) {
        demoItem(key = "try") { TryIt(picked, onNext = { picked = catalog?.random()?.name ?: picked }) }
        demoItem(key = "filter") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val total = catalog?.size?.toString().orEmpty()
                MochiSearchBar(
                    query,
                    { query = it },
                    placeholder = tr("搜索 $total 个图标，中英文都行", "Search $total icons", "Busca entre $total iconos"),
                )
                MochiChipGroup(contentPadding = PaddingValues(0.dp), bleed = 16.dp) {
                    Categories.forEachIndexed { i, c -> MochiChip(c.title, selected = category == i, onClick = { category = i }) }
                }
                MochiSegmentedControl(gridStyle, { gridStyle = it }, StyleNames, Modifier.fillMaxWidth())
            }
        }
        if (catalog != null && results.isEmpty()) {
            demoItem(key = "empty") {
                MochiEmptyState(
                    tr("没有找到「$query」", "No Results for “$query”", "Sin resultados para «$query»"),
                    message = tr("换个词试试：可以搜英文名（heart）、英文标签（love）或中文（喜欢）"),
                    icon = { MochiLucideIcon("search", tint = cs.onSurfaceVariant, size = 44.dp) },
                )
            }
        }
        sectionRows.forEachIndexed { index, (title, count, rows) ->
            item(key = "h-$title", contentType = "header") {
                val header = if (title == tr("结果")) tr("$count 个结果", "Results ($count)", "Resultados ($count)") else title
                MochiListSectionHeader(header, Modifier.keepBelow(0.dp))
            }
            iconRows(
                title, rows, columns, movement, list, headerIndex[index] + 1,
                StyleValues[gridStyle], cellLabelStyle, reserveIndexBar = query.isBlank(), onPick = onPickIcon,
            )
        }
        demoItem(key = "usage") {
            DemoSection(tr("用法")) {
                Code(
                    "MochiLucideIcon(\"heart\")\n" +
                        "MochiLucideIcon(\"heart\", style = Filled)\n" +
                        "MochiLucideIcon(\"chevron-right\", optical = false)\n" +
                        "MochiMorphIcon(rememberMochiLucideIcon(name)!!)\n" +
                        "MochiLucide.search(catalog, \"喜欢\")",
                )
            }
        }
    }

    IconSheet(sheet, picked, catalogByName[picked], onCopy = { code ->
        toast.show(actions.copyFeedback(code, tr("已复制代码")), subtitle = code)
    })
    MochiToastHost(toast)
}

/** 试一试：变形、描绘、弹一下 */
@Composable
private fun TryIt(name: String, onNext: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tryTitleStyle = remember(ts.titleMedium) { ts.titleMedium.copy(textAlign = TextAlign.Center) }
    val actions = rememberDemoActions()
    var style by rememberSaveable { mutableIntStateOf(0) }
    var weight by rememberSaveable { mutableIntStateOf(3) }
    var drawn by rememberSaveable { mutableStateOf(true) }
    var drawPass by remember { mutableIntStateOf(0) }
    var bounce by remember { mutableIntStateOf(0) }
    val fontWeight = FontWeight((weight + 1) * 100)
    val vector = remember(name, style, weight) { actions.vector(name, StyleValues[style], fontWeight) }
    LaunchedEffect(name, style, weight) { drawPass = 0 }

    DemoSection(tr("预览", "Preview", "Vista previa")) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(132.dp)
                    .background(cs.primaryContainer, TryItTileShape)
                    .mochiBounce(bounce.takeIf { it > 0 }),
                contentAlignment = Alignment.Center,
            ) {
                if (vector != null) {
                    if (drawPass == 0) {
                        MochiMorphIcon(vector, tint = cs.onPrimaryContainer, size = 84.dp)
                    } else {
                        key(drawPass) {
                            MochiDrawIcon(vector, drawn = drawn, tint = cs.onPrimaryContainer, size = 84.dp, initiallyDrawn = false)
                        }
                    }
                }
            }
        }
        MochiBlurText(
            name,
            style = tryTitleStyle,
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        )
        MochiSegmentedControl(style, { style = it }, StyleNames, Modifier.fillMaxWidth())
        MochiButtonGroup(Modifier.fillMaxWidth()) {
            MochiButton(
                {
                    drawn = true
                    drawPass++
                },
                Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) { Text(tr("描绘")) }
            MochiButton({ bounce++ }, Modifier.weight(1f), style = MochiButtonStyle.Tonal) { Text(tr("弹一下")) }
            MochiButton(onNext, Modifier.weight(1f), style = MochiButtonStyle.Tonal) { Text(tr("换一个")) }
        }
    }
    MochiListCard {
        MochiListSliderRow(
            value = weight.toFloat(),
            onValueChange = { weight = it.roundToInt() },
            valueRange = 0f..8f,
            steps = 7,
            title = tr("粗细"),
            valueText = WeightNames[weight],
            supportingText = tr("列表行里自动取标题的字重"),
        )
    }
}

/** 网格：每行一项（懒加载），一行 [columns] 个 */
private fun LazyListScope.iconRows(
    section: String,
    rows: List<List<MochiIconInfo>>,
    columns: Int,
    movement: GalleryReflow,
    list: LazyListState,
    firstRowIndex: Int,
    style: MochiIconStyle,
    labelStyle: TextStyle,
    reserveIndexBar: Boolean,
    onPick: (String) -> Unit,
) {
    rows.forEachIndexed { r, row ->
        item(key = "$section-$r-${row.first().name}", contentType = "icons") {
            // 首末列贴两边、中间等距：按格子等分居中会两边各空半格，和卡片对不齐
            Layout(
                content = { row.forEach { info -> IconCell(info.name, style, labelStyle, onPick) } },
                modifier = Modifier
                    .then(if (r < rows.lastIndex) Modifier.keepBelow(8.dp) else Modifier)
                    .fillMaxWidth()
                    .then(if (reserveIndexBar) Modifier.padding(end = MochiIndexBarDefaults.Width) else Modifier),
            ) { measurables, constraints ->
                val total = constraints.maxWidth
                val tile = TileSize.roundToPx()
                val cell = total / columns
                val placeables = measurables.map { it.measure(Constraints(minWidth = cell, maxWidth = cell)) }
                val height = placeables.maxOfOrNull { it.height } ?: 0
                val stride = height + 8.dp.roundToPx()
                layout(total, height) {
                    val first = if (movement.progress.value < 1f) list.firstVisibleItemIndex - firstRowIndex else 0
                    movement.place(this, placeables, r, first, total, tile, stride)
                }
            }
        }
    }
}

/** 让这一项和下一项只隔 [gap]：报告高度少掉多余的分组间距，内容照常画 */
@Composable
private fun Modifier.keepBelow(gap: Dp): Modifier {
    val spacing = LocalMochiListItemSpacing.current
    return layout { m, c ->
        val p = m.measure(c)
        val cut = (spacing - gap).roundToPx().coerceIn(0, p.height)
        layout(p.width, p.height - cut) { p.place(0, 0) }
    }
}

@Composable
private fun IconCell(name: String, style: MochiIconStyle, labelStyle: TextStyle, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    var taps by remember { mutableIntStateOf(0) }
    val onClick = remember(name, onPick) {
        {
            taps++
            onPick(name)
        }
    }
    Column(
        modifier
            .mochiPressDeform()
            .catalogTarget(IconTileShape)
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .semantics { contentDescription = name },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(TileSize)
                .background(MochiDefaults.groupedContainer(), IconTileShape),
            contentAlignment = Alignment.Center,
        ) {
            MochiLucideIcon(name, Modifier.mochiBounce(taps.takeIf { it > 0 }), style = style, tint = cs.onSurface, size = 28.dp)
        }
        Text(
            name,
            style = labelStyle,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        )
    }
}

/** 图标详情面板 */
@Composable
private fun IconSheet(state: MochiSheetState, name: String, info: MochiIconInfo?, onCopy: (String) -> Unit) {
    var style by rememberSaveable { mutableIntStateOf(0) }
    MochiSheet(state, presentation = demoSheetPresentation()) {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        val actions = rememberDemoActions()
        val vector = remember(name, style) { actions.vector(name, StyleValues[style]) }
        val code = if (style == 0) {
            "MochiLucideIcon(\"$name\")"
        } else {
            "MochiLucideIcon(\"$name\", style = MochiIconStyle.${StyleValues[style].name})"
        }
        MochiSheetScaffold(
            header = {
                MochiSheetHeader(
                    name,
                    actions = {
                        MochiBarIconButton({
                            state.hide()
                        }, Modifier.semantics { contentDescription = tr("关闭", "Close", "Cerrar") }) { Glyph(DemoIcons.CLOSE, cs.onSurface) }
                    },
                )
            },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(120.dp)
                        .background(MochiDefaults.groupedContainer(), SheetTileShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (vector != null) MochiMorphIcon(vector, tint = cs.onSurface, size = 76.dp)
                }
            }
            MochiSegmentedControl(style, { style = it }, StyleNames, Modifier.fillMaxWidth())
            if (info != null) {
                Text(
                    buildString {
                        append(tr("中文关键词：")).append(info.keywordsZh.joinToString("、"))
                        if (info.tags.isNotEmpty()) append(tr("\n英文标签：")).append(info.tags.joinToString(", "))
                    },
                    style = ts.subhead,
                    color = cs.onSurfaceVariant,
                )
            }
            Code(code)
            MochiButton({ onCopy(code) }, Modifier.align(Alignment.CenterHorizontally)) { Text(tr("复制代码")) }
        }
    }
}

/** 分类：按名字里的词粗分，给芯片筛选用 */
private class Category(val title: String, private val pattern: Regex?) {
    fun matches(name: String): Boolean = pattern?.containsMatchIn(name) ?: true
}

private val Categories get() = listOf(
    Category(tr("全部"), null),
    Category(
        tr("箭头"),
        Regex(
            "(arrow|chevron|corner|move|rotate|refresh|repeat|shuffle|maximize|minimize|expand|shrink|log-|external-link|undo|redo|trending)",
        ),
    ),
    Category(
        tr("媒体"),
        Regex(
            "(play|pause|rewind|fast-forward|skip|eighth-note|sixteenth-note|audio|volume|mic|video|film|camera|image|gallery|radio|voicemail|headset|headphones|disc|aperture|palette|brush|paintbrush|presentation|tv)",
        ),
    ),
    Category(
        tr("设备"),
        Regex(
            "(smartphone|tablet|laptop|monitor|watch|printer|cpu|microchip|server|database|battery|bluetooth|wifi|signal|grip|gamepad|power|flashlight|calculator|save|hard-drive)",
        ),
    ),
    Category(tr("沟通"), Regex("(message|mail|phone|send|bell|megaphone|share|at-sign|user|link|contact)")),
    Category(
        tr("自然"),
        Regex(
            "(sun|moon|cloud|snow|umbrella|thermometer|droplet|wind|tornado|flame|leaf|sprout|flower|rose|tree|earth|orbit|mountain|waves)",
        ),
    ),
)

private val StyleNames get() = persistentListOf(tr("描边"), tr("实心"), tr("直角"))
private val StyleValues = listOf(MochiIconStyle.Outline, MochiIconStyle.Filled, MochiIconStyle.Sharp)
private val WeightNames get() = listOf(tr("极细"), tr("纤细"), tr("细"), tr("常规"), tr("中等"), tr("半粗"), tr("粗"), tr("特粗"), tr("极粗"))

private val TileSize = 56.dp
private val IconTileShape = MochiRoundedRectangle(16.dp)
private val TryItTileShape = MochiRoundedRectangle(36.dp)
private val SheetTileShape = MochiRoundedRectangle(32.dp)
