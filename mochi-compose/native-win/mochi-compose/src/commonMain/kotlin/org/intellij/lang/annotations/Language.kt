// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package org.intellij.lang.annotations

/** 只给编辑器看的标注，原生版没有对应的依赖。 */
public annotation class Language(val value: String, val prefix: String = "", val suffix: String = "")
