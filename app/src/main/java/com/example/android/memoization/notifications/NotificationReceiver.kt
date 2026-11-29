package com.example.android.memoization.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Context.NOTIFICATION_SERVICE
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.android.memoization.MainActivity
import com.example.android.memoization.R
import com.example.android.memoization.data.database.stackdb.toMemoStack
import com.example.android.memoization.data.repository.LearningSettingsRepository
import com.example.android.memoization.data.repository.ReminderSettingsRepository
import com.example.android.memoization.data.repository.StackRepository
import com.example.android.memoization.notifications.NotificationReceiver.NotificationChannel.REMINDER_CHANNEL_ID
import com.example.android.memoization.utils.NotifConstants.NOTIFICATION_ID
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * The reminder alarm went off: the stacks whose schedule it was, and that have something to
 * review, are offered on the notification - the three with the most to review, each a button
 * that starts a session with it. Nothing to review, no notification.
 */
@AndroidEntryPoint
class NotificationReceiver : BroadcastReceiver() {

    @Inject
    lateinit var stackRepo: StackRepository

    @Inject
    lateinit var reminderSettings: ReminderSettingsRepository

    @Inject
    lateinit var learningSettings: LearningSettingsRepository

    @Inject
    lateinit var notificationScheduler: NotificationScheduler

    override fun onReceive(context: Context?, intent: Intent?) {
        Log.d(TAG, "onReceive: ")
        val appContext = context?.applicationContext ?: return
        // An inexact alarm can come late; whose reminder it is goes by when it was set for.
        val firedAt = Calendar.getInstance().apply {
            intent?.getLongExtra(NotificationScheduler.EXTRA_TRIGGER_AT, 0L)
                ?.takeIf { it > 0L }
                ?.let { timeInMillis = it }
        }

        // The work below touches the database, so hold the broadcast open for it.
        val pendingResult = goAsync()
        CoroutineScope(Job() + Dispatchers.IO).launch {
            try {
                val offers = ReminderPlan.offers(
                    stacks = stackRepo.getStacksWithWords().first().map { it.toMemoStack() },
                    library = reminderSettings.libraryTimes.first(),
                    libraryPractice = learningSettings.practiceSides.first(),
                    firedAt = firedAt,
                )
                if (offers.isNotEmpty()) {
                    showReminder(appContext, offers)
                } else {
                    Log.d(TAG, "onReceive: nothing to repeat, staying quiet")
                }
                // One-shot alarm: line up the next one whether or not we notified.
                notificationScheduler.reschedule()
            } catch (e: Exception) {
                Log.e(TAG, "onReceive: reminder failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    object NotificationChannel {
        const val REMINDER_CHANNEL_ID = "reminder_channel"
    }

    private fun createReminderChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val mChannel = NotificationChannel(REMINDER_CHANNEL_ID, context.getString(R.string.reminder_channel_name), importance)
            mChannel.description = context.getString(R.string.reminder_channel_description)
            val notificationManager =
                context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(mChannel)
        }
    }

    private fun showReminder(context: Context, offers: List<ReminderPlan.Offer>) {
        createReminderChannel(context)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val tapPendingIntent: PendingIntent = PendingIntent.getActivity(
            context, 0, tapIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val ntfBuilder = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(context.getString(R.string.notif_content))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(tapPendingIntent)
            .setAutoCancel(true)

        // Straight to the activity: Android 12 blocks starting one from a broadcast receiver.
        offers.forEachIndexed { index, offer ->
            val learn = PendingIntent.getActivity(
                context,
                LEARN_REQUEST_CODE + index,
                LearnFromReminder.intent(context, offer.stack.stackId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val name = offer.stack.name.ifBlank { context.getString(R.string.untitled_stack) }
            ntfBuilder.addAction(R.drawable.ic_play_arrow_24, name, learn)
        }

        with(NotificationManagerCompat.from(context)) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                notify(NOTIFICATION_ID, ntfBuilder.build())
            }
        }
    }

    companion object {
        private const val TAG = "NotificationReceiver"

        /** One request code per button, so each keeps its own stack. */
        private const val LEARN_REQUEST_CODE = 100
    }
}
