// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.stringResource

/** [MochiCalendar] 选中的内容，可以是一天，也可以是一段日期。 */
@Immutable
public sealed interface MochiDateSelection {
    /** 选一天；[date] = null 时没选 */
    public data class Single(val date: MochiDate?) : MochiDateSelection

    /** 选一段；先点起点（[end] = null），再点终点。点在起点之前就换成新的起点 */
    public data class Range(val start: MochiDate?, val end: MochiDate?) : MochiDateSelection
}

/**
 * [MochiCalendar] 的颜色。
 *
 * @property accent 选中日期的底色，也用于今天的数字。
 * @property onAccent 选中日期的文字颜色。
 * @property rangeFill 一段日期中间部分的底色。
 * @property content 日期的文字颜色。
 * @property secondaryContent 星期等次要文字的颜色。
 */
@Immutable
public data class MochiCalendarColors(
    /** 选中圆、今天的数字、翻页箭头 */
    val accent: Color,
    /** 选中圆里的数字 */
    val onAccent: Color,
    /** 范围中间段的底色 */
    val rangeFill: Color,
    val content: Color,
    /** 星期栏、超出范围的日子 */
    val secondaryContent: Color,
)

/** [MochiCalendar] 的默认尺寸和配色。 */
public object MochiCalendarDefaults {
    /** 每一行日期的高度。 */
    public val CellHeight: Dp = 44.dp

    /** 选中圆圈的直径。 */
    public val SelectionSize: Dp = 40.dp

    /** 创建日历的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        accent: Color = MochiTheme.colorScheme.primary,
        onAccent: Color = MochiTheme.colorScheme.onPrimary,
        rangeFill: Color = MochiTheme.colorScheme.primary.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.28f else 0.16f),
        content: Color = MochiTheme.colorScheme.onSurface,
        secondaryContent: Color = MochiTheme.colorScheme.onSurfaceVariant,
    ): MochiCalendarColors = remember(accent, onAccent, rangeFill, content, secondaryContent) {
        MochiCalendarColors(accent, onAccent, rangeFill, content, secondaryContent)
    }

    /** 当前地区每周从哪天开始，`1` 为周一，`7` 为周日。 */
    @Composable
    public fun firstDayOfWeek(): Int {
        val locale = currentLocale()
        return remember(locale) {
            when (Calendar.getInstance(locale).firstDayOfWeek) {
                Calendar.SUNDAY -> 7
                Calendar.SATURDAY -> 6
                else -> 1
            }
        }
    }
}

/**
 * 直接显示在页面里的月历，可以选一天或一段日期。左右滑动翻月，点击年月可以快速跳转。
 * 列表行里空间有限时用 [MochiDateField]，点击后才弹出月历。选择生日这类较早的日期时，[MochiDatePicker] 更快。
 *
 * 选择一段日期时，还没有选结束日期的状态也会传给 [onSelectionChange]。
 *
 * @param selection 当前选择。传 [MochiDateSelection.Single] 选一天，传 [MochiDateSelection.Range] 选一段日期。
 * @param onSelectionChange 选择变化时调用。
 * @param min 最早可以选择的日期。
 * @param max 最晚可以选择的日期。
 * @param firstDayOfWeek 每周从哪天开始，`1` 为周一，`7` 为周日。
 */
@Composable
public fun MochiCalendar(
    selection: MochiDateSelection,
    onSelectionChange: (MochiDateSelection) -> Unit,
    modifier: Modifier = Modifier,
    min: MochiDate = MochiDate(1900, 1, 1),
    max: MochiDate = MochiDate(2100, 12, 31),
    firstDayOfWeek: Int = MochiCalendarDefaults.firstDayOfWeek(),
    colors: MochiCalendarColors = MochiCalendarDefaults.colors(),
) {
    val loMin = minOf(min, max)
    val hiMax = maxOf(min, max)
    val locale = currentLocale()
    val cjk = locale.language in CjkLanguages
    val today = remember { MochiDate.today() }
    val anchor = when (selection) {
        is MochiDateSelection.Single -> selection.date
        is MochiDateSelection.Range -> selection.start
    } ?: today
    val pageCount = (CalendarGeometry.monthIndex(hiMax.year, hiMax.month, loMin.year, loMin.month) + 1).coerceAtLeast(1)
    val initialPage = CalendarGeometry.monthIndex(anchor.year, anchor.month, loMin.year, loMin.month).coerceIn(0, pageCount - 1)
    val pager = rememberPagerState(initialPage) { pageCount }
    val scope = rememberCoroutineScope()
    var wheels by remember { mutableStateOf(false) }
    var pendingTargetPage by remember { mutableIntStateOf(-1) }
    val navToken = remember { intArrayOf(0) }
    val haptics = rememberMochiHaptics()
    val current by rememberUpdatedState(selection)
    val change by rememberUpdatedState(onSelectionChange)
    val effectivePage = (if (pendingTargetPage >= 0) pendingTargetPage else pager.targetPage).coerceIn(0, pageCount - 1)
    val lastMonthPage = remember { intArrayOf(effectivePage) }
    LaunchedEffect(effectivePage, wheels) {
        if (effectivePage != lastMonthPage[0]) {
            lastMonthPage[0] = effectivePage
            if (!wheels) haptics.tick()
        }
    }
    val (shownYear, shownMonth) = CalendarGeometry.monthAt(effectivePage, loMin.year, loMin.month)
    val monthNames = remember(locale) { DateFormatSymbols.getInstance(locale).months }
    val monthYearFormat = remember(locale) { SimpleDateFormat(datePattern(locale, "yMMMM"), locale) }
    val title = remember(monthYearFormat, shownYear, shownMonth) {
        val month = Calendar.getInstance(locale).apply {
            clear()
            set(shownYear, shownMonth - 1, 1)
        }
        monthYearFormat.format(month.time)
    }
    val previousMonth = stringResource(MochiString.PreviousMonth)
    val nextMonth = stringResource(MochiString.NextMonth)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val body = MochiTheme.textStyles.body
    val headerTitleStyle = remember(body) { body.copy(fontWeight = FontWeight.SemiBold) }
    // 62 份日期字形布局提升到日历顶层一次性测量，翻页与多页共享，避免挂载 186 次及每翻月 62 次重测
    val normalLayouts = remember(measurer, body, density) {
        val style = body.copy(fontSize = body.fontSize * 1.1f, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
        Array(31) { measurer.measure(DayStrings[it], style) }
    }
    val boldLayouts = remember(measurer, body, density) {
        val style = body.copy(fontSize = body.fontSize * 1.1f, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Array(31) { measurer.measure(DayStrings[it], style) }
    }

    fun pick(date: MochiDate) {
        val prev = current
        val next = when (val s = prev) {
            is MochiDateSelection.Single -> MochiDateSelection.Single(date)

            is MochiDateSelection.Range -> when {
                s.start == null || s.end != null -> MochiDateSelection.Range(date, null)
                date < s.start -> MochiDateSelection.Range(date, null)
                else -> MochiDateSelection.Range(s.start, date)
            }
        }
        if (next != prev) haptics.tick()
        change(next)
    }

    Column(modifier) {
        // 顶栏：年月（点了切滚筒） + 翻页箭头
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            val chevron = animateFloatAsState(if (wheels) 90f else 0f, MochiMotionTokens.Settle, label = "chevron")
            Row(
                Modifier
                    .padding(start = 4.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            wheels = !wheels
                        }
                    }
                    .semantics {
                        role = Role.Button
                        onClick {
                            wheels = !wheels
                            true
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MochiBlurText(
                    title,
                    style = headerTitleStyle,
                    color = colors.content,
                    maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                MochiGlyphs.Chevron(colors.accent, size = 14.dp, rotation = { chevron.value })
            }
            Spacer(Modifier.weight(1f))
            MochiBlurCrossfade(wheels) { w ->
                if (!w) {
                    Row {
                        MochiIconButton(
                            onClick = {
                                val base = if (pendingTargetPage >= 0) pendingTargetPage else pager.targetPage
                                val prev = (base - 1).coerceAtLeast(0)
                                pendingTargetPage = prev
                                val token = ++navToken[0]
                                scope.launch {
                                    try {
                                        pager.animateScrollToPage(prev)
                                    } finally {
                                        if (navToken[0] == token) pendingTargetPage = -1
                                    }
                                }
                            },
                            modifier = Modifier.semantics { contentDescription = previousMonth },
                            style = MochiButtonStyle.Text,
                            size = 40.dp,
                            enabled = effectivePage > 0,
                        ) { MochiGlyphs.Chevron(colors.accent, size = 18.dp, rotation = { 180f }) }
                        MochiIconButton(
                            onClick = {
                                val base = if (pendingTargetPage >= 0) pendingTargetPage else pager.targetPage
                                val next = (base + 1).coerceAtMost(pageCount - 1)
                                pendingTargetPage = next
                                val token = ++navToken[0]
                                scope.launch {
                                    try {
                                        pager.animateScrollToPage(next)
                                    } finally {
                                        if (navToken[0] == token) pendingTargetPage = -1
                                    }
                                }
                            },
                            modifier = Modifier.semantics { contentDescription = nextMonth },
                            style = MochiButtonStyle.Text,
                            size = 40.dp,
                            enabled = effectivePage < pageCount - 1,
                        ) { MochiGlyphs.Chevron(colors.accent, size = 18.dp) }
                    }
                }
            }
        }

        val gridHeight = MochiCalendarDefaults.CellHeight * 7
        MochiBlurCrossfade(wheels, Modifier.fillMaxWidth().height(gridHeight), contentAlignment = Alignment.TopCenter) { w ->
            if (w) {
                MonthYearWheels(
                    year = shownYear,
                    month = shownMonth,
                    min = loMin,
                    max = hiMax,
                    cjk = cjk,
                    monthNames = monthNames,
                    onChange = { y, m ->
                        val page = CalendarGeometry.monthIndex(y, m, loMin.year, loMin.month).coerceIn(0, pageCount - 1)
                        pendingTargetPage = -1
                        navToken[0]++
                        scope.launch {
                            pager.scrollToPage(page)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = MochiCalendarDefaults.CellHeight),
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    WeekdayHeader(firstDayOfWeek, locale, colors)
                    HorizontalPager(
                        pager,
                        Modifier.fillMaxWidth().height(MochiCalendarDefaults.CellHeight * 6),
                        beyondViewportPageCount = 1,
                    ) { page ->
                        val (y, m) = CalendarGeometry.monthAt(page, loMin.year, loMin.month)
                        MonthGrid(y, m, firstDayOfWeek, selection, today, loMin, hiMax, colors, normalLayouts, boldLayouts, ::pick)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeader(firstDayOfWeek: Int, locale: Locale, colors: MochiCalendarColors) {
    // shortWeekdays 的下标：1 = 周日 … 7 = 周六；这里按 ISO（1 = 周一）换算
    val names = remember(locale, firstDayOfWeek) {
        val s = DateFormatSymbols.getInstance(locale).shortWeekdays
        (0 until 7).map { i ->
            val iso = ((firstDayOfWeek - 1 + i) % 7) + 1
            val cal = if (iso == 7) 1 else iso + 1
            s[cal].uppercase(locale)
        }
    }
    val footnote = MochiTheme.textStyles.footnote
    val weekdayStyle = remember(footnote) { footnote.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
    Row(Modifier.fillMaxWidth().height(MochiCalendarDefaults.CellHeight * 0.75f), verticalAlignment = Alignment.CenterVertically) {
        names.forEach {
            Text(
                it,
                Modifier.weight(1f),
                style = weekdayStyle,
                color = colors.secondaryContent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    month: Int,
    firstDayOfWeek: Int,
    selection: MochiDateSelection,
    today: MochiDate,
    min: MochiDate,
    max: MochiDate,
    colors: MochiCalendarColors,
    normalLayouts: Array<TextLayoutResult>,
    boldLayouts: Array<TextLayoutResult>,
    onPick: (MochiDate) -> Unit,
) {
    val blanks = remember(year, month, firstDayOfWeek) { CalendarGeometry.leadingBlanks(year, month, firstDayOfWeek) }
    val daysInMonth = remember(year, month) { MochiDate.daysInMonth(year, month) }
    val selected: MochiDate? = when (selection) {
        is MochiDateSelection.Single -> selection.date
        is MochiDateSelection.Range -> selection.start
    }
    val end: MochiDate? = (selection as? MochiDateSelection.Range)?.end
    val ymBase = year * 10000 + month * 100
    val minYmd = min.year * 10000 + min.month * 100 + min.day
    val maxYmd = max.year * 10000 + max.month * 100 + max.day
    val todayYmd = today.year * 10000 + today.month * 100 + today.day
    val selYmd = if (selected != null) selected.year * 10000 + selected.month * 100 + selected.day else -1
    val endYmd = if (end != null) end.year * 10000 + end.month * 100 + end.day else -1
    val disabledColor = colors.secondaryContent.copy(alpha = 0.4f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentPick by rememberUpdatedState(onPick)

    fun normCenterOf(d: MochiDate): Offset {
        val idx = blanks + d.day - 1
        return Offset((idx % 7) + 0.5f, (idx / 7) + 0.5f)
    }

    // 选中圆：归一化格子坐标 (col + 0.5, row + 0.5) 驱动动画，绘制时乘 cellW / cellH，彻底去除 BoxWithConstraints
    val target = if (selected != null && selected.year == year && selected.month == month) normCenterOf(selected) else null
    val reduce = mochiReduceMotion()
    val startMark = rememberCalendarMark(target, MochiMotionTokens.Pop, MochiMotionTokens.Settle, reduce)
    val endTarget = if (end != null && end.year == year && end.month == month) normCenterOf(end) else null
    val endMark = rememberCalendarMark(endTarget, EndEnterSpring, EndExitSpring, reduce)
    val segments = remember(selection, year, month, firstDayOfWeek) {
        val s = selection as? MochiDateSelection.Range
        if (s?.start != null && s.end != null) {
            CalendarGeometry.rangeSegments(s.start, s.end, year, month, firstDayOfWeek)
        } else {
            emptyList()
        }
    }
    val bands = rememberCalendarBands(segments, reduce)

    Spacer(
        Modifier
            .fillMaxSize()
            .pointerInput(year, month, firstDayOfWeek, minYmd, maxYmd, rtl) {
                detectTapGestures { p ->
                    val cellW = size.width / 7f
                    val cellH = MochiCalendarDefaults.CellHeight.toPx()
                    if (cellW <= 0f || cellH <= 0f) return@detectTapGestures
                    val r = (p.y / cellH).toInt()
                    val rawCol = (p.x / cellW).toInt().coerceIn(0, 6)
                    val c = if (rtl) 6 - rawCol else rawCol
                    if (r < 0) return@detectTapGestures
                    val d = CalendarGeometry.dayAt(year, month, firstDayOfWeek, r, c) ?: return@detectTapGestures
                    val ymd = ymBase + d
                    if (ymd in minYmd..maxYmd) currentPick(MochiDate(year, month, d))
                }
            }
            .drawWithCache {
                val isRtl = layoutDirection == LayoutDirection.Rtl
                val cellW = size.width / 7f
                val cellH = MochiCalendarDefaults.CellHeight.toPx()
                val selPx = MochiCalendarDefaults.SelectionSize.toPx()
                val rangePaths = if (cellW <= 0f || cellH <= 0f) {
                    emptyList()
                } else {
                    bands.map { (seg, alpha) ->
                        alpha to Path().apply {
                            val top = (seg.row + 0.5f) * cellH - selPx / 2f
                            val leftCol = if (isRtl) 6 - seg.endCol else seg.startCol
                            val rightCol = if (isRtl) 6 - seg.startCol else seg.endCol
                            val roundLeft = if (isRtl) seg.roundEnd else seg.roundStart
                            val roundRight = if (isRtl) seg.roundStart else seg.roundEnd
                            val left = if (roundLeft) (leftCol + 0.5f) * cellW - selPx / 2f else leftCol * cellW
                            val right = if (roundRight) (rightCol + 0.5f) * cellW + selPx / 2f else (rightCol + 1) * cellW
                            // 起止端是半圆头，换行处是直边（贴到格子边，和下一行的段接上）
                            val l = if (roundLeft) selPx / 2f else 0f
                            val r = if (roundRight) selPx / 2f else 0f
                            addG2RoundRect(Rect(left, top, right, top + selPx), l, r, r, l)
                        }
                    }
                }
                onDrawBehind {
                    for (index in rangePaths.indices) {
                        val (alpha, path) = rangePaths[index]
                        val ra = alpha.value.coerceIn(0f, 1f)
                        if (ra > 0.001f) drawPath(path, colors.rangeFill, alpha = ra)
                    }
                    val pr = startMark.presence.value
                    val pv = startMark.center
                    if (pr > 0f) {
                        val sx = if (isRtl) 7f - pv.x else pv.x
                        drawCircle(colors.accent, radius = selPx / 2f * pr, center = Offset(sx * cellW, pv.y * cellH))
                    }
                    val er = endMark.presence.value
                    val ev = endMark.center
                    if (er > 0f) {
                        val ex = if (isRtl) 7f - ev.x else ev.x
                        drawCircle(colors.accent, radius = selPx / 2f * er, center = Offset(ex * cellW, ev.y * cellH))
                    }

                    for (d in 1..daysInMonth) {
                        val idx = blanks + d - 1
                        val r = idx / 7
                        val c = idx % 7
                        val visCol = if (isRtl) 6 - c else c
                        val ymd = ymBase + d
                        val isSel = ymd == selYmd || ymd == endYmd
                        val isToday = ymd == todayYmd
                        val cellCenter = Offset(c + 0.5f, r + 0.5f)
                        val coveredBySelection = (ymd == selYmd && pr > 0.5f && (pv - cellCenter).getDistance() < 0.55f) ||
                            (ymd == endYmd && er > 0.5f && (ev - cellCenter).getDistance() < 0.55f) ||
                            (er > 0.5f && (ev - cellCenter).getDistance() < 0.35f) ||
                            (pr > 0.5f && (pv - cellCenter).getDistance() < 0.35f)
                        val color = when {
                            ymd < minYmd || ymd > maxYmd -> disabledColor
                            coveredBySelection -> colors.onAccent
                            isToday -> colors.accent
                            else -> colors.content
                        }
                        val layout = if (isSel || isToday) boldLayouts[d - 1] else normalLayouts[d - 1]
                        drawText(
                            layout,
                            color = color,
                            topLeft = Offset(
                                (visCol + 0.5f) * cellW - layout.size.width / 2f,
                                (r + 0.5f) * cellH - layout.size.height / 2f,
                            ),
                        )
                    }
                }
            },
    )
}

internal class CalendarMark(initial: Offset?) {
    val x = MochiSpringState(initial?.x ?: 0f)
    val y = MochiSpringState(initial?.y ?: 0f)
    val presence = MochiSpringState(if (initial == null) 0f else 1f)
    val center: Offset get() = Offset(x.value, y.value)
}

@Composable
internal fun rememberCalendarMark(
    target: Offset?,
    enter: AnimationSpec<Float>,
    exit: AnimationSpec<Float>,
    reduce: Boolean,
): CalendarMark {
    val mark = remember { CalendarMark(target) }
    LaunchedEffect(target, reduce) {
        val visible = mark.presence.value > 0f
        val goal = if (target == null) 0f else 1f
        // 完全消失后才允许在新格子直接出现。起点和终点都从画面中的位置接续。
        if (target != null && !reduce && visible) {
            if (mark.x.value != target.x || mark.x.velocity != 0f) launch { mark.x.animateTo(target.x, SelectionMoveSpring) }
            if (mark.y.value != target.y || mark.y.velocity != 0f) launch { mark.y.animateTo(target.y, SelectionMoveSpring) }
        } else {
            mark.x.snapTo(target?.x ?: mark.x.value)
            mark.y.snapTo(target?.y ?: mark.y.value)
        }
        if (reduce) {
            mark.presence.snapTo(goal)
        } else if (mark.presence.value != goal || mark.presence.velocity != 0f) {
            mark.presence.animateTo(goal, if (target != null) enter else exit)
        }
    }
    return mark
}

/** 每周一段。保留重叠的整段，变化的两段交替显隐，退完才移除旧路径。 */
@Composable
internal fun rememberCalendarBands(segments: List<RangeSegment>, reduce: Boolean): Map<RangeSegment, MochiSpringState> {
    val bands = remember {
        mutableStateMapOf<RangeSegment, MochiSpringState>().apply {
            for (segment in segments) put(segment, MochiSpringState(1f))
        }
    }
    LaunchedEffect(segments, reduce) {
        for (segment in segments) bands.getOrPut(segment) { MochiSpringState(0f) }
        for ((segment, alpha) in bands.toMap()) {
            val goal = if (segment in segments) 1f else 0f
            launch {
                if (reduce) {
                    alpha.snapTo(goal)
                } else if (alpha.value != goal || alpha.velocity != 0f) {
                    alpha.animateTo(goal, RangeFadeSpring)
                }
                if (goal == 0f) bands.remove(segment)
            }
        }
    }
    return bands
}

@Composable
private fun MonthYearWheels(
    year: Int,
    month: Int,
    min: MochiDate,
    max: MochiDate,
    cjk: Boolean,
    monthNames: Array<String>,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val months = remember(cjk, monthNames) { (1..12).map { if (cjk) "${it}月" else monthNames[it - 1] }.toImmutableList() }
    val years = remember(min.year, max.year, cjk) { (min.year..max.year).map { if (cjk) "${it}年" else it.toString() }.toImmutableList() }
    val y by rememberUpdatedState(year)
    val m by rememberUpdatedState(month)
    val yearIndex = (year - min.year).coerceIn(0, (years.size - 1).coerceAtLeast(0))
    val monthDisabled: (Int) -> Boolean = { idx ->
        val cand = idx + 1
        (year == min.year && cand < min.month) || (year == max.year && cand > max.month)
    }
    MochiWheelPickerGroup(modifier) {
        if (cjk) {
            MochiWheelPicker(years, yearIndex, { onChange(min.year + it, m) }, Modifier.weight(1f))
            MochiWheelPicker(months, month - 1, { onChange(y, it + 1) }, Modifier.weight(1f), cyclic = true, disabled = monthDisabled)
        } else {
            MochiWheelPicker(months, month - 1, { onChange(y, it + 1) }, Modifier.weight(1.4f), cyclic = true, disabled = monthDisabled)
            MochiWheelPicker(years, yearIndex, { onChange(min.year + it, m) }, Modifier.weight(1f))
        }
    }
}

private val CjkLanguages = setOf("zh", "ja", "ko")
private val SelectionMoveSpring = MochiMotionTokens.controlSpring(visibilityThreshold = 0.003f)

// 区间终点落点带轻微回弹，连线底色紧跟选中圆快速收束。
private val EndEnterSpring = spring<Float>(dampingRatio = 0.6f, stiffness = 500f)
private val EndExitSpring = MochiMotionTokens.controlReset<Float>()
private val RangeFadeSpring = spring<Float>(dampingRatio = 1f, stiffness = 600f)
private val DayStrings = Array(31) { (it + 1).toString() }
