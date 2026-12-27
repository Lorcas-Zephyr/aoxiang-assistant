// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.semantics.SemanticsOwner
import java.awt.Component
import java.awt.Container
import java.util.IdentityHashMap
import org.jetbrains.skiko.SkiaLayer

/** 窗口内全部语义树，主场景在前，浮层在后。 */
internal fun windowSemanticsOwners(window: ComposeWindow): List<SemanticsOwner> = collectWindowSemanticsOwners(window.contentPane)

internal fun collectWindowSemanticsOwners(root: Component): List<SemanticsOwner> {
    val found = LinkedHashSet<SemanticsOwner>()
    val visited = IdentityHashMap<Any, Boolean>()

    fun skiaLayers(c: Component, out: MutableList<SkiaLayer> = mutableListOf()): List<SkiaLayer> {
        if (c is SkiaLayer) out += c
        if (c is Container) c.components.forEach { skiaLayers(it, out) }
        return out
    }

    fun walk(obj: Any?, depth: Int) {
        if (obj == null || depth > 10) return
        val clsName = obj.javaClass.name
        if (clsName.startsWith("java.lang.") || clsName.startsWith("sun.") || clsName.startsWith("javax.swing.plaf")) return
        if (visited.put(obj, true) != null) return
        if (obj is SemanticsOwner) {
            found += obj
            return
        }
        val getter = obj.javaClass.methods.firstOrNull { it.name == "getSemanticsOwners" && it.parameterCount == 0 }
        if (getter != null) {
            runCatching {
                getter.isAccessible = true
                (getter.invoke(obj) as? Iterable<*>)?.filterIsInstance<SemanticsOwner>()?.let { found.addAll(it) }
            }
        }
        if (obj is Container) obj.components.forEach { walk(it, depth + 1) }
        if (obj is Iterable<*>) {
            obj.forEach { walk(it, depth + 1) }
            return
        }
        if (!clsName.startsWith("androidx.compose.") && !clsName.startsWith("org.jetbrains.skiko.")) return
        var cls: Class<*>? = obj.javaClass
        while (cls != null && cls != Any::class.java) {
            for (f in cls.declaredFields) {
                if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
                runCatching {
                    f.isAccessible = true
                    walk(f.get(obj), depth + 1)
                }
            }
            cls = cls.superclass
        }
    }

    skiaLayers(root).forEach {
        walk(it, 0)
        walk(it.parent, 0)
    }
    return found.toList()
}
