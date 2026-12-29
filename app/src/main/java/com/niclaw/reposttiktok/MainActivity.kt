package com.niclaw.reposttiktok

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.niclaw.reposttiktok.feature.settings.SettingsViewModel
import com.niclaw.reposttiktok.feature.history.HistoryViewModel
import com.niclaw.reposttiktok.feature.settings.SettingsScreen
import com.niclaw.reposttiktok.feature.history.HistoryScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val historyVm: HistoryViewModel = viewModel()
            val settings by settingsVm.settings.collectAsState()
            var tab by remember { mutableStateOf(0) }
            val scheme = if (settings.darkTheme) darkColorScheme(
                background = Color(0xFF101216), surface = Color(0xFF1B1F25),
                primary = Color(0xFF35D6C2), secondary = Color(0xFF9B7BFF)
            ) else lightColorScheme(
                primary = Color(0xFF087F75), secondary = Color(0xFF6750A4)
            )
            MaterialTheme(colorScheme = scheme) {
                Scaffold(bottomBar = {
                    NavigationBar {
                        NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Text("⚙") }, label = { Text("Paramètres") })
                        NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Text("◷") }, label = { Text("Historique") })
                    }
                }) { padding ->
                    Box(Modifier.padding(padding)) {
                        if (tab == 0) SettingsScreen(settingsVm) else HistoryScreen(historyVm)
                    }
                }
            }
        }
    }
}
