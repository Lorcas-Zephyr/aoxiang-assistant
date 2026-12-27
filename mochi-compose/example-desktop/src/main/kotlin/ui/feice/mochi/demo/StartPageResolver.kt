// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import java.text.Normalizer
import ui.feice.mochi.demo.catalog.CatalogSearchRoute
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.pages.StretchyHeaderRoute
import ui.feice.mochi.demo.theme.GlassPresetRoute
import ui.feice.mochi.demo.theme.ThemeSection

internal object StartPageResolver {
    private val diacritics = Regex("\\p{M}+")
    private val nonAlphaNum = Regex("[^\\p{L}\\p{N}]+")
    private val pageSuffixes = listOf("page", "screen", "demo")

    fun resolveStartRoute(
        args: Array<String>,
        systemProperty: String? = System.getProperty("mochi.startPage"),
        environmentVariable: String? = System.getenv("MOCHI_START_PAGE"),
    ): String? {
        val raw = extractRawStartPage(args)
            ?: systemProperty?.takeIf { it.isNotBlank() }
            ?: environmentVariable?.takeIf { it.isNotBlank() }
            ?: return null
        return matchRoute(raw)
    }

    fun resolveWindowSize(
        args: Array<String>,
        systemProperty: String? = System.getProperty("mochi.windowSize"),
        environmentVariable: String? = System.getenv("MOCHI_WINDOW_SIZE"),
    ): Pair<Int, Int>? {
        val raw = extractOptionValue(args, "--window-size")
            ?: systemProperty?.takeIf { it.isNotBlank() }
            ?: environmentVariable?.takeIf { it.isNotBlank() }
            ?: return null
        val parts = raw.trim().lowercase().split('x', '*', ',', '×').mapNotNull { it.trim().toIntOrNull() }
        if (parts.size != 2) return null
        val width = parts[0].coerceAtLeast(320)
        val height = parts[1].coerceAtLeast(400)
        return width to height
    }

    private fun extractRawStartPage(args: Array<String>): String? {
        extractOptionValue(args, "--page", "--start-page")?.let { return it }
        var index = 0
        while (index < args.size) {
            val token = args[index]
            when {
                token == "--window-size" || token == "--page" || token == "--start-page" -> index += 2
                token.startsWith("-") -> index += 1
                token.isNotBlank() -> return token
                else -> index += 1
            }
        }
        return null
    }

    private fun extractOptionValue(args: Array<String>, vararg names: String): String? {
        for (index in args.indices) {
            val token = args[index]
            for (name in names) {
                if (token.startsWith("$name=")) {
                    return token.substringAfter('=').takeIf { it.isNotBlank() }
                }
                if (token == name && index + 1 < args.size) {
                    return args[index + 1].takeIf { it.isNotBlank() }
                }
            }
        }
        return null
    }

    internal fun matchRoute(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val lower = trimmed.lowercase()
        when {
            lower.startsWith("push/") -> return "push/${trimmed.substringAfter('/').trim()}"

            lower.startsWith("bar/") -> return "bar/${trimmed.substringAfter('/').trim()}"

            lower.startsWith("theme/") -> {
                val sub = trimmed.substringAfter('/').trim()
                val section = matchThemeSection(sub) ?: ThemeSection.Appearance
                return "theme/${section.name}"
            }
        }

        val key = compact(trimmed)
        val strippedKey = stripPageSuffix(key)

        when (strippedKey) {
            "home", "index", "catalog", "首页", "目录" -> return "home"
            "about", "关于" -> return "about"
            "search", "catalogsearch", "搜索", "搜索演示应用" -> return CatalogSearchRoute
            "glasspreset", "玻璃样式" -> return GlassPresetRoute
            "stretchyheader" -> return StretchyHeaderRoute
            "theme", "themetab", "主题" -> return "theme/${ThemeSection.Appearance.name}"
        }

        catalog.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }?.let { return it.id }

        catalog.firstOrNull { entry ->
            val idKey = compact(entry.id)
            idKey == key || idKey == strippedKey
        }?.let { return it.id }

        catalog.firstOrNull { entry ->
            val aliases = buildList {
                add(entry.title)
                add(entry.originalTitle)
                addAll(searchAliases(entry.originalTitle))
            }
            aliases.any { alias ->
                val aliasKey = compact(alias)
                aliasKey.isNotEmpty() && (aliasKey == key || aliasKey == strippedKey)
            }
        }?.let { return it.id }

        matchThemeSection(trimmed)?.let { section ->
            return "theme/${section.name}"
        }

        if (strippedKey.length >= 3) {
            val prefixMatches = catalog.filter { compact(it.id).startsWith(strippedKey) }
            if (prefixMatches.size == 1) return prefixMatches[0].id
            val containsMatches = catalog.filter { compact(it.id).contains(strippedKey) }
            if (containsMatches.size == 1) return containsMatches[0].id
        }

        return trimmed
    }

    private fun matchThemeSection(query: String): ThemeSection? {
        val qKey = stripPageSuffix(compact(query))
        if (qKey.isEmpty()) return null
        return ThemeSection.entries.firstOrNull { section ->
            val candidates = buildList {
                add(section.name)
                add(section.originalTitle)
                add(section.title)
                addAll(searchAliases(section.originalTitle))
            }
            candidates.any { compact(it) == qKey }
        }
    }

    private fun compact(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(diacritics, "")
        .replace(nonAlphaNum, "")

    private fun stripPageSuffix(compacted: String): String {
        for (suffix in pageSuffixes) {
            if (compacted.length > suffix.length + 2 && compacted.endsWith(suffix)) {
                return compacted.removeSuffix(suffix)
            }
        }
        return compacted
    }
}
