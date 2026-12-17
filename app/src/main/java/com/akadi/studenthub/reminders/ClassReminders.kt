package com.akadi.studenthub.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.akadi.studenthub.AkadiApplication
import com.akadi.studenthub.MainActivity
import com.akadi.studenthub.R
import com.akadi.studenthub.data.AkadiRepository
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.ui.navigation.Destination
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Keeps one alarm set for the next class reminder and posts the notification when it goes off. */
object ClassReminders {
    private const val CHANNEL = "class_reminders"
    const val ACTION_REMIND = "com.akadi.studenthub.action.CLASS_REMINDER"
    const val EXTRA_AT = "at"

    /** Set on the notification's tap so MainActivity opens this tab's route. */
    const val EXTRA_OPEN = "com.akadi.studenthub.extra.OPEN"

    fun createChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName("Class reminders")
            .setDescription("A short note before each class starts.")
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /** True when Android 13+ still needs the student's yes before showing reminders. */
    fun needsPermission(context: Context) = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /** Sets the alarm for [plan]'s next reminder after [after], or clears it when there is none. */
    fun schedule(context: Context, plan: ReminderPlan, after: Instant = Instant.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val next = plan.next(after, ZoneId.systemDefault()).firstOrNull()
        if (next == null) {
            alarms.cancel(alarm(context, 0))
            return
        }
        val at = next.at.toEpochMilli()
        val intent = alarm(context, at)
        // Exact, because an inexact alarm set hours ahead may come up to an hour late, after the class has
        // started. USE_EXACT_ALARM (API 33+) and SCHEDULE_EXACT_ALARM (31-32) are granted at install; if a
        // device still refuses, fall back to inexact rather than no reminder.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    /** The alarm went off: shows what's due, then sets the next one. */
    internal fun fire(context: Context, plan: ReminderPlan, at: Instant) {
        val now = Instant.now()
        plan.due(at, now, ZoneId.systemDefault()).forEach { notify(context, it, plan.labels[it.classTime.subjectId] ?: return@forEach, now) }
        schedule(context, plan, maxOf(at, now))
    }

    private fun notify(context: Context, reminder: Reminder, label: String, now: Instant) {
        if (needsPermission(context)) return
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN, Destination.Schedule.route)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val classEnd = reminder.starts.plusMinutes(reminder.classTime.lengthMinutes.toLong()).toInstant()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(reminder.title(label, TIME))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setAutoCancel(true)
            // Gone once the class is over, so a stale "starts at" doesn't linger.
            .setTimeoutAfter(Duration.between(now, classEnd).toMillis())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(reminder.classTime.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // Notifications were turned off between the check and the post.
        }
    }

    // One alarm for the whole app: setting it again replaces the last one, since extras don't count toward a PendingIntent's identity.
    private fun alarm(context: Context, at: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND).putExtra(EXTRA_AT, at)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    suspend fun plan(repo: AkadiRepository) = ReminderPlan.of(AkadiState(repo.terms.first(), classTimes = repo.classTimes.first()))

    private val TIME: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
}

/** The reminder alarm, plus boot, app update and clock or time zone changes, which all need the alarm set again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as AkadiApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val plan = ClassReminders.plan(app.container.ownRepository)
                if (intent.action == ClassReminders.ACTION_REMIND) ClassReminders.fire(app, plan, Instant.ofEpochMilli(intent.getLongExtra(ClassReminders.EXTRA_AT, 0)))
                else ClassReminders.schedule(app, plan)
            } catch (_: Exception) {
                // A failed read leaves the alarm as it was; the next app start sets it again.
            } finally {
                pending.finish()
            }
        }
    }
}
