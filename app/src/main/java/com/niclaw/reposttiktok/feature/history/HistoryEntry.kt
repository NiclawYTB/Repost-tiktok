package com.niclaw.reposttiktok.feature.history

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class OperationStatus { PREPARED, SENT_TO_TIKTOK, AWAITING_CONFIRMATION, PUBLISHED, FAILED }

@Entity(tableName = "post_history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val videoFileName: String,
    val caption: String,
    val hashtags: String,
    val status: OperationStatus,
    val errorMessage: String? = null,
    val publishedUrl: String? = null
)
