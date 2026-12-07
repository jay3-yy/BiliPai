package com.android.purebilibili.feature.video.ui.components

import android.content.Context
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.feature.video.danmaku.appendDanmakuUserHashBlockRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

/** All request identity and sender values belong to the menu that submitted them. */
internal suspend fun submitPiliDanmakuReport(
    context: Context,
    cid: Long,
    dmid: Long,
    reason: Int,
    explanation: String,
    userHash: String,
    blockUser: Boolean,
    settingsScope: DanmakuSettingsScope,
) {
    if (cid <= 0L || dmid <= 0L) {
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_report_invalid_ids))
        return
    }
    val report = DanmakuRepository.reportDanmaku(
        cid = cid,
        dmid = dmid,
        reason = reason,
        content = explanation.trim(),
    )
    currentCoroutineContext().ensureActive()
    val reportMessage = report.fold(
        onSuccess = { context.getString(R.string.w10v_report_success) },
        onFailure = { context.getString(R.string.w10v_report_failed_fmt, it.message ?: context.getString(R.string.w10v_unknown_error)) },
    )
    val blockMessage = if (blockUser) {
        persistPiliDanmakuSenderBlock(context, userHash, settingsScope)
    } else {
        null
    }
    AppStatusPillBus.showOrToast(
        context,
        listOfNotNull(reportMessage, blockMessage).joinToString("\n"),
        longDuration = true,
    )
}

internal suspend fun blockPiliDanmakuSender(
    context: Context,
    userHash: String,
    settingsScope: DanmakuSettingsScope,
) {
    AppStatusPillBus.showOrToast(
        context,
        persistPiliDanmakuSenderBlock(context, userHash, settingsScope),
        longDuration = true,
    )
}

private suspend fun persistPiliDanmakuSenderBlock(
    context: Context,
    userHash: String,
    settingsScope: DanmakuSettingsScope,
): String {
    val sender = userHash.trim()
    if (sender.isBlank()) return context.getString(R.string.w10v_block_missing_sender)
    val localMessage = try {
        // Read the store at submission time; a menu snapshot must not overwrite newer rules.
        val currentRules = SettingsManager.getDanmakuBlockRulesRaw(context, settingsScope).first()
        val updatedRules = appendDanmakuUserHashBlockRule(currentRules, sender)
        if (currentRules != updatedRules) {
            SettingsManager.setDanmakuBlockRulesRaw(context, updatedRules, settingsScope)
        }
        resolveDanmakuBlockActionFeedbackMessage(
            target = DanmakuBlockActionTarget.USER,
            changed = currentRules != updatedRules,
            context = context,
        )
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        context.getString(R.string.w10v_local_block_failed_fmt, error.message ?: context.getString(R.string.w10v_unknown_error))
    }
    val cloud = DanmakuRepository.addDanmakuCloudFilterRule(type = 2, filter = sender)
    currentCoroutineContext().ensureActive()
    return cloud.fold(
        onSuccess = { context.getString(R.string.w10v_cloud_block_ok_fmt, localMessage) },
        onFailure = { context.getString(R.string.w10v_cloud_block_fail_fmt, localMessage, it.message ?: context.getString(R.string.w10v_unknown_error)) },
    )
}
