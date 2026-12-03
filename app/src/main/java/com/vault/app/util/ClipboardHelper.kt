package com.vault.app.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle

/**
 * Clipboard helper that marks sensitive secrets on Android 13+ (API 33+)
 * and automatically clears the clipboard after 30 seconds.
 */
object ClipboardHelper {

    private const val AUTO_CLEAR_DELAY_MS = 30_000L
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingClearRunnable: Runnable? = null

    fun copy(
        context: Context,
        label: String,
        text: String,
        isSensitive: Boolean = false,
        autoClear: Boolean = isSensitive
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return

        val clip = ClipData.newPlainText(label, text)
        if (isSensitive) {
            clip.description.extras = PersistableBundle().apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                } else {
                    putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)

        pendingClearRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingClearRunnable = null

        if (autoClear) {
            val appContext = context.applicationContext
            val clearTask = Runnable {
                clearNow(appContext)
            }
            pendingClearRunnable = clearTask
            mainHandler.postDelayed(clearTask, AUTO_CLEAR_DELAY_MS)
        }
    }

    fun clearNow(context: Context) {
        pendingClearRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingClearRunnable = null
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}
