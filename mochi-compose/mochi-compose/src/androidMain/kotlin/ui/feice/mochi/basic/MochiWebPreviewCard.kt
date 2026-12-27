// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/**
 * 长按链接时显示的网页预览卡片，放在 [MochiContextMenu] 的 `preview` 里使用。
 *
 * 卡片内会实际加载网页，但不响应网页里的点击。轻点卡片会触发 [MochiContextMenu] 的 `onPreviewClick`，可以在那里打开 [MochiBrowserSheet]。
 *
 * @param url 要预览的网址。
 * @param title 顶部显示的标题。传 `null` 时使用网页自己的标题。
 * @param html 直接显示的 HTML。传入后不再请求 [url]，离线也能预览。
 * @param baseUrl [html] 里相对链接的基准地址。传 `null` 时使用 [url]。
 * @param width 卡片宽度。
 * @param viewportHeight 网页部分的高度，不含顶部地址栏。
 * @param leadingIcon 地址栏左侧的图标。传 `null` 时根据连接是否加密自动选择。
 */
@Composable
public fun MochiWebPreviewCard(
    url: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    html: String? = null,
    baseUrl: String? = null,
    width: Dp = MochiWebPreviewDefaults.Width,
    viewportHeight: Dp = MochiWebPreviewDefaults.ViewportHeight,
    colors: MochiWebPreviewColors = MochiWebPreviewDefaults.colors(),
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val isDark = MochiTheme.colorScheme.isDark
    val ts = MochiTheme.textStyles
    val domainStyle = remember(ts.footnote) { ts.footnote.emphasized() }
    val subtitleStyle = ts.labelSmall
    val inspectionMode = LocalInspectionMode.current
    val hostContext = LocalContext.current
    val solidSurface = resolveOpaqueBrowserSurface(colors.container)

    val hostDomain = remember(url) { resolvePreviewDomain(url) }
    val isHttps = remember(url) { url.trim().startsWith("https://", ignoreCase = true) }
    val isCleartext = remember(url, html) { html == null && url.trim().startsWith("http://", ignoreCase = true) }

    var resolvedTitle by remember(url, title) { mutableStateOf(title.orEmpty()) }
    var isLoading by remember(url, html) { mutableStateOf(!inspectionMode) }
    var loadProgress by remember(url, html) { mutableFloatStateOf(if (inspectionMode) 1f else 0.14f) }

    val animatedProgress by animateFloatAsState(
        targetValue = loadProgress.coerceIn(0f, 1f),
        animationSpec = MochiMotionTokens.Page,
        label = "webPreviewProgress",
    )
    val progressAlpha by animateFloatAsState(
        targetValue = if (isLoading) 1f else 0f,
        animationSpec = if (isLoading) MochiMotionTokens.Fade else MochiMotionTokens.FadeOut,
        label = "webPreviewProgressAlpha",
    )

    val shape = remember { MochiRoundedRectangle(MochiWebPreviewDefaults.CornerRadius) }
    val shownSubtitle = (title?.takeIf { it.isNotBlank() } ?: resolvedTitle).takeIf {
        it.isNotBlank() && !it.equals(hostDomain, ignoreCase = true)
    }

    MochiMaterialsScope(MochiMaterials()) {
        Column(
            modifier
                .width(width)
                .clip(shape)
                .background(solidSurface),
        ) {
            // 顶部紧凑 Safari 风格地址栏 + 底部分隔细线 + 加载进度条
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(MochiWebPreviewDefaults.HeaderHeight)
                    .background(colors.header)
                    .drawBehind {
                        val hairline = 0.5.dp.toPx()
                        drawRect(
                            color = colors.divider,
                            topLeft = Offset(0f, size.height - hairline),
                            size = Size(size.width, hairline),
                        )
                        if (progressAlpha > 0.001f) {
                            val barH = MochiWebPreviewDefaults.ProgressHeight.toPx()
                            drawRect(
                                color = colors.progress,
                                topLeft = Offset(0f, size.height - barH),
                                size = Size(size.width * animatedProgress.coerceIn(0f, 1f), barH),
                                alpha = progressAlpha,
                            )
                        }
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                    } else {
                        when {
                            isHttps -> BrowserGlyphs.Lock(tint = colors.securityIcon, size = 12.dp)
                            isCleartext -> BrowserGlyphs.Warning(tint = colors.warningIcon, size = 12.dp)
                            else -> BrowserGlyphs.Globe(tint = colors.securityIcon, size = 12.dp)
                        }
                    }
                    Text(
                        text = hostDomain,
                        style = domainStyle,
                        color = colors.domain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = (width - 48.dp) * 0.62f),
                    )
                    if (shownSubtitle != null) {
                        Box(
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text(
                                text = shownSubtitle,
                                style = subtitleStyle,
                                color = colors.subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 下方实时网页视口（触摸透明容器包裹，确保点击穿透到预览卡片提交回调）
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .background(solidSurface),
            ) {
                if (!inspectionMode) {
                    LiveWebViewport(
                        context = hostContext,
                        url = url,
                        html = html,
                        baseUrl = baseUrl,
                        solidSurface = solidSurface,
                        isDark = isDark,
                        onTitleResolve = { t ->
                            if (title.isNullOrBlank() && t.isNotBlank()) resolvedTitle = t
                        },
                        onLoadingChange = { loading, p ->
                            isLoading = loading
                            loadProgress = p
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWebViewport(
    context: Context,
    url: String,
    html: String?,
    baseUrl: String?,
    solidSurface: Color,
    isDark: Boolean,
    onTitleResolve: (String) -> Unit,
    onLoadingChange: (Boolean, Float) -> Unit,
) {
    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    val loadedSpecRef = remember { arrayOfNulls<PreviewLoadSpec>(1) }
    val currentOnTitle by rememberUpdatedState(onTitleResolve)
    val currentOnLoading by rememberUpdatedState(onLoadingChange)
    var webAvailable by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose {
            loadedSpecRef[0] = null
            webViewRef[0]?.let { webView ->
                webViewRef[0] = null
                runCatching {
                    webView.stopLoading()
                    webView.loadUrl("about:blank")
                    webView.onPause()
                    webView.webChromeClient = null
                    webView.webViewClient = WebViewClient()
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView.removeAllViews()
                    webView.destroy()
                }
            }
        }
    }

    if (!webAvailable) return

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            val container = TouchPassthroughFrame(context)
            val created = runCatching {
                WebView(context).apply {
                    webViewRef[0] = this
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    isClickable = false
                    isLongClickable = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setBackgroundColor(solidSurface.toArgb())
                    configurePreviewWebSettings(settings, isDark)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            return evaluateUrlOverride(
                                rawUrl = target,
                                isForMainFrame = request?.isForMainFrame == true,
                                hasGesture = false,
                                isRedirect = false,
                            ) != BrowserUrlDecision.LoadInWebView
                        }

                        @Deprecated("Deprecated in Java")
                        override fun shouldOverrideUrlLoading(view: WebView?, targetUrl: String?): Boolean = evaluateUrlOverride(
                            rawUrl = targetUrl,
                            isForMainFrame = true,
                            hasGesture = false,
                            isRedirect = false,
                        ) != BrowserUrlDecision.LoadInWebView

                        override fun onPageStarted(view: WebView?, startedUrl: String?, favicon: Bitmap?) {
                            currentOnLoading(true, 0.18f)
                        }

                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            val pageTitle = view?.title?.trim().orEmpty()
                            if (pageTitle.isNotEmpty() && !pageTitle.equals("about:blank", ignoreCase = true)) {
                                currentOnTitle(pageTitle)
                            }
                            currentOnLoading(false, 1f)
                        }

                        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                            handler?.cancel()
                            currentOnLoading(false, 1f)
                        }

                        @RequiresApi(Build.VERSION_CODES.O)
                        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                            webViewRef[0] = null
                            (view?.parent as? ViewGroup)?.removeView(view)
                            runCatching { view?.destroy() }
                            webAvailable = false
                            currentOnLoading(false, 1f)
                            return true
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            val p = (newProgress / 100f).coerceIn(0.14f, 1f)
                            currentOnLoading(newProgress < 100, p)
                        }

                        override fun onReceivedTitle(view: WebView?, received: String?) {
                            val clean = received?.trim().orEmpty()
                            if (clean.isNotEmpty() && !clean.equals("about:blank", ignoreCase = true)) {
                                currentOnTitle(clean)
                            }
                        }
                    }
                }
            }.getOrNull()
            if (created != null) {
                container.addView(created)
                val spec = PreviewLoadSpec(url = url, html = html, baseUrl = baseUrl, isDark = isDark)
                loadedSpecRef[0] = spec
                loadPreviewSpec(created, spec)
            } else {
                webAvailable = false
                currentOnLoading(false, 1f)
            }
            container
        },
        update = {
            val webView = webViewRef[0] ?: return@AndroidView
            webView.setBackgroundColor(solidSurface.toArgb())
            configurePreviewWebSettings(webView.settings, isDark)
            val nextSpec = PreviewLoadSpec(url = url, html = html, baseUrl = baseUrl, isDark = isDark)
            val prev = loadedSpecRef[0]
            if (prev == null || prev.url != nextSpec.url || prev.html != nextSpec.html || prev.baseUrl != nextSpec.baseUrl) {
                loadedSpecRef[0] = nextSpec
                loadPreviewSpec(webView, nextSpec)
            } else if (prev.isDark != nextSpec.isDark && nextSpec.html != null) {
                loadedSpecRef[0] = nextSpec
                loadPreviewSpec(webView, nextSpec)
            }
        },
    )
}

private data class PreviewLoadSpec(val url: String, val html: String?, val baseUrl: String?, val isDark: Boolean)

private fun loadPreviewSpec(webView: WebView, spec: PreviewLoadSpec) {
    if (spec.html != null) {
        val resolvedBase = spec.baseUrl?.takeIf { it.isNotBlank() } ?: spec.url.ifBlank { DefaultInlineBaseUrl }
        webView.loadDataWithBaseURL(resolvedBase, spec.html, "text/html", "UTF-8", null)
    } else {
        val normalized = normalizeBrowserUrl(spec.url)
        if (normalized.isNotEmpty()) webView.loadUrl(normalized)
    }
}

private fun resolvePreviewDomain(url: String): String {
    val parsedHost = runCatching { Uri.parse(url.trim()).host }.getOrNull().orEmpty()
    val raw = parsedHost.ifEmpty { extractRawHost(url) }
    val stripped = if (raw.startsWith("www.") && raw.length > 4) raw.substring(4) else raw
    return stripped.ifEmpty { url.trim().ifEmpty { "网页预览" } }
}

/**
 * 触摸透传的 `WebView` 宿主容器：`dispatchTouchEvent` 恒返回 `false`，使手指按下形变与轻点打开预览全部由外层
 * [MochiContextMenu] 预览托盘统一接管，绝不被网页内部链接吞没。
 */
private class TouchPassthroughFrame(context: Context) : FrameLayout(context) {
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        val web = getChildAt(0) as? WebView ?: return
        if (visibility == View.VISIBLE) {
            web.onResume()
        } else if (visibility == View.GONE) {
            web.onPause()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configurePreviewWebSettings(settings: WebSettings, isDark: Boolean) {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.databaseEnabled = true
    settings.useWideViewPort = true
    settings.loadWithOverviewMode = true
    settings.setSupportZoom(false)
    settings.builtInZoomControls = false
    settings.displayZoomControls = false
    settings.mediaPlaybackRequiresUserGesture = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.setSupportMultipleWindows(false)
    settings.javaScriptCanOpenWindowsAutomatically = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) PreviewWebApi26.enableSafeBrowsing(settings)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        PreviewWebApi33.setAlgorithmicDarkening(settings, isDark)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        PreviewWebApi29.setForceDark(settings, isDark)
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private object PreviewWebApi26 {
    fun enableSafeBrowsing(settings: WebSettings) {
        settings.safeBrowsingEnabled = true
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private object PreviewWebApi29 {
    @Suppress("DEPRECATION")
    fun setForceDark(settings: WebSettings, isDark: Boolean) {
        settings.forceDark = if (isDark) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object PreviewWebApi33 {
    fun setAlgorithmicDarkening(settings: WebSettings, isDark: Boolean) {
        settings.isAlgorithmicDarkeningAllowed = isDark
    }
}
