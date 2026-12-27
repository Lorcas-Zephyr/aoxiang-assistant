// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 验证 Lucide 矢量资产、中文索引、别名表以及全仓已用旧 Ionicons 名的兼容解析 */
class IconDataTest {
    private val dir = File("src/androidMain/assets/mochi-icons")

    private fun lines(file: String) = File(dir, file).readLines().filter { it.isNotEmpty() && !it.startsWith('#') }

    @Test
    fun everyPathParsesAndStrokesArePreserved() {
        val records = lines("lucide.txt")
        val canonicalSet = HashSet<String>(2560)
        val fills = ArrayList<String>()
        records.forEach { line ->
            val key = line.substringBefore('\t')
            if (key.endsWith("@fill")) fills += key else canonicalSet += key
            val paths = parseIconLine(line.substringAfter('\t'))
            assertTrue("$key 没有路径", paths.isNotEmpty())
            var hasStroke = false
            var hasFill = false
            paths.forEach { p ->
                assertTrue("$key 既不填充也不描边", p.flags and 3 != 0)
                if (p.flags and 2 != 0) hasStroke = true
                if (p.flags and 1 != 0) hasFill = true
                val nodes = PathParser().parsePathString(p.d).toNodes()
                assertTrue("$key 的路径解析为空: ${p.d}", nodes.isNotEmpty())
                if (key.endsWith("@fill")) {
                    assertEquals("$key 应为无描边纯曲线填充轮廓", 0f, p.width, 1e-4f)
                    assertTrue("$key 应保留三次贝塞尔平滑圆角曲线", nodes.any { it is PathNode.CurveTo })
                    assertNoShortLineChains(key, nodes)
                }
            }
            if (!key.endsWith("@fill")) {
                assertTrue("$key 应保留真描边路径以支持字重与描绘动画", hasStroke)
            } else {
                assertTrue("$key 实心变体应包含实心填充路径", hasFill)
                assertTrue("$key 对应的主图标不存在", key.removeSuffix("@fill") in canonicalSet)
            }
        }
        assertEquals(2170, canonicalSet.size)
        assertEquals(84, fills.size)
    }

    private fun assertNoShortLineChains(key: String, nodes: List<PathNode>) {
        var cx = 0f
        var cy = 0f
        var sx = 0f
        var sy = 0f
        var shortRun = 0
        for (n in nodes) {
            when (n) {
                is PathNode.MoveTo -> {
                    assertTrue("$key 含长度 < 0.05 的连续短线段串", shortRun < 2)
                    shortRun = 0
                    cx = n.x
                    cy = n.y
                    sx = cx
                    sy = cy
                }

                is PathNode.LineTo -> {
                    val len = hypot(n.x - cx, n.y - cy)
                    if (len in 1e-5f..0.05f) {
                        shortRun++
                    } else {
                        assertTrue("$key 含长度 < 0.05 的连续短线段串", shortRun < 2)
                        shortRun = 0
                    }
                    cx = n.x
                    cy = n.y
                }

                is PathNode.CurveTo -> {
                    assertTrue("$key 含长度 < 0.05 的连续短线段串", shortRun < 2)
                    shortRun = 0
                    cx = n.x3
                    cy = n.y3
                }

                is PathNode.Close -> {
                    val len = hypot(sx - cx, sy - cy)
                    if (len in 1e-5f..0.05f) shortRun++
                    assertTrue("$key 含长度 < 0.05 的连续短线段串", shortRun < 2)
                    shortRun = 0
                    cx = sx
                    cy = sy
                }

                else -> {
                    assertTrue("$key 含长度 < 0.05 的连续短线段串", shortRun < 2)
                    shortRun = 0
                }
            }
        }
        assertTrue("$key 含长度 < 0.05 的连续短线段串", shortRun < 2)
    }

    @Test
    fun indexZhAndAliasesMatchCanonicalData() {
        val canonicalNames = lines("lucide.txt")
            .map { it.substringBefore('\t') }
            .filterNot { it.contains('@') }
            .toSet()
        val indexLines = lines("lucide-index.txt")
        val zhLines = lines("lucide-zh.txt")
        assertEquals(canonicalNames.size, indexLines.size)
        assertEquals(canonicalNames.size, zhLines.size)

        val indexNames = HashSet<String>(indexLines.size)
        indexLines.forEach { line ->
            val parts = line.split('\t')
            val name = parts[0]
            val bits = parts[1].toInt()
            assertTrue("目录项 $name 不在 lucide.txt 中", name in canonicalNames)
            assertEquals("每个图标均支持三种样式策略", 7, bits)
            indexNames += name
        }
        assertEquals(canonicalNames, indexNames)

        zhLines.forEach { line ->
            val parts = line.split('\t')
            assertTrue("中文词条 ${parts[0]} 不在目录中", parts[0] in canonicalNames)
            assertTrue("${parts[0]} 中文关键词为空", parts.getOrNull(1)?.isNotBlank() == true)
        }

        val aliases = HashMap<String, String>()
        val legacyOverrides = HashMap<String, String>()
        parseAliases(File(dir, "lucide-aliases.txt").readText(), aliases, legacyOverrides)
        assertTrue("别名表不应为空", aliases.isNotEmpty())
        aliases.forEach { (k, target) ->
            assertTrue("别名 $k -> $target 的目标不存在于主目录", target in canonicalNames)
        }
        legacyOverrides.forEach { (k, target) ->
            assertTrue("旧名覆盖 $k -> $target 的目标不存在于主目录", target in canonicalNames)
        }
        assertTrue("LICENSE-lucide.txt 必须存在", File(dir, "LICENSE-lucide.txt").isFile)
    }

    @Test
    fun allUsedLegacyIoniconNamesAndVariantsResolve() {
        val canonicalNames = lines("lucide.txt")
            .map { it.substringBefore('\t') }
            .filterNot { it.contains('@') }
            .toSet()
        val aliases = HashMap<String, String>()
        val legacyOverrides = HashMap<String, String>()
        parseAliases(File(dir, "lucide-aliases.txt").readText(), aliases, legacyOverrides)

        fun resolveLegacy(name: String, style: MochiIconStyle = MochiIconStyle.Outline): ResolvedIcon? =
            resolveIconName(name, style, legacy = true, canonicalNames::contains, aliases, legacyOverrides)

        // 全仓（example / mochi-scan / mochi-vocal / mochi-ime / mochi-keyboard / mochi-compose / docs）所有已用旧图标名与变体
        val usedNames = listOf(
            "add", "add-circle", "airplane", "albums", "alert-circle", "apps", "apps-outline",
            "arrow-back", "arrow-forward", "arrow-forward-circle", "arrow-redo", "arrow-undo", "arrow-up",
            "attach", "backspace", "barcode", "basketball", "bluetooth", "book", "book-outline", "bookmark",
            "browsers-outline", "build", "bulb", "calendar", "call", "camera", "camera-reverse", "car", "card",
            "chatbubble", "chatbubble-ellipses", "chatbubbles", "checkmark", "checkmark-circle", "checkmark-done",
            "chevron-back", "chevron-down", "chevron-down-circle", "chevron-expand", "chevron-forward", "chevron-up",
            "clipboard", "close", "close-circle", "cloud", "cloud-download", "cloud-offline", "cloud-offline-outline",
            "cloud-upload", "code", "cog", "color-filter", "color-palette", "color-wand", "compass", "contrast",
            "copy", "create", "create-outline", "crop", "cut", "desktop", "document-text", "download",
            "ellipsis-horizontal", "expand", "eye", "eye-off", "eye-off-outline", "eyedrop", "fast-food",
            "file-tray-stacked", "film", "filter", "flag", "flame", "flash", "flash-off", "flashlight", "flower",
            "football", "funnel-outline", "gift", "git-merge", "globe", "grid", "grid-outline", "happy",
            "heart", "heart-dislike", "help-circle", "home", "home-outline", "hourglass", "image", "images",
            "information-circle", "key", "keypad", "language", "language-outline", "laptop", "layers", "leaf",
            "link", "list", "lock-closed", "lock-open", "logo-alipay", "logo-apple", "logo-bitcoin", "logo-github",
            "logo-wechat", "mail", "mail-unread", "menu", "mic", "moon", "musical-notes", "navigate",
            "notifications", "notifications-off", "open", "options", "options-outline", "paper-plane",
            "partly-sunny", "pause", "paw", "people", "person", "person-add", "person-circle", "person-outline",
            "phone-portrait", "pin", "play", "play-back", "play-forward", "play-outline", "play-skip-back",
            "play-skip-forward", "pricetags", "print", "prism", "pulse", "qr-code", "radio", "radio-button-on",
            "reader", "refresh", "remove", "reorder-three-outline", "reorder-two", "resize", "return-down-back",
            "save", "scan", "scan-outline", "search", "search-outline", "send", "settings", "settings-outline",
            "shapes", "share", "share-outline", "share-social", "shield-checkmark", "shuffle", "snow", "sparkles",
            "speedometer", "square", "star", "stats-chart", "stop", "sunny", "swap-horizontal", "swap-vertical",
            "sync", "tablet-landscape", "text", "thumbs-down", "thumbs-up", "time", "today", "toggle",
            "trash", "trash-outline", "tv", "videocam", "volume-high", "volume-low", "volume-mute",
            "wallet", "warning", "warning-outline", "water", "wifi", "wifi-outline",
            // mochi-compose 内部语义槽位键
            "chevron.up.chevron.down", "list.chevron",
        )

        usedNames.forEach { name ->
            val res = resolveLegacy(name, MochiIconStyle.Filled)
            assertNotNull("已用旧图标名 \"$name\" 未能解析", res)
            assertTrue("解析目标 \"${res!!.canonical}\" 不在主目录中（原名: $name）", res.canonical in canonicalNames)
            when {
                name.endsWith("-outline") -> assertEquals("$name 应固定为 Outline", MochiIconStyle.Outline, res.style)
                name.endsWith("-sharp") -> assertEquals("$name 应固定为 Sharp", MochiIconStyle.Sharp, res.style)
                else -> assertEquals(MochiIconStyle.Filled, res.style)
            }
            if (!name.endsWith("-outline") && !name.endsWith("-sharp") && !name.contains('.')) {
                val outlineVar = resolveLegacy("$name-outline", MochiIconStyle.Filled)
                val sharpVar = resolveLegacy("$name-sharp", MochiIconStyle.Filled)
                assertNotNull("$name-outline 未能解析", outlineVar)
                assertNotNull("$name-sharp 未能解析", sharpVar)
                assertEquals(MochiIconStyle.Outline, outlineVar!!.style)
                assertEquals(MochiIconStyle.Sharp, sharpVar!!.style)
            }
        }

        // 核验关键语义映射与原生/兼容双入口行为
        assertEquals("user", resolveLegacy("person")?.canonical)
        assertEquals(
            "person",
            resolveIconName("person", MochiIconStyle.Outline, false, canonicalNames::contains, aliases, legacyOverrides)?.canonical,
        )
        assertEquals(
            "type-outline",
            resolveIconName("type-outline", MochiIconStyle.Filled, false, canonicalNames::contains, aliases, legacyOverrides)?.canonical,
        )
        assertEquals(
            MochiIconStyle.Filled,
            resolveIconName("type-outline", MochiIconStyle.Filled, false, canonicalNames::contains, aliases, legacyOverrides)?.style,
        )
        assertEquals("a-large-small", resolveLegacy("text")?.canonical)
        assertEquals("square-pen", resolveLegacy("create")?.canonical)
        assertEquals("bell", resolveLegacy("notifications")?.canonical)
        assertEquals("file-text", resolveLegacy("document-text")?.canonical)
        assertEquals("rotate-cw", resolveLegacy("refresh")?.canonical)
        assertEquals("refresh-cw", resolveLegacy("sync")?.canonical)
        assertEquals("lock", resolveLegacy("lock-closed")?.canonical)
        assertEquals("message-circle", resolveLegacy("logo-wechat")?.canonical)
        assertEquals("wallet", resolveLegacy("logo-alipay")?.canonical)

        // 非法名称必须返回 null，不能静默吞错为其它图标
        assertNull(resolveLegacy(""))
        assertNull(resolveLegacy("no-such-icon"))
        assertNull(resolveLegacy("no-such-icon-outline"))
        assertNull(resolveLegacy("heart@fill"))
    }

    @Test
    fun weightScaleIsMonotonic() {
        assertEquals(1f, strokeScale(400), 1e-4f)
        var last = 0f
        for (w in 100..900 step 50) {
            val s = strokeScale(w)
            assertTrue(s > last)
            last = s
        }
    }

    @Test
    fun parseLineHandlesDecimalsRotationAndSearchPreservesRankOrder() {
        val rot = parseIconLine("42,1.5,-45,12,12.002|M0 0L10 10\t5,0|M5 5z")
        assertEquals(2, rot.size)
        assertEquals(42, rot[0].flags)
        assertEquals(1.5f, rot[0].width, 1e-4f)
        assertEquals(-45f, rot[0].rotation, 1e-4f)
        assertEquals(12f, rot[0].px, 1e-4f)
        assertEquals(12.002f, rot[0].py, 1e-3f)
        assertEquals("M0 0L10 10", rot[0].d)

        val zhMap = lines("lucide-zh.txt").associate {
            val p = it.split('\t')
            p[0] to p.getOrElse(1) { "" }.split(' ').filter { w -> w.isNotEmpty() }
        }
        val catalog = lines("lucide-index.txt").map { line ->
            val p = line.split('\t')
            MochiIconInfo(
                p[0],
                p.getOrElse(2) { "" }.split(' ').filter { w -> w.isNotEmpty() },
                zhMap[p[0]].orEmpty(),
                p[1].toInt(),
            )
        }
        assertEquals("heart", MochiLucide.search(catalog, "heart").first().name)
        assertTrue(MochiLucide.search(catalog, "喜欢").any { it.name == "heart" })
        assertTrue(MochiLucide.search(catalog, "设置").any { it.name == "settings" })
        assertTrue(MochiLucide.search(catalog, "通知").any { it.name == "bell" })
    }
}
