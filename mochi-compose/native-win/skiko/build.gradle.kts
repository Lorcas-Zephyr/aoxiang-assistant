// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import org.gradle.api.tasks.Exec

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val upstreamDir = layout.buildDirectory.dir("upstream/kotlin")
val distDir = layout.buildDirectory.dir("native-dist")
val importLibFile = distDir.map { it.file("libskiko-windows-x64.dll.a") }

val buildSkikoWindowsDll by tasks.registering(Exec::class) {
    group = "skiko"
    description = "从 JetBrains/skiko 与预编译 Skia 静态库自建 skiko-windows-x64.dll 与 GNU 导入库"
    val scriptFile = rootProject.file("native-win/scripts/build_skiko_dll.py")
    inputs.file(scriptFile)
    inputs.dir("src/cpp")
    outputs.dir(upstreamDir)
    outputs.dir(distDir)
    commandLine("python", "-u", scriptFile.absolutePath)
}

kotlin {
    applyDefaultHierarchyTemplate()

    mingwX64 {
        compilations.named("main") {
            compileTaskProvider.configure {
                dependsOn(buildSkikoWindowsDll)
            }
            compilerOptions.configure {
                freeCompilerArgs.addAll(
                    provider {
                        listOf(
                            "-include-binary",
                            importLibFile.get().asFile.absolutePath,
                        )
                    },
                )
            }
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.ExperimentalStdlibApi")
            languageSettings.optIn("kotlin.experimental.ExperimentalNativeApi")
            languageSettings.optIn("kotlin.native.SymbolNameIsInternal")
            languageSettings.optIn("kotlin.native.internal.InternalForKotlinNative")
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("org.jetbrains.skiko.InternalSkikoApi")
        }
        commonMain {
            kotlin.srcDir(upstreamDir.map { it.dir("commonMain") })
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            }
        }
        val nativeJsMain by creating {
            dependsOn(commonMain.get())
            kotlin.srcDir(upstreamDir.map { it.dir("nativeJsMain") })
        }
        nativeMain {
            dependsOn(nativeJsMain)
            kotlin.srcDir(upstreamDir.map { it.dir("nativeMain") })
        }
        val mingwX64Main by getting {
            dependsOn(nativeMain.get())
        }
    }
}
