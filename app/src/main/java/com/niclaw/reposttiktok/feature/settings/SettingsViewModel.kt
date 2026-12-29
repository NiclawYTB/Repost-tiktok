package com.niclaw.reposttiktok.feature.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.niclaw.reposttiktok.core.model.*
import com.niclaw.reposttiktok.core.storage.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
    fun update(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        repository.save(transform(settings.value))
    }
    fun reset() = viewModelScope.launch { repository.reset() }
}
