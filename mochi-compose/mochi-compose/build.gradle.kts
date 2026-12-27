// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "ui.feice.mochi"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        targetSdk = 35
        // 截图测试（Robolectric + Roborazzi）要读库里的资源
        unitTests.isIncludeAndroidResources = true
        // 截图测试多，Gradle 默认的 512 MB 会在 CI 上内存溢出
        unitTests.all {
            it.maxHeapSize = if (System.getenv("CI") != null) "3g" else "2g"
            // Robolectric 的内存在同一个进程里只涨不放，跑完一批测试类就换新进程
            it.setForkEvery(40L)
        }
    }
}

val capsuleSources by configurations.creating

dependencies {
    capsuleSources("io.github.kyant0:capsule:${libs.versions.capsule.get()}:sources@jar")
}

val desktopCapsule by tasks.registering(Sync::class) {
    inputs.property("pathAdapter", 1)
    from(provider { zipTree(capsuleSources.singleFile) })
    include("com/kyant/capsule/**/*.kt")
    into(layout.buildDirectory.dir("generated/desktopCapsule"))
    filteringCharset = "UTF-8"
    filter { line: String ->
        when (line.trim()) {
            "import android.graphics.RectF" -> "import androidx.compose.ui.geometry.Rect"
            "import androidx.compose.ui.graphics.asAndroidPath" -> null
            "path.asAndroidPath().arcTo(" -> "path.arcTo("
            "RectF(" -> "Rect("
            "(sweepAngle * (180.0 / PI)).toFloat()" -> "$line, false"
            "path.asAndroidPath().addCircle(" -> "path.addOval(Rect(androidx.compose.ui.geometry.Offset("
            "center.y.toFloat()," -> "${line.trimEnd(',')}),"
            "android.graphics.Path.Direction.CW" -> "), Path.Direction.Clockwise"
            else -> line
        }
    }
}

// 单独拷一份给 commonMain：IDE 里一个源码目录只能属于一个模块，不能和桌面端共用
val ideCapsuleSources by tasks.registering(Sync::class) {
    from(desktopCapsule)
    into(layout.buildDirectory.dir("generated/ideCapsule"))
}
tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach { dependsOn(ideCapsuleSources) }

kotlin {
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        if (name != "compileCapsuleKotlinDesktop" && !name.contains("Test")) {
            compilerOptions.freeCompilerArgs.add("-Xexplicit-api=strict")
        }
    }
    androidTarget {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
    jvm("desktop") {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        val capsule = compilations.create("capsule") {
            defaultSourceSet.kotlin.srcDir(desktopCapsule)
            defaultSourceSet.dependencies {
                implementation(libs.cmp.foundation)
            }
        }
        compilations.getByName("main").associateWith(capsule)
        tasks.named<Jar>("desktopJar") {
            from(capsule.output.allOutputs)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.collections.immutable)
            implementation(libs.androidx.graphics.shapes)
            implementation(libs.materialkolor.utilities)
            // Compose 由各平台自己声明，构建时公共代码跟着平台走。IDE 只看 commonMain 声明了什么，
            // 不补上会整片标红。只在 IDE 导入工程时加，构建和发布的依赖都不变。
            if (providers.systemProperty("idea.sync.active").isPresent) {
                implementation(libs.cmp.ui)
                implementation(libs.cmp.foundation)
                implementation(libs.kyant.backdropCmp)
            }
        }
        // capsule 没有公共代码能用的版本，导入时直接给 IDE 看源码
        if (providers.systemProperty("idea.sync.active").isPresent) {
            commonMain.get().kotlin.srcDir(ideCapsuleSources)
        }
        val desktopMain by getting {
            dependencies {
                implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
                implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
                implementation(libs.jna)
                api(libs.cmp.ui)
                api(libs.cmp.foundation)
                implementation(libs.kyant.backdropCmp)
            }
        }
        androidMain.dependencies {
            api(project.dependencies.platform(libs.androidx.compose.bom))
            api(libs.androidx.compose.ui)
            api(libs.androidx.compose.ui.graphics)
            api(libs.androidx.compose.foundation)
            // 形状：iOS 式连续曲率圆角 https://github.com/Kyant0/Capsule
            api(libs.kyant.capsule)
            // 玻璃材质抓背后的内容 https://github.com/Kyant0/AndroidLiquidGlass
            implementation(libs.kyant.backdrop)
            implementation(libs.androidx.activity.compose)
        }
        val desktopTest by getting {
            dependencies {
                implementation(libs.junit)
                runtimeOnly(compose.desktop.currentOs)
            }
        }
        androidUnitTest.dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui.test.junit4)
        }
        androidInstrumentedTest.dependencies {
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.test.ext.junit)
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui.test.junit4)
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("gradle/compose-stability.conf"))
}

dependencies {
    // 随 AAR 发布的 Lint 检查（lint.jar），消费项目跑 lint 时自动生效
    lintPublish(project(":mochi-lint"))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

roborazzi {
    outputDir.set(file("src/androidUnitTest/screenshots"))
}
