package com.niclaw.reposttiktok.feature.history

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM post_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<HistoryEntry>>
    @Query("SELECT * FROM post_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HistoryEntry?
    @Insert suspend fun insert(entry: HistoryEntry): Long
    @Delete suspend fun delete(entry: HistoryEntry)
    @Query("UPDATE post_history SET status = :status, errorMessage = :error, publishedUrl = :url WHERE id = :id")
    suspend fun updateOutcome(id: Long, status: OperationStatus, error: String?, url: String?)
    @Query("DELETE FROM post_history")
    suspend fun clear()
}
