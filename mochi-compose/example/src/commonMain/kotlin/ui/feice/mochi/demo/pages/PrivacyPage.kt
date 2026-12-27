// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.DemoCard
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransition
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.effect.privacy.MochiPrivacyScreen
import ui.feice.mochi.effect.privacy.MochiPrivacyStyle
import ui.feice.mochi.effect.privacy.mochiPrivacy
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.icons.rememberMochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

internal val PrivacyCatalogIcon: DemoIcon = DemoIcon("eye-off")

private val PrivacyPhotoIds = listOf(R.drawable.photo_lorikeet)

private val StageStyleBlurTransition = MochiBlurTransition(
    blur = 8.dp,
    scale = 0.97f,
)

/**
 * 隐私保护演示页：
 * - 顶部预览区展示图片与多行备忘，切换预览区样式时使用 [MochiBlurCrossfade] 平滑模糊替换；
 * - 账户列表区将点云、毛玻璃与实色涂抹三种样式独立分项展示，分别呈现触点颗粒散逸、模糊半径收回与单侧擦除过渡；
 * - 页面外层通过 [MochiPrivacyScreen] 演示仅作用于本页的退后台自动整页打码。
 */
@Composable
fun PrivacyPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val photos = rememberPreloadedPhotos(PrivacyPhotoIds)
    val photo = photos[R.drawable.photo_lorikeet]

    var stageStyle by rememberSaveable { mutableStateOf(MochiPrivacyStyle.Particles) }
    var maskOnBackground by rememberSaveable { mutableStateOf(true) }

    var photoHidden by rememberSaveable { mutableStateOf(true) }
    var noteHidden by rememberSaveable { mutableStateOf(true) }
    var codeHidden by rememberSaveable { mutableStateOf(true) }
    var balanceHidden by rememberSaveable { mutableStateOf(true) }
    var contactHidden by rememberSaveable { mutableStateOf(true) }

    val anyHidden = photoHidden || noteHidden || codeHidden || balanceHidden || contactHidden
    val cs = MochiTheme.colorScheme

    MochiPrivacyScreen(
        modifier = modifier.fillMaxSize(),
        enabled = maskOnBackground,
        style = MochiPrivacyStyle.Particles,
    ) {
        DemoPage(
            entry = entry,
            actions = {
                val toggleLabel = if (anyHidden) {
                    tr("全部显示", "Reveal all", "Mostrar todo")
                } else {
                    tr("全部打码", "Mask all", "Ocultar todo")
                }
                val actionVector = rememberMochiLucideIcon(if (anyHidden) "eye" else "eye-off")
                MochiBarIconButton(
                    onClick = {
                        val next = !anyHidden
                        photoHidden = next
                        noteHidden = next
                        codeHidden = next
                        balanceHidden = next
                        contactHidden = next
                    },
                    modifier = Modifier
                        .catalogTarget()
                        .semantics { contentDescription = toggleLabel },
                    navId = "privacy.toggleAll",
                    contentKey = anyHidden,
                ) {
                    if (actionVector != null) {
                        MochiMorphIcon(icon = actionVector, tint = cs.onSurface, size = 22.dp)
                    }
                }
            },
        ) {
            demoItem(key = "privacy-stage") {
                PrivacyMediaAndNoteSection(
                    photo = photo,
                    stageStyle = stageStyle,
                    photoHidden = photoHidden,
                    onTogglePhoto = { photoHidden = !photoHidden },
                    noteHidden = noteHidden,
                    onToggleNote = { noteHidden = !noteHidden },
                )
            }
            demoItem(key = "privacy-independent-styles") {
                PrivacyIndependentStylesSection(
                    codeHidden = codeHidden,
                    onToggleCode = { codeHidden = !codeHidden },
                    balanceHidden = balanceHidden,
                    onToggleBalance = { balanceHidden = !balanceHidden },
                    contactHidden = contactHidden,
                    onToggleContact = { contactHidden = !contactHidden },
                )
            }
            demoItem(key = "privacy-settings") {
                PrivacyControlsSection(
                    stageStyle = stageStyle,
                    onStageStyleChange = { stageStyle = it },
                    maskOnBackground = maskOnBackground,
                    onMaskOnBackgroundChange = { maskOnBackground = it },
                )
            }
        }
    }
}

@Composable
private fun PrivacyMediaAndNoteSection(
    photo: ImageBitmap?,
    stageStyle: MochiPrivacyStyle,
    photoHidden: Boolean,
    onTogglePhoto: () -> Unit,
    noteHidden: Boolean,
    onToggleNote: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val photoShape = MochiTheme.shapes.extraLarge

    DemoSection(
        title = tr("照片和备忘", "Photo and note", "Foto y nota"),
        container = false,
        cards = true,
        footer = tr("点一下显示，再点一下遮住。", "Tap to show, tap again to hide.", "Toca para mostrar y vuelve a tocar para ocultar."),
    ) {
        MochiBlurCrossfade(
            targetState = stageStyle,
            transition = StageStyleBlurTransition,
            modifier = Modifier.fillMaxWidth(),
        ) { activeStyle ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MochiPrivacyBox(
                    hidden = photoHidden,
                    style = activeStyle,
                    shape = photoShape,
                    onClick = onTogglePhoto,
                    hiddenContentDescription = tr(
                        "已打码照片，点按显示",
                        "Masked photo, tap to reveal",
                        "Foto oculta, toca para mostrar",
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .mochiPressDeform()
                        .clip(photoShape)
                        .background(cs.surfaceContainerHigh, photoShape)
                        .catalogTarget(photoShape),
                ) {
                    if (photo != null) {
                        Image(
                            bitmap = photo,
                            contentDescription = tr("彩虹吸蜜鹦鹉", "Rainbow lorikeet", "Lori arcoíris"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(cs.surfaceContainerHighest),
                        )
                    }
                }

                DemoCard {
                    val innerCorner = MochiConcentric.current ?: 12.dp
                    val noteMaskShape = remember(innerCorner) { MochiRoundedRectangle(innerCorner) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr("家里的门禁和 Wi-Fi", "Home access and Wi-Fi", "Acceso y Wi-Fi de casa"),
                            style = remember(ts.subhead) { ts.subhead.emphasized() },
                            color = cs.onSurface,
                        )
                        Text(
                            text = tr("仅自己可见", "Private", "Privado"),
                            style = ts.footnote,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    MochiPrivacyBox(
                        hidden = noteHidden,
                        style = activeStyle,
                        shape = noteMaskShape,
                        onClick = onToggleNote,
                        hiddenContentDescription = tr(
                            "已打码备忘文本，点按显示",
                            "Masked note text, tap to reveal",
                            "Texto de nota oculto, toca para mostrar",
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .catalogTarget(noteMaskShape),
                    ) {
                        Text(
                            text = tr(
                                "门禁 2408#，备用钥匙在玄关第二格抽屉。Wi-Fi 密码 K9m4-Qp72-Vx81。",
                                "Gate code 2408#, spare key in the second hallway drawer. Wi-Fi Mochi-5G passphrase is K9m4-Qp72-Vx81.",
                                "Código de acceso 2408#, llave de repuesto en el segundo cajón de la entrada. La clave de Wi-Fi Mochi-5G es K9m4-Qp72-Vx81.",
                            ),
                            style = ts.body,
                            color = cs.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyIndependentStylesSection(
    codeHidden: Boolean,
    onToggleCode: () -> Unit,
    balanceHidden: Boolean,
    onToggleBalance: () -> Unit,
    contactHidden: Boolean,
    onToggleContact: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tabularBody = remember(ts.body) { ts.body.copy(fontFeatureSettings = "tnum") }
    val tabularCode = remember(ts.body) { ts.body.emphasized().copy(fontFeatureSettings = "tnum") }
    val tabularSubhead = remember(ts.subhead) { ts.subhead.copy(fontFeatureSettings = "tnum") }
    val inlineShape = remember { MochiRoundedRectangle(6.dp) }

    MochiListSection(
        header = tr("钱包", "Wallet", "Cartera"),
    ) {
        MochiListRow(
            title = tr("动态验证码", "Verification Code", "Código de verificación"),
            modifier = Modifier.catalogTarget(onActivate = onToggleCode),
            onClick = onToggleCode,
            leading = { MochiLucideIcon("key-round", tint = cs.onSurfaceVariant) },
            trailing = {
                Text(
                    text = "492 817",
                    style = tabularCode,
                    color = cs.primary,
                    modifier = Modifier
                        .mochiPrivacy(hidden = codeHidden, style = MochiPrivacyStyle.Particles, shape = inlineShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            },
        )
        MochiListRow(
            title = tr("可用余额", "Available Balance", "Saldo disponible"),
            modifier = Modifier.catalogTarget(onActivate = onToggleBalance),
            onClick = onToggleBalance,
            leading = { MochiLucideIcon("wallet", tint = cs.onSurfaceVariant) },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    style = tabularBody,
                    color = cs.onSurface,
                    modifier = Modifier
                        .mochiPrivacy(hidden = balanceHidden, style = MochiPrivacyStyle.Frosted, shape = inlineShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            },
        )
        MochiListRow(
            title = tr("紧急联系人", "Emergency Contact", "Contacto de emergencia"),
            modifier = Modifier.catalogTarget(onActivate = onToggleContact),
            onClick = onToggleContact,
            leading = { MochiLucideIcon("phone", tint = cs.onSurfaceVariant) },
            trailing = {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .mochiPrivacy(hidden = contactHidden, style = MochiPrivacyStyle.Redacted, shape = inlineShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = tr("林知夏", "Lin Zhixia", "Lin Zhixia"),
                        style = ts.subhead,
                        color = cs.onSurface,
                    )
                    Text(
                        text = "138 0013 8420",
                        style = tabularSubhead,
                        color = cs.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun PrivacyControlsSection(
    stageStyle: MochiPrivacyStyle,
    onStageStyleChange: (MochiPrivacyStyle) -> Unit,
    maskOnBackground: Boolean,
    onMaskOnBackgroundChange: (Boolean) -> Unit,
) {
    val styleOptions = listOf(
        tr("点云", "Particles", "Partículas") to MochiPrivacyStyle.Particles,
        tr("模糊", "Blur", "Desenfoque") to MochiPrivacyStyle.Frosted,
        tr("涂抹", "Solid", "Bloque") to MochiPrivacyStyle.Redacted,
    )

    DemoSettingsSection(
        title = tr("设置"),
        footer = tr(
            "切到后台或打开最近任务时，这一页会整页遮住。",
            "This page is covered when you leave the app or open Recents.",
            "Esta página se cubre al salir de la app o abrir Recientes.",
        ),
    ) {
        Toggles(
            label = tr("样式", "Style", "Estilo"),
            options = styleOptions,
            value = stageStyle,
            onChange = onStageStyleChange,
        )
        MochiListRow(
            title = tr("后台自动打码", "Mask in Background", "Ocultar en segundo plano"),
            trailing = {
                MochiSwitch(
                    checked = maskOnBackground,
                    onCheckedChange = onMaskOnBackgroundChange,
                )
            },
        )
    }
}
