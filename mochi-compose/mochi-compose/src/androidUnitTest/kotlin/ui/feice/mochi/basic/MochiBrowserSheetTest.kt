// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.content.Intent
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class MochiBrowserSheetTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun urlNormalizationDisplayHostAndSecurityStatesResolveAccurately() {
        val sheetState = MochiSheetState(listOf(MochiSheetDetent.Large), MochiSheetDetent.Large)
        val state = MochiBrowserState(sheetState, initialUrl = "  github.com/feice11/mochi  ")

        assertFalse(state.isVisible)
        assertEquals("https://github.com/feice11/mochi", state.currentUrl)
        assertEquals("github.com", state.displayHost)
        assertEquals(MochiBrowserSecurity.Https, state.security)

        state.loadUrl("https://www.github.com/feice11")
        assertEquals("github.com", state.displayHost)
        assertEquals(MochiBrowserSecurity.Https, state.security)

        state.loadUrl("http://www.example.com:8080/path?q=1")
        assertEquals("http://www.example.com:8080/path?q=1", state.currentUrl)
        assertEquals("example.com", state.displayHost)
        assertEquals(MochiBrowserSecurity.Cleartext, state.security)

        state.onSslError("https://expired.badssl.com/")
        assertEquals(MochiBrowserSecurity.Untrusted, state.security)

        state.openHtml("<html><body>隐私政策</body></html>", title = "隐私政策")
        assertTrue(state.isVisible)
        assertEquals("隐私政策", state.displayHost)
        assertEquals(MochiBrowserSecurity.Internal, state.security)

        state.loadHtml("<html><body>无标题内联页</body></html>")
        assertEquals("网页", state.displayHost)
        assertEquals(MochiBrowserSecurity.Internal, state.security)

        assertEquals("网页", extractBrowserDisplayHost("about:blank", "", isInlineContent = false))
        assertEquals("预览文档", extractBrowserDisplayHost("data:text/html,hi", "预览文档", isInlineContent = false))
        assertEquals("说明", extractBrowserDisplayHost("https://mochi.local/doc", "说明", isInlineContent = false))

        val errA = MochiBrowserError(-2, "连接失败", "https://example.com")
        val errB = MochiBrowserError(-2, "连接失败", "https://example.com")
        assertEquals(errA, errB)
        assertEquals(errA.hashCode(), errB.hashCode())
    }

    @Test
    fun intentUriSanitizationStripsPrivilegeEscalationFieldsAndExtractsSafeFallback() {
        val maliciousIntentUri =
            "intent://scan/#Intent;" +
                "scheme=zxing;" +
                "package=com.google.zxing.client.android;" +
                "component=ui.feice.mochi/.InternalDebugActivity;" +
                "launchFlags=0x000000c3;" +
                "S.browser_fallback_url=https%3A%2F%2Fmochi.example.com%2Fdownload;" +
                "SEL;component=ui.feice.mochi/.HiddenSelectorActivity;" +
                "end"

        val sanitized = sanitizeIntentUri(maliciousIntentUri)
        assertNotNull(sanitized)
        sanitized!!

        assertNull("显式 component 必须被置空", sanitized.intent.component)
        assertNull("嵌套 selector 必须被清空", sanitized.intent.selector)
        assertNull("clipData 必须为空", sanitized.intent.clipData)
        assertTrue(sanitized.intent.categories.contains(Intent.CATEGORY_BROWSABLE))
        assertEquals(0, sanitized.intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals(0, sanitized.intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertEquals(0, sanitized.intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        assertEquals(0, sanitized.intent.flags and Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
        assertEquals("https://mochi.example.com/download", sanitized.fallbackUrl)
        assertFalse(sanitized.intent.hasExtra("browser_fallback_url"))

        // 非 http/https 的危险 fallback_url 必须被丢弃
        val xssFallbackUri =
            "intent://open/#Intent;scheme=myapp;S.browser_fallback_url=javascript%3Aalert(1);end"
        val sanitizedXss = sanitizeIntentUri(xssFallbackUri)
        assertNotNull(sanitizedXss)
        assertNull(sanitizedXss!!.fallbackUrl)
    }

    @Test
    fun evaluateUrlOverrideBlocksDangerousSchemesAndSilentRedirectHijacking() {
        assertEquals(
            BrowserUrlDecision.LoadInWebView,
            evaluateUrlOverride("https://developer.android.com", isForMainFrame = true, hasGesture = false, isRedirect = true),
        )
        assertEquals(
            BrowserUrlDecision.LoadInWebView,
            evaluateUrlOverride("http://example.com", isForMainFrame = true, hasGesture = true, isRedirect = false),
        )

        // 危险本地与脚本协议一律阻断
        for (blocked in listOf("file:///etc/hosts", "content://media/external/images", "javascript:alert(1)")) {
            assertEquals(
                BrowserUrlDecision.BlockSilently,
                evaluateUrlOverride(blocked, isForMainFrame = true, hasGesture = true, isRedirect = false),
            )
        }

        val intentWithFallback =
            "intent://detail/42#Intent;scheme=shopapp;S.browser_fallback_url=https%3A%2F%2Fshop.example.com%2F42;end"

        // 无用户手势或服务端自动重定向时，严禁拉起外部应用，主框架回退至安全网页
        assertEquals(
            BrowserUrlDecision.LoadFallbackUrl("https://shop.example.com/42"),
            evaluateUrlOverride(intentWithFallback, isForMainFrame = true, hasGesture = false, isRedirect = false),
        )
        assertEquals(
            BrowserUrlDecision.LoadFallbackUrl("https://shop.example.com/42"),
            evaluateUrlOverride(intentWithFallback, isForMainFrame = true, hasGesture = true, isRedirect = true),
        )
        assertEquals(
            BrowserUrlDecision.BlockSilently,
            evaluateUrlOverride("weixin://dl/business", isForMainFrame = true, hasGesture = false, isRedirect = false),
        )
        assertEquals(
            BrowserUrlDecision.BlockSilently,
            evaluateUrlOverride(intentWithFallback, isForMainFrame = false, hasGesture = true, isRedirect = false),
        )

        // 主框架 + 真实用户手势 + 非重定向才允许进入外部应用策略
        val userDecision = evaluateUrlOverride(
            rawUrl = intentWithFallback,
            isForMainFrame = true,
            hasGesture = true,
            isRedirect = false,
        )
        assertTrue(userDecision is BrowserUrlDecision.HandleExternal)
    }

    @Test
    fun provideMochiBrowserUriHandlerRoutesWebLinksToSheetAndDelegatesOtherSchemes() {
        val delegated = ArrayList<String>()
        val parentHandler = object : UriHandler {
            override fun openUri(uri: String) {
                delegated += uri
            }
        }
        lateinit var browserState: MochiBrowserState
        lateinit var activeHandler: UriHandler

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalUriHandler provides parentHandler) {
                    browserState = rememberMochiBrowserState()
                    ProvideMochiBrowserUriHandler(browserState) {
                        activeHandler = LocalUriHandler.current
                    }
                }
            }
        }
        rule.waitForIdle()

        rule.runOnIdle { activeHandler.openUri("https://www.apple.com/cn/") }
        assertTrue(browserState.isVisible)
        assertEquals("https://www.apple.com/cn/", browserState.currentUrl)
        assertEquals("apple.com", browserState.displayHost)
        assertTrue(delegated.isEmpty())

        rule.runOnIdle { activeHandler.openUri("mailto:team@example.com") }
        assertEquals(listOf("mailto:team@example.com"), delegated)
        assertEquals("https://www.apple.com/cn/", browserState.currentUrl)
    }

    @Test
    fun browserSheetRendersUnderGlassAndNavigatesHistoryBeforeDismissingOnBack() {
        lateinit var browserState: MochiBrowserState
        lateinit var backDispatcher: OnBackPressedDispatcher
        var dismissedCount = 0

        rule.mainClock.autoAdvance = false
        try {
            rule.setContent {
                MochiTheme(
                    colors = darkColorScheme(),
                    systemBarAppearance = false,
                    materials = mochiGlassMaterials(),
                ) {
                    backDispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
                    browserState = rememberMochiBrowserState(
                        detents = persistentListOf(
                            MochiSheetDetent.Medium,
                            MochiSheetDetent.Large,
                        ),
                        initialDetent = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize().mochiSheetBackdrop(browserState.sheetState)) {
                        Text("宿主页面")
                    }
                    MochiBrowserSheet(
                        state = browserState,
                        onDismiss = { dismissedCount++ },
                        behavior = MochiBrowserDefaults.behavior(dismissStyle = MochiBrowserDismissStyle.Done),
                    )
                }
            }
            rule.mainClock.advanceTimeBy(48L)
            rule.waitForIdle()

            rule.runOnIdle { browserState.open("https://www.github.com/feice11") }
            repeat(45) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }

            assertTrue(browserState.isVisible)
            rule.onNodeWithText("github.com").assertExists()
            rule.onNodeWithText("完成").assertExists()

            // 模拟网页产生后退历史：第一次系统返回必须优先退网页历史，不关闭面板
            rule.runOnIdle { browserState.canGoBack = true }
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()

            rule.runOnIdle { backDispatcher.onBackPressed() }
            repeat(5) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertFalse("首次返回应消费网页后退栈", browserState.canGoBack)
            assertTrue("网页可后退时返回不得关闭面板", browserState.isVisible)
            assertEquals(0, dismissedCount)

            // 主框架错误空状态展示与重试恢复
            rule.runOnIdle {
                browserState.onMainFrameError(
                    MochiBrowserError(code = -2, description = "网络连接已断开", failingUrl = browserState.currentUrl),
                )
            }
            repeat(15) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            rule.onNodeWithText("无法打开页面").assertExists()
            rule.onNodeWithText("网络连接已断开").assertExists()
            rule.onNodeWithText("重试").performClick()
            repeat(5) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertNull("点击重试后应清空错误状态", browserState.lastError)

            // 历史栈已到底：再次系统返回应关闭外层 MochiSheet
            rule.runOnIdle { backDispatcher.onBackPressed() }
            repeat(90) {
                rule.mainClock.advanceTimeBy(16L)
                rule.waitForIdle()
            }
            assertFalse("无网页后退栈时返回应关闭面板", browserState.isVisible)
            assertFalse(browserState.sheetState.composed)
            assertEquals(1, dismissedCount)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
