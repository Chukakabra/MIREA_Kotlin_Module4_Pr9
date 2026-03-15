package com.example.module4_9

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class WeatherApp : Application() {

    companion object {
        const val CHANNEL_ID = "weather_channel"
        const val CHANNEL_NAME = "Weather Updates"
        const val NOTIFICATION_ID = 1001
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Канал для уведомлений о погоде"
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}