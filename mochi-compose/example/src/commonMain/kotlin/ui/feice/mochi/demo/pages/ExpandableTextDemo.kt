// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiExpandableText
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 长文字：一段纪录片简介和一段分行的更新说明 */
@Composable
internal fun ExpandableTextDemo(modifier: Modifier = Modifier) {
    val expand = tr("展开", "More", "Más")
    val collapse = tr("收起", "Less", "Menos")
    val secondary = MochiTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MochiDefaults.SectionSpacing)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("海岸线", "Coastline", "Litoral"), style = MochiTheme.textStyles.titleMedium)
            MochiExpandableText(
                text = tr(
                    "摄制组用两年时间走完一万八千公里海岸线，记录了渔港、盐场和灯塔里的日常。第一集从丹东的鸭绿江口出发，" +
                        "跟随一位养蛤人度过退潮后的四个小时。第二集来到舟山，凌晨三点的鱼市已经亮灯。" +
                        "第三集在湛江的红树林里等待候鸟，片尾采访了 Naozhou Lighthouse 的最后一位守塔人。",
                    "Over two years the crew followed 18,000 kilometres of coast, filming daily life in fishing ports, salt fields " +
                        "and lighthouses. The first episode starts at the mouth of the Yalu River with four hours at low tide beside " +
                        "a clam farmer. The second reaches Zhoushan, where the fish market is lit by three in the morning. The third " +
                        "waits for migrating birds in the mangroves of Zhanjiang.",
                    "Durante dos años el equipo recorrió 18.000 kilómetros de costa y filmó la vida diaria en puertos, salinas y " +
                        "faros. El primer episodio empieza en la desembocadura del río Yalu, con cuatro horas de marea baja junto a " +
                        "un criador de almejas. El segundo llega a Zhoushan, donde la lonja ya tiene luz a las tres de la mañana. " +
                        "El tercero espera a las aves migratorias en los manglares de Zhanjiang.",
                ),
                expandLabel = expand,
                collapseLabel = collapse,
                color = secondary,
                style = MochiTheme.textStyles.bodyMedium,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("版本 2.4", "Version 2.4", "Versión 2.4"), style = MochiTheme.textStyles.titleMedium)
            MochiExpandableText(
                text = tr(
                    "下载可以在后台继续\n字幕支持调整字号\n修复横屏时进度条错位\n修复切换音轨后没有声音\n缓存目录可以移到存储卡",
                    "Downloads continue in the background\nSubtitle size can be changed\nFixed the seek bar position in landscape\n" +
                        "Fixed missing sound after switching audio tracks\nThe cache can be moved to an SD card",
                    "Las descargas continúan en segundo plano\nSe puede cambiar el tamaño de los subtítulos\n" +
                        "Corregida la barra de progreso en horizontal\nCorregida la falta de sonido al cambiar de pista\n" +
                        "La caché se puede mover a la tarjeta SD",
                ),
                expandLabel = expand,
                collapseLabel = collapse,
                collapsedLines = 2,
                color = secondary,
                style = MochiTheme.textStyles.bodyMedium,
            )
        }
    }
}
