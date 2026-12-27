// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.NestedScrollingChild3
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 与 [MochiSheet] 协同的嵌套滚动 `WebView`：
 * 全程基于屏幕绝对坐标 `rawX / rawY` 计算位移与松手速度，消除面板逐帧移动引发的局部坐标锯齿抖动。
 */
internal class MochiNestedWebView(context: Context) :
    WebView(context),
    NestedScrollingChild3 {
    private var helperField: NestedScrollingChildHelper? = null
    private val childHelper: NestedScrollingChildHelper
        get() = helperField ?: NestedScrollingChildHelper(this).also {
            it.isNestedScrollingEnabled = true
            helperField = it
        }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val maxFlingVelocity = ViewConfiguration.get(context).scaledMaximumFlingVelocity
    private val scrollConsumed = IntArray(2)
    private val nestedConsumed = IntArray(2)

    private var velocityTracker: VelocityTracker? = null
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawY = 0f
    private var gestureAxis = AxisNone
    private var lastScrollDirectionY = 0
    private var sheetMoved = false
    private var superCancelled = false
    private var clampedAtTop = false

    var lastUserTouchUptimeMs: Long = 0L
        private set

    var backdropController: BrowserWebBackdropController? = null
    var onVerticalScroll: ((scrollY: Int, deltaY: Int) -> Unit)? = null

    init {
        isNestedScrollingEnabled = true
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) {
            onResume()
        } else if (visibility == View.GONE) {
            onPause()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w > 0 && h > 0) backdropController?.onWebViewSizeChanged(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        backdropController?.onWebViewDrawn(scrollX, scrollY)
    }

    override fun onDetachedFromWindow() {
        recycleVelocityTracker()
        super.onDetachedFromWindow()
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        if (t > 0) clampedAtTop = false
        backdropController?.onScrollChanged(l, t)
        onVerticalScroll?.invoke(t, t - oldt)
    }

    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
        super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
        clampedAtTop = clampedY && scrollY <= 0 && lastScrollDirectionY < 0
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) {
            lastUserTouchUptimeMs = SystemClock.uptimeMillis()
        }
        return when (action) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawY = event.rawY
                resetDragFlags()
                velocityTracker?.clear() ?: run { velocityTracker = VelocityTracker.obtain() }
                addRawMovement(event)
                startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
                super.onTouchEvent(event)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (sheetMoved) dispatchNestedPreFling(0f, 0f)
                stopNestedScroll(ViewCompat.TYPE_TOUCH)
                sheetMoved = false
                gestureAxis = AxisMultiTouch
                recycleVelocityTracker()
                if (superCancelled) true else super.onTouchEvent(event)
            }

            MotionEvent.ACTION_MOVE -> handleMoveEvent(event)

            MotionEvent.ACTION_UP -> finishTouchGesture(event, computeFling = true)

            MotionEvent.ACTION_CANCEL -> finishTouchGesture(event, computeFling = false)

            else -> super.onTouchEvent(event)
        }
    }

    private fun finishTouchGesture(event: MotionEvent, computeFling: Boolean): Boolean {
        if (computeFling) addRawMovement(event)
        if (sheetMoved) {
            val vy = if (computeFling) {
                velocityTracker?.let {
                    it.computeCurrentVelocity(1000, maxFlingVelocity.toFloat())
                    it.yVelocity
                } ?: 0f
            } else {
                0f
            }
            // AndroidViewHolder 将 fling 速度取反后传给 Compose onPreFling，此处预先取反使向下正速度原样抵达面板
            dispatchNestedPreFling(0f, -vy)
        } else if (computeFling) {
            backdropController?.notifyContentChanged(followUpMs = 120L, immediate = false)
        }
        stopNestedScroll(ViewCompat.TYPE_TOUCH)
        recycleVelocityTracker()
        val wasCancelled = superCancelled
        resetDragFlags()
        return if (wasCancelled) true else super.onTouchEvent(event)
    }

    private fun handleMoveEvent(event: MotionEvent): Boolean {
        if (gestureAxis == AxisMultiTouch || event.pointerCount > 1) {
            return if (superCancelled) true else super.onTouchEvent(event)
        }
        addRawMovement(event)
        if (gestureAxis == AxisNone) {
            val dx = event.rawX - downRawX
            val dy = event.rawY - downRawY
            if (abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                gestureAxis = AxisHorizontal
                parent?.requestDisallowInterceptTouchEvent(true)
                stopNestedScroll(ViewCompat.TYPE_TOUCH)
                return super.onTouchEvent(event)
            } else if (abs(dy) > touchSlop) {
                gestureAxis = AxisVertical
                parent?.requestDisallowInterceptTouchEvent(true)
                lastRawY = if (dy > 0f) downRawY + touchSlop else downRawY - touchSlop
            } else {
                return super.onTouchEvent(event)
            }
        }
        if (gestureAxis == AxisHorizontal) return super.onTouchEvent(event)

        val scrollDy = (lastRawY - event.rawY).roundToInt()
        if (scrollDy == 0) return true
        lastRawY -= scrollDy.toFloat()
        lastScrollDirectionY = scrollDy

        scrollConsumed[0] = 0
        scrollConsumed[1] = 0
        dispatchNestedPreScroll(0, scrollDy, scrollConsumed, null, ViewCompat.TYPE_TOUCH)
        val preY = scrollConsumed[1]
        val rem = scrollDy - preY
        if (preY != 0) {
            sheetMoved = true
            cancelSuperOnce(event)
        }
        if (rem > 0) {
            clampedAtTop = false
            reseedSuperIfCancelled(event)
            return super.onTouchEvent(event)
        }
        if (rem < 0) {
            val atTop = !canScrollVertically(-1) && scrollY == 0
            val ready = atTop && (sheetMoved || clampedAtTop || computeVerticalScrollRange() <= 0 || url.isNullOrEmpty())
            if (ready) {
                pullSheetDown(event, rem)
                return true
            }
            reseedSuperIfCancelled(event)
            val handled = super.onTouchEvent(event)
            if (atTop && clampedAtTop) pullSheetDown(event, rem)
            return handled
        }
        return true
    }

    private fun pullSheetDown(event: MotionEvent, rem: Int) {
        cancelSuperOnce(event)
        nestedConsumed[0] = 0
        nestedConsumed[1] = 0
        dispatchNestedScroll(0, 0, 0, rem, null, ViewCompat.TYPE_TOUCH, nestedConsumed)
        sheetMoved = true
    }

    private fun cancelSuperOnce(src: MotionEvent) {
        if (superCancelled) return
        sendSyntheticToSuper(src, MotionEvent.ACTION_CANCEL)
        superCancelled = true
    }

    private fun reseedSuperIfCancelled(src: MotionEvent) {
        if (!superCancelled) return
        sendSyntheticToSuper(src, MotionEvent.ACTION_DOWN)
        superCancelled = false
    }

    private fun sendSyntheticToSuper(src: MotionEvent, action: Int) {
        val copy = MotionEvent.obtain(src.downTime, src.eventTime, action, src.x, src.y, src.metaState)
        super.onTouchEvent(copy)
        copy.recycle()
    }

    private fun addRawMovement(src: MotionEvent) {
        val vt = velocityTracker ?: return
        val raw = MotionEvent.obtain(src.downTime, src.eventTime, src.actionMasked, src.rawX, src.rawY, 0)
        vt.addMovement(raw)
        raw.recycle()
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun resetDragFlags() {
        gestureAxis = AxisNone
        lastScrollDirectionY = 0
        sheetMoved = false
        superCancelled = false
        clampedAtTop = false
    }

    override fun setNestedScrollingEnabled(enabled: Boolean) {
        childHelper.isNestedScrollingEnabled = enabled
    }

    override fun isNestedScrollingEnabled(): Boolean = childHelper.isNestedScrollingEnabled
    override fun startNestedScroll(axes: Int, type: Int): Boolean = childHelper.startNestedScroll(axes, type)
    override fun stopNestedScroll(type: Int) = childHelper.stopNestedScroll(type)
    override fun hasNestedScrollingParent(type: Int): Boolean = childHelper.hasNestedScrollingParent(type)
    override fun dispatchNestedFling(velocityX: Float, velocityY: Float, consumed: Boolean): Boolean =
        childHelper.dispatchNestedFling(velocityX, velocityY, consumed)
    override fun dispatchNestedPreFling(velocityX: Float, velocityY: Float): Boolean =
        childHelper.dispatchNestedPreFling(velocityX, velocityY)
    override fun dispatchNestedPreScroll(dx: Int, dy: Int, consumed: IntArray?, offsetInWindow: IntArray?, type: Int): Boolean =
        childHelper.dispatchNestedPreScroll(dx, dy, consumed, offsetInWindow, type)
    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        type: Int,
    ): Boolean = childHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type)
    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        type: Int,
        consumed: IntArray,
    ) = childHelper.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type, consumed)
}

private const val AxisNone = 0
private const val AxisHorizontal = 1
private const val AxisVertical = 2
private const val AxisMultiTouch = 3
private const val RecentTouchWindowMs = 1_500L
private const val ErrorRenderProcessGone = -100

@Composable
internal fun BrowserWebViewHost(
    state: MochiBrowserState,
    behavior: MochiBrowserBehavior,
    solidSurface: Color,
    isDark: Boolean,
    backdropController: BrowserWebBackdropController,
    onVerticalScroll: (scrollY: Int, deltaY: Int) -> Unit,
    onExternalTarget: (SanitizedExternalIntent) -> Unit,
    onCustomViewChange: (BrowserCustomViewSession?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hostContext = LocalContext.current
    val currentBehavior by rememberUpdatedState(behavior)
    val currentBackdrop by rememberUpdatedState(backdropController)
    val currentOnScroll by rememberUpdatedState(onVerticalScroll)
    val currentOnExternal by rememberUpdatedState(onExternalTarget)
    val currentOnCustomView by rememberUpdatedState(onCustomViewChange)
    var renderGeneration by remember { mutableIntStateOf(0) }

    val fileCallbackHolder = remember { arrayOfNulls<ValueCallback<Array<Uri>>>(1) }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val cb = fileCallbackHolder[0] ?: return@rememberLauncherForActivityResult
        fileCallbackHolder[0] = null
        cb.onReceiveValue(parseFileChooserUris(res.resultCode, res.data))
    }

    key(renderGeneration) {
        val activeCustom = remember(renderGeneration) { arrayOfNulls<BrowserCustomViewSession>(1) }
        val popupWebViews = remember(renderGeneration) { ArrayList<WebView>(2) }
        val webViewRef = remember(renderGeneration) { arrayOfNulls<MochiNestedWebView>(1) }

        DisposableEffect(state, renderGeneration) {
            onDispose {
                activeCustom[0]?.callback?.onCustomViewHidden()
                activeCustom[0] = null
                currentOnCustomView(null)
                fileCallbackHolder[0]?.onReceiveValue(null)
                fileCallbackHolder[0] = null
                popupWebViews.forEach(::teardownTempWebView)
                popupWebViews.clear()
                webViewRef[0]?.let { view ->
                    webViewRef[0] = null
                    teardownBrowserWebView(view, state, currentBackdrop)
                }
            }
        }

        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = {
                val ctx = hostContext.findActivity() ?: hostContext
                MochiNestedWebView(ctx).apply {
                    webViewRef[0] = this
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(solidSurface.toArgb())
                    this.backdropController = currentBackdrop
                    this.onVerticalScroll = { sy, dy -> currentOnScroll(sy, dy) }
                    configureWebSettings(settings, currentBehavior, isDark)
                    webViewClient = BrowserClient(
                        hostWebView = this,
                        state = state,
                        backdropController = currentBackdrop,
                        onExternal = { currentOnExternal(it) },
                        onRendererCrash = { view ->
                            webViewRef[0] = null
                            currentBackdrop.detachWebView(view)
                            state.detachWebView(view)
                            (view.parent as? ViewGroup)?.removeView(view)
                            runCatching { view.destroy() }
                            state.onMainFrameError(
                                MochiBrowserError(ErrorRenderProcessGone, "页面渲染进程已退出，请点击重试重新加载。", state.currentUrl),
                            )
                            renderGeneration++
                        },
                    )
                    webChromeClient = BrowserChrome(
                        state = state,
                        popupWebViews = popupWebViews,
                        fileCallbackHolder = fileCallbackHolder,
                        launchFileChooser = { intent -> runCatching { fileLauncher.launch(intent) }.isSuccess },
                        activeCustom = activeCustom,
                        onExternal = { currentOnExternal(it) },
                        onCustomView = { currentOnCustomView(it) },
                        onProgressMilestone = { currentBackdrop.onProgressChanged(it) },
                    )
                    state.attachWebView(this)
                    currentBackdrop.attachWebView(this)
                }
            },
            update = { view ->
                view.setBackgroundColor(solidSurface.toArgb())
                view.backdropController = backdropController
                configureWebSettings(view.settings, behavior, isDark)
                state.applyDesktopMode(view)
            },
        )
    }
}

private fun teardownBrowserWebView(view: MochiNestedWebView, state: MochiBrowserState, backdropController: BrowserWebBackdropController) {
    backdropController.detachWebView(view)
    state.detachWebView(view)
    view.backdropController = null
    view.onVerticalScroll = null
    view.stopLoading()
    view.onPause()
    view.webChromeClient = null
    view.webViewClient = WebViewClient()
    (view.parent as? ViewGroup)?.removeView(view)
    view.removeAllViews()
    view.destroy()
}

private class BrowserClient(
    private val hostWebView: MochiNestedWebView,
    private val state: MochiBrowserState,
    private val backdropController: BrowserWebBackdropController,
    private val onExternal: (SanitizedExternalIntent) -> Unit,
    private val onRendererCrash: (WebView) -> Unit,
) : WebViewClient() {
    @RequiresApi(Build.VERSION_CODES.N)
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = handleDecision(
        evaluateUrlOverride(
            rawUrl = request.url?.toString(),
            isForMainFrame = request.isForMainFrame,
            hasGesture = request.hasGesture(),
            isRedirect = request.isRedirect,
        ),
    )

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView, url: String?): Boolean = handleDecision(
        evaluateUrlOverride(
            rawUrl = url,
            isForMainFrame = true,
            hasGesture = (SystemClock.uptimeMillis() - hostWebView.lastUserTouchUptimeMs) <= RecentTouchWindowMs,
            isRedirect = false,
        ),
    )

    private fun handleDecision(decision: BrowserUrlDecision): Boolean = when (decision) {
        BrowserUrlDecision.LoadInWebView -> {
            state.lastError = null
            false
        }

        BrowserUrlDecision.BlockSilently -> true

        is BrowserUrlDecision.LoadFallbackUrl -> {
            state.loadUrl(decision.fallbackUrl)
            true
        }

        is BrowserUrlDecision.HandleExternal -> {
            onExternal(decision.target)
            true
        }
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        state.onPageStarted(view, url)
        backdropController.onPageStarted()
    }

    override fun onPageCommitVisible(view: WebView, url: String?) {
        backdropController.notifyContentChanged(followUpMs = 120L)
    }

    override fun onPageFinished(view: WebView, url: String?) {
        state.onPageFinished(view, url)
        backdropController.notifyContentChanged(followUpMs = 200L)
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
        state.onHistoryUpdated(view, url)
        backdropController.notifyContentChanged(followUpMs = 120L)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (!request.isForMainFrame) return
        val desc = formatWebErrorDescription(error.errorCode, error.description?.toString())
        state.onMainFrameError(MochiBrowserError(error.errorCode, desc, request.url?.toString().orEmpty()))
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError?) {
        handler.cancel()
        state.onSslError(error?.url ?: state.currentUrl)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?): Boolean {
        onRendererCrash(view)
        return true
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureWebSettings(settings: WebSettings, behavior: MochiBrowserBehavior, isDark: Boolean) {
    settings.javaScriptEnabled = behavior.javaScriptEnabled
    settings.domStorageEnabled = behavior.domStorageEnabled
    settings.databaseEnabled = behavior.domStorageEnabled
    settings.setSupportZoom(behavior.supportZoom)
    settings.builtInZoomControls = behavior.supportZoom
    settings.displayZoomControls = false
    settings.useWideViewPort = true
    settings.loadWithOverviewMode = true
    settings.mediaPlaybackRequiresUserGesture = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.setSupportMultipleWindows(true)
    settings.javaScriptCanOpenWindowsAutomatically = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WebViewApi26.enableSafeBrowsing(settings)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        WebViewApi33.setAlgorithmicDarkening(settings, isDark)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        WebViewApi29.setForceDark(settings, isDark)
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private object WebViewApi26 {
    fun enableSafeBrowsing(settings: WebSettings) {
        settings.safeBrowsingEnabled = true
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private object WebViewApi29 {
    @Suppress("DEPRECATION")
    fun setForceDark(settings: WebSettings, isDark: Boolean) {
        settings.forceDark = if (isDark) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object WebViewApi33 {
    fun setAlgorithmicDarkening(settings: WebSettings, isDark: Boolean) {
        settings.isAlgorithmicDarkeningAllowed = isDark
    }
}
