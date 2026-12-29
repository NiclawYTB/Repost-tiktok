package dev.reposttiktok.overlay

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import kotlin.math.abs

/**
 * Opt-in overlay entry point. The host app must start/stop this service from its
 * settings screen after checking Settings.canDrawOverlays().
 *
 * The app's main activity should handle ACTION_PREPARE_LINK below and route the
 * URL into its existing link-preparation flow.
 */
class FloatingBubbleService : Service() {
    private lateinit var windowManager: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var dragged = false

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            removeViews()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun params(width: Int, height: Int) = WindowManager.LayoutParams(
        width, height, overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
    }

    private fun showBubble() {
        if (bubble != null) return
        val button = TextView(this).apply {
            text = "R"
            textSize = 21f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(28, 28, 34))
                setStroke(dp(2), Color.rgb(90, 210, 190))
            }
            elevation = dp(8).toFloat()
        }
        bubbleParams = params(dp(56), dp(56)).apply {
            val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
            x = prefs.getInt("bubble_x", dp(12))
            y = prefs.getInt("bubble_y", dp(180))
        }
        button.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = bubbleParams.x; startY = bubbleParams.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) + abs(dy) > dp(5)) dragged = true
                    bubbleParams.x = (startX + dx).coerceAtLeast(0)
                    bubbleParams.y = (startY + dy).coerceAtLeast(0)
                    windowManager.updateViewLayout(button, bubbleParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putInt("bubble_x", bubbleParams.x)
                        .putInt("bubble_y", bubbleParams.y).apply()
                    if (!dragged) showPanel()
                    true
                }
                else -> false
            }
        }
        bubble = button
        runCatching { windowManager.addView(button, bubbleParams) }
            .onFailure { bubble = null; stopSelf() }
    }

    private fun showPanel() {
        if (panel != null) {
            removePanel()
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.rgb(24, 24, 30))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(70, 70, 80))
            }
            elevation = dp(12).toFloat()
        }
        root.addView(TextView(this).apply {
            text = "Repost-tiktok"
            textSize = 18f
            setTextColor(Color.WHITE)
        })
        val input = EditText(this).apply {
            hint = "Lien TikTok"
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(90, 210, 190))
        }
        root.addView(input, LinearLayout.LayoutParams(dp(260), dp(52)).apply { topMargin = dp(12) })
        root.addView(actionButton("Coller") {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = clipboard.primaryClip
            val pasted = if (clipboard.hasPrimaryClip() && clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            } else ""
            if (pasted.isNotBlank()) input.setText(pasted)
            else Toast.makeText(this, "Presse-papiers vide", Toast.LENGTH_SHORT).show()
        })
        root.addView(actionButton("Continuer") {
            val url = input.text.toString().trim()
            if (!TikTokUrlValidator.isValid(url)) {
                Toast.makeText(this, "Lien TikTok invalide ou vide", Toast.LENGTH_SHORT).show()
            } else {
                removePanel()
                val intent = Intent(ACTION_PREPARE_LINK).apply {
                    data = android.net.Uri.parse("reposttiktok://prepare")
                    putExtra(EXTRA_TIKTOK_URL, url)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { startActivity(intent) }
                    .onFailure { Toast.makeText(this, "Impossible d'ouvrir Repost-tiktok", Toast.LENGTH_SHORT).show() }
            }
        })
        root.addView(actionButton("Fermer") { removePanel() })
        val panelParams = params(dp(300), WindowManager.LayoutParams.WRAP_CONTENT).apply {
            x = dp(12)
            y = bubbleParams.y.coerceAtLeast(dp(20))
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        panel = root
        runCatching { windowManager.addView(root, panelParams) }
            .onFailure { panel = null }
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(45, 115, 105))
        setOnClickListener { action() }
    }

    private fun removePanel() {
        panel?.let { runCatching { windowManager.removeView(it) } }
        panel = null
    }

    private fun removeViews() {
        removePanel()
        bubble?.let { runCatching { windowManager.removeView(it) } }
        bubble = null
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        removeViews()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PREPARE_LINK = "dev.reposttiktok.action.PREPARE_LINK"
        const val EXTRA_TIKTOK_URL = "dev.reposttiktok.extra.TIKTOK_URL"
        const val ACTION_HIDE = "dev.reposttiktok.action.HIDE_BUBBLE"
        const val PREFS = "floating_bubble"
    }
}
