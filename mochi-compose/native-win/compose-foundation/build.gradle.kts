// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val upstream = layout.buildDirectory.dir("upstream")

kotlin {
    mingwX64 {
        compilations.named("main") {
            compileTaskProvider.configure { dependsOn(":native-win:syncCmpUpstream") }
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
            languageSettings.optIn("androidx.compose.foundation.InternalFoundationApi")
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
                implementation("org.jetbrains.kotlinx:atomicfu:0.28.0")
                api("org.jetbrains.compose.runtime:runtime:1.12.2")
                api("org.jetbrains.compose.runtime:runtime-saveable:1.12.2")
                api(project(":native-win:compose-animation"))
                api(project(":native-win:compose-animation-core"))
                api(project(":native-win:compose-foundation-layout"))
                api(project(":native-win:compose-ui"))
                api(project(":native-win:compose-ui-graphics"))
                api(project(":native-win:compose-ui-text"))
                api(project(":native-win:compose-ui-unit"))
                implementation(project(":native-win:compose-ui-util"))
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
        }
    }
}
