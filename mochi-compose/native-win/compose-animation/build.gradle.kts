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
            languageSettings.optIn("androidx.compose.animation.ExperimentalAnimationApi")
            languageSettings.optIn("androidx.compose.animation.InternalAnimationApi")
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
        }
        commonMain {
            kotlin.srcDir(upstream.map { it.dir("commonMain/kotlin") })
            dependencies {
                api("androidx.annotation:annotation:1.9.1")
                implementation("androidx.collection:collection:1.5.0")
                api("org.jetbrains.compose.runtime:runtime:1.12.2")
                api(project(":native-win:compose-animation-core"))
                api(project(":native-win:compose-foundation-layout"))
                api(project(":native-win:compose-ui"))
                api(project(":native-win:compose-ui-geometry"))
                api(project(":native-win:compose-ui-unit"))
                implementation(project(":native-win:compose-ui-util"))
            }
        }
        val nonAndroidMain by creating {
            dependsOn(commonMain.get())
            kotlin.srcDir(upstream.map { it.dir("nonAndroidMain/kotlin") })
        }
        val nonJvmMain by creating {
            dependsOn(nonAndroidMain)
            kotlin.srcDir(upstream.map { it.dir("nonJvmMain/kotlin") })
        }
        val mingwX64Main by getting {
            dependsOn(nonJvmMain)
        }
    }
}
