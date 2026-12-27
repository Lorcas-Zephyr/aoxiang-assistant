// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Zip

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 示例源码只有一份：公共页面取自 `:example` 的 commonMain，桌面端页面与外壳取自 `:example-desktop`，
 * 这里只提供依赖 AWT、JVM 文件接口或 Compose 资源插件的几个文件的 Win32 实现。
 */
val repository = rootProject.layout.projectDirectory
val exampleResources = repository.dir("example/src/commonMain/composeResources")
val desktopSources = repository.dir("example-desktop/src/main")
val nativeImports =
    "; import ui.feice.mochi.nativecompat.*; import kotlin.jvm.*; import kotlin.concurrent.Volatile; import kotlinx.coroutines.IO"

val syncExampleSources by tasks.registering(Sync::class) {
    from(repository.dir("example/src/commonMain/kotlin"))
    from(desktopSources.dir("kotlin")) {
        exclude(
            "ui/feice/mochi/demo/Main.kt",
            "ui/feice/mochi/demo/DemoActions.desktop.kt",
            "ui/feice/mochi/demo/DemoSettings.desktop.kt",
            "ui/feice/mochi/demo/catalog/FocusOriginListener.kt",
        )
    }
    include("**/*.kt")
    into(layout.buildDirectory.dir("shared/kotlin"))
    filteringCharset = "UTF-8"
    val imports = nativeImports
    inputs.property("nativeImports", imports)
    filter { line: String ->
        when {
            line.startsWith("package ") -> line + imports

            // 原生版的 String 不实现 java.io.Serializable，泛型上界放宽。
            "fun <T" in line -> line.replace("T : Serializable", "T : Any").replace("S : Serializable", "S : Any")

            else -> line
        }
    }
}

val demoVersion = "0.1." + (System.getenv("GOO_VERSION_CODE") ?: property("EXAMPLE_VERSION_CODE"))
val generateVersion by tasks.registering {
    val version = demoVersion
    val target = layout.buildDirectory.file("shared/version/DemoVersion.kt")
    inputs.property("version", version)
    outputs.file(target)
    doLast {
        target.get().asFile.apply { parentFile.mkdirs() }
            .writeText("package ui.feice.mochi.demo\n\ninternal const val DemoVersionName = \"$version\"\n")
    }
}

// 把应用图标编进 exe，资源编号 1 同时作为窗口图标。
val compileIcon by tasks.registering(Exec::class) {
    val icon = repository.file("example-desktop/mochi.ico")
    val output = layout.buildDirectory.file("icon/mochi.res.o")
    val script = layout.buildDirectory.file("icon/mochi.rc")
    val toolchain = File(System.getProperty("user.home"), ".konan/dependencies/msys2-mingw-w64-x86_64-2/bin")
    // windres 随 Kotlin/Native 工具链下载，第一次编译 Kotlin 之后才有
    dependsOn("compileKotlinMingwX64")
    inputs.file(icon)
    outputs.file(output)
    doFirst {
        script.get().asFile.apply { parentFile.mkdirs() }.writeText("1 ICON \"${icon.asFile.invariantSeparatorsPath}\"\n")
    }
    environment("PATH", toolchain.path + File.pathSeparator + System.getenv("PATH"))
    commandLine(File(toolchain, "windres.exe").path, script.get().asFile.path, "-O", "coff", "-o", output.get().asFile.path)
}

kotlin {
    mingwX64 {
        compilations.named("main") {
            compileTaskProvider.configure { dependsOn(syncExampleSources, generateVersion) }
        }
        binaries {
            executable {
                baseName = "MochiNative"
                entryPoint = "ui.feice.mochi.demo.nativewin.main"
                linkerOpts("-Wl,--subsystem,windows", layout.buildDirectory.file("icon/mochi.res.o").get().asFile.path)
                linkTaskProvider.configure { dependsOn(compileIcon) }
                // 性能取样用的符号表。
                if (providers.gradleProperty("mochi.native.map").isPresent) {
                    linkerOpts("-Wl,-Map=${layout.buildDirectory.file("MochiNative.map").get().asFile.invariantSeparatorsPath}")
                }
                // 标记阶段与界面线程并行，回收时不再停一整帧。
                freeCompilerArgs += "-Xbinary=gc=${providers.gradleProperty("mochi.native.gc").getOrElse("cms")}"
                // 工具链默认用软件模拟的线程局部变量，运行时每次进出函数都要查一遍，占界面线程一成以上；改用系统原生的。
                freeCompilerArgs += "-Xoverride-konan-properties=clangFlags.mingw_x64=" +
                    "-cc1 -emit-obj -disable-llvm-passes -x ir -ffunction-sections -fdata-sections"
                // 这一遍只删少量重复的静态初始化检查，却要近两分钟，不划算。
                freeCompilerArgs += "-Xdisable-phases=RemoveRedundantCallsToStaticInitializersPhase"
                // 日常验证用：只跑一遍轻量优化，产物略大、略慢，正式包不要带。
                if (providers.gradleProperty("mochi.native.fast").isPresent) {
                    freeCompilerArgs += listOf(
                        "-Xdisable-phases=RemoveRedundantCallsToStaticInitializersPhase,EscapeAnalysis",
                        "-Xllvm-module-passes=always-inline,function(sroa,early-cse,simplifycfg)",
                        "-Xllvm-lto-passes=internalize,globaldce",
                        "-Xoverride-konan-properties=clangOptFlags.mingw_x64=-O1",
                    )
                }
                if (providers.gradleProperty("mochi.native.profile").isPresent) freeCompilerArgs += "-Xprofile-phases"
            }
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
        }
        val mingwX64Main by getting {
            kotlin.srcDir(layout.buildDirectory.dir("shared/kotlin"))
            kotlin.srcDir(layout.buildDirectory.dir("shared/version"))
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                implementation("org.jetbrains.compose.runtime:runtime:1.12.2")
                implementation(project(":native-win:compose-ui"))
                implementation(project(":native-win:compose-foundation"))
                implementation(project(":native-win:compose-animation"))
                implementation(project(":native-win:compose-ui-backhandler"))
                implementation(project(":native-win:compose-ui-util"))
                implementation(project(":native-win:skiko"))
                implementation(project(":native-win:mochi-compose"))
                implementation("androidx.navigationevent:navigationevent-compose:1.1.0")
            }
        }
    }
}

val skikoProject = project(":native-win:skiko")
val skikoDistDir = skikoProject.layout.buildDirectory.dir("native-dist")

listOf("Debug", "Release").forEach { buildVariant ->
    val lower = buildVariant.lowercase()
    val copyTask = tasks.register<Copy>("copySkikoRuntime${buildVariant}MingwX64") {
        dependsOn(":native-win:skiko:buildSkikoWindowsDll")
        from(skikoDistDir) {
            include("skiko-windows-x64.dll", "icudtl.dat")
        }
        into(layout.buildDirectory.dir("bin/mingwX64/${lower}Executable"))
        into("resources") {
            from(exampleResources)
            from(desktopSources.dir("resources"))
            from(repository.dir("mochi-icons/src/androidMain/assets"))
            from(repository.dir("mochi-nothing/src/androidMain/assets"))
            // Inter 换成只含拉丁字符的子集（tools/subset_nothing_inter.py 生成），其余字体照搬。
            from(repository.dir("mochi-nothing/src/androidMain/res")) {
                include("font/**")
                exclude("font/nothing_inter.ttf")
            }
            from(layout.projectDirectory.dir("resources"))
        }
    }
    tasks.matching { it.name == "link${buildVariant}ExecutableMingwX64" }.configureEach {
        finalizedBy(copyTask)
    }
    tasks.matching { it.name == "run${buildVariant}ExecutableMingwX64" }.configureEach {
        dependsOn(copyTask)
    }
}

// 发布包里的程序去掉约 14 MB 的符号表。用 Kotlin/Native 自带 MinGW 工具链里的 strip，
// 另存一份，编出来的原程序保留符号，方便本地取样和排查。
val strippedExeDir = layout.buildDirectory.dir("stripped")
val stripReleaseExecutable by tasks.registering(Exec::class) {
    dependsOn("linkReleaseExecutableMingwX64", "copySkikoRuntimeReleaseMingwX64")
    val konanDependencies = File(System.getenv("KONAN_DATA_DIR") ?: "${System.getProperty("user.home")}/.konan", "dependencies")
    val input = layout.buildDirectory.file("bin/mingwX64/releaseExecutable/MochiNative.exe")
    val output = strippedExeDir.map { it.file("MochiNative.exe") }
    inputs.file(input)
    outputs.file(output)
    argumentProviders.add { listOf("--strip-all", "-o", output.get().asFile.path, input.get().asFile.path) }
    doFirst {
        output.get().asFile.parentFile.mkdirs()
        // 工具链在链接时才下载，执行到这里再找
        executable = konanDependencies.listFiles { file -> file.name.startsWith("msys2-mingw-w64-x86_64") }
            ?.map { File(it, "bin/strip.exe") }
            ?.firstOrNull { it.isFile }
            ?.path
            ?: error("找不到 Kotlin/Native 的 MinGW strip.exe")
    }
}

// 免安装包：解压后运行 MochiNative/MochiNative.exe
tasks.register<Zip>("packageNativeZip") {
    group = "distribution"
    description = "打包 Windows 原生示例"
    dependsOn("linkReleaseExecutableMingwX64", "copySkikoRuntimeReleaseMingwX64", stripReleaseExecutable)
    from(layout.buildDirectory.dir("bin/mingwX64/releaseExecutable")) { exclude("MochiNative.exe") }
    from(strippedExeDir)
    from(repository.file("LICENSE"), repository.file("THIRD_PARTY_NOTICES.md"))
    into("MochiNative")
    archiveFileName.set("mochi-native-windows-x64.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
