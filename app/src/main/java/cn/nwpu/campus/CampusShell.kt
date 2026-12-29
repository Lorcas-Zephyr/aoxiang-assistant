package cn.nwpu.campus

import android.app.Activity
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy

/**
 * Native Jetpack Compose shell backed by mochi-compose.
 * Preserves the exact lifecycle and action interface previously exposed by the WebView shell.
 */
internal class CampusShell(
    private val activity: Activity,
    private val store: SharedPreferences,
    private val actions: Actions,
) {
    interface Actions {
        fun run(action: String, value: String)
    }

    companion object {
        @Volatile
        private var pendingToastMessage: String? = null
        @Volatile
        private var pendingToastLong: Boolean = false

        @JvmStatic
        fun enqueuePendingToast(message: String?, longDuration: Boolean) {
            val cleaned = message?.trim().orEmpty()
            if (cleaned.isEmpty()) return
            pendingToastMessage = cleaned
            pendingToastLong = longDuration
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var closed = false
    private val uiController = CampusUiController(
        activity = activity,
        store = store,
        actionSink = { action, value ->
            activity.runOnUiThread {
                if (!closed && !activity.isFinishing) {
                    actions.run(action, value)
                }
            }
        },
    )

    private val refreshTask = Runnable {
        if (!closed && !activity.isFinishing) {
            uiController.refresh()
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || CampusSnapshot.visible(key) || key == "mochi_liquid_glass") {
            scheduleRefresh()
        }
    }

    private val composeView = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            MochiCampusApp(ui = uiController)
        }
    }

    init {
        store.registerOnSharedPreferenceChangeListener(prefListener)
    }

    fun view(): View = composeView

    fun select(id: Int) {
        mainHandler.post {
            if (!closed) uiController.selectAndroidTab(id)
        }
    }

    fun scheduleRefresh() {
        mainHandler.removeCallbacks(refreshTask)
        if (!closed) mainHandler.postDelayed(refreshTask, 40L)
    }

    fun setLongSessionBusy(busy: Boolean) {
        mainHandler.post {
            if (!closed) uiController.setLongSessionBusy(busy)
        }
    }

    fun showToast(message: String?, longDuration: Boolean) {
        val cleaned = message?.trim().orEmpty()
        if (cleaned.isEmpty()) return
        mainHandler.post {
            if (!closed && !activity.isFinishing) {
                uiController.notifyToast(cleaned, longDuration)
            }
        }
    }

    fun flushPendingToasts() {
        val msg = pendingToastMessage ?: return
        val longDur = pendingToastLong
        pendingToastMessage = null
        pendingToastLong = false
        showToast(msg, longDur)
    }

    fun dispatch(event: String, value: String) {
        mainHandler.post {
            if (closed || activity.isFinishing) return@post
            when (event) {
                "tab" -> value.toIntOrNull()?.let { uiController.selectAndroidTab(it) }
                "refresh" -> uiController.refresh()
                "status" -> uiController.updateSyncStatus(value)
                "import" -> {
                    uiController.importBackupText(value)
                        .onSuccess { uiController.notifyToast(it) }
                        .onFailure { uiController.notifyToast(it.message ?: "导入失败") }
                }
            }
        }
    }

    fun destroy() {
        closed = true
        store.unregisterOnSharedPreferenceChangeListener(prefListener)
        mainHandler.removeCallbacks(refreshTask)
    }

    fun isDecisionDialogShowing(): Boolean = uiController.decisionModal != null

    fun isLoginDialogShowing(): Boolean =
        uiController.credentialsModal != null || uiController.smsModal != null

    fun showDecisionDialog(
        title: String,
        subtitle: String,
        body: String,
        secondaryText: String,
        secondaryAction: Runnable?,
        primaryText: String,
        primaryAction: Runnable?,
        imageResId: Int,
    ) {
        mainHandler.post {
            if (closed || activity.isFinishing) return@post
            uiController.showDecisionModal(
                NativeDecisionModal(
                    title = title,
                    subtitle = subtitle,
                    body = body,
                    secondaryLabel = secondaryText,
                    primaryLabel = primaryText,
                    imageResId = imageResId,
                    onSecondary = { secondaryAction?.run() },
                    onPrimary = { primaryAction?.run() },
                )
            )
        }
    }

    fun dismissDecisionDialog() {
        mainHandler.post {
            if (!closed) uiController.dismissDecisionModal()
        }
    }

    fun showCredentialsDialog(
        title: String,
        subtitle: String,
        usernameHint: String,
        initialUsername: String,
        initialPassword: String,
        positiveLabel: String,
        onSubmit: java.util.function.BiConsumer<String, String>,
        onCancel: Runnable,
    ) {
        mainHandler.post {
            if (closed || activity.isFinishing) return@post
            uiController.showCredentialsModal(
                NativeCredentialsModal(
                    title = title,
                    subtitle = subtitle,
                    usernameHint = usernameHint,
                    initialUsername = initialUsername,
                    initialPassword = initialPassword,
                    positiveLabel = positiveLabel,
                    onSubmit = { u, p -> onSubmit.accept(u, p) },
                    onCancel = { onCancel.run() },
                )
            )
        }
    }

    fun showSmsDialog(
        title: String,
        subtitle: String,
        onSubmit: java.util.function.Consumer<String>,
        onCancel: Runnable,
    ) {
        mainHandler.post {
            if (closed || activity.isFinishing) return@post
            uiController.showSmsModal(
                NativeSmsModal(
                    title = title,
                    subtitle = subtitle,
                    onSubmit = { code -> onSubmit.accept(code) },
                    onCancel = { onCancel.run() },
                )
            )
        }
    }

    fun retrySmsDialog(error: String) {
        mainHandler.post {
            if (!closed) uiController.setSmsVerifying(false, error)
        }
    }

    fun dismissLoginDialogs() {
        mainHandler.post {
            if (!closed) {
                uiController.dismissCredentialsModal()
                uiController.dismissSmsModal()
            }
        }
    }
}
