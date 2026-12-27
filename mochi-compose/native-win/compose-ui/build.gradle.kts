// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val upstream = layout.buildDirectory.dir("upstream")

// 滚轮平滑曲线与桌面端共用同一份源码。
val syncWheelSmoothing by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory.dir("mochi-compose/src/desktopMain/kotlin"))
    include("ui/feice/mochi/window/WheelSmoothingAccumulator.kt")
    into(layout.buildDirectory.dir("shared"))
}

kotlin {
    mingwX64 {
        compilations.named("main") {
            compileTaskProvider.configure { dependsOn(":native-win:syncCmpUpstream", syncWheelSmoothing) }
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlin.experimental.ExperimentalNativeApi")
        }
        commonMain {
            kotlin.srcDir(upstream.map { it.dir("commonMain/kotlin") })
            dependencies {
                api("androidx.annotation:annotation:1.9.1")
                implementation("androidx.collection:collection:1.5.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
                implementation("org.jetbrains.kotlinx:atomicfu:0.28.0")
                api("org.jetbrains.compose.runtime:runtime:1.12.2")
                api("org.jetbrains.compose.runtime:runtime-saveable:1.12.2")
                api("androidx.compose.runtime:runtime-retain:1.12.1")
                api("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
                api("androidx.lifecycle:lifecycle-viewmodel:2.11.0")
                api("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
                api("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.11.0")
                api("androidx.savedstate:savedstate-compose:1.4.0")
                api("androidx.navigationevent:navigationevent-compose:1.1.0")
                api(project(":native-win:compose-ui-geometry"))
                api(project(":native-win:compose-ui-graphics"))
                api(project(":native-win:compose-ui-text"))
                api(project(":native-win:compose-ui-unit"))
                api(project(":native-win:compose-ui-util"))
                api(project(":native-win:compose-ui-backhandler"))
            }
        }
        val skikoMain by creating {
            dependsOn(commonMain.get())
            kotlin.srcDir(upstream.map { it.dir("skikoMain/kotlin") })
            dependencies {
                api(project(":native-win:skiko"))
            }
        }
        val nonJvmMain by creating {
            dependsOn(skikoMain)
            kotlin.srcDir(upstream.map { it.dir("nonJvmMain/kotlin") })
        }
        val nativeMain by creating {
            dependsOn(nonJvmMain)
            kotlin.srcDir(upstream.map { it.dir("nativeMain/kotlin") })
        }
        val mingwX64Main by getting {
            dependsOn(nativeMain)
            kotlin.srcDir(layout.buildDirectory.dir("shared"))
        }
    }
}
