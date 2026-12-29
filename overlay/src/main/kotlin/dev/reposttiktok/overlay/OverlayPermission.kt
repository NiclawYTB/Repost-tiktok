package dev.reposttiktok.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Permission and service helpers for the host app's Settings screen.
 * Call requestFromActivity() only from a user-visible Activity.
 */
object OverlayPermission {
    fun isGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun requestFromActivity(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun start(context: Context): Boolean {
        if (!isGranted(context)) return false
        context.startService(Intent(context, FloatingBubbleService::class.java))
        return true
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, FloatingBubbleService::class.java))
    }
}
