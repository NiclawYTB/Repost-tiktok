package com.niclaw.reposttiktok

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.content.Context
import android.widget.VideoView
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.repostDataStore by preferencesDataStore(name = "repost_settings")
private val TagsKey = stringPreferencesKey("default_hashtags")
data class DraftUiState(val videoUri: Uri? = null, val caption: String = "", val hashtags: String = "#fyp #tiktok", val notice: String? = null)

class RepostViewModel : ViewModel() {
 private val _state = MutableStateFlow(DraftUiState()); val state = _state.asStateFlow()
 fun selectVideo(uri: Uri) { _state.value = _state.value.copy(videoUri = uri, notice = null) }
 fun setCaption(v: String) { _state.value = _state.value.copy(caption = v) }
 fun setHashtags(v: String) { _state.value = _state.value.copy(hashtags = v) }
 fun setNotice(v: String?) { _state.value = _state.value.copy(notice = v) }
 fun loadTags(c: Context) { viewModelScope.launch { _state.value = _state.value.copy(hashtags = c.repostDataStore.data.first()[TagsKey] ?: "#fyp #tiktok") } }
 fun saveTags(c: Context) { viewModelScope.launch { c.repostDataStore.edit { it[TagsKey] = _state.value.hashtags.trim() }; setNotice("Hashtags enregistrés sur cet appareil.") } }
 fun share(c: Context) {
  val uri = _state.value.videoUri ?: run { setNotice("Importe d'abord une vidéo."); return }
  val text = listOf(_state.value.caption.trim(), _state.value.hashtags.trim()).filter { it.isNotBlank() }.joinToString("\n")
  val intent = Intent(Intent.ACTION_SEND).apply { type = "video/*"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, text); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
  try { c.startActivity(Intent.createChooser(intent, "Continuer le partage")); setNotice("Partage ouvert. Termine et confirme la publication dans TikTok.") } catch (_: Exception) { setNotice("Aucune application compatible pour partager cette vidéo.") }
 }
}
private val Bg = Color(0xFF090B10); private val Panel = Color(0xFF151923); private val Accent = Color(0xFF55E6D0); private val Muted = Color(0xFF9AA4B2)
class MainActivity : ComponentActivity() { override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { RepostApp() } } }
@Composable fun RepostApp(vm: RepostViewModel = viewModel()) {
 val nav = rememberNavController(); val s by vm.state.collectAsState(); val c = LocalContext.current
 LaunchedEffect(Unit) { vm.loadTags(c) }
 val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(vm::selectVideo) }
 MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Panel, onBackground = Color.White, onSurface = Color.White)) {
  Scaffold(containerColor = Bg, bottomBar = { NavigationBar(containerColor = Panel) {
   NavigationBarItem(selected = nav.currentDestination?.route == "home", onClick = { nav.navigate("home") { launchSingleTop = true } }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Accueil") })
   NavigationBarItem(selected = nav.currentDestination?.route == "caption", onClick = { nav.navigate("caption") { launchSingleTop = true } }, icon = { Icon(Icons.Default.Edit, null) }, label = { Text("Légende") })
   NavigationBarItem(selected = nav.currentDestination?.route == "settings", onClick = { nav.navigate("settings") { launchSingleTop = true } }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Réglages") })
  } }) { p -> NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(p)) {
   composable("home") { Home(s, { picker.launch("video/*") }, { nav.navigate("preview") }, { nav.navigate("caption") }) }
   composable("preview") { Preview(s, { picker.launch("video/*") }, { nav.navigate("caption") }) }
   composable("caption") { Caption(s, vm, { vm.share(c) }) }
   composable("settings") { Settings(s, vm) }
  } }
 }
}
@Composable private fun Home(s: DraftUiState, import: () -> Unit, preview: () -> Unit, caption: () -> Unit) {
 Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
  Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("REPOST", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold); Text("TikTok Studio", fontSize = 29.sp, fontWeight = FontWeight.Bold); Text("Prépare ta prochaine vidéo.", color = Muted) }; Icon(Icons.Default.AutoAwesome, null, tint = Accent, modifier = Modifier.size(34.dp)) }
  Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
   Text("Ton contenu, prêt à publier", fontSize = 20.sp, fontWeight = FontWeight.SemiBold); Text("Importe une vidéo de ton téléphone, prévisualise-la et prépare une légende avec tes hashtags.", color = Muted)
   Button(onClick = import, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.VideoLibrary, null); Spacer(Modifier.width(10.dp)); Text("Importer une vidéo") }
   if (s.videoUri != null) OutlinedButton(onClick = preview, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PlayCircle, null); Spacer(Modifier.width(8.dp)); Text("Prévisualiser la vidéo") }
  } }
  Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("En 3 étapes", fontWeight = FontWeight.Bold); Step("01", "Importe ta vidéo"); Step("02", "Ajoute ta légende & tes tags"); Step("03", "Ouvre TikTok pour finaliser le post"); Text("La publication reste sous ton contrôle.", color = Muted, fontSize = 12.sp) } }
  OutlinedButton(onClick = caption, modifier = Modifier.fillMaxWidth()) { Text("Préparer la légende", color = Accent); Icon(Icons.Default.ArrowForward, null, tint = Accent) }; s.notice?.let { Text(it, color = Accent) }
 }
}
@Composable private fun Step(n: String, t: String) { Row(verticalAlignment = Alignment.CenterVertically) { Text(n, color = Accent, fontWeight = FontWeight.Bold); Spacer(Modifier.width(14.dp)); Text(t) } }
@Composable private fun Preview(s: DraftUiState, import: () -> Unit, caption: () -> Unit) {
 val context = LocalContext.current
 var metadata by remember(s.videoUri) { mutableStateOf<VideoMetadata?>(null) }
 LaunchedEffect(s.videoUri) { metadata = s.videoUri?.let { runCatching { VideoMetadataReader.read(context.contentResolver, it) }.getOrNull() } }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
  Text("Aperçu vidéo", fontSize = 26.sp, fontWeight = FontWeight.Bold)
  if (s.videoUri != null) key(s.videoUri) { AndroidView(factory = { ctx -> VideoView(ctx).apply { setVideoURI(s.videoUri); setOnPreparedListener { it.isLooping = true; start() } } }, modifier = Modifier.fillMaxWidth().height(430.dp).background(Color.Black, RoundedCornerShape(20.dp))) }
  else Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().height(300.dp)) { Box(contentAlignment = Alignment.Center) { Text("Aucune vidéo sélectionnée", color = Muted) } }
  metadata?.let { info -> Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(info.displayName, fontWeight = FontWeight.SemiBold); Text("Durée : ${info.durationLabel}  •  ${info.resolutionLabel}", color = Muted); Text("Taille : ${info.sizeLabel}  •  ${info.mimeType ?: "Type inconnu"}", color = Muted, fontSize = 12.sp) } } }
  Button(onClick = import, modifier = Modifier.fillMaxWidth()) { Text("Choisir une vidéo") }; Button(onClick = caption, modifier = Modifier.fillMaxWidth(), enabled = s.videoUri != null) { Text("Continuer vers la légende") }
 }
}
@Composable private fun Caption(s: DraftUiState, vm: RepostViewModel, share: () -> Unit) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
  Text("Ta légende", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("Écris ton texte, puis ajuste les hashtags.", color = Muted)
  OutlinedTextField(value = s.caption, onValueChange = vm::setCaption, label = { Text("Légende") }, modifier = Modifier.fillMaxWidth(), minLines = 4, colors = fields())
  OutlinedTextField(value = s.hashtags, onValueChange = vm::setHashtags, label = { Text("Hashtags") }, modifier = Modifier.fillMaxWidth(), minLines = 3, colors = fields())
  Text("${s.caption.length + s.hashtags.length} caractères (estimation)", color = Muted, fontSize = 12.sp)
  Button(onClick = share, enabled = s.videoUri != null, modifier = Modifier.fillMaxWidth().height(54.dp)) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text("Continuer vers TikTok") }
  Text("TikTok peut ne pas reprendre automatiquement la légende. Vérifie le contenu avant publication.", color = Muted, fontSize = 12.sp); s.notice?.let { Text(it, color = Accent) }
 }
}
@Composable private fun Settings(s: DraftUiState, vm: RepostViewModel) {
 val c = LocalContext.current
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
  Text("Paramètres", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("Tes hashtags par défaut seront proposés dans chaque légende.", color = Muted)
  OutlinedTextField(value = s.hashtags, onValueChange = vm::setHashtags, label = { Text("Hashtags prédéfinis") }, modifier = Modifier.fillMaxWidth(), minLines = 4, colors = fields())
  Button(onClick = { vm.saveTags(c) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("Enregistrer les paramètres") }
  s.notice?.let { Text(it, color = Accent) }; Text("Stockage local uniquement • aucun mot de passe TikTok demandé.", color = Muted, fontSize = 12.sp)
 }
}
@Composable private fun fields() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF343B49), focusedLabelColor = Accent, cursorColor = Accent)
