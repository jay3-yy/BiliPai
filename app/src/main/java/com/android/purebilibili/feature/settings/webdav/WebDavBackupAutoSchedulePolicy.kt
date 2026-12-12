package com.android.purebilibili.feature.settings.webdav

internal const val WEBDAV_AUTO_BACKUP_INTERVAL_HOURS = 24L
internal const val WEBDAV_AUTO_BACKUP_FLEX_HOURS = 2L

internal fun WebDavBackupConfig.isComplete(): Boolean =
    validWebDavBaseUrl(baseUrl) && username.isNotBlank() && password.isNotBlank()

internal fun shouldScheduleWebDavAutoBackup(config: WebDavBackupConfig): Boolean =
    config.enabled && config.isComplete()
