package com.kalx.sentinel.data.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kalx.sentinel.MainActivity
import com.kalx.sentinel.R

/** Notification channels and helpers. Every notification opens SENTINEL when tapped. */
object Notifications {
    const val CHANNEL_TIMER_RUNNING = "focus_running"
    const val CHANNEL_TIMER_DONE = "focus_done"
    const val CHANNEL_USAGE = "usage_limits"

    const val ID_TIMER_RUNNING = 1001
    const val ID_TIMER_DONE = 1002
    const val ID_GOAL = 1003
    private const val ID_LIMIT_BASE = 2000

    /** Extra on the launch intent: which workspace page to show. */
    const val EXTRA_PAGE = "com.kalx.sentinel.PAGE"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_TIMER_RUNNING, "Focus timer (running)", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows the remaining time while a focus session runs."
                    setShowBadge(false)
                },
                NotificationChannel(CHANNEL_TIMER_DONE, "Focus timer finished", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Tells you when a focus session is complete."
                },
                NotificationChannel(CHANNEL_USAGE, "Screen time", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "App limits and your daily screen-time goal."
                },
            ),
        )
    }

    /** True when SENTINEL may post (runtime permission on Android 13+, and not blocked by the user). */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openApp(context: Context, page: Int? = null, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (page != null) intent.putExtra(EXTRA_PAGE, page)
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun post(context: Context, id: Int, builder: NotificationCompat.Builder) {
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (e: SecurityException) {
            // Permission revoked between the check and the post; nothing to do.
        }
    }

    fun timerFinished(context: Context, minutes: Int) {
        ensureChannels(context)
        val text = "You completed a $minutes-minute focus session."
        post(
            context, ID_TIMER_DONE,
            NotificationCompat.Builder(context, CHANNEL_TIMER_DONE)
                .setSmallIcon(R.drawable.ic_stat_check)
                .setContentTitle("Focus session complete")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText("$text Take a short break before the next one."))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openApp(context, page = 0, requestCode = 2)),
        )
    }

    fun limitReached(context: Context, packageName: String, label: String, limitMinutes: Int) {
        ensureChannels(context)
        post(
            context, ID_LIMIT_BASE + (packageName.hashCode() and 0xFFFF),
            NotificationCompat.Builder(context, CHANNEL_USAGE)
                .setSmallIcon(R.drawable.ic_stat_hourglass)
                .setContentTitle("$label: daily limit reached")
                .setContentText("You've used $label for ${formatMinutes(limitMinutes)} today, your limit.")
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openApp(context, page = 2, requestCode = 3)),
        )
    }

    fun goalReached(context: Context, goalMinutes: Int) {
        ensureChannels(context)
        post(
            context, ID_GOAL,
            NotificationCompat.Builder(context, CHANNEL_USAGE)
                .setSmallIcon(R.drawable.ic_stat_hourglass)
                .setContentTitle("Daily screen-time goal reached")
                .setContentText("You've reached today's goal of ${formatMinutes(goalMinutes)} of screen time.")
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openApp(context, page = 2, requestCode = 4)),
        )
    }

    fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> (if (h == 1) "1 hour" else "$h hours") + " $m minutes"
            h > 0 -> if (h == 1) "1 hour" else "$h hours"
            else -> if (m == 1) "1 minute" else "$m minutes"
        }
    }
}
