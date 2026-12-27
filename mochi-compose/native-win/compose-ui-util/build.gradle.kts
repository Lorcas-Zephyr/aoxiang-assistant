// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.kotlin.multiplatform)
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
                implementation("androidx.collection:collection:1.5.0")
            }
        }
        val nonJvmMain by creating {
            dependsOn(commonMain.get())
            kotlin.srcDir(upstream.map { it.dir("nonJvmMain/kotlin") })
        }
        val mingwX64Main by getting {
            dependsOn(nonJvmMain)
        }
    }
}
