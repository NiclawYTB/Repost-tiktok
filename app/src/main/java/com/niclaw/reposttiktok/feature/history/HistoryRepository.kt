package com.niclaw.reposttiktok.feature.history

import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {
    val entries: Flow<List<HistoryEntry>> = dao.observeAll()
    suspend fun record(entry: HistoryEntry) = dao.insert(entry)
    suspend fun get(id: Long) = dao.getById(id)
    suspend fun delete(entry: HistoryEntry) = dao.delete(entry)
    suspend fun clear() = dao.clear()
}
