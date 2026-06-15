package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("PRAYER_NAME") ?: "Sholat"
        Log.d("PrayerAlarmReceiver", "Received Broadcast Alarm: $prayerName")

        // Trigger Sound Service
        val serviceIntent = Intent(context, PrayerSoundService::class.java).apply {
            putExtra("PRAYER_NAME", prayerName)
        }
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (e: Exception) {
            Log.e("PrayerAlarmReceiver", "Failed to start service", e)
        }

        // Reschedule for next batch of alarms
        PrayerAlarmScheduler.scheduleAllAlarms(context)
    }
}
