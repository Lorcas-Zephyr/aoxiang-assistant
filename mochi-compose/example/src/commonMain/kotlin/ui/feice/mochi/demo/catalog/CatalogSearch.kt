// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.DemoStyle
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.catalogIconColors
import ui.feice.mochi.demo.rememberDemoNavigation
import ui.feice.mochi.demo.searchAliases
import ui.feice.mochi.demo.supportsWallpaperColors
import ui.feice.mochi.demo.theme.GlassPresetRoute
import ui.feice.mochi.demo.theme.ThemeSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme

internal const val CatalogSearchRoute = "catalog-search"
internal fun catalogSearchTitle(): String = tr("搜索演示应用", "Search the demo", "Buscar en la app")

@Composable
internal fun CatalogSearchButton() {
    val nav = rememberDemoNavigation()
    MochiBarIconButton(
        onClick = { nav.open(CatalogSearchRoute) },
        modifier = Modifier.catalogTarget().semantics { contentDescription = catalogSearchTitle() },
        navId = CatalogSearchRoute,
        contentKey = DemoIcons.SEARCH,
    ) { Glyph(DemoIcons.SEARCH, MochiTheme.colorScheme.onSurface) }
}

private val marks = Regex("\\p{M}+")
private val separators = Regex("[^\\p{L}\\p{N}]+")
private fun normalize(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
    .replace(marks, "").replace(separators, " ").trim()

private class SearchHit(val item: SearchDestination, val rank: Int = 0, val section: String? = null)

private fun nearWord(query: String, word: String): Boolean {
    if (query.length < 4 || query.any { it !in 'a'..'z' } || word.any { it !in 'a'..'z' }) return false
    val limit = if (query.length >= 9) 2 else 1
    val width = if (query.length >= 5 && word.length > query.length + limit) query.length else word.length
    if (kotlin.math.abs(query.length - width) > limit) return false
    var older = IntArray(width + 1)
    var previous = IntArray(width + 1) { it }
    var current = IntArray(width + 1)
    for (i in 1..query.length) {
        current[0] = i
        var best = i
        for (j in 1..width) {
            val replace = previous[j - 1] + if (query[i - 1] == word[j - 1]) 0 else 1
            var edits = minOf(replace, previous[j] + 1, current[j - 1] + 1)
            if (i > 1 && j > 1 && query[i - 1] == word[j - 2] && query[i - 2] == word[j - 1]) {
                edits = minOf(edits, older[j - 2] + 1)
            }
            current[j] = edits
            best = minOf(best, edits)
        }
        if (best > limit) return false
        val reusable = older
        older = previous
        previous = current
        current = reusable
    }
    return previous[width] <= limit
}

private class SearchDestination(
    val route: String,
    val title: String,
    groupKey: String,
    val icon: DemoIcon,
    titleAliases: List<String>,
    sectionKeys: List<String>,
    aliases: String,
) {
    val group = tr(groupKey)
    private val names = (titleAliases + title + route).map(::normalize)
    private val sections = sectionKeys.associateWith { key ->
        val extra = if (key == "智能") listOf("Apple Intelligence", "Inteligencia de Apple", "Apple 智能") else emptyList()
        (searchAliases(key) + extra).map(::normalize)
    }
    private val sectionWords = sections.mapValues { (_, labels) -> labels.flatMap { it.split(' ') }.distinct() }
    private val titleWords = names.flatMap { it.split(' ') }.distinct()
    private val searchable = normalize((names + sections.values.flatten() + aliases + searchAliases(groupKey)).joinToString(" "))

    fun find(query: String, words: List<String>): SearchHit? {
        if (names.any { it == query }) return SearchHit(this)
        if (names.any { it.startsWith(query) }) return SearchHit(this, 1)
        if (names.any { it.contains(query) }) return SearchHit(this, 2)
        sections.entries.firstOrNull { query in it.value }?.let { return SearchHit(this, 3, it.key) }
        sections.entries.firstOrNull { (_, names) -> names.any { query in it } }?.let { return SearchHit(this, 4, it.key) }
        if (words.all(searchable::contains)) {
            val section = sectionWords.entries.firstOrNull { (_, terms) -> words.any { it in terms } }?.key
            return SearchHit(this, 5, section)
        }
        val unmatched = words.filterNot(searchable::contains)
        if (unmatched.all { q -> titleWords.any { nearWord(q, it) } }) return SearchHit(this, 6)
        val section = sectionWords.entries.firstOrNull { (_, terms) -> unmatched.all { q -> terms.any { nearWord(q, it) } } }
        return section?.let { SearchHit(this, 7, it.key) }
    }

    fun routeFor(section: String?): String = route
}

private fun buildDestinations(visibleThemeSections: List<ThemeSection>, style: DemoStyle?): List<SearchDestination> = buildList {
    for (entry in catalog) {
        add(
            SearchDestination(
                entry.id,
                entry.title,
                entry.group.originalTitle,
                entry.glyph,
                searchAliases(entry.originalTitle),
                sectionKeys[entry.id].orEmpty(),
                synonyms[entry.id].orEmpty(),
            ),
        )
    }
    for (section in visibleThemeSections) {
        add(
            SearchDestination(
                "theme/${section.name}",
                section.title,
                "主题",
                DemoIcons.PALETTE,
                searchAliases(section.originalTitle),
                sectionKeys[section.name].orEmpty() + if (section == ThemeSection.Colors && (style == null || style == DemoStyle.Mochi)) {
                    listOf("Tonal", "Expressive", "Vibrant", "Neutral")
                } else {
                    emptyList()
                },
                synonyms[section.name].orEmpty(),
            ),
        )
    }
    add(
        SearchDestination(
            GlassPresetRoute,
            tr("玻璃样式"),
            "主题",
            DemoIcons.PALETTE,
            searchAliases("玻璃样式"),
            listOf("液态玻璃", "标准", "毛玻璃", "厚实"),
            "glass optics liquid glass tint frosted vidrio cristal tinte 玻璃 染色",
        ),
    )
    for ((route, label, icon) in listOf(
        Triple("catalog-list", "目录列表视图", DemoIcons.LIST),
        Triple("catalog-grid", "目录网格视图", DemoIcons.GRID),
    )) {
        val keyword = if (route == "catalog-list") "列表" else "网格"
        add(
            SearchDestination(
                route,
                tr(label),
                "首页",
                icon,
                searchAliases(label) + searchAliases(keyword),
                listOf("布局"),
                "catalog layout view mode diseño vista disposición mostrar cambiar 布局 视图 切换",
            ),
        )
    }
    add(
        SearchDestination(
            "about",
            tr("关于"),
            "关于",
            DemoIcons.GROUP,
            searchAliases("关于"),
            listOf("开发者", "文档与社区", "鸣谢", "其他开源项目", "加入交流群"),
            "feice11 telegram docs documentation website community credits license contributors créditos licencia 社区 许可 贡献者",
        ),
    )
}

@Composable
internal fun CatalogSearchPage(onCatalogView: (Boolean) -> Unit) {
    val nav = rememberDemoNavigation()
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val appearance = LocalDemoAppearance.current
    val style = appearance?.style
    val nothingPalette = appearance?.nothingPalette == true
    val sections = remember(appearance, style, nothingPalette) { ThemeSection.visible(appearance != null, style, nothingPalette) }
    val destinations = remember(DemoLanguage.locale, sections, style) { buildDestinations(sections, style) }
    var query by rememberSaveable { mutableStateOf("") }
    val normalized = remember(query) { normalize(query) }
    val results = remember(destinations, normalized) {
        if (normalized.isEmpty()) {
            destinations.map { SearchHit(it) }
        } else {
            val words = normalized.split(' ')
            destinations.mapNotNull { it.find(normalized, words) }.sortedBy { it.rank }
        }
    }
    fun changeQuery(value: String) {
        query = value
        if (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0) scope.launch { list.scrollToItem(0) }
    }
    MochiLazyCompactTitleScaffold(
        title = catalogSearchTitle(),
        listState = list,
        navigationIcon = { DemoNavigationButtons() },
        searchBar = {
            // 输入框位于面板正文，使用主题胶囊底色，避免采样嵌套的面板和顶栏。
            MochiMaterialsScope(MochiMaterials()) {
                MochiSearchBar(
                    query,
                    ::changeQuery,
                    modifier = Modifier.catalogSearchFocus(),
                    placeholder = tr("搜索组件、效果、导航和设置", "Search demos and settings", "Buscar demos y ajustes"),
                )
            }
        },
    ) {
        if (query.isBlank()) {
            item(key = "examples") {
                // 和芯片演示页同一种分组：小标题、芯片和卡片外边对齐、说明放在下面
                DemoSection(
                    tr("试试搜索", "Try searching for", "Prueba a buscar"),
                    footer = tr("使用目录顶部的视图按钮切换列表与网格，也可以在此搜索。"),
                    container = false,
                ) {
                    MochiChipGroup(contentPadding = PaddingValues(0.dp), wrap = true) {
                        listOf(tr("键盘工具栏"), tr("颜色选择"), tr("液态玻璃"), "Siri", tr("语言"), tr("目录列表视图"), tr("目录网格视图")).forEach { example ->
                            MochiChip(example, selected = false, onClick = { changeQuery(example) })
                        }
                    }
                }
            }
        }
        if (results.isEmpty()) {
            item(key = "empty") {
                MochiEmptyState(
                    tr("没有找到「$query」", "No results for “$query”", "Sin resultados para «$query»"),
                    modifier = Modifier.fillMaxWidth(),
                    message = tr(
                        "试试组件名称或其他关键词。",
                        "Try a component name or another keyword.",
                        "Prueba con otro término o el nombre de un componente.",
                    ),
                )
            }
        } else {
            val grouped = if (normalized.isEmpty()) results.groupBy { it.item.group } else mapOf(tr("结果") to results)
            grouped.forEach { (heading, entries) ->
                mochiListSection(key = heading, header = heading) {
                    rows(entries, key = { it.item.route }) { result ->
                        val item = result.item
                        val match = result.section?.let(::tr)
                        val open: () -> Unit = {
                            focus.clearFocus()
                            when (item.route) {
                                "catalog-list" -> onCatalogView(true)
                                "catalog-grid" -> onCatalogView(false)
                                else -> nav.open(item.routeFor(result.section))
                            }
                        }
                        MochiListRow(
                            item.title,
                            modifier = Modifier.catalogTarget(onActivate = open),
                            subtitle = if (normalized.isEmpty()) {
                                null
                            } else {
                                listOfNotNull(
                                    item.group.takeUnless {
                                        it == item.title
                                    },
                                    match,
                                ).joinToString(", ").ifEmpty { null }
                            },
                            onClick = open,
                            leading = {
                                AppIcon(
                                    item.icon,
                                    catalogIconColors(),
                                    MochiListDefaults.LeadingSize,
                                    corner = MochiListDefaults.LeadingCorner,
                                )
                            },
                            chevron = true,
                        )
                    }
                }
            }
        }
    }
}

private val sectionKeys = mapOf(
    "button" to listOf("样式", "按钮组", "按钮组调节", "玻璃填充", "玻璃", "描边", "粗体", "斜体", "下划线", "新建备忘录", "按住关闭"),
    "chip" to listOf("单选", "多选", "可移除", "有附件", "恢复全部条件"),
    "segmented" to listOf("分段选择器", "页内标签", "跟着文字宽", "列表", "网格", "画廊"),
    "switch" to listOf("开关", "单选按钮", "音频码率"),
    "slider" to listOf("带标题的滑块", "调整条"),
    "stepper" to listOf("步进器", "打印份数", "同行人数", "专注时长"),
    "textinput" to listOf("多行与字数", "对话框里的输入框", "搜索栏", "原地更改", "输入框", "表单", "备注", "验证码", "消息输入栏", "密码", "邮箱", "昵称", "新建文件夹", "加入 Wi-Fi（密码）"),
    "dropdown" to listOf("长列表", "交互", "选择列表", "打开方式", "按压反馈", "拷贝链接", "新建笔记"),
    "contextmenu" to listOf("分享", "拷贝链接", "置顶", "删除照片"),
    "popover" to listOf("弹出层", "提示", "工具提示"),
    "dialog" to listOf("警告框", "操作确认", "长按确认", "请求照片权限", "加入网络", "按住删除", "存储到文件"),
    "toast" to listOf("拷贝链接", "连接耳机", "静音模式", "下载完成"),
    "list" to listOf(
        "查看大文件",
        "无线局域网",
        "蓝牙",
        "勿扰模式",
        "可展开",
        "浅色",
        "深色",
        "自动",
        "锁定屏幕",
        "横幅风格",
        "我的设备",
        "通知方式",
        "左滑操作",
        "全部删完了",
        "拖动排序",
        "触感",
        "滑过选项或刻度",
        "长按呼出",
        "越过阈值",
        "确认",
        "符号图标",
        "粗体文字",
    ),
    "list-edit" to listOf("笔记", "全选", "删除", "取消", "完成"),
    "index-bar" to listOf("通讯录", "字母索引"),
    "refresh" to listOf("下拉刷新", "清空列表"),
    "toolbar" to listOf("底部工具栏", "浮动工具栏", "编辑工具栏", "底部搜索工具栏", "键盘工具栏"),
    "loading" to listOf("文件传输", "转圈", "按钮里的加载", "进度", "骨架占位"),
    "picker" to listOf("滚筒", "日期和时间", "表单里", "日期", "时间", "水果滚筒", "日期滚筒", "时间滚筒", "每周"),
    "calendar" to listOf("选一天", "选一段"),
    "color" to listOf("颜色", "强调色", "纸张", "预览", "颜色选择", "主题色"),
    "carousel" to listOf("轮播", "页面指示器"),
    "avatar" to listOf("头像", "徽标", "红点"),
    "icons" to listOf("图标", "动态图标", "箭头", "中文关键词：", "西班牙语关键词：", "复制代码", "粗细", "描绘"),
    "shapes" to listOf("形状与变形", "连续圆角"),
    "navbar" to listOf("搜索栏", "无线局域网", "通知"),
    "sharedbar" to listOf("推进去看", "顶栏"),
    "push" to listOf("推入", "侧推", "占位内容"),
    "tabbar" to listOf("布局", "仅选中显示标签", "收起标签栏", "搜索歌曲、专辑"),
    "sheet" to listOf("名称", "安全性", "自动加入", "高级设置", "IP 设置", "半屏 / 全屏", "只有全屏"),
    "chart" to listOf("仪表", "仪表数值", "电量 %", "存储空间"),
    "sidebar" to listOf("侧边栏样式", "推开", "浮动面板"),
    "glow" to listOf("控制中心", "极光", "相机"),
    "elastic" to listOf("橡皮筋", "果冻"),
    "metaball" to listOf("把照片拖进相簿"),
    "content" to listOf("图标", "文字模糊替换", "出现与消失", "数字计数器", "流式文字", "景深切换"),
    "overscroll" to listOf("收件箱", "相簿"),
    "mask" to listOf("滚动区域", "横向滚动", "任意容器", "渐进模糊"),
    "corners" to listOf("曲率梳", "并排看", "超椭圆图标", "同心", "三层嵌套"),
    "blur-fx" to listOf("运动模糊", "模糊转场", "看图", "文字渐显", "图片渐显", "放大镜"),
    "privacy" to listOf("隐私保护", "后台自动打码"),
    "vibrancy" to listOf("对照"),
    "Display" to listOf("自动识别", "手机", "平板", "全屏", "最小宽度", "iPad mini"),
    "Language" to listOf("选择界面语言", "English", "Español", "简体中文"),
    "Appearance" to listOf("Mochi", "Nothing", "iOS", "衬线体标题", "预测性返回"),
    "Materials" to listOf("液态玻璃", "玻璃样式", "玻璃光学", "折射", "毛玻璃", "顶栏样式", "渐变模糊", "实色渐隐", "半透明渐隐"),
    "Colors" to listOfNotNull("模式", "取色算法", "跟随系统", if (supportsWallpaperColors) "系统取色" else null, "浅", "深"),
    "Seed" to listOf("主题色", "颜色选择"),
    "Palette" to listOf("主色", "辅助色", "第三色"),
    "Surfaces" to listOf("表面层级"),
    "Onboarding" to listOf("重新打开引导", "下次启动演示软件后重新播放引导"),
)

private val synonyms = mapOf(
    "button" to "pill capsule filled tint tinted prominent glass vidrio tintado botón 胶囊 按钮 玻璃 染色 " +
        "playground neck thickness spacing roundness length fusion distancia grosor unión redondez longitud 间距 粗细 圆角",
    "chip" to "chips tags filter etiqueta filtros selección 筛选 标签",
    "segmented" to "segments tabs selector rango control segmentos 时间范围 分段",
    "switch" to "radio checkbox casilla toggle on off interruptor activar desactivar 开启 关闭",
    "slider" to "range adjustment intensity brightness deslizador intensidad brillo 范围 调整 亮度",
    "stepper" to "counter increase decrease contador incremento copias 加减 数量",
    "textinput" to
        "keyboard text field search bar placeholder password validation email message composer teclado campo entrada buscar correo contraseña 键盘 输入 密码 搜索",
    "keyboard" to "typing input teclado escritura 输入法",
    "dropdown" to "menu submenu nested dropdown pop-up menú submenú desplegable opciones 二级菜单 子菜单 下拉菜单",
    "contextmenu" to "context menu preview long press menú contextual vista previa pulsación larga 长按 预览 菜单",
    "popover" to "popup pop-up bubble tip tooltip globo panel emergente ayuda 弹出 气泡",
    "dialog" to "alert confirmation warning permission alerta confirmar aviso permiso 警告 确认 权限",
    "toast" to "notification snackbar avisos mensaje notificación 通知 消息",
    "list" to "rows swipe grouped settings disclosure expandable haptic filas agrupadas deslizar háptico 列表行 触觉 展开",
    "list-edit" to "reorder delete checklist select editar ordenar borrar seleccionar 重排 删除 多选",
    "index-bar" to "alphabet contacts alphabetical index alfabeto contactos índice 字母 通讯录",
    "refresh" to "pull down swipe refresh empty state actualizar lista vacía 下拉 刷新 空状态",
    "toolbar" to "keyboard toolbar accessory search bottom floating editing done teclado barra de herramientas listo buscar 键盘 工具栏 搜索 完成",
    "loading" to "spinner skeleton progress download loader progreso indicador carga descarga 骨架 进度 下载",
    "picker" to "wheel dial duration time date picker selector rueda hora fecha duración 日期 时间 时长",
    "calendar" to "calendar month weekday date range calendario mes semana intervalo 日期 月份 星期",
    "color" to
        "color picker colour tint alpha opacity eyedropper palette selector de colores tinte matiz transparencia cuentagotas 调色 拾色 染色 透明度",
    "carousel" to "pager slides photos carrusel páginas fotos 幻灯片 图片",
    "avatar" to "badge notification dot insignia punto 通知 红点 profile initials group foto perfil iniciales grupo 头像 首字母",
    "chart" to "graph bar line pie gauge meter dial battery gráfico medidor dial batería 柱状图 折线图 表盘 电量",
    "icons" to "icon ionicons symbols glyph search draw pictogram iconos símbolos glifos buscar 图标 符号",
    "shapes" to
        "shapes morphing polygons corner geometry capsule circle cookie ghost formas transformaciones polígonos esquinas círculo galleta 形状 变形 多边形 曲奇",
    "navbar" to "navbar top navigation search header title back barra superior navegación título atrás 顶栏 搜索 返回",
    "sharedbar" to "shared top navigation buttons toolbar morph botones compartidos barra superior navegación 顶栏 共用 变形",
    "push" to "navigation transition push back stack gesture volver atrás transición apilar navegación 转场 侧推 返回",
    "tabbar" to "tab bar tabs search mini player accessory bottom pestañas buscar reproductor barra inferior 标签栏 搜索 播放条",
    "sheet" to "bottom sheet modal half full detents panel inferior modal media pantalla hoja 底部 面板 半屏 全屏",
    "wide-screen" to "landscape split view two panes adaptive width tablet 横屏 宽屏 平板 分屏 双栏 正文宽度 pantalla dividida tableta",
    "navigation-rail" to "navigation rail sidebar tablet 导航轨 侧栏 常驻侧边栏 barra lateral",
    "sidebar" to "drawer side menu sidebar menú lateral cajón panel lateral 抽屉 侧栏",
    "glow" to "press highlight light glow brillo reflejo al pulsar 高光 按压 发光",
    "elastic" to "deformation spring rubber bounce rebote elástico 拉伸 回弹",
    "metaball" to "metaball merge fusion droplets fusión gotas 融合 融球",
    "content" to "depth transition number counter animation blur text transición profundidad animación contador números texto 数字 计数 景深 切换",
    "overscroll" to "overscroll scrolling rebound bounce desplazamiento rebote 滚动 越界",
    "mask" to "gradient mask progressive blur edge fade degradado máscara desenfoque bordes 遮罩 渐变 模糊",
    "corners" to "radius continuous corner superellipse rounding radio curvatura esquinas redondeadas 连续圆角 曲率 超椭圆",
    "blur-fx" to "motion blur lightbox lens portal reveal progressive image desenfoque movimiento visor lupa 运动模糊 看图 放大镜 渐显",
    "privacy" to
        "privacy spoiler particles mosaic redacted mask background recents privacidad partículas mosaico ocultar 点云 打码 剧透 马赛克 模糊 涂抹 后台 隐私",
    "vibrancy" to "vibrancy vibrant text contrast blend texto vibrancia contraste mezcla 混合字 对比度",
    "Display" to
        "auto detect display mode phone tablet simulated fullscreen smallest width ancho mínimo teléfono tableta simular pantalla 设备 布局",
    "Language" to "language settings English Spanish Chinese español inglés chino idioma lenguajes idiomas 中文 英语 西班牙语 语言",
    "Appearance" to
        "theme settings system iOS Nothing font typography serif predictive back apariencia fuente tipografía ajustes 主题 字体 返回",
    "Materials" to
        "theme glass blur refraction frosted liquid tint translucency vidrio cristal desenfoque refracción esmerilado tinte 玻璃 模糊 折射 染色",
    "Colors" to "theme colors dark light mode esquema modo oscuro claro 主题 配色 深色 浅色" +
        if (supportsWallpaperColors) " dynamic wallpaper dinámico fondo" else "",
    "Seed" to "theme accent seed tint color de acento semilla tinte 主题色 种子色",
    "Palette" to "theme palette primary secondary tertiary paleta primario secundario terciario 色板 主色",
    "Surfaces" to "theme surfaces layers elevations superficies capas niveles 表面 层级",
    "Experimental" to "theme settings HDR brightness brightness headroom brillo experimental 高光 亮度",
    "Onboarding" to "welcome setup first launch intro onboarding presentación introducción bienvenida configuración 引导 欢迎 首次",
)
