package com.synox.calisthenics

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Locale

data class FitnessSyncResult(
    val statusMessage: String,
    val isConnected: Boolean,
    val todaySteps: Long,
    val todayDistanceKm: Double,
    val weeklyRecords: Map<String, DailyStepRecord>
)

object HealthConnectSyncManager {
    val REQUIRED_PERMISSIONS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class)
    )

    fun isAvailable(context: Context): Boolean {
        return try {
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
        } catch (e: Exception) {
            false
        }
    }

    suspend fun hasPermissions(context: Context): Boolean {
        if (!isAvailable(context)) return false
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(REQUIRED_PERMISSIONS)
        } catch (e: Exception) {
            false
        }
    }

    suspend fun syncLast7Days(context: Context, storage: StorageManager): FitnessSyncResult {
        val cached = storage.loadStepCache().toMutableMap()
        val todayStr = LocalDate.now().toString()

        if (!isAvailable(context)) {
            val todayCache = cached[todayStr]
            return FitnessSyncResult(
                statusMessage = "Health Connect unavailable — using Phone Step Sensor",
                isConnected = false,
                todaySteps = todayCache?.steps ?: 0L,
                todayDistanceKm = todayCache?.distanceKm ?: 0.0,
                weeklyRecords = cached
            )
        }

        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(REQUIRED_PERMISSIONS)) {
                val todayCache = cached[todayStr]
                return FitnessSyncResult(
                    statusMessage = "Tap 'Connect Google Fit' to sync steps & distance",
                    isConnected = false,
                    todaySteps = todayCache?.steps ?: 0L,
                    todayDistanceKm = todayCache?.distanceKm ?: 0.0,
                    weeklyRecords = cached
                )
            }

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now()

            for (offset in 0..6) {
                val date = today.minusDays(offset.toLong())
                val startInstant = date.atStartOfDay(zone).toInstant()
                val endInstant = if (offset == 0) {
                    Instant.now()
                } else {
                    date.plusDays(1).atStartOfDay(zone).toInstant()
                }

                val response = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL, DistanceRecord.DISTANCE_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startInstant, endInstant)
                    )
                )

                val steps = response[StepsRecord.COUNT_TOTAL] ?: 0L
                val meters = response[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0
                val km = if (meters > 0.0) meters / 1000.0 else steps * 0.00074

                val dStr = date.toString()
                val prev = cached[dStr]
                val finalSteps = maxOf(steps, prev?.steps ?: 0L)
                val finalKm = if (meters > 0.0) km else maxOf(km, prev?.distanceKm ?: 0.0)
                val record = DailyStepRecord(dStr, finalSteps, finalKm, "Health Connect")
                cached[dStr] = record
                storage.saveDailyStepCache(dStr, finalSteps, finalKm, "Health Connect")
            }

            val todayRec = cached[todayStr]
            FitnessSyncResult(
                statusMessage = "Synced with Google Fit / Health Connect",
                isConnected = true,
                todaySteps = todayRec?.steps ?: 0L,
                todayDistanceKm = todayRec?.distanceKm ?: 0.0,
                weeklyRecords = cached
            )
        } catch (e: Exception) {
            val todayCache = cached[todayStr]
            FitnessSyncResult(
                statusMessage = "Sync error — showing local data",
                isConnected = false,
                todaySteps = todayCache?.steps ?: 0L,
                todayDistanceKm = todayCache?.distanceKm ?: 0.0,
                weeklyRecords = cached
            )
        }
    }
}

object WorkoutNotificationHelper {
    private const val CHANNEL_ID = "synox_workout_reminders"
    private const val ALARM_REQUEST_CODE = 5901

    fun createChannel(context: Context) {
        val name = "SYNOX Workout Reminders"
        val desc = "Daily reminders for your scheduled calisthenics sessions"
        val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH).apply {
            description = desc
            enableVibration(true)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int, enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WorkoutReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        if (!enabled) return

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pendingIntent)
        }
    }

    fun sendWorkoutNotification(context: Context, title: String, message: String) {
        createChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_synox_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(1001, notification)
        } catch (_: SecurityException) {
        }
    }
}

class WorkoutReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val storage = StorageManager(context)
        val settings = storage.loadSettings()
        val weekPlan = storage.loadWeekPlan()
        val todayNum = LocalDate.now().dayOfWeek.value
        val todayPlan = weekPlan.find { it.dayOfWeek == todayNum }

        val title = if (todayPlan?.isRestDay == true) {
            "SYNOX Calisthenics • Recovery & Steps"
        } else {
            "SYNOX Workout Time • ${todayPlan?.title ?: "Train Hard"}"
        }
        val body = if (todayPlan?.isRestDay == true) {
            "Today is ${todayPlan.title}. Hit your daily step goal and stretch!"
        } else {
            "Time to crush ${todayPlan?.title ?: "today's session"} (${todayPlan?.exercises?.size ?: 0} exercises). Tap to start!"
        }

        WorkoutNotificationHelper.sendWorkoutNotification(context, title, body)
        if (settings.reminderEnabled) {
            WorkoutNotificationHelper.scheduleDailyReminder(
                context, settings.workoutHour, settings.workoutMinute, true
            )
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val settings = StorageManager(context).loadSettings()
            if (settings.reminderEnabled) {
                WorkoutNotificationHelper.scheduleDailyReminder(
                    context, settings.workoutHour, settings.workoutMinute, true
                )
            }
        }
    }
}

class AudioCoach(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(1.05f)
                ready = true
            }
        }
    }

    fun speak(text: String, enabled: Boolean) {
        if (!enabled || !ready) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "synox_cue")
        } catch (_: Exception) {
        }
    }

    fun beep(high: Boolean = false, enabled: Boolean) {
        if (!enabled) return
        try {
            val tone = if (high) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            tg.startTone(tone, if (high) 220 else 110)
        } catch (_: Exception) {
        }
    }

    fun vibrate(durationMs: Long = 70L) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }
}
