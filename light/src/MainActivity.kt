package com.niclaw.reposttiktok

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebSettings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import com.reposttiktok.core.link.LinkError
import com.reposttiktok.core.link.LinkException
import com.reposttiktok.core.link.TikTokVideoSource
import com.reposttiktok.core.media.Decision
import com.reposttiktok.core.media.LocalMediaPolicy
import com.reposttiktok.core.media.LocalVideoFacts
import com.reposttiktok.core.media.Reason
import com.reposttiktok.core.validation.TikTokUrlValidator
import dev.reposttiktok.overlay.FloatingBubbleService
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private class Video(val uri: Uri, val name: String, val details: String)
    private class Cancelled : RuntimeException()

    private lateinit var store: Store
    private lateinit var page: LinearLayout
    private lateinit var scroll: ScrollView
    private var tab = 0
    private var link = ""
    private var caption = ""
    private var hashtags = ""
    private var video: Video? = null
    private var message = ""
    /** Raised for each new import or cancel: an older background task then stops and is ignored. */
    @Volatile private var job = 0
    private var busy = false
    private var progressBar: ProgressBar? = null
    private var resumed = false
    private var openWhenResumed = false
    private var waitingForOverlay = false

    private val dark get() = store.dark
    private val background get() = Color.parseColor(if (dark) "#090B10" else "#F5F7FA")
    private val panel get() = Color.parseColor(if (dark) "#151923" else "#FFFFFF")
    private val text get() = Color.parseColor(if (dark) "#FFFFFF" else "#11151C")
    private val muted get() = Color.parseColor(if (dark) "#9AA4B2" else "#55606E")
    private val accent get() = Color.parseColor(if (dark) "#55E6D0" else "#00695C")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        store = Store(this)
        caption = store.caption
        hashtags = store.hashtags
        build()
        if (store.bubble) {
            if (Settings.canDrawOverlays(this)) startBubble() else store.bubble = false
        }
        if (state == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        if (waitingForOverlay) {
            waitingForOverlay = false
            if (Settings.canDrawOverlays(this)) enableBubble() else show()
        }
        if (openWhenResumed) { openWhenResumed = false; share() }
    }

    override fun onPause() { resumed = false; super.onPause() }
    override fun onDestroy() { job++; super.onDestroy() }

    private fun handle(intent: Intent?) {
        if (intent?.action != FloatingBubbleService.ACTION_PREPARE_LINK) return
        link = intent.getStringExtra(FloatingBubbleService.EXTRA_TIKTOK_URL) ?: return
        tab = 0
        importLink()
    }

    // ---- Import ----

    private fun importLink() {
        val checked = TikTokUrlValidator.validate(link)
        if (checked !is TikTokUrlValidator.Result.Valid) {
            message = if (link.isBlank()) "Colle d'abord un lien." else "Ce n'est pas un lien TikTok valide."
            show(); return
        }
        val id = begin("Téléchargement en meilleure qualité…")
        val agent = runCatching { WebSettings.getDefaultUserAgent(this) }.getOrNull()
        Thread {
            var result: Video? = null
            val error = try {
                val folder = VideoProvider.folder(this)
                // Recent files stay: TikTok may still be reading the last shared one.
                folder.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
                val source = TikTokVideoSource(agent)
                val remote = source.resolve(checked.normalized)
                val file = File(folder, remote.fileName)
                var shown = -1
                source.download(remote, file, LocalMediaPolicy.DEFAULT_MAX_SIZE_BYTES) { done, total ->
                    if (id != job) throw Cancelled()
                    val percent = if (total > 0) (done * 100 / total).toInt() else -1
                    if (percent != shown) { shown = percent; runOnUiThread { if (id == job) progress(percent) } }
                }
                val uri = VideoProvider.uriFor(file)
                inspect(uri) { result = it }
            } catch (_: Cancelled) {
                null
            } catch (e: LinkException) {
                linkMessage(e.error)
            } catch (_: Exception) {
                "Une erreur empêche d'importer cette vidéo."
            }
            finish(id, result, error, true)
        }.start()
    }

    private fun importFile(uri: Uri) {
        val id = begin("Analyse de la vidéo…")
        Thread {
            var result: Video? = null
            val error = inspect(uri) { result = it }
            finish(id, result, error, false)
        }.start()
    }

    private fun begin(notice: String): Int {
        video = null; busy = true; message = notice; openWhenResumed = false
        show()
        return ++job
    }

    private fun finish(id: Int, result: Video?, error: String?, open: Boolean) = runOnUiThread {
        if (id == job && !isDestroyed) {
            busy = false; video = result
            message = error ?: if (result != null) "Vidéo prête." else ""
            show()
            if (result != null && open) { if (resumed) share() else openWhenResumed = true }
        }
    }

    /** Returns an error message, or null after passing the video to [ready]. Runs off the main thread. */
    private fun inspect(uri: Uri, ready: (Video) -> Unit): String? {
        val media = MediaMetadataRetriever()
        try {
            var name = "Vidéo"
            var size: Long? = null
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) {
                    val n = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val s = it.getColumnIndex(OpenableColumns.SIZE)
                    if (n >= 0) name = it.getString(n) ?: name
                    if (s >= 0 && !it.isNull(s)) size = it.getLong(s)
                }
            }
            media.setDataSource(this, uri)
            val duration = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            var width = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            var height = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            if (rotation == "90" || rotation == "270") { val w = width; width = height; height = w }
            val decision = LocalMediaPolicy().validate(LocalVideoFacts(contentResolver.getType(uri), size, duration, width, height))
            if (decision is Decision.Rejected) return mediaMessage(decision.reason)
            val seconds = (duration ?: 0) / 1000
            ready(Video(uri, name, String.format(Locale.FRANCE, "%d:%02d • %d × %d • %.1f Mo", seconds / 60, seconds % 60, width, height, (size ?: 0) / 1_000_000.0)))
            return null
        } catch (_: Exception) {
            return "Impossible de lire cette vidéo."
        } finally {
            runCatching { media.release() }
        }
    }

    // ---- Share ----

    private fun share() {
        val current = video ?: return
        val words = listOf(caption.trim(), hashtags.trim()).filter { it.isNotEmpty() }.joinToString("\n")
        if (words.isNotEmpty()) copy(words)
        val send = Intent(Intent.ACTION_SEND).setType("video/*").putExtra(Intent.EXTRA_STREAM, current.uri)
            .putExtra(Intent.EXTRA_TEXT, words).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val opened = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill").any { launch(Intent(send).setPackage(it)) } ||
            launch(Intent.createChooser(send, "Partager la vidéo"))
        // Android does not say whether the post was finished, so the history never claims it was published.
        store.add(Store.Entry(System.currentTimeMillis(), current.name, words, opened))
        message = if (!opened) "Impossible d'ouvrir TikTok." else if (words.isEmpty()) "Termine la publication dans TikTok."
            else "Ta légende est copiée : colle-la dans TikTok avant de publier."
        if (opened && words.isNotEmpty()) Toast.makeText(this, "Légende copiée", Toast.LENGTH_SHORT).show()
        show()
    }

    private fun launch(intent: Intent) = try { startActivity(intent); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
    private fun copy(words: String) = getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Légende TikTok", words))

    // ---- Bubble ----

    private fun startBubble() { runCatching { FloatingBubbleService.start(this) } }

    private fun toggleBubble(on: Boolean) {
        if (!on) { store.bubble = false; FloatingBubbleService.stop(this) }
        else if (Settings.canDrawOverlays(this)) enableBubble()
        else {
            waitingForOverlay = true
            if (!launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))) { waitingForOverlay = false; show() }
        }
    }

    private fun enableBubble() {
        store.bubble = true
        // The bubble works without this permission: only its notification stays hidden.
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        startBubble()
        show()
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        val uri = data?.data
        if (request == 1 && result == RESULT_OK && uri != null) importFile(uri)
    }

    // ---- Screens ----

    private fun build() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(background)
        page = LinearLayout(this)
        page.orientation = LinearLayout.VERTICAL
        page.setPadding(dp(20), dp(20), dp(20), dp(20))
        scroll = ScrollView(this)
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val bar = LinearLayout(this)
        bar.setBackgroundColor(panel)
        listOf("Accueil", "Historique", "Réglages").forEachIndexed { index, name ->
            val item = TextView(this)
            item.text = name
            item.gravity = Gravity.CENTER
            item.setPadding(0, dp(16), 0, dp(16))
            item.setOnClickListener { tab = index; show(); scroll.scrollTo(0, 0) }
            bar.addView(item, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        root.addView(bar)
        this.bar = bar
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            root.setOnApplyWindowInsetsListener { view, insets ->
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                view.setPadding(i.left, i.top, i.right, i.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(root)
        window.statusBarColor = background
        window.navigationBarColor = panel
        if (Build.VERSION.SDK_INT >= 30) {
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        show()
    }

    private lateinit var bar: LinearLayout

    private fun show() {
        progressBar = null
        page.removeAllViews()
        for (i in 0 until bar.childCount) {
            val item = bar.getChildAt(i) as TextView
            item.setTextColor(if (i == tab) accent else muted)
            item.typeface = if (i == tab) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        when (tab) { 0 -> home(); 1 -> history(); else -> settings() }
    }

    private fun home() {
        page.addView(label("Repost TikTok", 28f, text, true))
        val card = card("Lien TikTok")
        card.addView(field("Colle un lien TikTok", link, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI) { link = it })
        if (busy) {
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
            bar.isIndeterminate = true
            card.addView(bar, space())
            progressBar = bar
            card.addView(button("Annuler", false) { job++; busy = false; message = ""; show() }, space())
        } else {
            card.addView(button("Coller", false) {
                val clip = getSystemService(ClipboardManager::class.java)?.primaryClip
                val pasted = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this).toString().trim() else ""
                if (pasted.isEmpty()) message = "Presse-papiers vide." else { link = pasted; message = "" }
                show()
            }, space())
            card.addView(button("Télécharger et ouvrir TikTok", true) { importLink() }, space())
        }
        card.addView(label("Republie seulement tes vidéos ou celles que tu as le droit de réutiliser.", 12f, muted), space())
        if (message.isNotEmpty()) page.addView(label(message, 15f, accent), space(16))

        val words = card("Légende")
        words.addView(field("Texte", caption, MULTILINE) { caption = it })
        words.addView(field("Hashtags", hashtags, MULTILINE) { hashtags = it }, space())
        words.addView(label("Copiés automatiquement à l'ouverture de TikTok.", 12f, muted), space())

        val file = card("Vidéo")
        video?.let { current ->
            file.addView(label(current.name, 15f, text, true))
            file.addView(label(current.details, 14f, muted), space(4))
            val player = VideoView(this)
            player.setVideoURI(current.uri)
            player.setOnPreparedListener { it.isLooping = true; player.seekTo(1) }
            player.setOnErrorListener { _, _, _ -> true }
            player.setOnClickListener { if (player.isPlaying) player.pause() else player.start() }
            file.addView(player, LinearLayout.LayoutParams(MATCH_PARENT, dp(360)).apply { topMargin = dp(10) })
            file.addView(label("Touche la vidéo pour lire ou mettre en pause.", 12f, muted), space(4))
            file.addView(button("Ouvrir dans TikTok", true) { share() }, space())
        }
        file.addView(button("Choisir une vidéo du téléphone", false) {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")
            try { startActivityForResult(pick, 1) } catch (_: ActivityNotFoundException) { message = "Aucun sélecteur de fichiers."; show() }
        }, space())
    }

    private fun history() {
        page.addView(label("Historique", 28f, text, true))
        val entries = store.history()
        if (entries.isEmpty()) { page.addView(label("Aucun partage pour le moment.", 15f, muted), space(16)); return }
        val format = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.FRANCE)
        entries.forEach { entry ->
            val card = card(entry.file)
            card.addView(label(format.format(Date(entry.time)) + if (entry.ok) " • Envoyé vers TikTok" else " • Échec", 13f, muted))
            if (entry.text.isNotEmpty()) {
                card.addView(label(entry.text, 14f, text), space(6))
                card.addView(button("Copier la légende", false) { copy(entry.text); Toast.makeText(this, "Légende copiée", Toast.LENGTH_SHORT).show() }, space())
            }
            card.addView(button("Supprimer", false) { store.remove(entry); show() }, space())
        }
        page.addView(button("Tout effacer", false) {
            AlertDialog.Builder(this).setTitle("Effacer l'historique ?")
                .setPositiveButton("Effacer") { _, _ -> store.clear(); show() }.setNegativeButton("Annuler", null).show()
        }, space(16))
    }

    private fun settings() {
        page.addView(label("Réglages", 28f, text, true))
        val bubble = card("Bulle flottante")
        bubble.addView(switch("Afficher la bulle", store.bubble) { toggleBubble(it) })
        bubble.addView(label("Dans la bulle, « Continuer » télécharge la vidéo puis ouvre TikTok.", 12f, muted), space())
        val words = card("Par défaut pour chaque post")
        var newCaption = store.caption
        var newHashtags = store.hashtags
        words.addView(field("Légende", newCaption, MULTILINE) { newCaption = it })
        words.addView(field("Hashtags", newHashtags, MULTILINE) { newHashtags = it }, space())
        words.addView(button("Enregistrer", true) {
            store.caption = newCaption.trim(); store.hashtags = newHashtags.trim()
            caption = store.caption; hashtags = store.hashtags
            Toast.makeText(this, "Enregistré", Toast.LENGTH_SHORT).show()
        }, space())
        val look = card("Apparence")
        look.addView(switch("Thème sombre", store.dark) { store.dark = it; build() })
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        page.addView(label("Version $version", 12f, muted), space(16))
    }

    private fun progress(percent: Int) {
        val bar = progressBar ?: return
        bar.isIndeterminate = percent < 0
        if (percent >= 0) bar.progress = percent
    }

    // ---- View helpers ----

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun space(top: Int = 10) = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) }

    private fun shape(color: Int, radius: Int, stroke: Int? = null): GradientDrawable {
        val shape = GradientDrawable()
        shape.setColor(color)
        shape.cornerRadius = dp(radius).toFloat()
        if (stroke != null) shape.setStroke(dp(1), stroke)
        return shape
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val view = TextView(this)
        view.text = value
        view.textSize = size
        view.setTextColor(color)
        if (bold) view.typeface = Typeface.DEFAULT_BOLD
        return view
    }

    private fun card(title: String): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = shape(panel, 20)
        card.setPadding(dp(18), dp(16), dp(18), dp(16))
        card.addView(label(title, 17f, text, true), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) })
        page.addView(card, space(16))
        return card
    }

    private fun button(name: String, main: Boolean, action: () -> Unit): Button {
        val button = Button(this)
        button.text = name
        button.isAllCaps = false
        button.stateListAnimator = null
        button.setTextColor(if (!main) accent else if (dark) Color.parseColor("#090B10") else Color.WHITE)
        button.background = if (main) shape(accent, 14) else shape(Color.TRANSPARENT, 14, muted)
        button.setOnClickListener { action() }
        return button
    }

    private fun field(hint: String, value: String, type: Int, changed: (String) -> Unit): EditText {
        val field = EditText(this)
        field.hint = hint
        field.inputType = type
        field.setText(value)
        field.setTextColor(text)
        field.setHintTextColor(muted)
        field.background = shape(background, 12, muted)
        field.setPadding(dp(12), dp(12), dp(12), dp(12))
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { changed(s?.toString().orEmpty()) }
        })
        return field
    }

    private fun switch(name: String, on: Boolean, changed: (Boolean) -> Unit): Switch {
        val view = Switch(this)
        view.text = name
        view.setTextColor(text)
        view.textSize = 15f
        view.isChecked = on
        view.setOnCheckedChangeListener { _, value -> changed(value) }
        return view
    }

    private fun linkMessage(error: LinkError) = when (error) {
        LinkError.INVALID_LINK -> "Lien invalide."
        LinkError.UNAVAILABLE -> "Cette vidéo n'existe pas ou a été supprimée."
        LinkError.PRIVATE -> "Cette vidéo est privée."
        LinkError.LOGIN_REQUIRED -> "TikTok demande une connexion pour cette vidéo."
        LinkError.PHOTO_POST -> "Ce post contient des photos, pas une vidéo."
        LinkError.RATE_LIMITED -> "TikTok reçoit trop de demandes. Réessaie plus tard."
        LinkError.REFUSED, LinkError.NO_VIDEO_DATA -> "TikTok n'a pas donné accès à la vidéo. Choisis le fichier depuis ton téléphone."
        LinkError.TOO_LARGE -> "La vidéo dépasse la limite de 1 Gio."
        LinkError.NETWORK -> "Problème de connexion. Vérifie internet et réessaie."
    }

    private fun mediaMessage(reason: Reason) = when (reason) {
        Reason.MIME_UNKNOWN, Reason.UNSUPPORTED_FORMAT -> "Format non pris en charge. Essaie une vidéo MP4 ou MOV."
        Reason.SIZE_UNKNOWN -> "Impossible de vérifier la taille du fichier."
        Reason.EMPTY_FILE -> "Le fichier vidéo est vide."
        Reason.FILE_TOO_LARGE -> "La vidéo dépasse la limite de 1 Gio."
        Reason.VIDEO_TOO_LONG -> "La vidéo dépasse 10 minutes."
        Reason.INVALID_DURATION, Reason.INVALID_DIMENSIONS -> "Impossible de lire cette vidéo."
    }

    private companion object {
        const val MULTILINE = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }
}
