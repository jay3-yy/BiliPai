package com.android.purebilibili.core.push

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf

private const val KEY_TAG = "notification_tag"
private const val KEY_COVER = "cover"
private const val KEY_AVATAR = "avatar"

class PushNotificationImagesWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val tag = inputData.getString(KEY_TAG) ?: return Result.failure()
        BiliPaiNotificationDispatcher.enrichPostedNotification(
            context = applicationContext,
            tag = tag,
            cover = inputData.getString(KEY_COVER),
            avatar = inputData.getString(KEY_AVATAR),
        )
        return Result.success()
    }
}

internal fun enqueuePushNotificationImages(context: Context, payload: PushPayload) {
    if (payload.cover == null && payload.avatar == null) return
    val request = OneTimeWorkRequestBuilder<PushNotificationImagesWorker>()
        .setInputData(
            workDataOf(
                KEY_TAG to "custom_push:${payload.id}",
                KEY_COVER to payload.cover,
                KEY_AVATAR to payload.avatar,
            ),
        )
        .build()
    WorkManager.getInstance(context).enqueue(request)
}
