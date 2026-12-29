package com.niclaw.reposttiktok

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings as AndroidSettings
import android.content.Context
import android.webkit.WebSettings
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.niclaw.reposttiktok.core.caption.HashtagComposer
import com.niclaw.reposttiktok.core.model.AppSettings
import com.niclaw.reposttiktok.core.model.HashtagInsertionMode
import com.niclaw.reposttiktok.feature.history.HistoryEntry
import com.niclaw.reposttiktok.feature.history.HistoryScreen
import com.niclaw.reposttiktok.feature.history.HistoryViewModel
import com.niclaw.reposttiktok.feature.history.OperationStatus
import com.niclaw.reposttiktok.feature.settings.SettingsScreen
import com.niclaw.reposttiktok.feature.settings.SettingsViewModel
import com.reposttiktok.core.validation.TikTokUrlValidator
import com.reposttiktok.core.media.VideoMetadata
import com.reposttiktok.core.media.VideoMetadataReader
import com.reposttiktok.core.media.MetadataResult
import com.reposttiktok.core.media.LocalMediaPolicy
import com.reposttiktok.core.media.LocalVideoFacts
import com.reposttiktok.core.media.Decision
import com.reposttiktok.core.media.MetadataError
import com.reposttiktok.core.media.Reason
import com.reposttiktok.core.link.LinkError
import com.reposttiktok.core.link.LinkException
import com.reposttiktok.core.link.TikTokVideoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.update
import dev.reposttiktok.overlay.FloatingBubbleService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

data class DraftUiState(val videoUri: Uri? = null, val metadata: VideoMetadata? = null, val caption: String = "", val hashtags: String = "#fyp #tiktok", val notice: String? = null, val link: String = "", val validLink: String? = null, val linkError: String? = null, val linkReceived: Boolean = false, val linkImporting: Boolean = false, val linkProgress: Float? = null, val linkImported: Boolean = false)

class RepostViewModel : ViewModel() {
 private val _state = MutableStateFlow(DraftUiState()); val state = _state.asStateFlow()
 fun selectVideo(uri: Uri, metadata: VideoMetadata) { _state.value = _state.value.copy(videoUri = uri, metadata = metadata, notice = null) }
 fun clearVideo(notice: String) { _state.value = _state.value.copy(videoUri = null, metadata = null, notice = notice) }
 private val policy = LocalMediaPolicy(); private var importJob: Job? = null
 fun importFile(c: Context, uri: Uri) { cancelImport(); importJob = viewModelScope.launch { check(c, uri) } }
 /** Every video goes through this check, whether picked on the phone or imported from a link. */
 private suspend fun check(c: Context, uri: Uri): Boolean {
  clearVideo("Analyse de la vidéo…")
  val error = when (val result = VideoMetadataReader(c).read(uri)) {
   is MetadataResult.Ready -> {
    val info = result.metadata
    when (val decision = policy.validate(LocalVideoFacts(info.mimeType, info.sizeBytes, info.durationMs, info.displayWidth, info.displayHeight))) {
     Decision.Accepted -> { selectVideo(uri, info); return true }
     is Decision.Rejected -> mediaReasonMessage(decision.reason)
    }
   }
   is MetadataResult.Error -> metadataMessage(result.reason)
  }
  setNotice(error); return false
 }
 fun importLink(c: Context, cleanup: Boolean) {
  val link = _state.value.validLink ?: return
  cancelImport()
  importJob = viewModelScope.launch {
   _state.value = _state.value.copy(linkImporting = true, linkProgress = null, linkError = null)
   try {
    val agent = runCatching { WebSettings.getDefaultUserAgent(c) }.getOrNull()
    val file = withContext(Dispatchers.IO) {
     val folder = File(c.cacheDir, "imports").apply { mkdirs() }
     // Recent files stay: TikTok may still be reading the last shared one.
     if (cleanup) folder.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > DAY_MS }?.forEach { it.delete() }
     val source = TikTokVideoSource(agent)
     val video = source.resolve(link)
     File(folder, video.fileName).also { target ->
      var shown = -1
      source.download(video, target, LocalMediaPolicy.DEFAULT_MAX_SIZE_BYTES) { done, total ->
       ensureActive()
       val percent = if (total > 0) (done * 100 / total).toInt() else -1
       if (percent != shown) { shown = percent; _state.update { it.copy(linkProgress = percent / 100f) } }
      }
     }
    }
    if (check(c, FileProvider.getUriForFile(c, c.packageName + ".files", file))) _state.value = _state.value.copy(linkImported = true)
   } catch (e: LinkException) {
    _state.value = _state.value.copy(linkError = importMessage(e.error))
   } finally {
    // A newer import owns the progress display once this one has been cancelled.
    if (isActive) _state.value = _state.value.copy(linkImporting = false, linkProgress = null)
   }
  }
 }
 fun cancelImport() { importJob?.cancel(); _state.value = _state.value.copy(linkImporting = false, linkProgress = null) }
 fun importHandled() { _state.value = _state.value.copy(linkImported = false) }
 fun setCaption(v: String) { _state.value = _state.value.copy(caption = v) }
 fun setHashtags(v: String) { _state.value = _state.value.copy(hashtags = v) }
 fun setNotice(v: String?) { _state.value = _state.value.copy(notice = v) }
 private var preset = AppSettings(); private var presetCaption = ""
 // Prefills the draft when the saved caption or hashtags change. A caption typed for this post is kept.
 fun applyPreset(new: AppSettings) {
  val tagsChanged = new.hashtags != preset.hashtags || new.hashtagInsertionMode != preset.hashtagInsertionMode
  if (!tagsChanged && new.defaultCaption == preset.defaultCaption) return
  preset = new
  val draft = _state.value; val untouched = draft.caption.isBlank() || draft.caption == presetCaption
  val base = if (untouched) new.defaultCaption else draft.caption
  val append = new.hashtagInsertionMode == HashtagInsertionMode.APPEND_TO_CAPTION
  val caption = if (append) HashtagComposer.compose(base, new.hashtags) else base
  if (untouched) presetCaption = caption
  val hashtags = if (append) "" else if (tagsChanged) new.hashtags.filter { it.enabled }.joinToString(" ") { it.text } else draft.hashtags
  _state.value = draft.copy(caption = caption, hashtags = hashtags)
 }
 fun setLink(v: String) { if (_state.value.linkImporting) cancelImport(); _state.value = _state.value.copy(link = v, validLink = null, linkError = null) }
 fun checkLink() {
  _state.value = when (val r = TikTokUrlValidator.validate(_state.value.link)) {
   is TikTokUrlValidator.Result.Valid -> _state.value.copy(validLink = r.normalized, linkError = null)
   is TikTokUrlValidator.Result.Invalid -> _state.value.copy(validLink = null, linkError = linkMessage(r.reason))
  }
 }
 fun receiveLink(v: String) { setLink(v); checkLink(); _state.value = _state.value.copy(linkReceived = true) }
 fun linkHandled() { _state.value = _state.value.copy(linkReceived = false) }
 fun share(c: Context, record: (HistoryEntry) -> Unit) {
  val uri = _state.value.videoUri ?: run { setNotice("Importe d'abord une vidéo."); return }
  val text = listOf(_state.value.caption.trim(), _state.value.hashtags.trim()).filter { it.isNotBlank() }.joinToString("\n")
  val intent = Intent(Intent.ACTION_SEND).apply { type = "video/*"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, text); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
  val entry = HistoryEntry(timestamp = System.currentTimeMillis(), videoFileName = fileName(c, uri), caption = _state.value.caption.trim(), hashtags = _state.value.hashtags.trim(), status = OperationStatus.PREPARED)
  // Android does not tell whether the post was finished, so it is never recorded as sent or published.
  // TikTok often ignores shared text, so the caption is also ready to paste.
  if (text.isNotBlank()) c.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Légende TikTok", text))
  try {
   if (!openTikTok(c, intent)) c.startActivity(Intent.createChooser(intent, "Continuer le partage"))
   record(entry); setNotice(if (text.isBlank()) "Vidéo envoyée. Termine la publication dans TikTok." else "Vidéo envoyée. Ta légende est copiée : colle-la dans TikTok avant de publier.")
  }
  catch (_: Exception) { val error = "Aucune application compatible pour partager cette vidéo."; record(entry.copy(status = OperationStatus.FAILED, errorMessage = error)); setNotice(error) }
 }
}
private val TIKTOK_PACKAGES = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
private fun openTikTok(c: Context, share: Intent): Boolean = TIKTOK_PACKAGES.any { name ->
 try { c.startActivity(Intent(share).setPackage(name)); true } catch (_: ActivityNotFoundException) { false }
}
private const val DAY_MS = 86_400_000L
private fun importMessage(error: LinkError) = when (error) {
 LinkError.INVALID_LINK -> "Lien invalide."
 LinkError.UNAVAILABLE -> "Cette vidéo n'existe pas ou a été supprimée."
 LinkError.PRIVATE -> "Cette vidéo est privée."
 LinkError.LOGIN_REQUIRED -> "TikTok demande une connexion pour cette vidéo. Importe plutôt le fichier depuis ton téléphone."
 LinkError.PHOTO_POST -> "Ce post contient des photos, pas une vidéo."
 LinkError.RATE_LIMITED -> "TikTok reçoit trop de demandes. Réessaie plus tard."
 LinkError.REFUSED, LinkError.NO_VIDEO_DATA -> "TikTok n'a pas donné accès à la vidéo. Importe plutôt le fichier depuis ton téléphone."
 LinkError.TOO_LARGE -> "La vidéo dépasse la limite de 1 Gio."
 LinkError.NETWORK -> "Problème de connexion. Vérifie internet et réessaie."
}
private fun metadataMessage(error: MetadataError) = when (error) {
 MetadataError.UNSUPPORTED_URI_SCHEME -> "Source de fichier non prise en charge."
 MetadataError.ACCESS_DENIED -> "Accès au fichier refusé. Sélectionne-le à nouveau."
 MetadataError.MISSING_OR_INVALID_METADATA -> "Les métadonnées de cette vidéo sont incomplètes."
 MetadataError.UNREADABLE_OR_UNSUPPORTED_MEDIA -> "Impossible de lire cette vidéo ou son format est incompatible."
}
private fun mediaReasonMessage(reason: Reason) = when (reason) {
 Reason.MIME_UNKNOWN -> "Format vidéo inconnu : sélectionne un fichier vidéo standard."
 Reason.UNSUPPORTED_FORMAT -> "Format non pris en charge. Essaie une vidéo MP4 ou MOV."
 Reason.SIZE_UNKNOWN -> "Impossible de vérifier la taille du fichier. Réimporte-le depuis le stockage local."
 Reason.EMPTY_FILE -> "Le fichier vidéo est vide."
 Reason.FILE_TOO_LARGE -> "La vidéo dépasse la limite de 1 Gio."
 Reason.INVALID_DURATION -> "Impossible de lire la durée de la vidéo."
 Reason.VIDEO_TOO_LONG -> "La vidéo dépasse la durée maximale de 10 minutes."
 Reason.INVALID_DIMENSIONS -> "Impossible de lire les dimensions de la vidéo."
}
private fun videoDetails(info: VideoMetadata): String {
 val seconds = info.durationMs / 1000
 val size = info.sizeBytes?.let { String.format(Locale.FRANCE, " • %.1f Mo", it / 1_000_000.0) }.orEmpty()
 return String.format(Locale.FRANCE, "%d:%02d", seconds / 60, seconds % 60) + " • ${info.displayWidth} × ${info.displayHeight}" + size
}
private fun linkMessage(reason: TikTokUrlValidator.Reason) = when (reason) {
 TikTokUrlValidator.Reason.EMPTY -> "Colle d'abord un lien."
 TikTokUrlValidator.Reason.HTTPS_REQUIRED -> "Le lien doit commencer par https://"
 TikTokUrlValidator.Reason.HOST_NOT_ALLOWED, TikTokUrlValidator.Reason.IP_ADDRESS_NOT_ALLOWED -> "Ce n'est pas un lien TikTok."
 else -> "Lien invalide."
}
private fun fileName(c: Context, uri: Uri): String = runCatching {
 c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull() ?: "Vidéo"

private val DarkColors = darkColorScheme(primary = Color(0xFF55E6D0), background = Color(0xFF090B10), surface = Color(0xFF151923), onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color(0xFF9AA4B2), outline = Color(0xFF343B49))
private val LightColors = lightColorScheme(primary = Color(0xFF00695C), background = Color(0xFFF5F7FA), surface = Color.White, onBackground = Color(0xFF11151C), onSurface = Color(0xFF11151C), onSurfaceVariant = Color(0xFF55606E), outline = Color(0xFFB6BEC9))

class MainActivity : ComponentActivity() {
 private val vm: RepostViewModel by viewModels()
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  if (savedInstanceState == null) handleLink(intent)
  setContent { RepostApp(vm) }
 }
 override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleLink(intent) }
 private fun handleLink(intent: Intent) {
  if (intent.action == FloatingBubbleService.ACTION_PREPARE_LINK) intent.getStringExtra(FloatingBubbleService.EXTRA_TIKTOK_URL)?.let(vm::receiveLink)
 }
}
@Composable fun RepostApp(vm: RepostViewModel, settingsVm: SettingsViewModel = viewModel(), historyVm: HistoryViewModel = viewModel()) {
 val nav = rememberNavController(); val s by vm.state.collectAsState(); val c = LocalContext.current
 val settings by settingsVm.settings.collectAsState(); val route = nav.currentBackStackEntryAsState().value?.destination?.route
 LaunchedEffect(settings) { vm.applyPreset(settings) }
 val activity = LocalActivity.current as? ComponentActivity
 LaunchedEffect(settings.darkTheme) {
  val bars = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { settings.darkTheme }
  activity?.enableEdgeToEdge(bars, bars)
 }
 // The saved setting drives the service. It is stopped only after having been on, so the
 // default value emitted before DataStore loads does not hide a bubble already on screen.
 var bubbleWasOn by remember { mutableStateOf(false) }
 LaunchedEffect(settings.floatingBubbleEnabled) {
  if (settings.floatingBubbleEnabled) {
   bubbleWasOn = true
   if (AndroidSettings.canDrawOverlays(c)) runCatching { FloatingBubbleService.start(c) } else settingsVm.update { it.copy(floatingBubbleEnabled = false) }
  } else if (bubbleWasOn) { bubbleWasOn = false; FloatingBubbleService.stop(c) }
 }
 val enableBubble = { settingsVm.update { it.copy(floatingBubbleEnabled = true) }; Unit }
 // The bubble works without the notification permission, so the answer does not matter here.
 val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enableBubble() }
 val askThenEnable = { if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else enableBubble() }
 val overlayPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (AndroidSettings.canDrawOverlays(c)) askThenEnable() }
 val toggleBubble: (Boolean) -> Unit = { on ->
  if (!on) settingsVm.update { it.copy(floatingBubbleEnabled = false) }
  else if (AndroidSettings.canDrawOverlays(c)) askThenEnable()
  else overlayPermission.launch(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}")))
 }
 val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if (uri != null) {
   runCatching { c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
   vm.importFile(c.applicationContext, uri)
  }
 }
 MaterialTheme(colorScheme = if (settings.darkTheme) DarkColors else LightColors) {
  Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
   NavigationBarItem(selected = route == "home", onClick = { nav.navigate("home") { launchSingleTop = true } }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Accueil") })
   NavigationBarItem(selected = route == "caption", onClick = { nav.navigate("caption") { launchSingleTop = true } }, icon = { Icon(Icons.Default.Edit, null) }, label = { Text("Légende") })
   NavigationBarItem(selected = route == "history", onClick = { nav.navigate("history") { launchSingleTop = true } }, icon = { Icon(Icons.Default.History, null) }, label = { Text("Historique") })
   NavigationBarItem(selected = route == "settings", onClick = { nav.navigate("settings") { launchSingleTop = true } }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Réglages") })
  } }) { p -> NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(p)) {
   composable("home") { Home(s, vm, { vm.importLink(c.applicationContext, settings.cleanupTemporaryFiles) }, { picker.launch(arrayOf("video/*")) }, { nav.navigate("preview") }, { nav.navigate("caption") }) }
   composable("preview") { Preview(s, { picker.launch(arrayOf("video/*")) }, { nav.navigate("caption") }) }
   composable("caption") { Caption(s, vm, settings.hashtagInsertionMode == HashtagInsertionMode.SEPARATE_EDITABLE_SECTION, { vm.share(c) { historyVm.record(it) } }) }
   composable("history") { HistoryScreen(historyVm) }
   composable("settings") { SettingsScreen(settingsVm, toggleBubble) }
  }
   // Declared after NavHost: the graph must exist before navigating to a link sent by the bubble.
   LaunchedEffect(s.linkReceived) { if (s.linkReceived) { nav.navigate("home") { launchSingleTop = true }; vm.linkHandled(); vm.importLink(c.applicationContext, settings.cleanupTemporaryFiles) } }
   LaunchedEffect(s.linkImported) { if (s.linkImported) { vm.importHandled(); vm.share(c) { historyVm.record(it) } } }
  }
 }
}
@Composable private fun Home(s: DraftUiState, vm: RepostViewModel, importLink: () -> Unit, import: () -> Unit, preview: () -> Unit, caption: () -> Unit) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
  Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("REPOST", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold); Text("TikTok Studio", fontSize = 29.sp, fontWeight = FontWeight.Bold); Text("Prépare ta prochaine vidéo.", color = MaterialTheme.colorScheme.onSurfaceVariant) }; Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp)) }
  Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
   Text("Ton contenu, prêt à publier", fontSize = 20.sp, fontWeight = FontWeight.SemiBold); Text("Importe une vidéo de ton téléphone, prévisualise-la et prépare une légende avec tes hashtags.", color = MaterialTheme.colorScheme.onSurfaceVariant)
   Button(onClick = import, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.VideoLibrary, null); Spacer(Modifier.width(10.dp)); Text("Importer une vidéo") }
   if (s.videoUri != null) OutlinedButton(onClick = preview, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PlayCircle, null); Spacer(Modifier.width(8.dp)); Text("Prévisualiser la vidéo") }
  } }
  LinkCard(s, vm, importLink)
  Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("En 3 étapes", fontWeight = FontWeight.Bold); Step("01", "Importe ta vidéo"); Step("02", "Ajoute ta légende & tes tags"); Step("03", "Ouvre TikTok pour finaliser le post"); Text("La publication reste sous ton contrôle.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) } }
  OutlinedButton(onClick = caption, modifier = Modifier.fillMaxWidth()) { Text("Préparer la légende", color = MaterialTheme.colorScheme.primary); Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.primary) }; s.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
 }
}
@Composable private fun LinkCard(s: DraftUiState, vm: RepostViewModel, importLink: () -> Unit) {
 val uriHandler = LocalUriHandler.current
 Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
  Text("Lien TikTok", fontWeight = FontWeight.Bold)
  OutlinedTextField(value = s.link, onValueChange = vm::setLink, label = { Text("Colle un lien TikTok") }, singleLine = true, isError = s.linkError != null, supportingText = s.linkError?.let { e -> { Text(e) } }, modifier = Modifier.fillMaxWidth(), colors = fields())
  OutlinedButton(onClick = vm::checkLink, modifier = Modifier.fillMaxWidth()) { Text("Vérifier le lien") }
  s.validLink?.let { url ->
   Text("Lien valide : $url", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
   if (s.linkImporting) {
    val progress = s.linkProgress
    if (progress != null && progress >= 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
    TextButton(onClick = vm::cancelImport) { Text("Annuler") }
   } else {
    Button(onClick = importLink, modifier = Modifier.fillMaxWidth()) { Text("Télécharger et ouvrir TikTok") }
    Text("Republie seulement tes vidéos ou celles que tu as le droit de réutiliser.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
   }
   TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) { Text("Ouvrir dans TikTok") }
  }
 } }
}
@Composable private fun Step(n: String, t: String) { Row(verticalAlignment = Alignment.CenterVertically) { Text(n, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold); Spacer(Modifier.width(14.dp)); Text(t) } }
@Composable private fun Preview(s: DraftUiState, import: () -> Unit, caption: () -> Unit) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
  Text("Aperçu vidéo", fontSize = 26.sp, fontWeight = FontWeight.Bold)
  if (s.videoUri != null) key(s.videoUri) { AndroidView(factory = { ctx -> VideoView(ctx).apply { setVideoURI(s.videoUri); setOnPreparedListener { it.isLooping = true; start() } } }, modifier = Modifier.fillMaxWidth().height(430.dp).background(Color.Black, RoundedCornerShape(20.dp))) }
  else Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().height(300.dp)) { Box(contentAlignment = Alignment.Center) { Text("Aucune vidéo sélectionnée", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
  s.metadata?.let { info -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
   Text(info.displayName, fontWeight = FontWeight.SemiBold)
   Text(videoDetails(info), color = MaterialTheme.colorScheme.onSurfaceVariant)
  } } }
  Button(onClick = import, modifier = Modifier.fillMaxWidth()) { Text("Choisir une vidéo") }; Button(onClick = caption, modifier = Modifier.fillMaxWidth(), enabled = s.videoUri != null) { Text("Continuer vers la légende") }
  s.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
 }
}
@Composable private fun Caption(s: DraftUiState, vm: RepostViewModel, separateTags: Boolean, share: () -> Unit) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
  Text("Ta légende", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text(if (separateTags) "Écris ton texte, puis ajuste les hashtags." else "Tes hashtags sont ajoutés directement dans la légende.", color = MaterialTheme.colorScheme.onSurfaceVariant)
  OutlinedTextField(value = s.caption, onValueChange = vm::setCaption, label = { Text("Légende") }, modifier = Modifier.fillMaxWidth(), minLines = 4, colors = fields())
  if (separateTags) OutlinedTextField(value = s.hashtags, onValueChange = vm::setHashtags, label = { Text("Hashtags") }, modifier = Modifier.fillMaxWidth(), minLines = 3, colors = fields())
  Text("${s.caption.length + s.hashtags.length} caractères (estimation)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
  Button(onClick = share, enabled = s.videoUri != null, modifier = Modifier.fillMaxWidth().height(54.dp)) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text("Continuer vers TikTok") }
  Text("TikTok peut ne pas reprendre automatiquement la légende. Vérifie le contenu avant publication.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp); s.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
 }
}
@Composable private fun fields() = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary, unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedLabelColor = MaterialTheme.colorScheme.primary, cursorColor = MaterialTheme.colorScheme.primary)
