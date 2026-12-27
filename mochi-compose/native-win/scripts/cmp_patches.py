# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""
Small source edits applied to the synced Compose Multiplatform files.

Compose only lets touch drag a scrollable. On Windows most people use a mouse, so horizontal rows
and pagers can also be dragged with the left button, and one wheel notch turns one page. Text fields keep using mouse drags to select.
"""

from __future__ import annotations

from pathlib import Path

GESTURES = "compose-foundation/build/upstream/commonMain/kotlin/androidx/compose/foundation/gestures"
TEXT = "compose-foundation/build/upstream/commonMain/kotlin/androidx/compose/foundation/text"

# file -> [(original, replacement)]; every original must occur exactly once.
PATCHES: dict[str, list[tuple[str, str]]] = {
    f"{GESTURES}/AbstractScrollableNode.kt": [
        (
            "    orientation: Orientation?,\n) :\n    DragGestureNode(\n        canDrag = CanDragCalculation,\n",
            "    orientation: Orientation?,\n    canDrag: (PointerType) -> Boolean = CanDragCalculation,\n"
            ") :\n    DragGestureNode(\n        canDrag = canDrag,\n",
        ),
        (
            "internal val CanDragCalculation: (PointerType) -> Boolean = { type -> type != PointerType.Mouse }\n",
            "internal val CanDragCalculation: (PointerType) -> Boolean = { type -> type != PointerType.Mouse }\n\n"
            "/** Marks a scroll state whose container uses mouse drags for something else, such as selecting text. */\n"
            "internal interface NoMouseDragScroll\n\n"
            "internal class NoMouseDragScrollableState(state: ScrollableState) : ScrollableState by state, NoMouseDragScroll {\n"
            "    private val source = state\n"
            "    override fun equals(other: Any?) = other is NoMouseDragScrollableState && other.source == source\n"
            "    override fun hashCode() = source.hashCode()\n"
            "}\n\n"
            "private val AnyPointerCanDrag: (PointerType) -> Boolean = { true }\n\n"
            "internal fun scrollableCanDrag(state: ScrollableState, orientation: Orientation): (PointerType) -> Boolean =\n"
            "    if (orientation == Orientation.Horizontal && state !is NoMouseDragScroll) AnyPointerCanDrag else CanDragCalculation\n",
        ),
    ],
    f"{GESTURES}/Scrollable.kt": [
        (
            "        interactionSource = interactionSource,\n        orientation = orientation,\n    ),\n    KeyInputModifierNode,",
            "        interactionSource = interactionSource,\n        orientation = orientation,\n"
            "        canDrag = scrollableCanDrag(state, orientation),\n    ),\n    KeyInputModifierNode,",
        ),
        ("            canDrag = CanDragCalculation,\n", "            canDrag = scrollableCanDrag(state, orientation),\n"),
        (
            # One wheel notch moves a pager by a fraction of a page, which would then spring back.
            "    private fun onMouseWheelScrollStopped(velocity: Velocity) {\n        nestedScrollDispatcher.coroutineScope.launch {\n",
            "    private fun onMouseWheelScrollStopped(velocity: Velocity) {\n        nestedScrollDispatcher.coroutineScope.launch {\n"
            "            val pager = scrollLogic.scrollableState as? androidx.compose.foundation.pager.PagerState\n"
            "            val offset = pager?.currentPageOffsetFraction ?: 0f\n"
            "            if (pager != null && kotlin.math.abs(offset) > 0.04f) {\n"
            "                val direction = if (pager.lastScrolledForward) 1 else -1\n"
            "                val target = pager.currentPage + if (offset * direction > 0f) direction else 0\n"
            "                pager.animateScrollToPage(target.coerceIn(0, pager.pageCount - 1))\n"
            "                return@launch\n"
            "            }\n",
        ),
    ],
    f"{GESTURES}/Draggable.kt": [
        (
            # The default mouse slop is a fraction of a pixel, so a click with a slight movement would become a drag.
            "                        currentValueOf(LocalViewConfiguration).pointerSlop(dragEvent.type)\n",
            "                        currentValueOf(LocalViewConfiguration).run {\n"
            "                            if (this@DragGestureNode is ScrollableNode) touchSlop / 3f else pointerSlop(dragEvent.type)\n"
            "                        }\n",
        ),
    ],
    f"{TEXT}/BasicTextField.kt": [
        (
            "            .scrollable(\n                state = scrollState,\n",
            "            .scrollable(\n                state = androidx.compose.foundation.gestures.NoMouseDragScrollableState(scrollState),\n",
        ),
    ],
    f"{TEXT}/TextFieldScroll.kt": [
        (
            "                object : ScrollableState by scrollableState {\n",
            "                object :\n                    ScrollableState by scrollableState,\n"
            "                    androidx.compose.foundation.gestures.NoMouseDragScroll {\n",
        ),
    ],
}


def apply_patches(root: Path) -> None:
    for name, edits in PATCHES.items():
        path = root / name
        text = path.read_text(encoding="utf-8")
        for original, replacement in edits:
            if replacement in text:
                continue
            if text.count(original) != 1:
                raise RuntimeError(f"Patch no longer matches {name}: {original[:80]!r}")
            text = text.replace(original, replacement)
        path.write_text(text, encoding="utf-8", newline="\n")
