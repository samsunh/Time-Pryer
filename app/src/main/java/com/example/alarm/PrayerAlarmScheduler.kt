package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.PrayerTimeCalculator
import java.util.Calendar
import java.util.TimeZone

object PrayerAlarmScheduler {
    private const val PREFS_NAME = "waktu_sholat_prefs"

    fun scheduleAllAlarms(context: Context) {
        val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lat = sharedPrefs.getFloat("latitude", 0f).toDouble()
        val lng = sharedPrefs.getFloat("longitude", 0f).toDouble()
        
        // If location is not set, we can't schedule alarms
        if (lat == 0.0 && lng == 0.0) {
            Log.d("PrayerAlarmScheduler", "Location is not set, skipping alarm scheduling.")
            return
        }

        val methodName = sharedPrefs.getString("calculation_method", PrayerTimeCalculator.CalculationMethod.KEMENAG_RI.name)
        val method = try {
            PrayerTimeCalculator.CalculationMethod.valueOf(methodName ?: "KEMENAG_RI")
        } catch (e: Exception) {
            PrayerTimeCalculator.CalculationMethod.KEMENAG_RI
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // Get Current timezone offset
        val tz = TimeZone.getDefault()
        val timezoneOffset = tz.getOffset(System.currentTimeMillis()) / (1000.0 * 60.0 * 60.0)

        // Schedule for Today and Tomorrow
        val calendar = Calendar.getInstance()
        scheduleForDate(context, alarmManager, calendar, lat, lng, timezoneOffset, method, dayOffset = 0)
        
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        scheduleForDate(context, alarmManager, tomorrow, lat, lng, timezoneOffset, method, dayOffset = 10)
    }

    private fun scheduleForDate(
        context: Context,
        alarmManager: AlarmManager,
        date: Calendar,
        lat: Double,
        lng: Double,
        timezoneOffset: Double,
        method: PrayerTimeCalculator.CalculationMethod,
        dayOffset: Int
    ) {
        val times = PrayerTimeCalculator.calculateTimes(lat, lng, timezoneOffset, date, method)
        
        val prayersToSchedule = listOf(
            "Subuh" to times.fajr,
            "Dzuhur" to times.dhuhr,
            "Ashar" to times.asr,
            "Maghrib" to times.maghrib,
            "Isya" to times.isha
        )

        val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        prayersToSchedule.forEachIndexed { index, (prayerName, timeStr) ->
            // Check if user enabled notifications for this prayer
            val isEnabled = sharedPrefs.getBoolean("notify_$prayerName", true)
            if (!isEnabled) {
                cancelAlarm(context, alarmManager, index + dayOffset)
                return@forEachIndexed
            }

            try {
                val parts = timeStr.split(":")
                val hour = parts[0].toInt()
                val min = parts[1].toInt()

                val triggerTime = Calendar.getInstance().apply {
                    timeInMillis = date.timeInMillis
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, min)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                // If alarm time is in the past, skip scheduling
                if (triggerTime.timeInMillis <= System.currentTimeMillis()) {
                    return@forEachIndexed
                }

                val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                    putExtra("PRAYER_NAME", prayerName)
                }

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    index + dayOffset,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTime.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        triggerTime.timeInMillis,
                        pendingIntent
                    )
                }
                Log.d("PrayerAlarmScheduler", "Scheduled alarm for $prayerName at ${triggerTime.time} (ID: ${index + dayOffset})")
            } catch (e: Exception) {
                Log.e("PrayerAlarmScheduler", "Error scheduling alarm for $prayerName", e)
            }
        }
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, reqCode: Int) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
