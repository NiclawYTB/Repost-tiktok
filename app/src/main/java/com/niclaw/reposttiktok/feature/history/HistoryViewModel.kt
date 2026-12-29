package com.niclaw.reposttiktok.feature.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = Room.databaseBuilder(application, HistoryDatabase::class.java, "repost_history.db").build().historyDao()
    private val repository = HistoryRepository(dao)
    val entries = repository.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun record(entry: HistoryEntry) = viewModelScope.launch { repository.record(entry) }
    fun updateOutcome(id: Long, status: OperationStatus, error: String? = null, publishedUrl: String? = null) =
        viewModelScope.launch { repository.updateOutcome(id, status, error, publishedUrl) }
    fun confirmPublished(id: Long, publishedUrl: String? = null) =
        viewModelScope.launch { repository.confirmPublished(id, publishedUrl) }
    fun delete(entry: HistoryEntry) = viewModelScope.launch { repository.delete(entry) }
    fun clear() = viewModelScope.launch { repository.clear() }
    suspend fun get(id: Long) = repository.get(id)
}
