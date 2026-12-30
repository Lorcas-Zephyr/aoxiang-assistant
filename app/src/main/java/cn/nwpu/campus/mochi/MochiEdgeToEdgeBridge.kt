package cn.nwpu.campus

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge

object MochiEdgeToEdgeBridge {
    @JvmStatic
    fun enable(activity: ComponentActivity) {
        activity.enableEdgeToEdge()
    }
}
