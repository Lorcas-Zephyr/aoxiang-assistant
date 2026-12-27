// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.compose.hot.reload) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.maven.publish) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.binary.compatibility.validator)
}

// 格式检查：ktlint + Compose 规则，所有源码文件带 Apache-2.0 许可头（和 miuix 一致）
// 只遍历源码目录：artifacts/ 里有十几万个本地截图，用 targetExclude 也会先整棵遍历一遍，每次白等近一分钟
val spotlessSkippedDirs = setOf("artifacts", "build", "spotless", ".git", ".gradle", ".idea", ".kotlin")
val spotlessRoots = rootDir.listFiles { f -> f.isDirectory && f.name !in spotlessSkippedDirs }.orEmpty().sorted()

fun spotlessSources(extension: String) = files(
    spotlessRoots.map { dir ->
        fileTree(dir) {
            include("**/*.$extension")
            exclude("**/build/**", "**/.cache/**")
        }
    },
    rootDir.listFiles { f -> f.isFile && f.name.endsWith(".$extension") }.orEmpty().toList(),
)

spotless {
    // 本地只查相对 origin/main 改过的文件；CI 或 -PspotlessAll 查全仓库
    if (System.getenv("CI") == null && !providers.gradleProperty("spotlessAll").isPresent) {
        ratchetFrom("origin/main")
    }
    val ktlintVersion = libs.versions.ktlint.get()
    val composeRules = "io.nlopez.compose.rules:ktlint:${libs.versions.composeRules.get()}"
    kotlin {
        target(spotlessSources("kt"))
        ktlint(ktlintVersion).customRuleSets(listOf(composeRules))
        licenseHeaderFile(rootProject.file("spotless/copyright.kt"))
    }
    kotlinGradle {
        target(spotlessSources("kts"))
        ktlint(ktlintVersion)
        // 许可头后面正文的第一行
        licenseHeaderFile(rootProject.file("spotless/copyright.kts"), "^(plugins|import|pluginManagement|rootProject|@file)")
    }
}

// 基线配置文件（baseline-prof.txt）：系统按它预先编译库和演示代码，刚装好时第一次出现的转场、模糊不必解释执行。
// 打包工具不展开按包的通配，只认逐个类的规则，所以按编译产物生成。新增类以后跑一次：./gradlew updateBaselineProfiles
tasks.register("updateBaselineProfiles") {
    group = "build"
    description = "按 release 编译产物重新生成 mochi-compose 和 example 的 baseline-prof.txt"
    val targets = listOf(
        Triple(":mochi-compose:compileReleaseKotlinAndroid", file("mochi-compose/src/androidMain/baseline-prof.txt"), "ui/feice/mochi/"),
        Triple(":example:compileReleaseKotlin", file("example/src/main/baseline-prof.txt"), "ui/feice/mochi/demo/"),
    )
    dependsOn(targets.map { it.first })
    doLast {
        for ((taskPath, out, prefix) in targets) {
            val classes = (tasks.getByPath(taskPath) as KotlinCompile).destinationDirectory.get().asFile
            val names = classes.walkTopDown()
                .filter { it.isFile && it.extension == "class" }
                .map { it.relativeTo(classes).invariantSeparatorsPath.removeSuffix(".class") }
                .filter { it.startsWith(prefix) }
                .sorted()
                .toList()
            check(names.isNotEmpty()) { "未在 $classes 下找到 $prefix 的编译产物" }
            out.writeText(names.joinToString("") { "HSPL$it;->**(**)**\nL$it;\n" })
            println("${out.path}: ${names.size} classes")
        }
    }
}

// Maven Central 各模块共用的 GROUP、POM_* 由 gradle.properties 提供。
// javadoc 发空包：AGP 自带的 javadoc 生成读不了依赖里 Java 17 的 sealed 类会失败，Central 只要求有这个 jar。
// 有签名密钥（CI 发布时的 signingInMemoryKey）才签名，本地 publishToMavenLocal 不需要密钥
subprojects {
    plugins.withId("com.vanniktech.maven.publish") {
        extensions.configure<com.vanniktech.maven.publish.MavenPublishBaseExtension> {
            configure(
                if (plugins.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
                    com.vanniktech.maven.publish.KotlinMultiplatform(
                        javadocJar = com.vanniktech.maven.publish.JavadocJar.Empty(),
                        sourcesJar = com.vanniktech.maven.publish.SourcesJar.Sources(),
                        androidVariantsToPublish = listOf("release"),
                    )
                } else {
                    com.vanniktech.maven.publish.AndroidSingleVariantLibrary(
                        javadocJar = com.vanniktech.maven.publish.JavadocJar.Empty(),
                        sourcesJar = com.vanniktech.maven.publish.SourcesJar.Sources(),
                        variant = "release",
                    )
                },
            )
            if (project.findProperty("signingInMemoryKey") != null) signAllPublications()
        }
    }
}

// 各库的 api 目录保存公开签名，KMP 按目标分目录。apiCheck 与编译产物比对，
// 改了公开 API 会失败。确认是有意的改动就跑 ./gradlew apiDump，把 .api 的 diff 和代码一起提交
apiValidation {
    // 独立应用、Windows 原生子模块与本地私有模块存在时加入忽略列表（插件对不存在的项目名会报错）
    ignoredProjects +=
        listOf(
            "example",
            "example-desktop",
            "example-native",
            "mochi-keyboard",
            "mochi-ime",
            "mochi-scan",
            "mochi-vocal",
        ).filter { rootProject.findProject(":$it") != null }
    ignoredProjects +=
        rootProject.subprojects
            .filter { it.path.startsWith(":native-win") }
            .map { it.name }
            // 插件只认项目名。与根目录下的库同名的（mochi-compose）不能写进来，否则主库的签名检查也被跳过
            .filter { rootProject.findProject(":$it") == null }
}
