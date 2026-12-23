package com.example.receiver

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PersonalPrayerSettings
import com.example.util.Formatters
import com.example.util.PrayerTimeCalculator
import java.util.Calendar
import java.util.TimeZone

class AdzanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "Sholat"
        val city = intent.getStringExtra(EXTRA_CITY) ?: "Lokasi Anda"
        val soundMode = intent.getStringExtra(EXTRA_SOUND_MODE) ?: "ADZAN"
        val isPreReminder = intent.getBooleanExtra(EXTRA_PRE_REMINDER, false)
        val reminderMins = intent.getIntExtra(EXTRA_REMINDER_MINUTES, 10)

        ensureChannel(context)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            prayerName.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPreReminder) {
            "$reminderMins menit menuju waktu $prayerName"
        } else {
            "Waktunya Sholat $prayerName"
        }
        val body = "Jadwal wilayah $city • MY RIMUT Riyadlul Muttaqien"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)

        when (soundMode) {
            "SENYAP" -> builder.setSilent(true)
            else -> builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify((prayerName + if (isPreReminder) "_pre" else "").hashCode(), builder.build())
    }

    companion object {
        const val CHANNEL_ID = "my_rimut_adzan_channel"
        const val EXTRA_PRAYER_NAME = "prayer_name"
        const val EXTRA_CITY = "city"
        const val EXTRA_SOUND_MODE = "sound_mode"
        const val EXTRA_PRE_REMINDER = "pre_reminder"
        const val EXTRA_REMINDER_MINUTES = "reminder_minutes"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Pengingat Adzan & Sholat MY RIMUT",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Notifikasi personal waktu sholat berdasarkan lokasi masing-masing pengguna"
                        enableVibration(true)
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }

        fun scheduleForUser(context: Context, settings: PersonalPrayerSettings) {
            ensureChannel(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val tz = TimeZone.getTimeZone(settings.timezoneId)
            val now = Formatters.nowCalendar(tz)
            val todaySchedule = PrayerTimeCalculator.calculate(settings, now)

            val enabledMap = mapOf(
                "Subuh" to settings.alarmSubuh,
                "Dzuhur" to settings.alarmDzuhur,
                "Ashar" to settings.alarmAshar,
                "Maghrib" to settings.alarmMaghrib,
                "Isya" to settings.alarmIsya
            )

            todaySchedule.timesMinutes.forEachIndexed { idx, (name, totalMins) ->
                val isEnabled = enabledMap[name] == true
                val exactReq = 2000 + idx
                val preReq = 2100 + idx

                if (!isEnabled) {
                    cancelAlarm(context, alarmManager, exactReq)
                    cancelAlarm(context, alarmManager, preReq)
                    return@forEachIndexed
                }

                val target = Calendar.getInstance(tz).apply {
                    set(Calendar.HOUR_OF_DAY, totalMins / 60)
                    set(Calendar.MINUTE, totalMins % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_MONTH, 1)
                }
                scheduleSingle(context, alarmManager, exactReq, target.timeInMillis, name, settings, false)

                if (settings.reminderMinutes > 0) {
                    val preTime = target.timeInMillis - settings.reminderMinutes * 60_000L
                    if (preTime > now.timeInMillis) {
                        scheduleSingle(context, alarmManager, preReq, preTime, name, settings, true)
                    }
                } else {
                    cancelAlarm(context, alarmManager, preReq)
                }
            }
        }

        private fun scheduleSingle(
            context: Context,
            alarmManager: AlarmManager,
            reqCode: Int,
            triggerAtMillis: Long,
            prayerName: String,
            settings: PersonalPrayerSettings,
            isPre: Boolean
        ) {
            val intent = Intent(context, AdzanAlarmReceiver::class.java).apply {
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_CITY, settings.city)
                putExtra(EXTRA_SOUND_MODE, settings.soundMode)
                putExtra(EXTRA_PRE_REMINDER, isPre)
                putExtra(EXTRA_REMINDER_MINUTES, settings.reminderMinutes)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }

        private fun cancelAlarm(context: Context, alarmManager: AlarmManager, reqCode: Int) {
            val intent = Intent(context, AdzanAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) alarmManager.cancel(pi)
        }
    }
}
