// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

internal fun DemoActions.copyFeedback(text: String, success: String): String = if (copy(text)) {
    success
} else {
    tr(
        "剪贴板不可用，请稍后重试。",
        "Clipboard unavailable. Try again later.",
        "El portapapeles no está disponible. Vuelve a intentarlo más tarde.",
    )
}

internal fun browserUnavailable() = tr(
    "无法打开链接，请检查默认浏览器设置。",
    "Couldn’t open the link. Check your default browser settings.",
    "No se pudo abrir el enlace. Revisa la configuración del navegador predeterminado.",
)
