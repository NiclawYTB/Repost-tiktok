package com.niclaw.reposttiktok.feature.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(vm: HistoryViewModel) {
    val entries by vm.entries.collectAsState()
    val context = LocalContext.current
    var selected by remember { mutableStateOf<HistoryEntry?>(null) }
    var clearDialog by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Historique", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { clearDialog = true }, enabled = entries.isNotEmpty()) { Text("Tout effacer") }
        } }
        if(entries.isEmpty()) item { Text("Aucune opération enregistrée pour le moment.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(entries, key = { it.id }) { entry ->
            Card(onClick = { selected = entry }) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(entry.videoFileName, style = MaterialTheme.typography.titleMedium)
                    Text(date(entry.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(statusLabel(entry.status), color = statusColor(entry.status))
                    Row {
                        TextButton(onClick = { copyCaption(context, entry.caption) }) { Text("Copier légende") }
                        TextButton(onClick = { vm.delete(entry) }) { Text("Supprimer") }
                    }
                }
            }
        }
    }
    selected?.let { entry ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text(entry.videoFileName) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(date(entry.timestamp)); Text("État : ${statusLabel(entry.status)}")
                Text("Légende : ${entry.caption}"); Text("Hashtags : ${entry.hashtags}")
                entry.errorMessage?.let { Text("Erreur : $it", color = MaterialTheme.colorScheme.error) }
                entry.publishedUrl?.let { Text("Lien publié : $it", color = MaterialTheme.colorScheme.primary) }
            }
        }, confirmButton = { TextButton(onClick = { copyCaption(context, entry.caption) }) { Text("Copier la légende") } }, dismissButton = { TextButton(onClick = { selected = null }) { Text("Fermer") } })
    }
    if(clearDialog) AlertDialog(onDismissRequest = { clearDialog = false }, title = { Text("Effacer l'historique ?") }, text = { Text("Cette action supprimera toutes les opérations locales.") }, confirmButton = { TextButton(onClick = { vm.clear(); clearDialog = false }) { Text("Tout effacer") } }, dismissButton = { TextButton(onClick = { clearDialog = false }) { Text("Annuler") } })
}
private fun date(time: Long) = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault()).format(Date(time))
private fun statusLabel(status: OperationStatus) = when(status) {
    OperationStatus.PREPARED -> "Préparé"
    OperationStatus.SENT_TO_TIKTOK -> "Transmis à TikTok"
    OperationStatus.AWAITING_CONFIRMATION -> "En attente de confirmation"
    OperationStatus.PUBLISHED -> "Publié (confirmé)"
    OperationStatus.FAILED -> "Échec"
}
@Composable private fun statusColor(status: OperationStatus) = when(status) {
    OperationStatus.PUBLISHED -> MaterialTheme.colorScheme.primary
    OperationStatus.FAILED -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.secondary
}
private fun copyCaption(context: Context, caption: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Légende TikTok", caption))
}
