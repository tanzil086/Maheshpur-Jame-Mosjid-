package com.example.notifications

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerAlarmScheduler.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val prayerName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME) ?: "নামাজ"
        val alertType = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_ALERT_TYPE) ?: "সময়"
        val timeText = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_TIME_TEXT).orEmpty()

        val notification = NotificationCompat.Builder(context, PrayerAlarmScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$prayerName — $alertType-এর সময় হয়েছে")
            .setContentText("মহেশপুর দক্ষিণ-পশ্চিমপাড়া জামে মসজিদ ($timeText)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify((prayerName + alertType).hashCode(), notification)
    }
}
