package com.niclaw.reposttiktok.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.niclaw.reposttiktok.core.caption.HashtagComposer
import com.niclaw.reposttiktok.core.model.*

@Composable
fun SettingsScreen(vm: SettingsViewModel, onBubbleToggle: (Boolean) -> Unit) {
    val settings by vm.settings.collectAsState()
    var tagInput by remember { mutableStateOf("") }
    var editIndex by remember { mutableIntStateOf(-1) }
    // Shown while typing: waiting for storage on each key would make the cursor jump.
    var captionInput by remember { mutableStateOf<String?>(null) }
    var resetDialog by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Paramètres", style = MaterialTheme.typography.headlineMedium) }
        item { Text("Personnalise le comportement de l'application.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Hashtags", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(tagInput, { tagInput = it; error = null }, Modifier.weight(1f), label = { Text(if(editIndex >= 0) "Modifier le hashtag" else "Ajouter un hashtag") }, singleLine = true)
                Button(onClick = {
                    val normalized = HashtagComposer.normalize(tagInput)
                    if (normalized == null) error = "Hashtag invalide. Lettres, chiffres et underscore uniquement."
                    else {
                        val list = settings.hashtags.toMutableList()
                        if (editIndex >= 0) list[editIndex] = Hashtag(normalized, list[editIndex].enabled)
                        else if (list.none { it.text.equals(normalized, true) }) list.add(Hashtag(normalized))
                        vm.update { it.copy(hashtags = list) }; tagInput = ""; editIndex = -1
                    }
                }) { Text(if(editIndex >= 0) "Enregistrer" else "Ajouter") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (settings.hashtags.isEmpty()) Text("Aucun hashtag enregistré.")
            settings.hashtags.forEachIndexed { index, tag ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(tag.enabled, { enabled -> vm.update { s -> s.copy(hashtags = s.hashtags.mapIndexed { i, t -> if(i == index) t.copy(enabled = enabled) else t }) } })
                    Text(tag.text, Modifier.weight(1f))
                    TextButton(onClick = { tagInput = tag.text; editIndex = index }) { Text("Modifier") }
                    TextButton(onClick = { vm.update { s -> s.copy(hashtags = s.hashtags.filterIndexed { i, _ -> i != index }) }; if(editIndex == index) editIndex = -1 }) { Text("Suppr.") }
                }
            }
            Text("Aperçu de la légende", style = MaterialTheme.typography.titleSmall)
            Text(HashtagComposer.compose(settings.defaultCaption.ifBlank { "Votre légende ici" }, settings.hashtags), color = MaterialTheme.colorScheme.primary)
        } } }
        item { Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Légende par défaut", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(captionInput ?: settings.defaultCaption, { captionInput = it; vm.update { s -> s.copy(defaultCaption = it) } }, Modifier.fillMaxWidth(), label = { Text("Texte prérempli (facultatif)") })
            Text("Insertion des hashtags")
            HashtagInsertionMode.entries.forEach { option ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(settings.hashtagInsertionMode == option, { vm.update { s -> s.copy(hashtagInsertionMode = option) } })
                    Text(if(option == HashtagInsertionMode.APPEND_TO_CAPTION) "Ajouter à la légende" else "Section séparée et modifiable")
                }
            }
        } } }
        item { Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Préférences", style = MaterialTheme.typography.titleLarge)
            SettingSwitch("Thème sombre", settings.darkTheme) { vm.update { s -> s.copy(darkTheme = it) } }
            SettingSwitch("Bulle flottante activée", settings.floatingBubbleEnabled, onBubbleToggle)
            Text("La bulle s'affiche par-dessus les autres applis pour coller un lien TikTok. Android te demandera l'autorisation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("À l'ouverture")
            OpenBehavior.entries.forEach { option ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(settings.openBehavior == option, { vm.update { s -> s.copy(openBehavior = option) } })
                    Text(when(option) { OpenBehavior.HOME -> "Accueil"; OpenBehavior.IMPORT -> "Import vidéo"; OpenBehavior.PREVIEW -> "Aperçu" })
                }
            }
            Text("Import vidéo")
            ImportPreference.entries.forEach { option ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(settings.importPreference == option, { vm.update { s -> s.copy(importPreference = option) } })
                    Text(when(option) { ImportPreference.KEEP_ORIGINAL -> "Conserver le fichier original"; ImportPreference.ASK_BEFORE_COPY -> "Demander avant copie"; ImportPreference.COPY_TO_APP -> "Copier dans l'application" })
                }
            }
            SettingSwitch("Nettoyer les fichiers temporaires", settings.cleanupTemporaryFiles) { vm.update { s -> s.copy(cleanupTemporaryFiles = it) } }
        } } }
        item { OutlinedButton(onClick = { resetDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Réinitialiser les paramètres") } }
    }
    if(resetDialog) AlertDialog(onDismissRequest = { resetDialog = false }, title = { Text("Réinitialiser ?") }, text = { Text("Toutes les préférences et la liste de hashtags seront remises à zéro.") }, confirmButton = { TextButton(onClick = { vm.reset(); captionInput = null; resetDialog = false }) { Text("Réinitialiser") } }, dismissButton = { TextButton(onClick = { resetDialog = false }) { Text("Annuler") } })
}
@Composable private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(checked, onChange)
    }
}
