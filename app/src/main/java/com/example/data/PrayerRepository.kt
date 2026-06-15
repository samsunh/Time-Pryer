package com.example.data

import kotlinx.coroutines.flow.Flow

class PrayerRepository(private val prayerLogDao: PrayerLogDao) {
    fun getLogsForDate(date: String): Flow<List<PrayerLog>> = prayerLogDao.getLogsForDate(date)

    fun getAllLogs(): Flow<List<PrayerLog>> = prayerLogDao.getAllLogs()

    suspend fun saveLog(log: PrayerLog) {
        // Delete any existing log for this date & prayer to prevent duplicates, then insert
        prayerLogDao.deleteLog(log.date, log.prayerName)
        prayerLogDao.insertLog(log)
    }

    suspend fun getLog(date: String, prayerName: String): PrayerLog? = prayerLogDao.getLog(date, prayerName)
}
