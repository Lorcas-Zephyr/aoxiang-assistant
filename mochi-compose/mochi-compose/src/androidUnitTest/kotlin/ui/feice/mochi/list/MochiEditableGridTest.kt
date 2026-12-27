// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiEditableGridTest {
    @get:Rule val rule = createComposeRule()

    private val grid get() = rule.onNodeWithTag("grid")
    private val a = Offset(60f, 30f)
    private val b = Offset(230f, 30f)
    private val handle = Offset(130f, 80f)
    private var order by mutableStateOf(listOf("A", "B", "C", "D").toImmutableList())
    private var spans by mutableStateOf(emptyMap<String, Int>())
    private var editing by mutableStateOf(true)
    private var width by mutableStateOf(320.dp)
    private val moves = mutableListOf<Pair<Int, Int>>()
    private val clicks = mutableListOf<String>()
    private val identities = mutableMapOf<String, Any>()

    private fun render() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiEditableGrid(
                        order,
                        key = { it },
                        onMove = { from, to ->
                            moves.add(from to to)
                            order = order.toMutableList().apply { add(to, removeAt(from)) }.toImmutableList()
                        },
                        modifier = Modifier.width(width).testTag("grid"),
                        editing = editing,
                        span = { spans[it] ?: 1 },
                        onSpanChange = { id, n -> spans = spans + (id to n) },
                        onItemClick = { clicks.add(it) },
                        actionLabels = MochiGridActionLabels("earlier", "later", "wider", "narrower"),
                    ) { id, _ ->
                        val identity = remember { Any() }
                        SideEffect { identities[id] = identity }
                        Text(id)
                    }
                }
            }
        }
        advance(32)
    }

    private fun advance(ms: Long) {
        rule.runOnIdle { Snapshot.sendApplyNotifications() }
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun dragAToB() {
        grid.performTouchInput { down(a) }
        advance(650)
        grid.performTouchInput { moveTo(b) }
        advance(64)
    }

    @Test
    fun tapCancelAndReleaseOnlyCommitOnTheMatchingGesture() {
        render()
        val old = identities.toMap()
        grid.performTouchInput {
            down(a)
            up()
        }
        advance(100)
        assertEquals(listOf("A"), clicks)
        dragAToB()
        assertTrue(moves.isEmpty())
        grid.performTouchInput { cancel() }
        advance(800)
        assertTrue(moves.isEmpty())
        dragAToB()
        grid.performTouchInput { up() }
        advance(800)
        assertEquals(listOf(0 to 1), moves)
        assertEquals(listOf("B", "A", "C", "D"), order)
        assertEquals(old, identities)
        assertEquals(listOf("A"), clicks)
    }

    @Test
    fun shrinkingToOneColumnOrLeavingEditingDuringADragNeverCommits() {
        render()
        dragAToB()
        width = 160.dp
        advance(100)
        grid.performTouchInput { up() }
        width = 320.dp
        advance(900)
        dragAToB()
        editing = false
        advance(100)
        grid.performTouchInput { up() }
        advance(800)
        assertTrue(moves.isEmpty())
        val config = rule.onNodeWithText("A").fetchSemanticsNode().config
        assertFalse(config.contains(SemanticsActions.CustomActions))
    }

    @Test
    fun resizingPreviewsUntilReleaseAndTappingCyclesBackToOne() {
        render()
        grid.performTouchInput {
            down(handle)
            moveTo(Offset(280f, 80f))
        }
        advance(100)
        assertTrue(spans.isEmpty())
        grid.performTouchInput { cancel() }
        advance(800)
        assertTrue(spans.isEmpty())
        grid.performTouchInput {
            down(handle)
            moveTo(Offset(280f, 80f))
            up()
        }
        advance(800)
        assertEquals(2, spans["A"])
        grid.performTouchInput {
            down(Offset(300f, 80f))
            up()
        }
        advance(800)
        assertEquals(1, spans["A"])
        assertTrue(clicks.isEmpty())
        assertTrue(moves.isEmpty())
    }

    @Test
    fun regrabbingAnOverlappingCardUsesItsCurrentDrawingOrder() {
        val session = GridSession(GridMetrics(320, 136, 104, 12, rtl = false), listOf(1, 1))
        val (first, second) = session.initial.cells
        val raised = GridCardMotion(first)
        session.cards[0] = raised
        session.cards[1] = GridCardMotion(second).apply { flight = GridFlight(Offset.Zero) }
        val overlap = Offset(45f, 35f)
        assertEquals(second, session.hit(overlap))
        runBlocking { raised.lift.snapTo(0.5f) }
        assertEquals(first, session.hit(overlap))
    }

    @Test
    fun accessibilityActionsRespectBothOrderAndSpanLimits() {
        render()
        fun actions() = rule.onNodeWithText("A").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("later", "wider"), actions().map { it.label })
        val later = actions().first()
        rule.runOnIdle { assertTrue(later.action()) }
        advance(800)
        assertEquals(listOf("B", "A", "C", "D"), order)
        val wider = actions().first { it.label == "wider" }
        rule.runOnIdle { assertTrue(wider.action()) }
        advance(800)
        assertEquals(2, spans["A"])
        assertEquals(listOf("earlier", "later", "narrower"), actions().map { it.label })
    }

    @Test
    fun holdingAtTheVisibleEdgeScrollsTheParentAndCancellationStopsIt() {
        lateinit var scroller: ScrollState
        val cards = (0..30).toImmutableList()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                scroller = rememberScrollState()
                Column(Modifier.width(320.dp).height(240.dp).verticalScroll(scroller)) {
                    MochiEditableGrid(
                        cards,
                        key = { it },
                        onMove = { from, to -> moves.add(from to to) },
                        modifier = Modifier.testTag("grid"),
                        scrollState = scroller,
                    ) { id, _ -> Text(id.toString()) }
                }
            }
        }
        advance(32)
        grid.performTouchInput { down(a) }
        advance(650)
        grid.performTouchInput { moveTo(Offset(80f, 230f)) }
        repeat(15) { advance(32) }
        assertTrue(scroller.value > 0)
        grid.performTouchInput { cancel() }
        advance(64)
        val stopped = scroller.value
        advance(500)
        assertEquals(stopped, scroller.value)
        assertTrue(moves.isEmpty())
    }
}
