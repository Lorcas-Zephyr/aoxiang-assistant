// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

/**
 * mochi-compose 的 Windows 原生版：直接引用 `:mochi-compose` 的 commonMain 与桌面端里只依赖 Skia 的平台实现，
 * 只在这里补 Win32 部分。原模块的构建与发布产物不受影响。
 */
val repository = rootProject.layout.projectDirectory
val nativeImports =
    "; import ui.feice.mochi.nativecompat.*; import kotlin.jvm.*; import kotlin.concurrent.Volatile; import kotlinx.coroutines.IO"

// 依赖 AWT / JNA / java.awt 的桌面实现不进原生版，由 src/mingwX64Main 提供。
val jvmOnlyDesktopSources = listOf(
    "ui/feice/mochi/window/DesktopSkiaLayerBridge.kt",
    "ui/feice/mochi/window/DesktopWheelSmoother.kt",
    "ui/feice/mochi/window/MochiDesktopWindow.kt",
    "ui/feice/mochi/window/MochiWindowGestures.kt",
    "ui/feice/mochi/window/WindowSemanticsOwners.kt",
    "ui/feice/mochi/window/WindowSideButtonBack.kt",
    "ui/feice/mochi/window/WindowsNativeFrame.kt",
    // 由 :native-win:compose-ui 的窗口直接使用。
    "ui/feice/mochi/window/WheelSmoothingAccumulator.kt",
    "ui/feice/mochi/icons/IconPlatform.desktop.kt",
    "ui/feice/mochi/nothing/**",
    "ui/feice/mochi/effect/overscroll/WheelScrollInput.desktop.kt",
    "ui/feice/mochi/shape/FocusModality.desktop.kt",
)

val libraryModules = listOf(
    "mochi-compose",
    "mochi-icons",
    "mochi-nothing",
    "mochi-ios",
    "mochi-nav-typed",
    "mochi-markdown",
    "mochi-navigation3",
)

fun Sync.mirror(sourceSet: String, target: String) {
    libraryModules.forEach { from(repository.dir("$it/src/$sourceSet/kotlin")) }
    include("**/*.kt")
    into(layout.buildDirectory.dir("library/$target"))
    filteringCharset = "UTF-8"
    // 接在 package 同一行，行号与原文件保持一致。文件自己导入过的留空行，否则重名报错。
    filter { line: String ->
        when {
            line.startsWith("package ") -> line + nativeImports
            line == "import kotlin.concurrent.Volatile" -> ""
            else -> line
        }
    }
    inputs.property("nativeImports", nativeImports)
}

val syncLibraryCommon by tasks.registering(Sync::class) {
    // 开关和勾选框是 Mochi 自己画的，不依赖 Material 3 库；模块里其余文件依赖，原生版没有那个库
    from(repository.dir("mochi-material3/src/commonMain/kotlin")) {
        exclude("ui/feice/mochi/material3/Material*.kt", "ui/feice/mochi/material3/MochiMaterialTheme.kt")
    }
    mirror("commonMain", "common")
}
val syncLibrarySkia by tasks.registering(Sync::class) {
    mirror("desktopMain", "skia")
    exclude(jvmOnlyDesktopSources)
}

// 这几个库没有发布 mingwX64 版本，用它们公开的源码包一起编译。
val thirdPartySources: Configuration by configurations.creating { isTransitive = false }
dependencies {
    thirdPartySources("io.github.kyant0:backdrop:${libs.versions.backdropCmp.get()}:sources@jar")
    thirdPartySources("io.github.kyant0:shapes:1.2.1:sources@jar")
    thirdPartySources("com.materialkolor:material-color-utilities:${libs.versions.materialKolor.get()}:sources@jar")
}
val syncThirdParty by tasks.registering(Sync::class) {
    from(provider { thirdPartySources.files.map { zipTree(it) } })
    include("commonMain/**/*.kt", "skikoMain/**/*.kt")
    filteringCharset = "UTF-8"
    // Poko 是编译器插件，作用等同于按主构造参数生成 equals / hashCode，用 data class 代替。
    var poko = false
    filter { line: String ->
        when {
            line == "import dev.drewhamilton.poko.Poko" -> ""

            line == "@Poko" -> {
                poko = true
                ""
            }

            poko && line.startsWith("public class ") -> {
                poko = false
                line.replaceFirst("public class ", "@ConsistentCopyVisibility public data class ")
            }

            else -> line
        }
    }
    into(layout.buildDirectory.dir("thirdParty"))
}

kotlin {
    compilerOptions.freeCompilerArgs.add("-Xcontext-parameters")
    mingwX64 {
        compilations.named("main") {
            compileTaskProvider.configure {
                dependsOn(syncLibraryCommon, syncLibrarySkia, syncThirdParty, ":mochi-compose:desktopCapsule")
            }
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlin.experimental.ExperimentalNativeApi")
        }
        commonMain {
            kotlin.srcDir(layout.buildDirectory.dir("library/common"))
            kotlin.srcDir(layout.buildDirectory.dir("thirdParty/commonMain"))
            kotlin.srcDir(rootProject.layout.projectDirectory.dir("mochi-compose/build/generated/desktopCapsule"))
            dependencies {
                api(libs.kotlinx.collections.immutable)
                // mochi-nav-typed：inline reified 的 push/entry 在调用方模块编译，serializer() 需在类路径
                api(libs.kotlinx.serialization.core)
                implementation(libs.kotlinx.serialization.json)
                api(libs.androidx.navigation3.runtime)
                implementation(libs.jetbrains.markdown)
                implementation(libs.androidx.graphics.shapes)
                implementation("androidx.collection:collection:1.5.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                implementation("org.jetbrains.kotlinx:atomicfu:0.28.0")
                implementation("androidx.navigationevent:navigationevent-compose:1.1.0")
                api("org.jetbrains.compose.runtime:runtime:1.12.2")
                api("org.jetbrains.compose.runtime:runtime-saveable:1.12.2")
                api(project(":native-win:compose-ui"))
                api(project(":native-win:compose-foundation"))
                api(project(":native-win:compose-animation"))
                implementation(project(":native-win:compose-ui-backhandler"))
                implementation(project(":native-win:compose-ui-util"))
                implementation(project(":native-win:skiko"))
            }
        }
        val mingwX64Main by getting {
            kotlin.srcDir(layout.buildDirectory.dir("library/skia"))
            kotlin.srcDir(layout.buildDirectory.dir("thirdParty/skikoMain"))
        }
    }
}
