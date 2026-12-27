// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * 页面在前台时持续报告手机的受力方向，单位是重力加速度：x 向右、y 向下，跟着屏幕旋转换算。
 * 用加速度计而不是重力传感器，晃动手机也能感觉到。没有传感器时返回 false。
 */
@Composable
internal fun tiltEffect(enabled: Boolean, onTilt: (x: Float, y: Float) -> Unit): Boolean {
    val context = LocalContext.current
    val view = LocalView.current
    val report by rememberUpdatedState(onTilt)
    val manager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val sensor = remember(manager) { manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    LifecycleResumeEffect(manager, sensor, enabled) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0] / SensorManager.GRAVITY_EARTH
                val y = event.values[1] / SensorManager.GRAVITY_EARTH
                when (view.display?.rotation) {
                    Surface.ROTATION_90 -> report(y, x)
                    Surface.ROTATION_180 -> report(x, -y)
                    Surface.ROTATION_270 -> report(-y, -x)
                    else -> report(-x, y)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose { manager?.unregisterListener(listener) }
    }
    return enabled && sensor != null
}
