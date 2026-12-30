import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "cn.nwpu.campus.shared"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    ohosArm64 {
        binaries.sharedLib {
            baseName = "kn"
            export("org.jetbrains.compose.export:export:1.6.1-KBA-007")
            val ohosLibsDir = rootProject.file("harmonyApp/entry/libs/arm64-v8a")
            if (ohosLibsDir.exists()) {
                linkerOpts("-L${ohosLibsDir.absolutePath}")
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(compose.runtime)
            api(compose.foundation)
            api(compose.material3)
            api(compose.ui)
            api(compose.animation)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0-KBA-002")
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.9.3")
        }
        val ohosArm64Main by getting {
            dependencies {
                api("org.jetbrains.compose.export:export:1.6.1-KBA-007")
            }
        }
    }
}

arrayOf("debug", "release").forEach { type ->
    val capType = type.replaceFirstChar { it.uppercase() }
    tasks.register<Copy>("publish${capType}BinariesToHarmonyApp") {
        group = "harmony"
        description = "Compile ohosArm64 $type shared library and copy libkn.so + header into harmonyApp"
        dependsOn("link${capType}SharedOhosArm64")
        into(rootProject.file("harmonyApp"))
        from(layout.buildDirectory.file("bin/ohosArm64/${type}Shared/libkn_api.h")) {
            into("entry/src/main/cpp/include/")
        }
        from(layout.buildDirectory.file("bin/ohosArm64/${type}Shared/libkn.so")) {
            into("entry/libs/arm64-v8a/")
        }
    }
}
