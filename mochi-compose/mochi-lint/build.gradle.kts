// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

// 设计规范的 Lint 检查：通过 mochi-compose 的 lintPublish 打进 AAR（lint.jar），不单独发布
plugins {
    `java-library`
    // 根工程已通过 kotlin-android 把 Kotlin Gradle 插件放上 classpath，这里不能再带版本
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Lint 运行时自带的 Kotlin 比 2.3 旧，降到 2.1 的 API/元数据，避免加载检查时不认
        apiVersion.set(KotlinVersion.KOTLIN_2_1)
        languageVersion.set(KotlinVersion.KOTLIN_2_1)
    }
}

dependencies {
    // Lint 运行时提供这些类，lint.jar 里不能带
    compileOnly(libs.lint.api)
    compileOnly(libs.lint.checks)
    testImplementation(libs.lint.api)
    testImplementation(libs.lint.checks)
    testImplementation(libs.lint.tests)
    testImplementation(libs.junit)
}

// 不是公开 API，不进 API 快照比对
tasks.matching { it.name == "apiCheck" || it.name == "apiDump" }.configureEach { enabled = false }

// lintPublish 只接受一个 jar：Kotlin 标准库由 Lint 运行时提供，不随 lint.jar 传递
configurations.matching { it.name == "apiElements" || it.name == "runtimeElements" }.configureEach {
    exclude(group = "org.jetbrains.kotlin")
}
