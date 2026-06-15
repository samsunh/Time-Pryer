package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class PrayerSoundService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == "STOP_SOUND") {
            stopSound()
            stopSelf()
            return START_NOT_STICKY
        }

        val prayerName = intent?.getStringExtra("PRAYER_NAME") ?: "Sholat"
        
        // Show foreground notification first
        createNotificationChannel()
        val dismissIntent = Intent(this, PrayerSoundService::class.java).apply {
            this.action = "STOP_SOUND"
        }
        val dismissPendingIntent = PendingIntent.getService(
            this, 999, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "prayer_service_channel")
            .setContentTitle("Waktu Sholat $prayerName Tiba")
            .setContentText("Adzan berkumandang merdu, saatnya menunaikan ibadah sholat $prayerName.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hentikan Adzan", dismissPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(pendingIntent, true)
            .setAutoCancel(true)
            .build()

        startForeground(1001, notification)

        // Play Sound
        playSound()

        return START_STICKY
    }

    private fun playSound() {
        AdhanSynthesizer.play(serviceScope) {
            // Auto stop foreground service once the short adhan finishes playing
            stopSelf()
        }
    }

    private fun stopSound() {
        AdhanSynthesizer.stop()
    }

    override fun onDestroy() {
        stopSound()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                "prayer_service_channel",
                "Prayer Sound Notification Channel",
                NotificationManager.IMPORTANCE_HIGH
            )
            serviceChannel.description = "Channel for prayer alarm rings and notifications"
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }
}
