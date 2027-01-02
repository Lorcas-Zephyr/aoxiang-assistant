package cn.nwpu.campus.shared.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusAppController
import cn.nwpu.campus.shared.CampusSharedFormatters
import cn.nwpu.campus.shared.GradeModel
import cn.nwpu.campus.shared.MochiGlassMaterial
import cn.nwpu.campus.shared.MochiGlassVariant
import cn.nwpu.campus.shared.MochiHapticKind
import cn.nwpu.campus.shared.PlatformBackHandler
import cn.nwpu.campus.shared.drawPlatformGlassShape
import cn.nwpu.campus.shared.formatDecimal
import cn.nwpu.campus.shared.mochiGlassBackdropSource
import cn.nwpu.campus.shared.platformSupportsGlassBlur
import cn.nwpu.campus.shared.rememberMochiGlassBackdrop
import cn.nwpu.campus.shared.rememberMochiGlassSurfaceHandle
import cn.nwpu.campus.shared.rememberMochiHaptic
import cn.nwpu.campus.shared.rememberRetainedValue
import cn.nwpu.campus.shared.ui.LocalMochiGlassMaterial
import cn.nwpu.campus.shared.ui.MochiKmpBarIconButton
import cn.nwpu.campus.shared.ui.MochiKmpButton
import cn.nwpu.campus.shared.ui.MochiKmpChip
import cn.nwpu.campus.shared.ui.MochiKmpDialog
import cn.nwpu.campus.shared.ui.MochiKmpDialogButton
import cn.nwpu.campus.shared.ui.MochiKmpDivider
import cn.nwpu.campus.shared.ui.MochiKmpEmptyState
import cn.nwpu.campus.shared.ui.MochiKmpIcon
import cn.nwpu.campus.shared.ui.MochiKmpPullRefreshBox
import cn.nwpu.campus.shared.ui.MochiKmpScreenScaffold
import cn.nwpu.campus.shared.ui.MochiKmpSection
import cn.nwpu.campus.shared.ui.MochiKmpStat
import cn.nwpu.campus.shared.ui.MochiKmpSyncIcon
import cn.nwpu.campus.shared.ui.MochiKmpTheme
import cn.nwpu.campus.shared.ui.MochiKmpTopBar
import cn.nwpu.campus.shared.ui.mochiLerp
import cn.nwpu.campus.shared.ui.mochiOverscroll
import cn.nwpu.campus.shared.ui.mochiSmoothstep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class GradeSortMode(val label: String) {
    Date("出分时间"),
    Name("课程名"),
    Score("成绩"),
    Credit("学分"),
}

private enum class GradeIndicatorTier {
    Muted,
    Red,
    Yellow,
    Green,
    Rainbow,
}

private val GRADE_RAINBOW_COLORS = listOf(
    Color(0xFFFF4D6D),
    Color(0xFFFFB703),
    Color(0xFF2EC4B6),
    Color(0xFF3A86FF),
    Color(0xFF9B5DE5),
    Color(0xFFFF4D6D),
)

private val PASS_FAIL_NP_DETAIL = Regex("""(?:^|[\s:：,，;；])(NP|N/P|不通过|不合格|未通过)(?=$|[\s,，;；])""", RegexOption.IGNORE_CASE)
private val PASS_FAIL_P_DETAIL = Regex("""(?:^|[\s:：,，;；])(P|通过|合格)(?=$|[\s,，;；])""", RegexOption.IGNORE_CASE)

private fun detectPassFail(grade: GradeModel): String? {
    val raw = grade.gradeText.trim().uppercase()
    if (raw.isNotEmpty()) {
        if (raw == "NP" || raw == "N/P" || raw == "NO PASS" || raw == "FAIL"
            || raw == "不通过" || raw == "不合格" || raw == "未通过"
        ) return "NP"
        if (raw == "P" || raw == "PASS" || raw == "通过" || raw == "合格") return "P"
    }
    if (grade.score == null && grade.point == null && grade.detail.isNotBlank()) {
        if (PASS_FAIL_NP_DETAIL.containsMatchIn(grade.detail)) return "NP"
        if (PASS_FAIL_P_DETAIL.containsMatchIn(grade.detail)) return "P"
    }
    return null
}

private fun resolveIndicatorTier(grade: GradeModel, disabled: Boolean): GradeIndicatorTier {
    if (disabled) return GradeIndicatorTier.Muted
    val passFail = detectPassFail(grade)
    if (passFail == "P") return GradeIndicatorTier.Green
    if (passFail == "NP") return GradeIndicatorTier.Red

    val score = grade.score
    if (score != null && score.isFinite()) {
        return when {
            score >= 95.0 -> GradeIndicatorTier.Rainbow
            score < 60.0 -> GradeIndicatorTier.Red
            score < 80.0 -> GradeIndicatorTier.Yellow
            else -> GradeIndicatorTier.Green
        }
    }

    val point = grade.point
    if (point != null && point.isFinite()) {
        val eps = 1e-6
        return when {
            point >= 4.0 - eps -> GradeIndicatorTier.Rainbow
            point >= 3.3 - eps -> GradeIndicatorTier.Green
            point >= 1.0 - eps -> GradeIndicatorTier.Yellow
            else -> GradeIndicatorTier.Red
        }
    }

    return GradeIndicatorTier.Muted
}

private fun scoreSortWeight(grade: GradeModel): Double {
    val score = grade.score
    if (score != null && score.isFinite()) return score
    val point = grade.point
    if (point != null && point.isFinite()) return point * 24.0
    return when (detectPassFail(grade)) {
        "P" -> 60.0
        "NP" -> 0.0
        else -> -1.0
    }
}

@Composable
fun GradesScreen(ui: CampusAppController) {
    val snapshot = ui.snapshot
    var query by rememberSaveable { mutableStateOf("") }
    var sortModeName by rememberSaveable { mutableStateOf(GradeSortMode.Date.name) }
    val sortMode = GradeSortMode.entries.firstOrNull { it.name == sortModeName } ?: GradeSortMode.Date
    var selectedGrade by remember { mutableStateOf<GradeModel?>(null) }

    val filtered = remember(snapshot.grades, query, sortMode) {
        val q = query.trim().lowercase()
        val base = snapshot.grades.filter { q.isEmpty() || it.course.lowercase().contains(q) }
        when (sortMode) {
            GradeSortMode.Score -> base.sortedByDescending { scoreSortWeight(it) }
            GradeSortMode.Credit -> base.sortedByDescending { it.credits }
            GradeSortMode.Name -> base.sortedBy { it.course }
            GradeSortMode.Date -> CampusSharedFormatters.newestGradesFirst(base)
        }
    }

    val indicatorDisabled = snapshot.prefs.gradeIndicatorDisabled
    val showDetail = snapshot.prefs.gradeShowDetail
    val hasTopTier = remember(filtered, indicatorDisabled) {
        !indicatorDisabled && filtered.any { resolveIndicatorTier(it, false) == GradeIndicatorTier.Rainbow }
    }
    val rainbowPhase: State<Float> = if (hasTopTier) {
        val transition = rememberInfiniteTransition(label = "gradeRainbow")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "gradeRainbowPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val c = MochiKmpTheme.colors
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val haptic = rememberMochiHaptic()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val searchFocusRequester = remember { FocusRequester() }

    val collapseThresholdPx = with(density) { 36.dp.toPx() }
    val expandThresholdPx = with(density) { 10.dp.toPx() }
    var isAtTop by remember { mutableStateOf(true) }
    var manualExpanded by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }

    LaunchedEffect(listState, collapseThresholdPx, expandThresholdPx) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val returnedToTop = index == 0 && offset <= expandThresholdPx
                val scrolledDown = index > 0 || offset > collapseThresholdPx
                if (returnedToTop) {
                    isAtTop = true
                    manualExpanded = false
                } else if (scrolledDown) {
                    isAtTop = false
                }
            }
    }

    val searchExpanded = isAtTop || manualExpanded || isSearchFocused
    val morph = remember { Animatable(1f) }
    val glassMaterial = LocalMochiGlassMaterial.current
    val glassEnabled = glassMaterial != MochiGlassMaterial.Default && platformSupportsGlassBlur()
    val gradesBackdrop = rememberMochiGlassBackdrop()
    val searchGlassHandle = rememberMochiGlassSurfaceHandle()
    val searchGlassActive = glassEnabled && (searchExpanded || morph.value > 0.02f)

    LaunchedEffect(searchExpanded) {
        morph.animateTo(
            targetValue = if (searchExpanded) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
        )
    }

    LaunchedEffect(searchGlassActive, query, filtered.size, c.isDark, glassMaterial) {
        if (searchGlassActive) {
            gradesBackdrop.notifyContentMoved()
        }
    }

    PlatformBackHandler(enabled = !isAtTop && (manualExpanded || isSearchFocused)) {
        manualExpanded = false
        focusManager.clearFocus()
    }

    val collapseOnScrollConnection = remember(glassEnabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y < -8f) {
                    if (isSearchFocused) focusManager.clearFocus()
                    if (manualExpanded && !isAtTop) manualExpanded = false
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (glassEnabled && (consumed.y != 0f || available.y != 0f) && (searchExpanded || morph.value > 0.02f)) {
                    gradesBackdrop.notifyContentMoved()
                }
                return Offset.Zero
            }
        }
    }

    var hostTopLeft by remember { mutableStateOf(Offset.Zero) }
    var hostWidthPx by remember { mutableFloatStateOf(0f) }
    var collapsedAnchorRoot by remember { mutableStateOf(Rect.Zero) }
    var expandedTopPx by remember { mutableFloatStateOf(0f) }
    var searchPillWindowTopLeft by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .onGloballyPositioned { coords ->
                hostTopLeft = coords.positionInRoot()
                hostWidthPx = coords.size.width.toFloat()
            },
    ) {
        MochiKmpScreenScaffold(
            modifier = Modifier.mochiGlassBackdropSource(gradesBackdrop, enabled = searchGlassActive),
            topBar = {
                MochiKmpTopBar(
                    title = "成绩",
                    actions = {
                        // Exact 38.dp anchor slot right beside the refresh button for the collapsed search circle
                        Spacer(
                            modifier = Modifier
                                .size(38.dp)
                                .onGloballyPositioned { coords ->
                                    collapsedAnchorRoot = coords.boundsInRoot()
                                },
                        )
                        MochiKmpBarIconButton(onClick = { ui.sendAction("sync", "grades") }) {
                            MochiKmpSyncIcon(
                                spinning = ui.syncStatus.isNotEmpty(),
                                tint = c.onSurface,
                                size = 18.dp,
                                contentDescription = "更新成绩",
                            )
                        }
                    },
                )
            },
        ) { topBarPadding ->
            expandedTopPx = with(density) { (topBarPadding + 4.dp).toPx() }
            MochiKmpPullRefreshBox(
                onRefresh = {
                    ui.sendAction("sync", "grades")
                    delay(500)
                },
                indicatorTopPadding = topBarPadding + 52.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(collapseOnScrollConnection)
                        .mochiOverscroll(),
                    // Constant top padding keeps scroll offset 100% immune to feedback jitter when search morphs!
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topBarPadding + 60.dp, bottom = 122.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "grades-summary") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            MochiKmpStat(value = snapshot.gpaText, label = "累计平均绩点", large = true)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MochiKmpStat(value = snapshot.weightedText, label = "加权平均", modifier = Modifier.weight(1f))
                                MochiKmpStat(value = snapshot.creditsText, label = "已修学分", modifier = Modifier.weight(1f))
                                MochiKmpStat(
                                    value = snapshot.grades.size.toString(),
                                    label = "已修课程",
                                    unit = "门",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    item(key = "grades-sort") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GradeSortMode.entries) { mode ->
                                MochiKmpChip(
                                    label = mode.label,
                                    selected = sortMode == mode,
                                    onClick = { sortModeName = mode.name },
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "grades-empty") {
                            MochiKmpEmptyState(
                                title = if (query.isNotBlank()) "未找到匹配课程" else "暂无成绩",
                                message = if (query.isNotBlank()) "尝试更换关键词搜索" else "点击右上角同步按钮从教务系统获取成绩",
                                iconName = "graduation-cap",
                                action = if (query.isBlank()) {
                                    { MochiKmpButton(text = "同步成绩", onClick = { ui.sendAction("sync", "grades") }) }
                                } else null,
                            )
                        }
                    } else {
                        item(key = "grades-list") {
                            val showScoreRight = snapshot.prefs.gradeRightDisplay == "score"
                            val rightTextColor = if (c.isDark) Color.White else c.onSurface
                            MochiKmpSection(header = "课程成绩") {
                                filtered.forEachIndexed { idx, grade ->
                                    val passFail = detectPassFail(grade)
                                    val tier = resolveIndicatorTier(grade, indicatorDisabled)
                                    val creditStr = "${formatDecimal(grade.credits, 1)} 学分"
                                    val secondaryMetric = when {
                                        passFail != null -> ""
                                        showScoreRight -> grade.pointText.takeIf { it.isNotBlank() && it != "--" }?.let { "绩点 $it" } ?: ""
                                        grade.score != null -> "得分 ${grade.scoreText}"
                                        grade.gradeText.isNotBlank() -> grade.gradeText
                                        else -> ""
                                    }
                                    val meta = listOf(
                                        grade.category,
                                        creditStr,
                                        grade.rank.takeIf { it.isNotBlank() }?.let { "排名 $it" } ?: "",
                                        secondaryMetric,
                                    ).filter { it.isNotBlank() }.joinToString("  ")
                                    val rightText = when {
                                        passFail != null -> passFail
                                        showScoreRight -> grade.score?.let { grade.scoreText }
                                            ?: grade.gradeText.ifBlank { grade.pointText.ifBlank { "--" } }
                                        else -> grade.point?.let { grade.pointText }
                                            ?: grade.gradeText.ifBlank { grade.scoreText.ifBlank { "--" } }
                                    }
                                    val detailLine = if (showDetail) grade.detail.trim() else ""

                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (!showDetail) {
                                                        Modifier.clickable { selectedGrade = grade }
                                                    } else Modifier
                                                )
                                                .padding(horizontal = 16.dp, vertical = 13.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            GradeScoreIndicatorBar(
                                                tier = tier,
                                                isDark = c.isDark,
                                                mutedColor = c.outlineVariant,
                                                rainbowPhase = rainbowPhase,
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    text = grade.course.ifEmpty { "课程" },
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = c.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (meta.isNotBlank()) {
                                                    Text(
                                                        text = meta,
                                                        fontSize = 12.sp,
                                                        color = c.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (detailLine.isNotBlank()) {
                                                    Text(
                                                        text = detailLine,
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp,
                                                        color = c.onSurfaceVariant.copy(alpha = 0.85f),
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier.widthIn(min = 44.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = rightText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = rightTextColor,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        if (idx < filtered.lastIndex) {
                                            MochiKmpDivider(startIndent = 32.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Single shared-geometry morphing search pill: glides seamlessly between the full-width search bar
        // below the TopBar and the 38.dp circular search icon button beside the top-right Refresh button.
        if (hostWidthPx > 0f) {
            val hPadPx = with(density) { 16.dp.toPx() }
            val expandedHeightPx = with(density) { 44.dp.toPx() }
            val expandedRect = Rect(
                left = hPadPx,
                top = expandedTopPx,
                right = (hostWidthPx - hPadPx).coerceAtLeast(hPadPx + 44f),
                bottom = expandedTopPx + expandedHeightPx,
            )
            val collapsedRect = if (collapsedAnchorRoot != Rect.Zero) {
                collapsedAnchorRoot.translate(-hostTopLeft)
            } else {
                val btnPx = with(density) { 38.dp.toPx() }
                val gapPx = with(density) { 8.dp.toPx() }
                val right = (hostWidthPx - hPadPx - btnPx - gapPx).coerceAtLeast(btnPx)
                val top = (expandedTopPx - btnPx - with(density) { 14.dp.toPx() }).coerceAtLeast(0f)
                Rect(right - btnPx, top, right, top + btnPx)
            }

            val rawP = morph.value
            val p = rawP.coerceIn(0f, 1f)
            val curLeft = mochiLerp(collapsedRect.left, expandedRect.left, rawP)
            val curTop = mochiLerp(collapsedRect.top, expandedRect.top, rawP)
            val curRight = mochiLerp(collapsedRect.right, expandedRect.right, rawP)
            val curBottom = mochiLerp(collapsedRect.bottom, expandedRect.bottom, rawP)
            val curW = (curRight - curLeft).coerceAtLeast(with(density) { 36.dp.toPx() })
            val curH = (curBottom - curTop).coerceAtLeast(with(density) { 36.dp.toPx() })

            val isLiquid = glassMaterial == MochiGlassMaterial.Liquid
            val glassBlend = if (glassEnabled) mochiSmoothstep(0.04f, 0.42f, p) else 0f
            val floatingOverList = !isAtTop && p > 0.05f
            val tapInteraction = remember { MutableInteractionSource() }
            val collapsedPressed by tapInteraction.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (!searchExpanded && collapsedPressed) 0.88f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 580f),
                label = "searchBtnPress",
            )

            val fallbackBg by animateColorAsState(
                targetValue = when {
                    glassEnabled && !searchExpanded && collapsedPressed ->
                        if (c.isDark) c.surfaceContainerHighest.copy(alpha = 0.66f) else Color.White.copy(alpha = 0.78f)
                    glassEnabled ->
                        if (c.isDark) c.surfaceContainerHigh.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.54f)
                    !searchExpanded && collapsedPressed -> c.outlineVariant.copy(alpha = 0.85f)
                    !isAtTop && searchExpanded -> if (c.isDark) c.surfaceContainerHigh else c.surfaceContainerLowest
                    else -> c.surfaceContainerLow
                },
                animationSpec = tween(160),
                label = "gradeSearchBg",
            )
            val iconTint by animateColorAsState(
                targetValue = when {
                    query.isNotEmpty() && !searchExpanded -> c.primary
                    !searchExpanded -> c.onSurface
                    isSearchFocused -> c.primary
                    else -> c.onSurfaceVariant
                },
                animationSpec = tween(160),
                label = "gradeSearchIconTint",
            )
            val collapsedGlassRimAlpha = if (glassEnabled) (1f - glassBlend) else if (!isAtTop && searchExpanded) 1f else 0f
            val glassBorderMod = if (collapsedGlassRimAlpha > 0.02f) {
                val rimBrush = if (c.isDark) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f * collapsedGlassRimAlpha),
                            Color.White.copy(alpha = 0.05f * collapsedGlassRimAlpha),
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.90f * collapsedGlassRimAlpha),
                            Color(0xFF0F172A).copy(alpha = 0.10f * collapsedGlassRimAlpha),
                        ),
                    )
                }
                Modifier.border(width = 0.75.dp, brush = rimBrush, shape = CircleShape)
            } else {
                Modifier
            }
            val shadowDp = if (!glassEnabled && floatingOverList) (8f * p).dp else 0.dp
            val shadowColor = if (c.isDark) Color.Black.copy(alpha = 0.88f) else Color(0xFF0F172A).copy(alpha = 0.52f)
            val fieldAlpha = mochiSmoothstep(0.32f, 0.90f, p)
            val badgeAlpha = 1f - mochiSmoothstep(0.0f, 0.35f, p)
            val iconStartDp = mochiLerp(10f, 14f, p).dp
            val iconScale = mochiLerp(1.0f, 0.89f, p)

            Box(
                modifier = Modifier
                    .offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
                    .size(
                        width = with(density) { curW.toDp() },
                        height = with(density) { curH.toDp() },
                    )
                    .onGloballyPositioned { coords ->
                        searchPillWindowTopLeft = coords.positionInWindow()
                    }
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .drawBehind {
                        val r = minOf(size.width, size.height) * 0.5f
                        val rect = Rect(0f, 0f, size.width, size.height)
                        val solidAlpha = 1f - glassBlend
                        if (solidAlpha > 0.01f) {
                            drawRoundRect(
                                color = fallbackBg.copy(alpha = fallbackBg.alpha * solidAlpha),
                                topLeft = Offset.Zero,
                                size = size,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                            )
                        }
                        if (glassBlend > 0.01f) {
                            val tint = if (isLiquid) {
                                (if (c.isDark) c.surfaceContainerHigh else Color.White)
                                    .copy(alpha = if (c.isDark) 0.10f else 0.08f)
                            } else {
                                (if (c.isDark) c.surfaceContainerHigh else Color.White)
                                    .copy(alpha = if (c.isDark) 0.18f else 0.18f)
                            }
                            val drawn = drawPlatformGlassShape(
                                backdrop = gradesBackdrop,
                                handle = searchGlassHandle,
                                material = glassMaterial,
                                variant = MochiGlassVariant.Regular,
                                surfaceWindowTopLeft = searchPillWindowTopLeft,
                                rectA = rect,
                                radiusA = r,
                                rectB = rect,
                                radiusB = r,
                                fusePx = 0f,
                                tintColor = tint,
                                fallbackBackdropColor = c.background,
                                blurRadiusDp = if (isLiquid) 8.5f else 18f,
                                refractStrengthDp = 16f,
                                bevelWidthDp = 16f,
                                dispersion = 0.20f,
                                saturation = if (isLiquid) 1.26f else 1.18f,
                                rimAlpha = 1.0f,
                                pressGlow = if (isSearchFocused && isLiquid) 0.18f else 0f,
                                isDark = c.isDark,
                                shadowColor = shadowColor,
                                shadowAlpha = if (floatingOverList) 0.58f * p else 0.22f * p,
                                alpha = glassBlend,
                            )
                            if (!drawn && solidAlpha <= 0.01f) {
                                drawRoundRect(
                                    color = fallbackBg,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                                )
                            }
                        }
                    }
                    .shadow(
                        elevation = shadowDp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.45f else 0.18f),
                        spotColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.22f),
                    )
                    .clip(CircleShape)
                    .then(glassBorderMod)
                    .then(
                        if (!searchExpanded) {
                            Modifier.clickable(
                                interactionSource = tapInteraction,
                                indication = null,
                            ) {
                                haptic(MochiHapticKind.Click)
                                manualExpanded = true
                                scope.launch {
                                    delay(130L)
                                    runCatching { searchFocusRequester.requestFocus() }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = iconStartDp, end = mochiLerp(0f, 12f, p).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MochiKmpIcon(
                        name = "search",
                        size = 18.dp,
                        tint = iconTint,
                        contentDescription = "搜索课程",
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    )
                    if (fieldAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    alpha = fieldAlpha
                                    translationX = (1f - fieldAlpha) * 14f
                                },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "搜索课程",
                                    fontSize = 15.sp,
                                    color = c.onSurfaceVariant.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                maxLines = 1,
                                enabled = p > 0.55f,
                                textStyle = TextStyle(
                                    fontSize = 15.sp,
                                    color = c.onSurface,
                                ),
                                cursorBrush = SolidColor(c.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                                    .onFocusChanged { isSearchFocused = it.isFocused },
                            )
                        }
                        if (query.isNotEmpty() || !isAtTop) {
                            MochiKmpIcon(
                                name = "x",
                                size = 16.dp,
                                tint = c.onSurfaceVariant,
                                contentDescription = if (query.isNotEmpty()) "清空搜索" else "收起搜索",
                                modifier = Modifier
                                    .graphicsLayer { alpha = fieldAlpha }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        if (query.isNotEmpty()) {
                                            query = ""
                                        } else {
                                            manualExpanded = false
                                            focusManager.clearFocus()
                                        }
                                    },
                            )
                        }
                    }
                }
                // Subtle primary active indicator dot when collapsed with an active filter query
                if (query.isNotEmpty() && badgeAlpha > 0.02f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 7.dp, end = 7.dp)
                            .size(6.dp)
                            .graphicsLayer { alpha = badgeAlpha }
                            .clip(CircleShape)
                            .background(c.primary),
                    )
                }
            }
        }

        val active = if (showDetail) null else selectedGrade
        val current = rememberRetainedValue(active)
        MochiKmpDialog(
            visible = active != null,
            onDismissRequest = { selectedGrade = null },
            title = current?.course.orEmpty(),
            message = current?.let { g ->
                val pf = detectPassFail(g)
                buildList {
                    if (pf != null) {
                        add("成绩：$pf    学分：${formatDecimal(g.credits, 1)}")
                    } else {
                        val scoreDisplay = g.score?.let { g.scoreText } ?: g.gradeText.ifBlank { "--" }
                        add("绩点：${g.pointText}    成绩：$scoreDisplay    学分：${formatDecimal(g.credits, 1)}")
                    }
                    if (g.rank.isNotBlank()) add("教学班排名：${g.rank}")
                    if (g.publishedAt.isNotBlank()) add("出分时间：${g.publishedAt}")
                    if (g.detail.isNotBlank()) add(g.detail)
                }.joinToString("\n")
            },
            buttons = listOf(MochiKmpDialogButton("关闭", primary = true) { selectedGrade = null }),
            dismissOnOutsideTap = true,
        )
    }
}

@Composable
private fun GradeScoreIndicatorBar(
    tier: GradeIndicatorTier,
    isDark: Boolean,
    mutedColor: Color,
    rainbowPhase: State<Float>,
) {
    val barModifier = Modifier.width(4.dp).height(30.dp)
    val capsule = RoundedCornerShape(50)

    if (tier == GradeIndicatorTier.Muted) {
        Box(modifier = barModifier.clip(capsule).background(mutedColor))
        return
    }

    if (tier == GradeIndicatorTier.Rainbow) {
        Box(
            modifier = barModifier
                .clip(capsule)
                .drawBehind {
                    val vx = size.width * 3f
                    val vy = size.height * 0.95f
                    val p = rainbowPhase.value
                    val ox = vx * p
                    val oy = vy * p
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = GRADE_RAINBOW_COLORS,
                            start = Offset(ox - vx, oy - vy),
                            end = Offset(ox, oy),
                            tileMode = TileMode.Repeated,
                        ),
                    )
                },
        )
        return
    }

    val tierColor = when (tier) {
        GradeIndicatorTier.Red -> if (isDark) Color(0xFFEF5350) else Color(0xFFE53935)
        GradeIndicatorTier.Yellow -> if (isDark) Color(0xFFFBBF24) else Color(0xFFF59E0B)
        GradeIndicatorTier.Green -> if (isDark) Color(0xFF34D399) else Color(0xFF22A06B)
        else -> mutedColor
    }
    Box(modifier = barModifier.clip(capsule).background(tierColor))
}
