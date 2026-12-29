package com.niclaw.reposttiktok.feature.history

import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {
    val entries: Flow<List<HistoryEntry>> = dao.observeAll()
    suspend fun record(entry: HistoryEntry) = dao.insert(entry)
    suspend fun get(id: Long) = dao.getById(id)
    suspend fun updateOutcome(id: Long, status: OperationStatus, error: String? = null, publishedUrl: String? = null) {
        require(status != OperationStatus.PUBLISHED) {
            "Use confirmPublished only after a real TikTok publication confirmation."
        }
        dao.updateOutcome(id, status, error, publishedUrl)
    }
    suspend fun confirmPublished(id: Long, publishedUrl: String? = null) {
        dao.updateOutcome(id, OperationStatus.PUBLISHED, null, publishedUrl)
    }
    suspend fun delete(entry: HistoryEntry) = dao.delete(entry)
    suspend fun clear() = dao.clear()
}
