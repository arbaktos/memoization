package com.example.android.memoization.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.android.memoization.data.repository.ReminderSettingsRepository
import com.example.android.memoization.data.repository.StackRepository
import com.example.android.memoization.utils.NotifConstants
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the reminder alarm: works out when the next reminder is due across every stack's
 * schedule (see ReminderPlan) and hands that single moment to AlarmManager. The alarm is
 * one-shot - NotificationReceiver asks for the next one every time it fires - and carries the
 * moment it was set for, so the receiver knows whose schedule it was.
 */
@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminderSettings: ReminderSettingsRepository,
    private val stackRepo: StackRepository,
) {

    suspend fun reschedule() {
        // The rows alone: loading every pair here would hold up the library on every launch.
        val stacks = stackRepo.getStacks().first()
        val library = reminderSettings.libraryTimes.first()
        // Calendar.getInstance() reads the device timezone, so this is local wall-clock.
        val nextTrigger = ReminderPlan.nextTriggerAt(stacks, library)
        if (nextTrigger != null) setAlarm(nextTrigger) else cancel()
    }

    fun cancel() {
        alarmManager()?.cancel(alarmIntent(null))
        Log.d(TAG, "cancel: reminder alarm cancelled")
    }

    /**
     * Exact alarms need a permission the user has to grant by hand on Android 12+.
     * Without it a reminder within a 15 minute window is better than none at all.
     */
    private fun setAlarm(triggerAtMillis: Long) {
        val alarmManager = alarmManager() ?: return
        val intent = alarmIntent(triggerAtMillis)
        alarmManager.cancel(intent)

        if (canScheduleExactAlarms(alarmManager)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, intent)
        } else {
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                INEXACT_WINDOW_MILLIS,
                intent
            )
        }
        Log.d(TAG, "setAlarm: next reminder at ${formatted(triggerAtMillis)}")
    }

    private fun canScheduleExactAlarms(alarmManager: AlarmManager): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    }

    private fun alarmManager(): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /** Extras do not tell PendingIntents apart, so cancelling with none cancels any. */
    private fun alarmIntent(triggerAtMillis: Long?): PendingIntent = PendingIntent.getBroadcast(
        context,
        NotifConstants.ALARM_REQUEST_CODE,
        Intent(context, NotificationReceiver::class.java).apply {
            if (triggerAtMillis != null) putExtra(EXTRA_TRIGGER_AT, triggerAtMillis)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun formatted(millis: Long): String =
        SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()).format(millis)

    companion object {
        /** The moment the alarm was set for, which an inexact alarm may fire after. */
        const val EXTRA_TRIGGER_AT = "com.example.android.memoization.extra.TRIGGER_AT"
        private const val TAG = "NotificationScheduler"
        private const val INEXACT_WINDOW_MILLIS = 15 * 60 * 1000L
    }
}
