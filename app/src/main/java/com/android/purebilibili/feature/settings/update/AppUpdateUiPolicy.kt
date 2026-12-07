package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class AppUpdateDialogMode {
    NONE,
    UPDATE_AVAILABLE,
    CHANGELOG
}

internal fun resolveAppUpdateDialogMode(
    isUpdateAvailable: Boolean,
    shouldOpenReleaseNotes: Boolean
): AppUpdateDialogMode {
    return when {
        isUpdateAvailable -> AppUpdateDialogMode.UPDATE_AVAILABLE
        shouldOpenReleaseNotes -> AppUpdateDialogMode.CHANGELOG
        else -> AppUpdateDialogMode.NONE
    }
}

internal fun resolveAutoCheckUpdateSubtitle(autoCheckEnabled: Boolean): String {
    return if (autoCheckEnabled) {
        localizedString(R.string.w16a_upd_auto_on, "进入应用时自动检查新版本")
    } else {
        localizedString(R.string.w16a_upd_auto_off, "关闭后仅手动检查")
    }
}

internal fun shouldRunAppEntryAutoCheck(
    autoCheckEnabled: Boolean,
    gateAllowsCheck: Boolean
): Boolean = autoCheckEnabled && gateAllowsCheck
