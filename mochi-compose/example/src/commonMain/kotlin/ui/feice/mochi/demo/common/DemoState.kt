// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import java.io.Serializable

@Composable
internal fun <T : Serializable> rememberDemoList(initial: () -> List<T>): SnapshotStateList<T> =
    rememberDemoList(save = { it }, restore = { it }, initial = initial)

/** 清空列表也是用户操作，空快照仍要保存，不能在旋转时回到初始数据。 */
@Composable
internal fun <T, S : Serializable> rememberDemoList(save: (T) -> S, restore: (S) -> T, initial: () -> List<T>): SnapshotStateList<T> =
    rememberSaveable(
        saver = Saver<SnapshotStateList<T>, ArrayList<S>>(
            save = { it.mapTo(ArrayList(), save) },
            restore = { it.map(restore).toMutableStateList() },
        ),
    ) { initial().toMutableStateList() }

/** 每组由一条标题和若干网格行组成。换列后让原首行的第一个元素仍在首行。 */
@Composable
internal fun rememberGalleryListState(firstHeader: Int, columns: Int, sizes: List<Int>): LazyListState = rememberSaveable(
    saver = listSaver<LazyListState, Int>(
        save = { listOf(it.firstVisibleItemIndex, it.firstVisibleItemScrollOffset, columns) },
        restore = { (index, offset, oldColumns) ->
            var header = firstHeader
            var newIndex = index
            for (size in sizes) {
                if (index <= header) break
                val oldRows = (size + oldColumns - 1) / oldColumns
                val row = index - header - 1
                if (row < oldRows) {
                    newIndex += row * oldColumns / columns - row
                    break
                }
                newIndex += (size + columns - 1) / columns - oldRows
                header += 1 + oldRows
            }
            LazyListState(newIndex, offset)
        },
    ),
) { LazyListState() }
