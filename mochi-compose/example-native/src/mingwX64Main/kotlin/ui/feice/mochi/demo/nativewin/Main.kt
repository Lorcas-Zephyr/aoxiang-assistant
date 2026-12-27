// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativewin

import ui.feice.mochi.demo.runDemo
import ui.feice.mochi.demo.runPageSweep

fun main(args: Array<String>) {
    val check = args.firstOrNull { it.startsWith("--verify-") }
    val output = check?.substringAfter('=')?.trim('"').orEmpty()
    when (check?.substringBefore('=')) {
        "--verify-window" -> runWindowCheck(output)
        "--verify-ime" -> runImeCheck(output)
        "--verify-frame" -> runFrameCheck(output)
        "--verify-scroll" -> runScrollCheck(output)
        "--verify-pointer" -> runPointerCheck(output)
        "--verify-motion" -> runMotionCheck(output)
        "--verify-pages" -> runPageSweep(output)
        else -> runDemo(args)
    }
}
