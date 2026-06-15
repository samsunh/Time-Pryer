package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerLogDao {
    @Query("SELECT * FROM prayer_logs WHERE date = :date")
    fun getLogsForDate(date: String): Flow<List<PrayerLog>>

    @Query("SELECT * FROM prayer_logs ORDER BY date DESC, timestamp DESC LIMIT 150")
    fun getAllLogs(): Flow<List<PrayerLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: PrayerLog)

    @Query("DELETE FROM prayer_logs WHERE date = :date AND prayerName = :prayerName")
    suspend fun deleteLog(date: String, prayerName: String)

    @Query("SELECT * FROM prayer_logs WHERE date = :date AND prayerName = :prayerName LIMIT 1")
    suspend fun getLog(date: String, prayerName: String): PrayerLog?
}
