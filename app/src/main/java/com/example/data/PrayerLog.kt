package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "prayer_logs")
data class PrayerLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String, // Format: "yyyy-MM-dd"
    val prayerName: String, // "Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya"
    val status: String, // "BELUM", "BERJAMAAH", "MUNFARID_TEPAT_WAKTU", "MUNFARID_TERENDAT", "TERLEWAT"
    val timestamp: Long = System.currentTimeMillis()
)
