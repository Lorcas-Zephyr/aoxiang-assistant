// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.menu.ContextMenuLiftScale
import ui.feice.mochi.basic.menu.computeContextMenuMorphTick
import ui.feice.mochi.basic.menu.computeLiftedCardPlacement
import ui.feice.mochi.basic.menu.computePreviewMaxSize
import ui.feice.mochi.basic.menu.computeRichPreviewPlacement
import ui.feice.mochi.basic.menu.interpolateContextMenuStage
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ContextMenuPreviewTest {
    @get:Rule
    val rule = createComposeRule()

    private val screen = Size(1080f, 2400f)
    private val safeTop = 120f
    private val safeBottom = 96f
    private val margin = 48f
    private val accGap = 24f
    private val menuGap = 30f
    private val eps = 1f

    @Test
    fun liftedCardStaysInPlaceWhenAccessoryAndMenuFitWithinSafeBounds() {
        val anchor = Rect(80f, 760f, 720f, 920f)
        val accSize = Size(680f, 138f)
        val placement = computeLiftedCardPlacement(
            anchor = anchor,
            container = screen,
            menuWidth = 660f,
            wantedMenuHeight = 520f,
            minMenuHeight = 360f,
            accessorySize = accSize,
            safeTop = safeTop,
            safeBottom = safeBottom,
            margin = margin,
            accessoryGap = accGap,
            menuGap = menuGap,
            align = MochiAlign.Start,
        )
        assertEquals(anchor.left, placement.cardTarget.left, eps)
        assertEquals(anchor.top, placement.cardTarget.top, eps)
        assertNonOverlappingInSafeArea(placement.accessoryTarget, placement.cardTarget, placement.menuTarget, hasAccessory = true)
    }

    @Test
    fun largeImagePreservesItsAspectRatioInsideAShortWindow() {
        val anchor = Rect(0f, 0f, 800f, 600f)
        val placement = computeLiftedCardPlacement(
            anchor = anchor,
            container = Size(800f, 360f),
            menuWidth = 240f,
            wantedMenuHeight = 360f,
            minMenuHeight = 180f,
            accessorySize = Size(300f, 46f),
            safeTop = 24f,
            safeBottom = 16f,
            margin = 12f,
            accessoryGap = 8f,
            menuGap = 10f,
        )
        val preview = placement.cardTarget
        assertEquals(anchor.width / anchor.height, preview.width / preview.height, 0.001f)
        assertTrue(placement.accessoryTarget.top >= 36f - eps)
        assertTrue(placement.accessoryTarget.bottom < preview.top)
        assertTrue(preview.bottom < placement.menuTarget.top)
        assertTrue(placement.menuTarget.bottom <= 332f + eps)
    }

    @Test
    fun liftedCardNearTopAndBottomShiftsCleanlyWithoutOverlap() {
        val nearTop = Rect(120f, 150f, 760f, 300f)
        val topPlace = computeLiftedCardPlacement(
            anchor = nearTop,
            container = screen,
            menuWidth = 660f,
            wantedMenuHeight = 560f,
            minMenuHeight = 360f,
            accessorySize = Size(700f, 138f),
            safeTop = safeTop,
            safeBottom = safeBottom,
            margin = margin,
            accessoryGap = accGap,
            menuGap = menuGap,
        )
        assertTrue(topPlace.cardTarget.top > nearTop.top)
        assertNonOverlappingInSafeArea(topPlace.accessoryTarget, topPlace.cardTarget, topPlace.menuTarget, hasAccessory = true)

        val nearBottom = Rect(300f, 2060f, 980f, 2240f)
        val botPlace = computeLiftedCardPlacement(
            anchor = nearBottom,
            container = screen,
            menuWidth = 660f,
            wantedMenuHeight = 620f,
            minMenuHeight = 360f,
            accessorySize = Size(700f, 138f),
            safeTop = safeTop,
            safeBottom = safeBottom,
            margin = margin,
            accessoryGap = accGap,
            menuGap = menuGap,
            align = MochiAlign.End,
        )
        assertTrue(botPlace.cardTarget.top < nearBottom.top)
        assertNonOverlappingInSafeArea(botPlace.accessoryTarget, botPlace.cardTarget, botPlace.menuTarget, hasAccessory = true)
    }

    @Test
    fun liftedAppIconNearBottomWithoutAccessoryFlipsMenuUpwardInPlace() {
        val iconAnchor = Rect(100f, 2060f, 280f, 2240f)
        val placement = computeLiftedCardPlacement(
            anchor = iconAnchor,
            container = screen,
            menuWidth = 640f,
            wantedMenuHeight = 520f,
            minMenuHeight = 360f,
            accessorySize = Size.Zero,
            safeTop = safeTop,
            safeBottom = safeBottom,
            margin = margin,
            accessoryGap = accGap,
            menuGap = menuGap,
        )
        assertEquals(iconAnchor.top, placement.cardTarget.top, eps)
        assertTrue(placement.menuUpward)
        assertTrue(placement.menuTarget.bottom <= placement.cardTarget.top - menuGap * 0.5f + eps)
    }

    @Test
    fun richPreviewPlacementAvoidsOverlapAcrossTopMiddleAndBottomAnchors() {
        val maxSize = computePreviewMaxSize(
            container = screen,
            safeTop = safeTop,
            safeBottom = safeBottom,
            margin = margin,
            accessoryHeight = 0f,
            accessoryGap = accGap,
            menuGap = menuGap,
            wantedMenuHeight = 560f,
            minMenuHeight = 400f,
        )
        val previewSize = Size(minOf(980f, maxSize.width), minOf(1100f, maxSize.height))
        for (anchorY in listOf(180f, 1100f, 2120f)) {
            val anchor = Rect(48f, anchorY, 1032f, anchorY + 156f)
            val placement = computeRichPreviewPlacement(
                anchor = anchor,
                previewSize = previewSize,
                container = screen,
                menuWidth = 680f,
                wantedMenuHeight = 560f,
                minMenuHeight = 400f,
                safeTop = safeTop,
                safeBottom = safeBottom,
                margin = margin,
                accessoryGap = accGap,
                menuGap = menuGap,
            )
            assertNonOverlappingInSafeArea(placement.accessoryTarget, placement.cardTarget, placement.menuTarget, hasAccessory = false)
        }
    }

    @Test
    fun richPreviewFitsItsMeasuredHeightWithAnAccessoryAndScrollableMenu() {
        for (height in listOf(320f, 411f, 844f)) {
            val window = Size(914f, height)
            val accessory = Size(300f, 46f)
            val measured = computePreviewMaxSize(
                container = window,
                safeTop = 24f,
                safeBottom = 16f,
                margin = 12f,
                accessoryHeight = accessory.height,
                accessoryGap = 8f,
                menuGap = 10f,
                wantedMenuHeight = 248f,
                minMenuHeight = 184f,
            )
            val placement = computeRichPreviewPlacement(
                anchor = Rect(40f, 128f, 200f, 288f),
                previewSize = measured,
                container = window,
                menuWidth = 240f,
                wantedMenuHeight = 248f,
                minMenuHeight = 184f,
                accessorySize = accessory,
                safeTop = 24f,
                safeBottom = 16f,
                margin = 12f,
                accessoryGap = 8f,
                menuGap = 10f,
            )
            assertEquals(measured.height, placement.cardTarget.height, 0.001f)
            assertTrue(placement.accessoryTarget.top >= 36f - eps)
            assertEquals(8f, placement.cardTarget.top - placement.accessoryTarget.bottom, eps)
            assertEquals(10f, placement.menuTarget.top - placement.cardTarget.bottom, eps)
            assertTrue(placement.menuTarget.bottom <= height - 28f + eps)
        }
    }

    @Test
    fun sharedMorphClockAndStageInterpolationStaySynchronized() {
        val tickZero = computeContextMenuMorphTick(progressValue = 0f, closeFrom = null, reduceMotion = false)
        val tickMid = computeContextMenuMorphTick(progressValue = 0.25f, closeFrom = null, reduceMotion = false)
        val tickFull = computeContextMenuMorphTick(progressValue = 1f, closeFrom = null, reduceMotion = false)
        assertEquals(0f, tickZero.spatial, 1e-4f)
        assertTrue("中段弹簧进度应快速推进与菜单同步: ${tickMid.spatial}", tickMid.spatial > 0.65f)
        assertEquals(1f, tickFull.settled, 0.02f)

        val anchor = Rect(60f, 900f, 420f, 1260f)
        val placement = computeRichPreviewPlacement(
            anchor = anchor,
            previewSize = Size(960f, 720f),
            container = screen,
            menuWidth = 660f,
            wantedMenuHeight = 520f,
            minMenuHeight = 360f,
            safeTop = safeTop,
            safeBottom = safeBottom,
            margin = margin,
            accessoryGap = accGap,
            menuGap = menuGap,
        )
        val start = interpolateContextMenuStage(anchor, 56f, placement, 72f, 0f, hasRichPreview = true, spatialProgress = 0f)
        val end = interpolateContextMenuStage(anchor, 56f, placement, 72f, 1f, hasRichPreview = true, spatialProgress = 1f)
        assertEquals(anchor.width, start.cardRect.width, eps)
        assertEquals(placement.cardTarget.width, end.cardRect.width, eps)
        assertEquals(placement.cardTarget.height, end.cardRect.height, eps)
        assertEquals(1f, end.previewScale, 1e-3f)
        assertEquals(
            ContextMenuLiftScale,
            interpolateContextMenuStage(anchor, 56f, placement, 72f, 1f, hasRichPreview = false).liftScale,
            1e-3f,
        )
    }

    @Test
    fun disabledOrEmptyMenuDoesNotAnnounceAnUnavailableLongPress() {
        var enabled by mutableStateOf(false)
        var items by mutableStateOf(persistentListOf(MochiItem("打开链接")))
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiContextMenu(items, enabled = enabled, modifier = Modifier.testTag("anchor")) {
                        Text("链接")
                    }
                }
            }
        }
        val anchor = rule.onNodeWithTag("anchor")
        val noLongClick = SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick)
        anchor.assert(noLongClick)
        rule.runOnIdle { enabled = true }
        anchor.performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("打开链接").assertExists()
        rule.runOnIdle { items = persistentListOf() }
        rule.onNodeWithText("打开链接").assertDoesNotExist()
        anchor.assert(noLongClick)
        rule.runOnIdle { items = persistentListOf(MochiItem("拷贝链接")) }
        anchor.performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNodeWithText("拷贝链接").assertExists()
    }

    @Test
    fun contextMenuExpandsFullRichPreviewHeightBeyondAnchorAndCommitsClick() {
        var previewCommitted = 0
        var selectedReaction by mutableIntStateOf(-1)
        val reactions = persistentListOf(
            MochiReactionItem("heart", "爱心", Color.Red) { Text("心") },
            MochiReactionItem("up", "赞同", Color.Blue) { Text("赞") },
        )

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize()) {
                        MochiContextMenu(
                            items = persistentListOf(MochiItem("打开链接")),
                            modifier = Modifier.testTag("link-anchor"),
                            onPreviewClick = { previewCommitted++ },
                            preview = {
                                Box(Modifier.size(320.dp, 280.dp).testTag("rich-preview-box")) {
                                    Text("实时网页预览主体")
                                }
                            },
                            accessory = { close ->
                                MochiReactionBar(
                                    items = reactions,
                                    selectedIndex = selectedReaction,
                                    onSelect = { idx ->
                                        selectedReaction = idx
                                        close()
                                    },
                                )
                            },
                        ) {
                            Box(Modifier.size(160.dp, 52.dp)) {
                                Text("长按目标链接")
                            }
                        }
                    }
                }
            }
        }

        rule.onNodeWithTag("link-anchor").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()

        val previewBounds = rule.onNodeWithTag("rich-preview-box").fetchSemanticsNode().boundsInRoot
        assertTrue("52dp 行锚点展开后富预览必须完整展示 280dp 高度而非被压扁: $previewBounds", previewBounds.height > 260f)
        assertTrue("富预览必须完整展示 320dp 宽度: $previewBounds", previewBounds.width > 300f)
        rule.onNodeWithText("打开链接").assertExists()
        rule.onNodeWithContentDescription("赞同").assertExists().performClick()
        rule.waitForIdle()
        assertEquals(1, selectedReaction)
        rule.onNodeWithText("打开链接").assertDoesNotExist()

        rule.onNodeWithTag("link-anchor").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("赞同").assertIsSelected()
        rule.onNodeWithText("实时网页预览主体").performClick()
        rule.waitForIdle()
        assertEquals(1, previewCommitted)
        rule.onNodeWithText("打开链接").assertDoesNotExist()
    }

    private fun assertNonOverlappingInSafeArea(accessory: Rect, card: Rect, menu: Rect, hasAccessory: Boolean) {
        val ceilY = safeTop + margin
        val floorY = screen.height - safeBottom - margin
        if (hasAccessory) {
            assertTrue(accessory.left >= margin - eps)
            assertTrue(accessory.right <= screen.width - margin + eps)
            assertTrue(accessory.top >= ceilY - eps)
            assertTrue(accessory.bottom <= card.top - accGap * 0.5f + eps)
        }
        assertTrue(card.left >= margin - eps)
        assertTrue(card.right <= screen.width - margin + eps)
        assertTrue(card.top >= ceilY - eps)
        assertTrue(card.bottom <= menu.top - menuGap * 0.5f + eps)
        assertTrue(menu.bottom <= floorY + eps)
    }
}
