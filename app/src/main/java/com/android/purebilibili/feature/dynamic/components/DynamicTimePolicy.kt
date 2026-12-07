package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.util.FormatUtils

internal fun resolveDynamicAuthorTimeText(
    pubTime: String,
    pubTs: Long,
    nowMs: Long = System.currentTimeMillis(),
    publishTimeFormatter: (Long, Long) -> String = { ts, now -> FormatUtils.formatPublishTime(timestampSeconds = ts, nowMs = now) },
): String {
    return if (pubTs > 0L) {
        publishTimeFormatter(pubTs, nowMs)
    } else {
        pubTime
    }
}
