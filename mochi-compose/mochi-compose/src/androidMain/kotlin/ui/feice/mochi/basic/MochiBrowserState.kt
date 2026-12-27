// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * 创建并记住浏览器面板的状态，用来打开网址、前进后退和关闭面板。
 *
 * @param initialUrl 一开始加载的网址。传 `null` 时等待调用 [MochiBrowserState.open]。
 * @param detents 面板可以停留的高度，默认只有全屏。
 * @param initialDetent 打开时先停在哪一档。
 */
@Composable
public fun rememberMochiBrowserState(
    initialUrl: String? = null,
    detents: ImmutableList<MochiSheetDetent> = persistentListOf(MochiSheetDetent.Large),
    initialDetent: MochiSheetDetent = detents.firstOrNull() ?: MochiSheetDetent.Large,
): MochiBrowserState = remember { MochiBrowserState(MochiSheetState(detents, initialDetent), initialUrl) }

/**
 * 让 [content] 里的网页链接在应用内的浏览器面板中打开。
 * `http` 和 `https` 链接交给 [state]，邮件、电话等其他链接仍由系统处理。
 *
 * @param state 用来打开链接的浏览器状态，需要同时放置 [MochiBrowserSheet]。
 */
@Composable
public fun ProvideMochiBrowserUriHandler(state: MochiBrowserState, content: @Composable () -> Unit) {
    val parent = LocalUriHandler.current
    val handler = remember(state, parent) {
        object : UriHandler {
            override fun openUri(uri: String) {
                val trimmed = uri.trim()
                if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                    state.open(trimmed)
                } else {
                    try {
                        parent.openUri(uri)
                    } catch (_: ActivityNotFoundException) {
                        // 无外部协议处理应用时静默忽略
                    }
                }
            }
        }
    }
    CompositionLocalProvider(LocalUriHandler provides handler, content = content)
}

/**
 * 内置浏览器的状态，用来打开网页、后退和关闭面板。用 [rememberMochiBrowserState] 创建，传给 [MochiBrowserSheet]。
 *
 * @property sheetState 浏览器所在面板的状态。
 */
@Stable
public class MochiBrowserState(public val sheetState: MochiSheetState, initialUrl: String? = null) {
    internal var webView: WebView? = null
        private set

    private var defaultUserAgent: String? = null
    private var activeRequest: BrowserLoadRequest? = null
    private var pendingRequest: BrowserLoadRequest? = null
    private var isInlineContent by mutableStateOf(false)
    private var inlineTitle: String? = null
    private var untrustedHost: String? = null

    internal var loadSeq by mutableIntStateOf(0)
        private set

    internal var webScrollYPx by mutableIntStateOf(0)

    /** 面板是否处于可见状态 */
    public val isVisible: Boolean get() = sheetState.isVisible

    /** 当前网页的完整地址。 */
    public var currentUrl: String by mutableStateOf("")
        internal set

    /** 当前网页的标题。 */
    public var pageTitle: String by mutableStateOf("")
        internal set

    private val displayHostState = derivedStateOf {
        extractBrowserDisplayHost(currentUrl, pageTitle, isInlineContent)
    }

    /** 顶栏展示用的精简域名（自动剥离 `www.`，内联或本地页面回退为标题或「网页」） */
    public val displayHost: String get() = displayHostState.value

    /** 加载进度（`0f..1f`） */
    public var progress: Float by mutableFloatStateOf(0f)
        internal set

    /** 网页是否正在加载。 */
    public var isLoading: Boolean by mutableStateOf(false)
        internal set

    /** 是否可以后退到上一页历史 */
    public var canGoBack: Boolean by mutableStateOf(false)
        internal set

    /** 是否可以前进到下一个网页。 */
    public var canGoForward: Boolean by mutableStateOf(false)
        internal set

    /** 当前连接的安全级别 */
    public var security: MochiBrowserSecurity by mutableStateOf(MochiBrowserSecurity.Internal)
        internal set

    /** 是否启用桌面版网站 User-Agent 与宽视口模式 */
    public var desktopMode: Boolean by mutableStateOf(false)
        internal set

    /** 最近一次主框架加载错误；正常加载或重试时清空为 `null` */
    public var lastError: MochiBrowserError? by mutableStateOf(null)
        internal set

    internal val isHttpOrHttps: Boolean
        get() = currentUrl.startsWith("https://", ignoreCase = true) || currentUrl.startsWith("http://", ignoreCase = true)

    init {
        if (!initialUrl.isNullOrBlank()) loadUrl(initialUrl)
    }

    /** 规范化目标网址、发起加载并展开浏览器面板 */
    public fun open(url: String) {
        if (url.isNotBlank()) loadUrl(url)
        sheetState.show()
    }

    /**
     * 打开面板并显示一段 HTML。适合没有网址的内容，例如应用内的许可说明。
     *
     * @param html 要显示的 HTML 文本。
     * @param baseUrl HTML 里的相对链接以它为基准。
     * @param title 标题栏显示的文字。传 `null` 时使用 HTML 自带的标题。
     */
    public fun openHtml(html: String, baseUrl: String = DefaultInlineBaseUrl, title: String? = null) {
        loadHtml(html = html, baseUrl = baseUrl, title = title)
        sheetState.show()
    }

    /** 关闭浏览器面板。 */
    public fun dismiss() {
        sheetState.hide()
    }

    /** 在当前浏览器实例中加载指定网址（裸域名自动补全 `https://`） */
    public fun loadUrl(url: String) {
        val normalized = normalizeBrowserUrl(url)
        if (normalized.isEmpty()) return
        lastError = null
        untrustedHost = null
        isInlineContent = false
        inlineTitle = null
        webScrollYPx = 0
        currentUrl = normalized
        security = resolveBrowserSecurity(normalized, isInlineContent = false, untrusted = false)
        isLoading = true
        progress = InitialLoadProgress
        loadSeq++
        dispatchOrEnqueue(BrowserLoadRequest.Url(normalized))
    }

    /**
     * 在已经打开的浏览器里改为显示一段 HTML，不改变面板的开关状态。
     *
     * @param html 要显示的 HTML 文本。
     * @param baseUrl HTML 里的相对链接以它为基准。
     * @param title 标题栏显示的文字。传 `null` 时使用 HTML 自带的标题。
     */
    public fun loadHtml(html: String, baseUrl: String = DefaultInlineBaseUrl, title: String? = null) {
        val resolvedBase = baseUrl.trim().ifEmpty { DefaultInlineBaseUrl }
        lastError = null
        untrustedHost = null
        isInlineContent = true
        inlineTitle = title
        pageTitle = title.orEmpty()
        webScrollYPx = 0
        currentUrl = resolvedBase
        security = MochiBrowserSecurity.Internal
        isLoading = true
        progress = InitialLoadProgress
        loadSeq++
        dispatchOrEnqueue(BrowserLoadRequest.Html(html, resolvedBase, title))
    }

    private fun dispatchOrEnqueue(req: BrowserLoadRequest) {
        activeRequest = req
        val view = webView
        if (view != null) {
            pendingRequest = null
            executeRequest(view, req)
        } else {
            pendingRequest = req
        }
    }

    /** 后退一页网页历史；成功触发后退返回 `true`，无历史可退返回 `false` */
    public fun goBack(): Boolean {
        val view = webView
        if (view != null && view.canGoBack()) {
            lastError = null
            view.goBack()
            syncNavigationState(view, view.url)
            return true
        }
        if (!canGoBack) return false
        lastError = null
        view?.goBack()
        canGoBack = view?.canGoBack() ?: false
        canGoForward = view?.canGoForward() ?: true
        return true
    }

    /** 前进一页网页历史；成功触发前进返回 `true`，无历史可进返回 `false` */
    public fun goForward(): Boolean {
        val view = webView
        if (view != null && view.canGoForward()) {
            lastError = null
            view.goForward()
            syncNavigationState(view, view.url)
            return true
        }
        if (!canGoForward) return false
        lastError = null
        view?.goForward()
        canGoForward = view?.canGoForward() ?: false
        canGoBack = view?.canGoBack() ?: true
        return true
    }

    /** 重新加载当前网页。 */
    public fun reload() {
        lastError = null
        untrustedHost = null
        isLoading = true
        progress = InitialLoadProgress
        loadSeq++
        val view = webView
        val req = activeRequest
        if (view != null) {
            when {
                req is BrowserLoadRequest.Html && isInlineContent -> executeRequest(view, req)
                !view.url.isNullOrEmpty() -> view.reload()
                req != null -> executeRequest(view, req)
                currentUrl.isNotEmpty() -> view.loadUrl(currentUrl)
                else -> resetIdleProgress()
            }
        } else if (req != null) {
            pendingRequest = req
        } else {
            resetIdleProgress()
        }
    }

    private fun resetIdleProgress() {
        isLoading = false
        progress = 0f
    }

    /** 停止当前正在进行的页面加载 */
    public fun stopLoading() {
        webView?.stopLoading()
        isLoading = false
        progress = 1f
    }

    /** 切换桌面版与移动版网站模式并刷新当前页面 */
    public fun toggleDesktopMode() {
        desktopMode = !desktopMode
        webView?.let(::applyDesktopMode)
        if (currentUrl.isNotEmpty() || activeRequest != null) reload()
    }

    internal fun attachWebView(view: WebView) {
        webView = view
        if (defaultUserAgent == null) {
            defaultUserAgent = runCatching { view.settings.userAgentString }.getOrNull()
        }
        applyDesktopMode(view)
        val req = pendingRequest ?: activeRequest?.takeIf { view.url.isNullOrEmpty() }
        pendingRequest = null
        if (req != null) executeRequest(view, req)
    }

    internal fun detachWebView(view: WebView) {
        if (webView === view) {
            webView = null
            isLoading = false
            canGoBack = false
            canGoForward = false
            webScrollYPx = 0
        }
    }

    internal fun applyDesktopMode(view: WebView) {
        val settings = view.settings
        val baseUa = defaultUserAgent ?: settings.userAgentString.orEmpty().also {
            if (it.isNotEmpty()) defaultUserAgent = it
        }
        if (desktopMode) {
            settings.userAgentString = DesktopUserAgent
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        } else if (baseUa.isNotEmpty()) {
            settings.userAgentString = baseUa
        }
    }

    private fun executeRequest(view: WebView, request: BrowserLoadRequest) {
        applyDesktopMode(view)
        when (request) {
            is BrowserLoadRequest.Url -> {
                view.loadUrl(request.url)
                syncNavigationState(view, request.url)
            }

            is BrowserLoadRequest.Html -> {
                view.loadDataWithBaseURL(request.baseUrl, request.html, "text/html", "UTF-8", null)
                syncNavigationState(view, request.baseUrl)
            }
        }
    }

    internal fun onPageStarted(view: WebView, url: String?) {
        val clean = url?.trim().orEmpty()
        if (clean.isNotEmpty() && !clean.equals("about:blank", ignoreCase = true)) {
            val newHost = extractRawHost(clean)
            val htmlBaseHost = (activeRequest as? BrowserLoadRequest.Html)?.let { extractRawHost(it.baseUrl) }
            if (isInlineContent && newHost.isNotEmpty() && newHost != htmlBaseHost && !isInternalPlaceholderHost(newHost)) {
                isInlineContent = false
                inlineTitle = null
            }
            if (untrustedHost != null && untrustedHost != "*" && untrustedHost != newHost) {
                untrustedHost = null
            }
            currentUrl = clean
            if (!isInlineContent) activeRequest = BrowserLoadRequest.Url(clean)
        }
        webScrollYPx = 0
        isLoading = true
        if (progress <= 0f || progress >= 1f) progress = InitialLoadProgress
        syncNavigationState(view, clean.ifEmpty { currentUrl })
    }

    internal fun onPageFinished(view: WebView, url: String?) {
        val clean = url?.trim().orEmpty()
        if (clean.isNotEmpty() && !clean.equals("about:blank", ignoreCase = true)) currentUrl = clean
        val viewTitle = view.title?.trim().orEmpty()
        if (viewTitle.isNotEmpty() && !viewTitle.equals("about:blank", ignoreCase = true)) {
            pageTitle = viewTitle
        } else if (isInlineContent && !inlineTitle.isNullOrEmpty()) {
            pageTitle = inlineTitle.orEmpty()
        }
        progress = 1f
        isLoading = false
        syncNavigationState(view, clean.ifEmpty { currentUrl })
    }

    internal fun onHistoryUpdated(view: WebView, url: String?) {
        val clean = url?.trim().orEmpty()
        if (clean.isNotEmpty() && !clean.equals("about:blank", ignoreCase = true)) {
            val newHost = extractRawHost(clean)
            val htmlBaseHost = (activeRequest as? BrowserLoadRequest.Html)?.let { extractRawHost(it.baseUrl) }
            if (isInlineContent && newHost.isNotEmpty() && newHost != htmlBaseHost && !isInternalPlaceholderHost(newHost)) {
                isInlineContent = false
                inlineTitle = null
            }
            currentUrl = clean
        }
        syncNavigationState(view, clean.ifEmpty { currentUrl })
    }

    internal fun onTitleChanged(title: String?) {
        val clean = title?.trim().orEmpty()
        if (clean.isNotEmpty() && !clean.equals("about:blank", ignoreCase = true)) pageTitle = clean
    }

    internal fun onProgressUpdated(newProgress: Int) {
        val normalized = (newProgress / 100f).coerceIn(0f, 1f)
        if (normalized < 1f) {
            isLoading = true
            progress = maxOf(InitialLoadProgress, normalized)
        } else {
            progress = 1f
        }
    }

    internal fun onSslError(failingUrl: String?) {
        untrustedHost = extractRawHost(failingUrl.orEmpty()).ifEmpty { "*" }
        security = MochiBrowserSecurity.Untrusted
    }

    internal fun onMainFrameError(error: MochiBrowserError) {
        lastError = error
        isLoading = false
        progress = 1f
    }

    internal fun syncNavigationState(view: WebView, url: String?) {
        canGoBack = view.canGoBack()
        canGoForward = view.canGoForward()
        val effectiveUrl = url?.takeIf { it.isNotEmpty() } ?: currentUrl
        val host = extractRawHost(effectiveUrl)
        val isUntrusted = untrustedHost != null && (untrustedHost == "*" || untrustedHost == host)
        security = resolveBrowserSecurity(effectiveUrl, isInlineContent, isUntrusted)
    }
}

internal sealed interface BrowserLoadRequest {
    data class Url(val url: String) : BrowserLoadRequest
    data class Html(val html: String, val baseUrl: String, val title: String?) : BrowserLoadRequest
}

internal const val InitialLoadProgress: Float = 0.08f
internal const val DefaultInlineBaseUrl: String = "https://mochi.local/"
private const val DefaultInlineTitle: String = "网页"
private const val DesktopUserAgent: String =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

internal fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || "://" in trimmed) return trimmed
    if (
        trimmed.startsWith("about:", ignoreCase = true) ||
        trimmed.startsWith("data:", ignoreCase = true) ||
        trimmed.startsWith("blob:", ignoreCase = true)
    ) {
        return trimmed
    }
    return "https://$trimmed"
}

internal fun extractBrowserDisplayHost(url: String, pageTitle: String, isInlineContent: Boolean): String {
    val fallback = pageTitle.trim().ifEmpty { DefaultInlineTitle }
    if (isInlineContent) return fallback
    val trimmed = url.trim()
    if (
        trimmed.isEmpty() ||
        trimmed.startsWith("about:", ignoreCase = true) ||
        trimmed.startsWith("data:", ignoreCase = true) ||
        trimmed.startsWith("blob:", ignoreCase = true)
    ) {
        return fallback
    }
    val rawHost = extractRawHost(trimmed)
    if (rawHost.isEmpty() || isInternalPlaceholderHost(rawHost)) return fallback
    return if (rawHost.startsWith("www.") && rawHost.length > 4) rawHost.substring(4) else rawHost
}

internal fun resolveBrowserSecurity(url: String, isInlineContent: Boolean, untrusted: Boolean): MochiBrowserSecurity {
    if (untrusted) return MochiBrowserSecurity.Untrusted
    if (isInlineContent) return MochiBrowserSecurity.Internal
    val trimmed = url.trim()
    if (trimmed.isEmpty() || isInternalPlaceholderHost(extractRawHost(trimmed))) return MochiBrowserSecurity.Internal
    return when (trimmed.substringBefore("://", missingDelimiterValue = "").lowercase(Locale.ROOT)) {
        "https" -> MochiBrowserSecurity.Https
        "http" -> MochiBrowserSecurity.Cleartext
        else -> MochiBrowserSecurity.Internal
    }
}

internal fun extractRawHost(url: String): String {
    val delimiter = url.indexOf("://")
    if (delimiter < 0) return ""
    val start = delimiter + 3
    var end = url.length
    for (i in start until url.length) {
        val ch = url[i]
        if (ch == '/' || ch == '?' || ch == '#') {
            end = i
            break
        }
    }
    if (end <= start) return ""
    val authority = url.substring(start, end).substringAfterLast('@')
    if (authority.isEmpty()) return ""
    val hostPart = if (authority.startsWith('[')) {
        val close = authority.indexOf(']')
        if (close > 0) authority.substring(0, close + 1) else authority
    } else {
        authority.substringBefore(':')
    }
    return hostPart.trimEnd('.').lowercase(Locale.ROOT)
}

private fun isInternalPlaceholderHost(host: String): Boolean = host == "mochi.local" || host.endsWith(".mochi.local")

internal fun copyBrowserUrlToClipboard(context: Context, url: String): Boolean {
    if (url.isEmpty()) return false
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
    return true
}

internal fun shareBrowserUrl(context: Context, url: String, title: String) {
    if (url.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
        if (title.isNotEmpty()) putExtra(Intent.EXTRA_SUBJECT, title)
    }
    startSafeBrowserActivity(context, Intent.createChooser(send, null))
}

internal fun openUrlInDefaultBrowser(context: Context, url: String): Boolean {
    if (url.isEmpty()) return false
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    return startSafeBrowserActivity(context, Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
}

internal fun startSafeBrowserActivity(context: Context, intent: Intent): Boolean {
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}
