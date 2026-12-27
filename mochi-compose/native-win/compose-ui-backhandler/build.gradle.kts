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
        commonMain {
            kotlin.srcDir(upstream.map { it.dir("commonMain/kotlin") })
            dependencies {
                api("androidx.annotation:annotation:1.9.1")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                api("org.jetbrains.compose.runtime:runtime:1.12.2")
                api("androidx.navigationevent:navigationevent-compose:1.1.0")
                implementation(project(":native-win:compose-ui-util"))
            }
        }
        val jbMain by creating {
            dependsOn(commonMain.get())
            kotlin.srcDir(upstream.map { it.dir("jbMain/kotlin") })
        }
        val mingwX64Main by getting {
            dependsOn(jbMain)
        }
    }
}
