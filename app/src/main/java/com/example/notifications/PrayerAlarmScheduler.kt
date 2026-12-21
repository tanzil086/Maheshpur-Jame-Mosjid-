package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.PrayerTimeEntity
import com.example.util.BanglaUtils
import java.util.Calendar

object PrayerAlarmScheduler {
    const val CHANNEL_ID = "mosque_prayer_channel"
    const val EXTRA_PRAYER_NAME = "extra_prayer_name"
    const val EXTRA_ALERT_TYPE = "extra_alert_type"
    const val EXTRA_TIME_TEXT = "extra_time_text"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "নামাজের সময়সূচি অ্যালার্ট",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "আজান ও জামাতের সময়ের রিমাইন্ডার"
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun syncAlarms(context: Context, prayers: List<PrayerTimeEntity>) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        prayers.forEach { prayer ->
            scheduleOrCancel(context, alarmManager, prayer.prayerKey, prayer.nameBn, "আজান", prayer.azanTime, prayer.azanNotifEnabled, prayer.sortOrder * 10 + 1)
            scheduleOrCancel(context, alarmManager, prayer.prayerKey, prayer.nameBn, "জামাত", prayer.jamaatTime, prayer.jamaatNotifEnabled, prayer.sortOrder * 10 + 2)
        }
    }

    private fun scheduleOrCancel(
        context: Context,
        alarmManager: AlarmManager,
        prayerKey: String,
        prayerName: String,
        alertType: String,
        hhMm: String,
        enabled: Boolean,
        requestCode: Int
    ) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            putExtra(EXTRA_PRAYER_NAME, prayerName)
            putExtra(EXTRA_ALERT_TYPE, alertType)
            putExtra(EXTRA_TIME_TEXT, BanglaUtils.formatTime24hToBn(hhMm))
            putExtra("prayer_key", prayerKey)
        }
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!enabled) {
            alarmManager.cancel(pi)
            return
        }
        val parts = hhMm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: return
        val cal = Calendar.getInstance(BanglaUtils.BD_TIMEZONE).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }
}
