// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import org.gradle.api.tasks.Exec

tasks.register<Exec>("syncCmpUpstream") {
    group = "native-win"
    description = "同步 JetBrains/compose-multiplatform-core v1.12.2 共享源码到各子模块 build/upstream"
    val scriptFile = project.file("scripts/sync_cmp_upstream.py")
    inputs.files(scriptFile, project.file("scripts/cmp_patches.py"))
    outputs.files(
        listOf(
            "compose-ui-geometry",
            "compose-ui-unit",
            "compose-ui-util",
            "compose-ui-graphics",
            "compose-ui-text",
            "compose-animation-core",
            "compose-animation",
            "compose-ui",
            "compose-ui-backhandler",
            "compose-foundation-layout",
            "compose-foundation",
        ).map { project.file("$it/build/upstream/.synced-v1.12.2") },
    )
    commandLine("python", "-u", scriptFile.absolutePath)
}
