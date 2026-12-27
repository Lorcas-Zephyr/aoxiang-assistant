// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiSpring
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoPhoto
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/** 融球连接：把照片拖进相簿。标签栏选中块、从按钮长出的菜单用的是同一套。 */
@Composable
fun MetaballPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(
                tr("把照片拖进相簿"),
            ) {
                AlbumStage()
            }
        }
        panel {
            DemoSection(tr("用法")) {
                Code(
                    "val renderer = rememberMochiMetaballRenderer()\ndrawMochiMetaball(\n    renderer,\n    MochiMetaballFrame(a, b, fuse),\n    colors, shadow, glow = glow,\n)",
                )
            }
        }
    }
}

private val Shots = listOf("jellyfish", "lorikeet", "blood_oranges", "ladybug").map(::demoPhoto)
private val ShotShape = MochiRoundedRectangle(20.dp)

private val AlbumWidth = 200.dp
private val AlbumHeight = 56.dp
private val AlbumBottomPadding = 24.dp
private val AbsorbSpring = MochiMotions.responseSpring(0.32f, 1f)
private val AppearSpring = MochiMotions.responseSpring(0.4f, 0.62f)
private val ReturnSpring = mochiSpring<Offset>(400, bounce = 0.25)

@Composable
private fun AlbumStage() {
    // 颈部最粗能到多少
    val fuse = 32.dp
    val short = MochiDefaults.isCompactHeight()
    val photoSize = if (short) 104.dp else 150.dp
    val photoTopPadding = if (short) MochiDefaults.PageHorizontalPadding else MochiDefaults.StageSpacing
    val fuseRange = 54.dp
    val minHeight = photoTopPadding + photoSize + fuseRange + AlbumHeight + AlbumBottomPadding
    val stageHeight = if (short) (demoPreviewHeight(400.dp) - MochiDefaults.PageHorizontalPadding * 2).coerceAtLeast(minHeight) else 400.dp
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val shadows = MochiTheme.shadows
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics()
    val renderer = rememberMochiMetaballRenderer()
    val pointerState = remember { mutableStateOf(Offset.Zero) }
    val glow = rememberMochiGlowState(pointer = { pointerState.value })
    val dragging = remember { mutableStateOf(false) }
    val dragTarget = remember { mutableStateOf(Offset.Zero) }
    val dragAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    // 吸入相簿与弹出新图的进度（0..1），只在绘制阶段读取
    val absorb = remember { Animatable(0f) }
    val appear = remember { Animatable(1f) }
    var count by rememberSaveable { mutableIntStateOf(12) }
    var shot by rememberSaveable { mutableIntStateOf(0) }
    val colors = remember(cs.secondaryContainer, cs.surfaceContainerHighest, cs.shadow) {
        MochiMetaballColors(a = cs.secondaryContainer, b = cs.surfaceContainerHighest, shadow = cs.shadow)
    }
    val shadow = remember(shadows, density, cs.isDark) { shadows.floating.resolve(density, cs.isDark) }
    val albumWPx = with(density) { AlbumWidth.toPx() }
    val albumHPx = with(density) { AlbumHeight.toPx() }
    val albumBottomOffsetPx = with(density) { (AlbumBottomPadding + AlbumHeight).toPx() }
    val photoSizePx = with(density) { photoSize.toPx() }
    val photoTopPx = with(density) { photoTopPadding.toPx() }
    val photoCornerPx = with(density) { 28.dp.toPx() }
    val fuseRangePx = with(density) { fuseRange.toPx() }
    val fuseMaxPx = with(density) { fuse.toPx() }
    val centerDeltaY = with(density) {
        (stageHeight - AlbumBottomPadding - AlbumHeight / 2 - (photoTopPadding + photoSize / 2)).toPx()
    }
    val photos = rememberDemoPhotos(Shots)
    val countFormat = remember { { v: Long -> tr("$v 张照片", "Photos: $v", "Fotos: $v") } }

    fun currentDrag(): Offset = if (dragging.value) dragTarget.value else dragAnim.value

    Box(
        Modifier
            .fillMaxWidth()
            .height(stageHeight),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(albumWPx, albumHPx, albumBottomOffsetPx, photoSizePx, photoTopPx, fuseRangePx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val a = Rect(Offset((w - albumWPx) / 2f, h - albumBottomOffsetPx), Size(albumWPx, albumHPx))
                        val b0 = Rect(Offset((w - photoSizePx) / 2f, photoTopPx), Size(photoSizePx, photoSizePx))
                        val startDrag = currentDrag()
                        if (absorb.isRunning || appear.isRunning || !b0.translate(startDrag).contains(down.position)) {
                            return@awaitEachGesture
                        }
                        dragTarget.value = startDrag
                        dragging.value = true
                        pointerState.value = down.position
                        haptics.longPress()
                        scope.launch {
                            dragAnim.stop()
                            glow.press(
                                radius = MochiGlowDefaults.radius(b0.size, this@pointerInput),
                                intensity = MochiGlowDefaults.SurfaceIntensity,
                            )
                        }
                        var last = down.position
                        var linked = proximityFuse(a, b0.translate(startDrag), fuseRangePx) > 0.35f
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            val d = c.position - last
                            dragTarget.value += d
                            last = c.position
                            pointerState.value = c.position
                            val near = proximityFuse(a, b0.translate(dragTarget.value), fuseRangePx) > 0.35f
                            if (near != linked) {
                                linked = near
                                haptics.threshold()
                            }
                            c.consume()
                        }
                        val finalDrag = dragTarget.value
                        val shouldAbsorb = linked
                        scope.launch {
                            glow.release()
                            dragAnim.snapTo(finalDrag)
                            dragging.value = false
                            if (shouldAbsorb) {
                                absorb.animateTo(1f, AbsorbSpring)
                                haptics.confirm()
                                count++
                                shot = (shot + 1) % Shots.size
                                dragAnim.snapTo(Offset.Zero)
                                dragTarget.value = Offset.Zero
                                appear.snapTo(0f)
                                absorb.snapTo(0f)
                                appear.animateTo(1f, AppearSpring)
                            } else {
                                dragAnim.animateTo(Offset.Zero, ReturnSpring)
                            }
                        }
                    }
                }
                .drawBehind {
                    val a = Rect(Offset((size.width - albumWPx) / 2f, size.height - albumBottomOffsetPx), Size(albumWPx, albumHPx))
                    val b0 = Rect(Offset((size.width - photoSizePx) / 2f, photoTopPx), Size(photoSizePx, photoSizePx))
                    // 照片当前矩形：拖动位移，吸入时收向胶囊中心成圆，新照片按比例弹出
                    val k = absorb.value
                    val dragged = b0.translate(currentDrag())
                    val center = dragged.center + (a.center - dragged.center) * k
                    val side = (dragged.width + (albumHPx - dragged.width) * k) * appear.value.coerceAtLeast(0.01f)
                    val b = Rect(center.x - side / 2f, center.y - side / 2f, center.x + side / 2f, center.y + side / 2f)
                    val corner = photoCornerPx + (side / 2f - photoCornerPx) * k
                    val near = proximityFuse(a, b, fuseRangePx)
                    val frame = MochiMetaballFrame(
                        a = MochiBlob(a, albumHPx / 2f),
                        b = MochiBlob(b, corner.coerceAtMost(side / 2f)),
                        fuse = fuseMaxPx * maxOf(near, k),
                    )
                    drawMochiMetaball(renderer, frame, colors, shadow, smoothing = 1f, glow = glow)
                },
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = AlbumBottomPadding)
                .size(AlbumWidth, AlbumHeight),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Glyph(DemoIcons.GRID, cs.onSecondaryContainer, size = 20, filled = true)
                MochiCounterText(
                    count.toLong(),
                    style = ts.labelLarge,
                    color = cs.onSecondaryContainer,
                    format = countFormat,
                )
            }
        }
        // 照片四周留 8dp，露出融球本身的边，内外圆角同心
        DemoPhotoImage(
            Shots[shot],
            photos,
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = photoTopPadding)
                .size(photoSize)
                .graphicsLayer {
                    val k = absorb.value
                    val d = currentDrag()
                    val side = (photoSizePx + (albumHPx - photoSizePx) * k) * appear.value.coerceAtLeast(0.01f)
                    val s = side / photoSizePx
                    translationX = d.x * (1f - k)
                    translationY = d.y * (1f - k) + centerDeltaY * k
                    scaleX = s
                    scaleY = s
                    alpha = (1f - k * 2.5f).coerceIn(0f, 1f)
                }
                .padding(8.dp)
                .clip(ShotShape),
        )
    }
}
