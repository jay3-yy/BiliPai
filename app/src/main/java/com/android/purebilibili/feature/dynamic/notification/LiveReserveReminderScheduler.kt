package com.android.purebilibili.feature.dynamic.notification

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.android.purebilibili.feature.dynamic.components.DynamicReserveAction
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit

internal object LiveReserveReminderScheduler {
    private const val REMINDER_LEAD_MILLIS = 10 * 60 * 1000L
    private val notificationMutex = Mutex()

    suspend fun schedule(context: Context, action: DynamicReserveAction) {
        if (action.reserveId <= 0L) return
        val startAtMillis = action.startAtMillis
        if (action.dynamicId.isBlank() || startAtMillis == null) {
            cancel(context, action.reserveId)
            return
        }
        val now = System.currentTimeMillis()
        val reminderAtMillis = startAtMillis - REMINDER_LEAD_MILLIS
        if (startAtMillis <= now) {
            cancel(context, action.reserveId)
            return
        }
        val work = OneTimeWorkRequestBuilder<LiveReserveReminderWorker>()
            .setInputData(
                Data.Builder()
                    .putLong(LiveReserveReminderWorker.KEY_RESERVE_ID, action.reserveId)
                    .putString(LiveReserveReminderWorker.KEY_DYNAMIC_ID, action.dynamicId)
                    .putString(LiveReserveReminderWorker.KEY_TITLE, action.title)
                    .putLong(LiveReserveReminderWorker.KEY_START_AT, startAtMillis)
                    .build(),
            )
            .setInitialDelay((reminderAtMillis - now).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .addTag(workName(action.reserveId))
            .build()
        val appContext = context.applicationContext
        notificationMutex.withLock {
            withContext(NonCancellable) {
                WorkManager.getInstance(appContext).enqueueUniqueWork(
                    workName(action.reserveId),
                    ExistingWorkPolicy.REPLACE,
                    work,
                ).await()
                cancelNotification(appContext, action.reserveId)
            }
        }
    }

    suspend fun cancel(context: Context, reserveId: Long) {
        if (reserveId <= 0L) return
        val appContext = context.applicationContext
        notificationMutex.withLock {
            withContext(NonCancellable) {
                WorkManager.getInstance(appContext).cancelUniqueWork(workName(reserveId)).await()
                cancelNotification(appContext, reserveId)
            }
        }
    }

    suspend fun publishIfCurrent(context: Context, workId: UUID, publish: () -> Unit) {
        notificationMutex.withLock {
            val workInfo = WorkManager.getInstance(context).getWorkInfoByIdFlow(workId).first()
            if (workInfo?.state == WorkInfo.State.RUNNING) publish()
        }
    }

    fun notificationTag(reserveId: Long): String = "live-reserve:$reserveId"
    fun notificationId(reserveId: Long): Int = (reserveId % Int.MAX_VALUE).toInt().coerceAtLeast(1)

    private fun cancelNotification(context: Context, reserveId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationTag(reserveId), notificationId(reserveId))
    }

    private fun workName(reserveId: Long) = "live_reserve_reminder_$reserveId"
}
