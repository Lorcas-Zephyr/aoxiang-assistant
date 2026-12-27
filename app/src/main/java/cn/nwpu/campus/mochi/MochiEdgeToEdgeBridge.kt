package cn.nwpu.campus

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

object MochiEdgeToEdgeBridge {
    @JvmStatic
    fun enable(activity: ComponentActivity) {
        activity.mochiEnableEdgeToEdge()
    }
}

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF2F80ED)): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}
