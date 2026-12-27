// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.GlassSources
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.rememberUnderTintBackdrop
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle

/** 面板浏览器顶栏左上角关闭按钮的样式 */
public enum class MochiBrowserDismissStyle {
    /** 圆形的关闭图标。 */
    Close,

    /** 「完成」文字按钮。 */
    Done,
}

/** 网页触发外部应用或自定义协议链接时的处理策略 */
public enum class MochiBrowserExternalPolicy {
    /** 先询问用户，再打开其他应用。 */
    Ask,

    /** 用户点击链接时直接打开其他应用，网页自动跳转时不会打开。 */
    Allow,

    /** 不打开其他应用。链接提供了备用网页时，在浏览器里打开它。 */
    Block,
}

/** 当前网页连接的安全状态 */
public enum class MochiBrowserSecurity {
    /** 使用 HTTPS 的加密连接。 */
    Https,

    /** 没有加密的 HTTP 连接。 */
    Cleartext,

    /** 证书无效或不受信任。 */
    Untrusted,

    /** 应用提供的 HTML 或空白页，不来自网络。 */
    Internal,
}

/**
 * 网页主框架加载失败信息。
 *
 * @property code 系统 `WebViewClient` 错误码
 * @property description 面向用户展示的失败原因说明
 * @property failingUrl 加载失败的目标地址
 */
@Immutable
public class MochiBrowserError(public val code: Int, public val description: String, public val failingUrl: String) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiBrowserError) return false
        return code == other.code && description == other.description && failingUrl == other.failingUrl
    }

    override fun hashCode(): Int {
        var result = code
        result = 31 * result + description.hashCode()
        result = 31 * result + failingUrl.hashCode()
        return result
    }

    override fun toString(): String = "MochiBrowserError(code=$code, description=$description, failingUrl=$failingUrl)"
}

/**
 * 面板浏览器的配色令牌。
 *
 * @property container 面板与网页画布的不透明底色
 * @property topBar 顶栏背景色
 * @property title 顶栏域名与标题文字颜色
 * @property securityIcon 加密锁与内联地球图标颜色
 * @property warningIcon 明文或证书异常警告图标颜色
 * @property progress 顶栏加载进度条颜色
 * @property divider 顶栏底部分隔细线颜色
 * @property bottomEdge 底栏背后的滚动渐隐底色；透明表示不绘制渐隐遮罩
 */
@Immutable
public class MochiBrowserColors(
    /** 面板底色。 */
    public val container: Color,
    /** 顶部地址栏的底色。 */
    public val topBar: Color,
    /** 网页标题的颜色。 */
    public val title: Color,
    /** 连接安全时图标的颜色。 */
    public val securityIcon: Color,
    /** 连接不安全时图标的颜色。 */
    public val warningIcon: Color,
    /** 加载进度条的颜色。 */
    public val progress: Color,
    /** 地址栏下方分隔线的颜色。 */
    public val divider: Color,
    /** 底部工具栏背后渐隐区域的颜色。 */
    public val bottomEdge: Color,
) {
    /** 复制一份配色，只替换传入的几项。 */
    public fun copy(
        container: Color = this.container,
        topBar: Color = this.topBar,
        title: Color = this.title,
        securityIcon: Color = this.securityIcon,
        warningIcon: Color = this.warningIcon,
        progress: Color = this.progress,
        divider: Color = this.divider,
        bottomEdge: Color = this.bottomEdge,
    ): MochiBrowserColors = MochiBrowserColors(
        container = container,
        topBar = topBar,
        title = title,
        securityIcon = securityIcon,
        warningIcon = warningIcon,
        progress = progress,
        divider = divider,
        bottomEdge = bottomEdge,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiBrowserColors) return false
        return container == other.container &&
            topBar == other.topBar &&
            title == other.title &&
            securityIcon == other.securityIcon &&
            warningIcon == other.warningIcon &&
            progress == other.progress &&
            divider == other.divider &&
            bottomEdge == other.bottomEdge
    }

    override fun hashCode(): Int {
        var result = container.hashCode()
        result = 31 * result + topBar.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + securityIcon.hashCode()
        result = 31 * result + warningIcon.hashCode()
        result = 31 * result + progress.hashCode()
        result = 31 * result + divider.hashCode()
        result = 31 * result + bottomEdge.hashCode()
        return result
    }

    override fun toString(): String = "MochiBrowserColors(container=$container, topBar=$topBar, title=$title, " +
        "securityIcon=$securityIcon, warningIcon=$warningIcon, progress=$progress, " +
        "divider=$divider, bottomEdge=$bottomEdge)"
}

/**
 * 面板浏览器的交互与内核能力配置。
 *
 * @property dismissStyle 顶栏左上角关闭按钮样式
 * @property externalPolicy 外部协议与深链拉起策略
 * @property showBottomBar 是否显示底部浮动工具栏
 * @property collapseBarsOnScroll 向下滚动网页时是否自动收起底栏
 * @property grabber 是否显示面板顶部拖拽指示条
 * @property hideNavigationBar 半屏悬浮时是否自动隐藏系统导航栏
 * @property javaScriptEnabled 是否启用网页 JavaScript
 * @property domStorageEnabled 是否启用网页 DOM Storage
 * @property supportZoom 是否支持双指缩放网页
 */
@Immutable
public class MochiBrowserBehavior(
    /** 关闭按钮的样式。 */
    public val dismissStyle: MochiBrowserDismissStyle = MochiBrowserDismissStyle.Close,
    /** 网页要打开其他应用时如何处理，例如电话或应用商店链接。 */
    public val externalPolicy: MochiBrowserExternalPolicy = MochiBrowserExternalPolicy.Ask,
    /** 是否显示底部工具栏。 */
    public val showBottomBar: Boolean = true,
    /** 向下滚动网页时是否收起上下两栏。 */
    public val collapseBarsOnScroll: Boolean = true,
    /** 是否在面板顶部显示拖动用的短横条。 */
    public val grabber: Boolean = true,
    /** 面板停在半屏时，是否暂时隐藏系统导航栏。 */
    public val hideNavigationBar: Boolean = true,
    /** 是否允许网页运行 JavaScript。 */
    public val javaScriptEnabled: Boolean = true,
    /** 是否允许网页使用本地存储。许多网站登录时需要它。 */
    public val domStorageEnabled: Boolean = true,
    /** 是否允许双指缩放网页。 */
    public val supportZoom: Boolean = true,
) {
    /** 复制一份行为设置，只替换传入的几项。 */
    public fun copy(
        dismissStyle: MochiBrowserDismissStyle = this.dismissStyle,
        externalPolicy: MochiBrowserExternalPolicy = this.externalPolicy,
        showBottomBar: Boolean = this.showBottomBar,
        collapseBarsOnScroll: Boolean = this.collapseBarsOnScroll,
        grabber: Boolean = this.grabber,
        hideNavigationBar: Boolean = this.hideNavigationBar,
        javaScriptEnabled: Boolean = this.javaScriptEnabled,
        domStorageEnabled: Boolean = this.domStorageEnabled,
        supportZoom: Boolean = this.supportZoom,
    ): MochiBrowserBehavior = MochiBrowserBehavior(
        dismissStyle = dismissStyle,
        externalPolicy = externalPolicy,
        showBottomBar = showBottomBar,
        collapseBarsOnScroll = collapseBarsOnScroll,
        grabber = grabber,
        hideNavigationBar = hideNavigationBar,
        javaScriptEnabled = javaScriptEnabled,
        domStorageEnabled = domStorageEnabled,
        supportZoom = supportZoom,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiBrowserBehavior) return false
        return dismissStyle == other.dismissStyle &&
            externalPolicy == other.externalPolicy &&
            showBottomBar == other.showBottomBar &&
            collapseBarsOnScroll == other.collapseBarsOnScroll &&
            grabber == other.grabber &&
            hideNavigationBar == other.hideNavigationBar &&
            javaScriptEnabled == other.javaScriptEnabled &&
            domStorageEnabled == other.domStorageEnabled &&
            supportZoom == other.supportZoom
    }

    override fun hashCode(): Int {
        var result = dismissStyle.hashCode()
        result = 31 * result + externalPolicy.hashCode()
        result = 31 * result + showBottomBar.hashCode()
        result = 31 * result + collapseBarsOnScroll.hashCode()
        result = 31 * result + grabber.hashCode()
        result = 31 * result + hideNavigationBar.hashCode()
        result = 31 * result + javaScriptEnabled.hashCode()
        result = 31 * result + domStorageEnabled.hashCode()
        result = 31 * result + supportZoom.hashCode()
        return result
    }

    override fun toString(): String = "MochiBrowserBehavior(dismissStyle=$dismissStyle, externalPolicy=$externalPolicy, " +
        "showBottomBar=$showBottomBar, collapseBarsOnScroll=$collapseBarsOnScroll, " +
        "grabber=$grabber, hideNavigationBar=$hideNavigationBar, " +
        "javaScriptEnabled=$javaScriptEnabled, domStorageEnabled=$domStorageEnabled, " +
        "supportZoom=$supportZoom)"
}

/** 面板浏览器的默认尺寸、颜色与行为工厂 */
public object MochiBrowserDefaults {
    /** 顶栏底部加载进度条高度 */
    public val ProgressHeight: Dp = 2.5.dp

    /** 独立模式下的顶栏最小高度 */
    public val HeaderHeight: Dp = 56.dp

    /** 创建浏览器面板的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.run {
            if (isDark) surfaceContainerLow else surfaceContainerLowest
        },
        topBar: Color = container,
        title: Color = MochiTheme.colorScheme.onSurface,
        securityIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        warningIcon: Color = MochiTheme.colorScheme.error,
        progress: Color = MochiTheme.colorScheme.primary,
        divider: Color = MochiTheme.colorScheme.outlineVariant,
        bottomEdge: Color = Color.Transparent,
    ): MochiBrowserColors = remember(
        container,
        topBar,
        title,
        securityIcon,
        warningIcon,
        progress,
        divider,
        bottomEdge,
    ) {
        MochiBrowserColors(container, topBar, title, securityIcon, warningIcon, progress, divider, bottomEdge)
    }

    /** 创建浏览器面板的行为设置。每一项的含义见 [MochiBrowserBehavior] 的同名属性。 */
    public fun behavior(
        dismissStyle: MochiBrowserDismissStyle = MochiBrowserDismissStyle.Close,
        externalPolicy: MochiBrowserExternalPolicy = MochiBrowserExternalPolicy.Ask,
        showBottomBar: Boolean = true,
        collapseBarsOnScroll: Boolean = true,
        grabber: Boolean = true,
        hideNavigationBar: Boolean = true,
        javaScriptEnabled: Boolean = true,
        domStorageEnabled: Boolean = true,
        supportZoom: Boolean = true,
    ): MochiBrowserBehavior = MochiBrowserBehavior(
        dismissStyle = dismissStyle,
        externalPolicy = externalPolicy,
        showBottomBar = showBottomBar,
        collapseBarsOnScroll = collapseBarsOnScroll,
        grabber = grabber,
        hideNavigationBar = hideNavigationBar,
        javaScriptEnabled = javaScriptEnabled,
        domStorageEnabled = domStorageEnabled,
        supportZoom = supportZoom,
    )
}

internal class SanitizedExternalIntent(val intent: Intent, val uri: Uri, val fallbackUrl: String?)

internal sealed interface BrowserUrlDecision {
    data object LoadInWebView : BrowserUrlDecision
    data object BlockSilently : BrowserUrlDecision
    data class LoadFallbackUrl(val fallbackUrl: String) : BrowserUrlDecision
    data class HandleExternal(val target: SanitizedExternalIntent) : BrowserUrlDecision
}

internal fun sanitizeIntentUri(rawUrl: String): SanitizedExternalIntent? {
    val parsed = runCatching { Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return null
    val rawFallback = runCatching { parsed.getStringExtra("browser_fallback_url") }.getOrNull()
    parsed.removeExtra("browser_fallback_url")
    val safeFallback = rawFallback?.trim()?.takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    }
    parsed.addCategory(Intent.CATEGORY_BROWSABLE)
    parsed.component = null
    parsed.selector = null
    parsed.clipData = null
    val grantMask = Intent.FLAG_GRANT_READ_URI_PERMISSION or
        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
    parsed.flags = parsed.flags and grantMask.inv()
    return SanitizedExternalIntent(parsed, parsed.data ?: Uri.parse(rawUrl), safeFallback)
}

internal fun evaluateUrlOverride(rawUrl: String?, isForMainFrame: Boolean, hasGesture: Boolean, isRedirect: Boolean): BrowserUrlDecision {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return BrowserUrlDecision.BlockSilently
    return when (extractSchemeLowercase(trimmed)) {
        "http", "https", "about", "data", "blob" -> BrowserUrlDecision.LoadInWebView

        "file", "content", "javascript", "" -> BrowserUrlDecision.BlockSilently

        "intent" -> {
            val sanitized = sanitizeIntentUri(trimmed) ?: return BrowserUrlDecision.BlockSilently
            if (!isForMainFrame) {
                BrowserUrlDecision.BlockSilently
            } else if (!hasGesture || isRedirect) {
                sanitized.fallbackUrl?.let(BrowserUrlDecision::LoadFallbackUrl) ?: BrowserUrlDecision.BlockSilently
            } else {
                BrowserUrlDecision.HandleExternal(sanitized)
            }
        }

        else -> {
            if (!isForMainFrame || !hasGesture || isRedirect) return BrowserUrlDecision.BlockSilently
            val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return BrowserUrlDecision.BlockSilently
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                component = null
                selector = null
                clipData = null
            }
            BrowserUrlDecision.HandleExternal(SanitizedExternalIntent(intent, uri, fallbackUrl = null))
        }
    }
}

private fun extractSchemeLowercase(url: String): String {
    val idx = url.indexOf(':')
    if (idx <= 0) return ""
    for (i in 0 until idx) {
        val c = url[i]
        val valid = (c in 'a'..'z') || (c in 'A'..'Z') ||
            (i > 0 && ((c in '0'..'9') || c == '+' || c == '-' || c == '.'))
        if (!valid) return ""
    }
    return url.substring(0, idx).lowercase(Locale.ROOT)
}

internal class BrowserCustomViewSession(val view: View, val callback: WebChromeClient.CustomViewCallback?)

internal fun parseFileChooserUris(resultCode: Int, data: Intent?): Array<Uri>? {
    if (resultCode != Activity.RESULT_OK || data == null) return null
    val clip = data.clipData
    if (clip != null && clip.itemCount > 0) {
        val list = ArrayList<Uri>(clip.itemCount)
        for (i in 0 until clip.itemCount) clip.getItemAt(i)?.uri?.let(list::add)
        if (list.isNotEmpty()) return list.toTypedArray()
    }
    return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
}

internal fun formatWebErrorDescription(code: Int, raw: String?): String {
    val clean = raw?.trim().orEmpty()
    if (clean.isNotEmpty() && !clean.startsWith("net::", ignoreCase = true)) return clean
    return when (code) {
        WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT -> "无法连接到服务器，请检查网络连接或网址是否正确。"
        WebViewClient.ERROR_TIMEOUT -> "服务器响应超时，请稍后重试。"
        WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "无法建立安全的加密连接。"
        else -> clean.ifEmpty { "加载网页时发生网络错误，请稍后重试。" }
    }
}

internal fun teardownTempWebView(temp: WebView) {
    temp.stopLoading()
    temp.webViewClient = WebViewClient()
    temp.destroy()
}

internal class BrowserChrome(
    private val state: MochiBrowserState,
    private val popupWebViews: MutableList<WebView>,
    private val fileCallbackHolder: Array<ValueCallback<Array<Uri>>?>,
    private val launchFileChooser: (Intent) -> Boolean,
    private val activeCustom: Array<BrowserCustomViewSession?>,
    private val onExternal: (SanitizedExternalIntent) -> Unit,
    private val onCustomView: (BrowserCustomViewSession?) -> Unit,
    private val onProgressMilestone: ((Int) -> Unit)? = null,
) : WebChromeClient() {
    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        state.onProgressUpdated(newProgress)
        onProgressMilestone?.invoke(newProgress)
    }
    override fun onReceivedTitle(view: WebView?, title: String?) = state.onTitleChanged(title)

    override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
        if (!isUserGesture || view == null || resultMsg == null) return false
        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
        val temp = WebView(view.context)
        popupWebViews.add(temp)
        var routed = false
        fun finishRoute(url: String?) {
            if (routed) return
            val target = url?.trim().orEmpty()
            if (target.isEmpty() || target.equals("about:blank", ignoreCase = true)) return
            routed = true
            temp.stopLoading()
            when (val d = evaluateUrlOverride(target, isForMainFrame = true, hasGesture = true, isRedirect = false)) {
                BrowserUrlDecision.LoadInWebView -> state.loadUrl(target)
                is BrowserUrlDecision.LoadFallbackUrl -> state.loadUrl(d.fallbackUrl)
                is BrowserUrlDecision.HandleExternal -> onExternal(d.target)
                BrowserUrlDecision.BlockSilently -> Unit
            }
            view.post {
                popupWebViews.remove(temp)
                teardownTempWebView(temp)
            }
        }
        temp.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                finishRoute(request?.url?.toString())
                return true
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(v: WebView?, url: String?): Boolean {
                finishRoute(url)
                return true
            }

            override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) = finishRoute(url)
        }
        view.postDelayed({
            if (!routed) {
                routed = true
                popupWebViews.remove(temp)
                teardownTempWebView(temp)
            }
        }, 5_000L)
        transport.webView = temp
        resultMsg.sendToTarget()
        return true
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
    ): Boolean {
        if (filePathCallback == null) return false
        fileCallbackHolder[0]?.onReceiveValue(null)
        fileCallbackHolder[0] = filePathCallback
        val intent = runCatching { fileChooserParams?.createIntent() }.getOrNull()
            ?: Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        if (!launchFileChooser(intent)) {
            fileCallbackHolder[0] = null
            filePathCallback.onReceiveValue(null)
            return false
        }
        return true
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null) {
            callback?.onCustomViewHidden()
            return
        }
        activeCustom[0]?.callback?.onCustomViewHidden()
        val session = BrowserCustomViewSession(view, callback)
        activeCustom[0] = session
        onCustomView(session)
    }

    override fun onHideCustomView() {
        activeCustom[0] = null
        onCustomView(null)
    }
}

@Composable
internal fun resolveOpaqueBrowserSurface(container: Color): Color {
    val cs = MochiTheme.colorScheme
    val fallback = if (cs.isDark) cs.surfaceContainerLow else cs.surfaceContainerLowest
    return if (container.alpha >= 1f) container else container.compositeOver(fallback)
}

@Composable
internal fun rememberBrowserWebBackdropController(
    solidSurface: Color,
    topBarColor: Color,
    enabled: Boolean,
    hasError: Boolean,
    isFullscreen: Boolean,
): BrowserWebBackdropController {
    val backdrop = rememberMochiBackdrop(solidSurface)
    val ctl = remember(backdrop) { BrowserWebBackdropController(backdrop, solidSurface, topBarColor) }
    SideEffect { ctl.updateEnvironment(solidSurface, topBarColor, enabled, hasError, isFullscreen) }
    DisposableEffect(ctl) { onDispose { ctl.dispose() } }
    return ctl
}

@Composable
internal fun rememberBrowserTopBarGlassSources(
    backdropController: BrowserWebBackdropController,
    topBarSurface: Color,
    topBarBlurs: Boolean,
    edgeProgress: () -> Float,
): GlassSources {
    val parentSources = LocalGlassSources.current
    if (!glassOn(GlassRole.Control)) return parentSources
    val edge = MochiTheme.materials.scrollEdge
    val dark = MochiTheme.colorScheme.isDark
    val maxTintAlpha = remember(edge, topBarBlurs) {
        when {
            !topBarBlurs -> 0.88f
            edge?.style == MochiTopBarStyle.GradientBlur -> 0.65f
            else -> 0.72f
        }
    }
    val tintScale = remember(edge, dark, topBarBlurs, maxTintAlpha) {
        if (!topBarBlurs) {
            0.88f
        } else {
            val fill = edge?.let { if (dark) it.fillDark else it.fill } ?: 1f
            val scaled = if (edge?.style == MochiTopBarStyle.GradientBlur) fill * 0.8f else fill
            scaled.coerceAtMost(maxTintAlpha)
        }
    }
    val currentTopColor by rememberUpdatedState(topBarSurface)
    val currentTintScale by rememberUpdatedState(tintScale)
    val currentMaxAlpha by rememberUpdatedState(maxTintAlpha)
    val tintedLayer = rememberUnderTintBackdrop(backdropController.backdrop.layer) {
        val a = (edgeProgress() * currentTintScale).coerceIn(0f, currentMaxAlpha)
        if (a <= 0.001f) Color.Unspecified else currentTopColor.copy(alpha = currentTopColor.alpha * a)
    }
    val barSource = remember(tintedLayer) { GlassSource(tintedLayer, tintedLayer) }
    return remember(parentSources, barSource) { parentSources.copy(bar = barSource) }
}
