package com.example.android.memoization.notifications

import android.content.Context
import android.content.Intent
import com.example.android.memoization.MainActivity

/**
 * The way in from a stack's button on a reminder: the app opens straight into a session with
 * that stack, over the library, so Back lands where a session started by hand would.
 */
object LearnFromReminder {

    private const val ACTION = "com.example.android.memoization.action.LEARN_FROM_REMINDER"
    private const val EXTRA_STACK_ID = "com.example.android.memoization.extra.LEARN_STACK_ID"

    fun intent(context: Context, stackId: Long): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION)
            .putExtra(EXTRA_STACK_ID, stackId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    /** The stack a reminder's button asked to learn, or null if the app was opened any other way. */
    fun stackIdOf(intent: Intent?): Long? =
        intent?.takeIf { it.action == ACTION && it.hasExtra(EXTRA_STACK_ID) }?.getLongExtra(EXTRA_STACK_ID, 0L)
}
