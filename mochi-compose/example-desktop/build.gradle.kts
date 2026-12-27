// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import java.io.File
import java.io.RandomAccessFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.JavaExec
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.reload.gradle.AbstractComposeHotRun

plugins {
    kotlin("jvm")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.hot.reload)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val shared = project(":example").layout.projectDirectory.dir("src/commonMain")
val demoVersion = "0.1." + (System.getenv("GOO_VERSION_CODE") ?: property("EXAMPLE_VERSION_CODE"))

fun isExecutableInUse(file: File): Boolean {
    if (!file.exists()) return false
    return try {
        RandomAccessFile(file, "rw").use { raf ->
            val lock = raf.channel.tryLock()
            if (lock == null) {
                true
            } else {
                lock.release()
                false
            }
        }
    } catch (_: Throwable) {
        true
    }
}

val defaultBinariesDir = layout.buildDirectory.dir("compose/binaries")
val fallbackBinariesDir = layout.buildDirectory.dir("compose/binaries-next")
val customPackageOut = providers.gradleProperty("mochi.packageOutputDir").orNull
val selectedBinariesDir = when {
    !customPackageOut.isNullOrBlank() -> layout.projectDirectory.dir(customPackageOut)
    isExecutableInUse(defaultBinariesDir.get().file("main/app/Mochi/Mochi.exe").asFile) -> fallbackBinariesDir.get()
    else -> defaultBinariesDir.get()
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    sourceSets.main { kotlin.srcDir(shared.dir("kotlin")) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":mochi-compose"))
    implementation(project(":mochi-nothing"))
    implementation(project(":mochi-ios"))
    implementation(project(":mochi-icons"))
    implementation(project(":mochi-material3"))
    implementation(project(":mochi-nav-typed"))
    implementation(project(":mochi-markdown"))
    implementation(compose.desktop.currentOs)
    implementation(libs.jna)
    implementation("org.jetbrains.compose.components:components-resources:${libs.versions.composeMultiplatform.get()}")
    implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
    testImplementation(libs.junit)
}

compose.resources {
    packageOfResClass = "ui.feice.mochi.demo.resources"
    customDirectory("main", provider { shared.dir("composeResources") })
    generateResClass = always
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("gradle/compose-stability.conf"))
}

tasks.jar {
    manifest.attributes["Implementation-Version"] = demoVersion
}

val commonGcAndHeapArgs = listOf(
    "-Xms32m",
    "-Xmx192m",
    "-XX:+UseG1GC",
    "-XX:MaxGCPauseMillis=8",
    "-XX:G1PeriodicGCInterval=10000",
    "-XX:MinHeapFreeRatio=15",
    "-XX:MaxHeapFreeRatio=35",
    "-XX:+UseStringDeduplication",
)

compose.desktop {
    application {
        mainClass = "ui.feice.mochi.demo.MainKt"
        jvmArgs += commonGcAndHeapArgs
        jvmArgs += listOf(
            "-Xshare:auto",
            "-XX:SharedArchiveFile=\$APPDIR/mochi-app.jsa",
            "-Dskiko.renderApi=DIRECT3D",
            "-Dskiko.gpu.resourceCacheLimit=67108864",
            "-Dcompose.scrolling.smooth.enabled=false",
            "-Dmochi.version=$demoVersion",
        )
        nativeDistributions {
            outputBaseDir.set(selectedBinariesDir)
            targetFormats(TargetFormat.AppImage)
            packageName = "Mochi"
            includeAllModules = false
            windows {
                iconFile.set(project.file("mochi.ico"))
            }
            packageVersion = demoVersion
            modules("java.desktop", "java.instrument", "java.logging", "jdk.unsupported", "jdk.localedata")
        }
    }
}

val requestedStartPage = providers.gradleProperty("mochi.startPage")
    .orElse(providers.gradleProperty("startPage"))
    .orElse(providers.environmentVariable("MOCHI_START_PAGE"))
val requestedWindowSize = providers.gradleProperty("mochi.windowSize")
    .orElse(providers.environmentVariable("MOCHI_WINDOW_SIZE"))
val requestedSettingsDir = providers.gradleProperty("mochi.settingsDir")
    .orElse(providers.environmentVariable("MOCHI_DEMO_SETTINGS_DIR"))
val hotAutoReload = providers.gradleProperty("mochi.hotAutoReload")
    .map { it.toBoolean() }
    .orElse(true)

tasks.withType<JavaExec>().configureEach {
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            buildList {
                requestedStartPage.orNull?.takeIf { it.isNotBlank() }?.let { add("-Dmochi.startPage=$it") }
                requestedWindowSize.orNull?.takeIf { it.isNotBlank() }?.let { add("-Dmochi.windowSize=$it") }
                requestedSettingsDir.orNull?.takeIf { it.isNotBlank() }?.let { add("-Dmochi.demo.settingsDir=$it") }
            }
        },
    )
}

val hotReloadRootDir: File = rootProject.projectDir
val hotReloadRootPath: String = hotReloadRootDir.absolutePath

fun computeHotReloadWrapperEnv(rootPath: String, baseEnv: Map<String, *>): Map<String, String> {
    val isWin = System.getProperty("os.name").lowercase().contains("win")
    val pathKey = baseEnv.keys.firstOrNull { it.equals("PATH", ignoreCase = true) } ?: "Path"
    val existingPath = baseEnv[pathKey]?.toString().orEmpty()
    val systemRoot = baseEnv.entries.firstOrNull { it.key.equals("SystemRoot", ignoreCase = true) }?.value?.toString()
        ?.takeIf { it.isNotBlank() } ?: "C:\\Windows"
    val system32 = "$systemRoot\\System32"
    val pathEntries = LinkedHashSet<String>()
    // Compose Hot Reload 的 GradleRecompiler 在 Windows 下固定执行 `cmd /c gradlew.bat`；
    // 将仓库根目录前置写入 Path，保证即便宿主终端开启了 NoDefaultCurrentDirectoryInExePath 或工作目录在子模块也能定位到 gradlew.bat
    pathEntries.add(rootPath)
    existingPath.split(File.pathSeparatorChar).filter { it.isNotBlank() }.forEach(pathEntries::add)
    if (isWin) {
        pathEntries.add(system32)
    }
    return buildMap {
        put(pathKey, pathEntries.joinToString(File.pathSeparator))
        if (isWin) {
            val pathExtKey = baseEnv.keys.firstOrNull { it.equals("PATHEXT", ignoreCase = true) } ?: "PATHEXT"
            val existingPathExt = baseEnv[pathExtKey]?.toString().orEmpty()
            val resolvedPathExt = if (existingPathExt.contains(".BAT", ignoreCase = true)) {
                existingPathExt
            } else {
                ".COM;.EXE;.BAT;.CMD;$existingPathExt".trimEnd(';')
            }
            put(pathExtKey, resolvedPathExt)
            val comSpecKey = baseEnv.keys.firstOrNull { it.equals("ComSpec", ignoreCase = true) } ?: "ComSpec"
            if (baseEnv[comSpecKey]?.toString().isNullOrBlank()) {
                put(comSpecKey, "$system32\\cmd.exe")
            }
        }
    }
}

tasks.withType<AbstractComposeHotRun>().configureEach {
    workingDir = hotReloadRootDir
    mainClass.set("ui.feice.mochi.demo.MainKt")
    isAutoReloadEnabled.set(hotAutoReload)
    environment.keys.removeIf { it.equals("NoDefaultCurrentDirectoryInExePath", ignoreCase = true) }
    environment(computeHotReloadWrapperEnv(hotReloadRootPath, environment))
    jvmArgs(
        "-Xms64m",
        "-Xmx512m",
        "-XX:+UseG1GC",
        "-Dskiko.renderApi=DIRECT3D",
        "-Dskiko.gpu.resourceCacheLimit=67108864",
        "-Dcompose.scrolling.smooth.enabled=false",
        "-Dmochi.version=$demoVersion",
    )
}

tasks.matching { it.name == "hotRunJvmAsync" || it.name == "hotRunAsync" }.configureEach {
    val rootPath = hotReloadRootPath
    val providerFactory = providers
    runCatching {
        val field = generateSequence<Class<*>>(javaClass) { it.superclass }
            .mapNotNull { cls ->
                cls.declaredFields.firstOrNull { it.name == "orchestrationListenerPortEnvironmentVariables" }
            }
            .firstOrNull()
            ?: return@runCatching
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val baseProvider = field.get(this) as? Provider<Map<String, String>>
        val mergedProvider = providerFactory.provider {
            val sysEnv = System.getenv()
            val isWin = System.getProperty("os.name").lowercase().contains("win")
            val pathKey = sysEnv.keys.firstOrNull { it.equals("PATH", ignoreCase = true) } ?: "Path"
            val existingPath = sysEnv[pathKey].orEmpty()
            val systemRoot = sysEnv.entries.firstOrNull { it.key.equals("SystemRoot", ignoreCase = true) }?.value
                ?.takeIf { it.isNotBlank() } ?: "C:\\Windows"
            val system32 = "$systemRoot\\System32"
            val entries = LinkedHashSet<String>()
            entries.add(rootPath)
            existingPath.split(File.pathSeparatorChar).filter { it.isNotBlank() }.forEach(entries::add)
            if (isWin) entries.add(system32)

            LinkedHashMap<String, String>().apply {
                baseProvider?.orNull?.let(::putAll)
                put(pathKey, entries.joinToString(File.pathSeparator))
                if (isWin) {
                    val pathExtKey = sysEnv.keys.firstOrNull { it.equals("PATHEXT", ignoreCase = true) } ?: "PATHEXT"
                    val existingPathExt = sysEnv[pathExtKey].orEmpty()
                    put(
                        pathExtKey,
                        if (existingPathExt.contains(".BAT", ignoreCase = true)) {
                            existingPathExt
                        } else {
                            ".COM;.EXE;.BAT;.CMD;$existingPathExt".trimEnd(';')
                        },
                    )
                }
            }
        }
        field.set(this, mergedProvider)
    }
}

tasks.register("hotRunDesktop") {
    group = "Compose Hot Reload: Run"
    description = "以 Compose Hot Reload 模式启动桌面示例窗口（默认开启保存自动热重载）"
    dependsOn(tasks.matching { it.name == "hotRunJvm" || it.name == "hotRun" })
}

tasks.register("hotRunDesktopAsync") {
    group = "Compose Hot Reload: Run"
    description = "后台启动 Compose Hot Reload 桌面示例窗口并立即退出 Gradle（释放构建锁）"
    dependsOn(tasks.matching { it.name == "hotRunJvmAsync" || it.name == "hotRunAsync" })
}

tasks.matching { it.name == "packageAppImage" || it.name == "createDistributable" }.configureEach {
    doLast {
        val appRoot = selectedBinariesDir.asFile.walkTopDown()
            .firstOrNull { it.isDirectory && it.name == "Mochi" && File(it, "Mochi.exe").isFile && File(it, "runtime").isDirectory }
            ?: return@doLast
        val javaHome = File(System.getProperty("java.home"))
        val isWin = System.getProperty("os.name").lowercase().contains("win")
        val exeSuffix = if (isWin) ".exe" else ""
        val jlinkExe = File(javaHome, "bin/jlink$exeSuffix")
        if (!jlinkExe.isFile) return@doLast

        val runtimeDir = File(appRoot, "runtime")
        val slimRuntimeDir = File(appRoot, "runtime-slim")
        slimRuntimeDir.deleteRecursively()

        // 1. 使用 jlink 仅保留 jdeps 扫描出的最小必需模块并裁剪为中/英/西三语区域数据、剥离调试符号并启用 zip-6 压缩
        val jlinkProc = ProcessBuilder(
            jlinkExe.absolutePath,
            "--module-path",
            File(javaHome, "jmods").absolutePath,
            "--add-modules",
            "java.base,java.desktop,java.instrument,java.logging,jdk.unsupported,jdk.localedata",
            "--include-locales=en,zh,es",
            "--strip-debug",
            "--no-man-pages",
            "--no-header-files",
            "--compress=zip-6",
            "--output",
            slimRuntimeDir.absolutePath,
        ).inheritIO().start()
        check(jlinkProc.waitFor() == 0) { "jlink slim runtime failed" }

        runtimeDir.deleteRecursively()
        check(slimRuntimeDir.renameTo(runtimeDir)) { "Failed to replace runtime with slim jlink image" }

        // 2. 按 Mochi.cfg 中完全一致的 classpath 顺序离屏预热首帧类列表，并合并生成单文件静态 AppCDS 归档 (mochi-app.jsa)
        val bundledJava = File(runtimeDir, "bin/java$exeSuffix")
        val appDir = File(appRoot, "app")
        val cfgFile = File(appDir, "Mochi.cfg")
        val appJsa = File(appDir, "mochi-app.jsa")
        appJsa.delete()
        if (cfgFile.isFile) {
            val cpEntries = cfgFile.readLines()
                .filter { it.startsWith("app.classpath=") }
                .map { line ->
                    line.removePrefix("app.classpath=")
                        .replace("\$APPDIR\\", "")
                        .replace("\$APPDIR/", "")
                        .let { File(appDir, it).absolutePath }
                }
            val mainClass = cfgFile.readLines()
                .firstOrNull { it.startsWith("app.mainclass=") }
                ?.removePrefix("app.mainclass=")
                ?.trim()
                ?: "ui.feice.mochi.demo.MainKt"
            if (cpEntries.isNotEmpty()) {
                val cdsWorkDir = layout.buildDirectory.dir("tmp/cds-warmup").get().asFile.apply {
                    deleteRecursively()
                    mkdirs()
                }
                val warmupSettings = File(cdsWorkDir, "prefs").apply { mkdirs() }
                val classListFile = File(cdsWorkDir, "mochi-classes.lst")
                val cpArg = cpEntries.joinToString(File.pathSeparator)

                val traceCmd = buildList {
                    add(bundledJava.absolutePath)
                    addAll(commonGcAndHeapArgs)
                    add("-Xshare:off")
                    add("-XX:DumpLoadedClassList=${classListFile.absolutePath}")
                    add("-Djava.awt.headless=true")
                    add("-Dcompose.application.resources.dir=${File(appDir, "resources").absolutePath}")
                    add("-Dskiko.library.path=${appDir.absolutePath}")
                    add("-Dmochi.demo.settingsDir=${warmupSettings.absolutePath}")
                    add("-Dmochi.version=$demoVersion")
                    add("-cp")
                    add(cpArg)
                    add(mainClass)
                    add("--cds-warmup")
                }
                val traceRc = ProcessBuilder(traceCmd).directory(appRoot).inheritIO().start().waitFor()
                check(traceRc == 0 && classListFile.isFile) { "CDS classlist trace failed (exit=$traceRc)" }

                val dumpCmd = buildList {
                    add(bundledJava.absolutePath)
                    addAll(commonGcAndHeapArgs)
                    add("-Xshare:dump")
                    add("-XX:SharedClassListFile=${classListFile.absolutePath}")
                    add("-XX:SharedArchiveFile=${appJsa.absolutePath}")
                    add("-cp")
                    add(cpArg)
                }
                val dumpRc = ProcessBuilder(dumpCmd).directory(appRoot).inheritIO().start().waitFor()
                cdsWorkDir.deleteRecursively()
                check(dumpRc == 0 && appJsa.isFile) { "Static AppCDS archive dump failed (exit=$dumpRc)" }
            }
        }
    }
}
