package com.example.core.study

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.StudyAlarmRecord
import java.util.Calendar

private const val CHANNEL_ID = "nextra_study_alarms"
private const val ACTION_STUDY_ALARM = "com.example.ACTION_STUDY_ALARM"
private const val ACTION_SNOOZE_ALARM = "com.example.ACTION_SNOOZE_ALARM"
private const val EXTRA_ALARM_CODE = "extra_alarm_code"
private const val EXTRA_SUBJECT = "extra_subject"
private const val EXTRA_CHAPTER = "extra_chapter"
private const val EXTRA_DURATION = "extra_duration"
private const val EXTRA_SNOOZE = "extra_snooze"

object StudyAlarmScheduler {
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Study Alarms & Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Scheduled study session reminders for NEXTRA SKILL Study Academy"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun nextTriggerTimeMillis(hour: Int, minute: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    /**
     * Schedules an inexact/idle-safe study reminder without requiring restricted USE_EXACT_ALARM permission.
     */
    fun schedule(context: Context, alarm: StudyAlarmRecord) {
        if (!alarm.enabled) {
            cancel(context, alarm.alarmCode)
            return
        }
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = buildAlarmPendingIntent(context, alarm.alarmCode, alarm.subject, alarm.chapter, alarm.durationMinutes, alarm.snoozeMinutes)
        val triggerMs = nextTriggerTimeMillis(alarm.hour, alarm.minute)
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pending)
        }
    }

    fun scheduleSnooze(context: Context, code: Int, subject: String, chapter: String, durationMin: Int, snoozeMin: Int) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = buildAlarmPendingIntent(context, code, subject, chapter, durationMin, snoozeMin)
        val triggerMs = System.currentTimeMillis() + (snoozeMin.coerceIn(5, 60) * 60_000L)
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pending)
        }
    }

    fun cancel(context: Context, alarmCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply { action = ACTION_STUDY_ALARM }
        val pending = PendingIntent.getBroadcast(
            context,
            alarmCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching { alarmManager.cancel(pending) }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        code: Int,
        subject: String,
        chapter: String,
        durationMin: Int,
        snoozeMin: Int
    ): PendingIntent {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = ACTION_STUDY_ALARM
            putExtra(EXTRA_ALARM_CODE, code)
            putExtra(EXTRA_SUBJECT, subject)
            putExtra(EXTRA_CHAPTER, chapter)
            putExtra(EXTRA_DURATION, durationMin)
            putExtra(EXTRA_SNOOZE, snoozeMin)
        }
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class StudyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getIntExtra(EXTRA_ALARM_CODE, 1001)
        val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Study Session"
        val chapter = intent.getStringExtra(EXTRA_CHAPTER).orEmpty()
        val duration = intent.getIntExtra(EXTRA_DURATION, 45)
        val snoozeMin = intent.getIntExtra(EXTRA_SNOOZE, 10)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (intent.action == ACTION_SNOOZE_ALARM) {
            manager.cancel(code)
            StudyAlarmScheduler.scheduleSnooze(context, code, subject, chapter, duration, snoozeMin)
            return
        }

        StudyAlarmScheduler.ensureChannel(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            code + 50000,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozeIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE_ALARM
            putExtra(EXTRA_ALARM_CODE, code)
            putExtra(EXTRA_SUBJECT, subject)
            putExtra(EXTRA_CHAPTER, chapter)
            putExtra(EXTRA_DURATION, duration)
            putExtra(EXTRA_SNOOZE, snoozeMin)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            code + 100000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detail = buildString {
            append("$duration min target")
            if (chapter.isNotBlank()) append(" • $chapter")
            append(". Ready to study calmly?")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Study Time: $subject")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Snooze ${snoozeMin}m", snoozePending)
            .build()

        runCatching { manager.notify(code, notification) }
    }
}
