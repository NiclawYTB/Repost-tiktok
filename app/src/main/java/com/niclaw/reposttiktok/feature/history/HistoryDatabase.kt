package com.niclaw.reposttiktok.feature.history

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class HistoryConverters {
    @TypeConverter fun statusToString(value: OperationStatus) = value.name
    @TypeConverter fun stringToStatus(value: String) = OperationStatus.valueOf(value)
}

@Database(entities = [HistoryEntry::class], version = 1, exportSchema = false)
@TypeConverters(HistoryConverters::class)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}
