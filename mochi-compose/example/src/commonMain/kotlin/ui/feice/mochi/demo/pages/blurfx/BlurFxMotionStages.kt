// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.blurfx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun VelocityBlurSection() {
    var enabled by rememberSaveable { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val fling = MochiScrollDefaults.flingBehavior()
    val scope = rememberCoroutineScope()
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles

    DemoSettingsSection(title = tr("运动模糊")) {
        Toggles(
            label = tr("效果"),
            options = listOf(tr("开启") to true, tr("关闭") to false),
            value = enabled,
            onChange = { enabled = it },
        )
    }
    DemoSection(
        title = null,
        footer = tr("快速甩动列表时产生纵向模糊，停下即清晰。"),
        padding = 0.dp,
    ) {
        Column {
            LazyColumn(
                state = listState,
                flingBehavior = fling,
                overscrollEffect = overscroll,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
                    .mochiScrollFadeMask(listState, extent = 16.dp)
                    .mochiVelocityBlur(state = listState, enabled = enabled, maxBlur = 6.dp)
                    .mochiContainedScroll(overscroll),
            ) {
                items(60, key = { it }) { idx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MochiRoundedRectangle(14.dp))
                            .background(cs.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (idx % 2 == 0) cs.primary else cs.tertiary),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = VelocityRows[idx % VelocityRows.size],
                            style = ts.subhead.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "09:${(10 + idx % 50).toString().padStart(2, '0')}",
                            style = ts.footnote,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
            MochiButton(
                onClick = {
                    scope.launch {
                        val target = if (listState.firstVisibleItemIndex < 25) 48 else 0
                        listState.animateScrollToItem(target)
                    }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 10.dp),
                style = MochiButtonStyle.Tonal,
            ) {
                Text(tr("快速滚动"))
            }
        }
    }
}

@Composable
internal fun BlurPortalSection(photos: Map<Int, ImageBitmap>) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var forward by rememberSaveable { mutableStateOf(true) }
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val titles = remember { listOf(tr("相册"), tr("拍摄信息"), tr("位置")) }
    val descs = remember {
        listOf(
            tr("共 18 张照片"),
            "35mm F1.8，1/250s",
            tr("捷克 布拉格动物园"),
        )
    }

    DemoSection(
        title = tr("模糊转场"),
        footer = tr("右滑返回上一步。"),
    ) {
        MochiBlurPortal(
            targetState = step,
            forward = forward,
            containerColor = MochiTheme.colorScheme.surfaceContainerLow,
            swipeBackEnabled = step > 0,
            previousState = (step - 1).takeIf { it >= 0 },
            onSwipeBack = {
                if (step > 0) {
                    forward = false
                    step -= 1
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(MochiRoundedRectangle(20.dp))
                .background(cs.surfaceContainerLow),
        ) { s ->
            val resId = BlurPhotoIds[s % BlurPhotoIds.size]
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(118.dp)) {
                    photos[resId]?.let { bmp ->
                        Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = titles[s],
                        style = ts.body.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                    )
                    Text(descs[s], style = ts.footnote, color = cs.onSurfaceVariant)
                }
            }
        }

        MochiButtonGroup(Modifier.fillMaxWidth()) {
            MochiButton(
                onClick = {
                    forward = false
                    step = (step - 1 + titles.size) % titles.size
                },
                modifier = Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) {
                Text(tr("上一步"))
            }
            MochiButton(
                onClick = {
                    forward = true
                    step = (step + 1) % titles.size
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(tr("下一步"))
            }
        }
    }
}

private val VelocityRows get() = listOf(
    tr("评审改到明天下午 3 点"),
    tr("周末去爬山吗？天气不错"),
    tr("你的订单已发货"),
    tr("到家了吗"),
    tr("牙医预约，周三 10:00"),
    tr("10 月账单已出"),
    tr("照片发你了"),
    tr("停水通知"),
    tr("下周课表更新"),
)
