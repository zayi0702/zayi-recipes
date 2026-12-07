package id.zayi.recipes.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import id.zayi.recipes.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RunningTimer(
    val id: Long,
    val label: String,
    val totalSeconds: Long,
    val endsAtMs: Long,
    val done: Boolean = false,
) {
    fun remainingSeconds(nowMs: Long): Long =
        ((endsAtMs - nowMs + 999) / 1000).coerceAtLeast(0)
}

/**
 * Cooking timers. Several run at once, each named by its
 * step. They run in the background in a foreground service.
 * A sound and vibration mark the end, when the toggle is on.
 */
object TimerStore {
    private val _timers = MutableStateFlow<List<RunningTimer>>(emptyList())
    val timers: StateFlow<List<RunningTimer>> = _timers.asStateFlow()

    fun add(timer: RunningTimer) {
        _timers.value = _timers.value + timer
    }

    fun remove(id: Long) {
        _timers.value = _timers.value.filter { it.id != id }
    }

    fun markDone(id: Long) {
        _timers.value = _timers.value.map {
            if (it.id == id) it.copy(done = true) else it
        }
    }

    fun clearDone() {
        _timers.value = _timers.value.filter { !it.done }
    }
}

class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tickJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        ensureChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        if (tickJob?.isActive != true) {
            tickJob = scope.launch {
                while (true) {
                    delay(500)
                    val now = System.currentTimeMillis()
                    var changed = false
                    for (timer in TimerStore.timers.value) {
                        if (!timer.done && now >= timer.endsAtMs) {
                            TimerStore.markDone(timer.id)
                            announceDone(timer)
                            changed = true
                        }
                    }
                    val active = TimerStore.timers.value.any { !it.done }
                    if (active || changed) {
                        val manager = getSystemService(
                            NotificationManager::class.java)
                        manager.notify(NOTIFICATION_ID, buildNotification())
                    }
                    if (TimerStore.timers.value.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        break
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun announceDone(timer: RunningTimer) {
        val settings = SettingsStore(applicationContext)
            .settings.value
        if (settings.timerSound) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(
                        RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(applicationContext, uri)
                    ?.play()
            }
        }
        runCatching {
            val vibrator = getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(
                    longArrayOf(0, 400, 200, 400), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 400, 200, 400), -1)
            }
        }
        val manager = getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Timer done")
            .setContentText(timer.label)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        manager.notify((timer.id % 100000).toInt() + 5000, notification)
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE)
    }

    private fun buildNotification(): Notification {
        val now = System.currentTimeMillis()
        val active = TimerStore.timers.value.filter { !it.done }
        val text = if (active.isEmpty()) {
            "Timer done"
        } else {
            active.joinToString(" · ") {
                "${it.label} ${formatTimer(it.remainingSeconds(now))}"
            }
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Cooking timer")
            .setContentText(text)
            .setOngoing(active.isNotEmpty())
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, "Cooking timers",
                NotificationManager.IMPORTANCE_HIGH))
        }
    }

    companion object {
        private const val CHANNEL_ID = "cooking_timers"
        private const val NOTIFICATION_ID = 4201

        fun startTimer(context: Context, label: String, seconds: Long) {
            val timer = RunningTimer(
                id = System.currentTimeMillis(),
                label = label,
                totalSeconds = seconds,
                endsAtMs = System.currentTimeMillis() + seconds * 1000,
            )
            TimerStore.add(timer)
            val intent = Intent(context, TimerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancelTimer(context: Context, id: Long) {
            TimerStore.remove(id)
            if (TimerStore.timers.value.isEmpty()) {
                context.stopService(Intent(context, TimerService::class.java))
            }
        }
    }
}
