package com.android.purebilibili.core.store

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.android.purebilibili.core.lifecycle.BackgroundManager
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "AppLauncherIconSync"
private val launcherIconMutex = Mutex()
private const val APP_ICON_CACHE_PREFS = "app_icon_cache"
private const val THEME_INDEX_PREF = "theme_palette_index"
private const val LAST_SYNCED_ALIAS_PREF = "last_synced_alias"
private const val PENDING_LAUNCHER_ICON_SYNC_PREF = "pending_launcher_icon_sync"
private const val PENDING_NIGHT_MODE_ICON_REFRESH_PREF = "pending_night_mode_icon_refresh"

internal enum class LauncherIconSyncAction {
    APPLY_NOW,
    DEFER_TO_BACKGROUND,
    NO_OP,
}

internal fun resolveLauncherIconSyncAction(
    aliasChangeNeeded: Boolean,
    applyImmediately: Boolean,
    isInBackground: Boolean,
    hasActiveBackgroundWork: Boolean,
): LauncherIconSyncAction {
    if (!aliasChangeNeeded) return LauncherIconSyncAction.NO_OP
    if (applyImmediately) return LauncherIconSyncAction.APPLY_NOW
    return if (isInBackground && !hasActiveBackgroundWork) {
        LauncherIconSyncAction.APPLY_NOW
    } else {
        LauncherIconSyncAction.DEFER_TO_BACKGROUND
    }
}

internal fun shouldFlushPendingLauncherIconSync(
    hasPendingAliasSync: Boolean,
    hasPendingNightModeRefresh: Boolean,
    isInBackground: Boolean,
    hasActiveBackgroundWork: Boolean,
): Boolean {
    if (!hasPendingAliasSync && !hasPendingNightModeRefresh) return false
    return isInBackground && !hasActiveBackgroundWork
}

internal fun shouldTreatDisabledAliasAsReinstall(
    currentIconKey: String,
    isTargetAliasDisabled: Boolean,
    hasPendingSync: Boolean,
): Boolean {
    if (hasPendingSync || !isTargetAliasDisabled) return false
    return currentIconKey != DEFAULT_APP_ICON_KEY &&
        currentIconKey != BILIPAI_THEME_ICON_KEY
}

fun hasPendingLauncherIconSync(context: Context): Boolean {
    val prefs = context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
    return prefs.getBoolean(PENDING_LAUNCHER_ICON_SYNC_PREF, false) ||
        prefs.getBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, false)
}

fun getBiliPaiThemeIconIndexSync(context: Context): Int {
    val prefs = context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
    val storedIndex = prefs.getInt(THEME_INDEX_PREF, DEFAULT_BILIPAI_THEME_ICON_INDEX)
    if (storedIndex in 0 until BILIPAI_THEME_ICON_PALETTE_SIZE) return storedIndex
    val colors = getBiliPaiIconColorSettingsSync(context)
    val migratedIndex = migrateBiliPaiThemeIconIndex(
        storedIndex = storedIndex,
        customForeground = colors.foreground,
        customBackground = colors.background,
    )
    prefs.edit().putInt(THEME_INDEX_PREF, migratedIndex).apply()
    return migratedIndex
}

/**
 * 所有入口切换读取同一份已保存选择，并串行提交，避免主题更新与用户选图标交错。
 * 默认在前台仅登记待同步标记，退到后台且无活跃播放/画中画/下载时再提交 PackageManager，
 * 避免系统因禁用当前活动 launcher alias 而杀死或重启前台应用。
 */
suspend fun syncAppLauncherIcon(
    context: Context,
    applyImmediately: Boolean = false,
    isInBackground: Boolean = BackgroundManager.isInBackground,
    hasActiveBackgroundWork: Boolean = false,
) = withContext(Dispatchers.IO) {
    launcherIconMutex.withLock {
        syncSavedLauncherIconLocked(
            context = context,
            applyImmediately = applyImmediately,
            isInBackground = isInBackground,
            hasActiveBackgroundWork = hasActiveBackgroundWork,
        )
    }
}

suspend fun syncAppThemeLauncherIcon(
    context: Context,
    index: Int,
    applyImmediately: Boolean = false,
    isInBackground: Boolean = BackgroundManager.isInBackground,
    hasActiveBackgroundWork: Boolean = false,
) = withContext(Dispatchers.IO) {
    val normalizedIndex = normalizeBiliPaiThemeIconIndex(index)
    launcherIconMutex.withLock {
        val prefs = context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(THEME_INDEX_PREF, DEFAULT_BILIPAI_THEME_ICON_INDEX) != normalizedIndex) {
            check(prefs.edit().putInt(THEME_INDEX_PREF, normalizedIndex).commit())
        }
        if (SettingsManager.getEffectiveAppIconSync(context) == BILIPAI_THEME_ICON_KEY) {
            syncSavedLauncherIconLocked(
                context = context,
                applyImmediately = applyImmediately,
                isInBackground = isInBackground,
                hasActiveBackgroundWork = hasActiveBackgroundWork,
            )
        }
    }
}

/**
 * 深浅色模式切换时刷新桌面图标。
 * 前台期间仅标记待刷新，避免禁用再启用当前 alias 触发系统重启前台进程。
 */
suspend fun requestNightModeLauncherIconRefresh(
    context: Context,
    isInBackground: Boolean = BackgroundManager.isInBackground,
    hasActiveBackgroundWork: Boolean = false,
) = withContext(Dispatchers.IO) {
    launcherIconMutex.withLock {
        if (SettingsManager.isAppIconDarkOverrideEnabledSync(context)) {
            val lightIcon = SettingsManager.getAppIconSync(context)
            val darkIcon = SettingsManager.getAppIconDarkSync(context)
            if (lightIcon != darkIcon) {
                syncSavedLauncherIconLocked(
                    context = context,
                    applyImmediately = false,
                    isInBackground = isInBackground,
                    hasActiveBackgroundWork = hasActiveBackgroundWork,
                )
                return@withLock
            }
        }
        val appearance = SettingsManager.getAppIconAppearanceSync(context)
        if (appearance != AppIconAppearance.FOLLOW_SYSTEM) return@withLock
        val currentIcon = SettingsManager.getEffectiveAppIconSync(context)
        if (!supportsAppIconAppearance(currentIcon)) return@withLock

        val action = resolveLauncherIconSyncAction(
            aliasChangeNeeded = true,
            applyImmediately = false,
            isInBackground = isInBackground,
            hasActiveBackgroundWork = hasActiveBackgroundWork,
        )
        val prefs = context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
        when (action) {
            LauncherIconSyncAction.APPLY_NOW -> {
                refreshActiveAliasForNightModeLocked(context, currentIcon, appearance)
                prefs.edit().putBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, false).apply()
            }
            LauncherIconSyncAction.DEFER_TO_BACKGROUND -> {
                prefs.edit().putBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, true).apply()
                Logger.d(TAG, "Deferred night-mode launcher icon refresh until background")
            }
            LauncherIconSyncAction.NO_OP -> Unit
        }
    }
}

/**
 * 应用进入后台后提交先前延迟的桌面图标变更。
 * 提交前再次核对前后台状态与活跃后台任务，避免在刚切回前台或播放/下载期间触发进程重建。
 */
suspend fun flushPendingAppLauncherIconSync(
    context: Context,
    isInBackgroundProvider: () -> Boolean = { BackgroundManager.isInBackground },
    hasActiveBackgroundWorkProvider: suspend () -> Boolean = { false },
) = withContext(Dispatchers.IO) {
    launcherIconMutex.withLock {
        val prefs = context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
        val hasPendingAliasSync = prefs.getBoolean(PENDING_LAUNCHER_ICON_SYNC_PREF, false)
        val hasPendingNightModeRefresh = prefs.getBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, false)
        if (!hasPendingAliasSync && !hasPendingNightModeRefresh) return@withLock

        val inBackground = isInBackgroundProvider()
        val hasActiveWork = if (inBackground) hasActiveBackgroundWorkProvider() else true
        if (!shouldFlushPendingLauncherIconSync(
                hasPendingAliasSync = hasPendingAliasSync,
                hasPendingNightModeRefresh = hasPendingNightModeRefresh,
                isInBackground = inBackground,
                hasActiveBackgroundWork = hasActiveWork,
            )
        ) {
            return@withLock
        }

        if (hasPendingAliasSync) {
            applySavedLauncherIconLocked(context)
            return@withLock
        }

        val appearance = SettingsManager.getAppIconAppearanceSync(context)
        val currentIcon = SettingsManager.getEffectiveAppIconSync(context)
        if (appearance == AppIconAppearance.FOLLOW_SYSTEM && supportsAppIconAppearance(currentIcon)) {
            refreshActiveAliasForNightModeLocked(context, currentIcon, appearance)
        }
        prefs.edit().putBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, false).apply()
    }
}

private fun syncSavedLauncherIconLocked(
    context: Context,
    applyImmediately: Boolean,
    isInBackground: Boolean,
    hasActiveBackgroundWork: Boolean,
) {
    val target = resolveSavedTargetAlias(context)
    val changes = computeLauncherAliasChanges(context, target)
    val prefs = context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
    when (
        resolveLauncherIconSyncAction(
            aliasChangeNeeded = changes.isNotEmpty(),
            applyImmediately = applyImmediately,
            isInBackground = isInBackground,
            hasActiveBackgroundWork = hasActiveBackgroundWork,
        )
    ) {
        LauncherIconSyncAction.NO_OP -> {
            prefs.edit()
                .putString(LAST_SYNCED_ALIAS_PREF, target)
                .putBoolean(PENDING_LAUNCHER_ICON_SYNC_PREF, false)
                .apply()
        }
        LauncherIconSyncAction.DEFER_TO_BACKGROUND -> {
            prefs.edit()
                .putBoolean(PENDING_LAUNCHER_ICON_SYNC_PREF, true)
                .apply()
            Logger.d(TAG, "Deferred launcher icon switch until background: $target")
        }
        LauncherIconSyncAction.APPLY_NOW -> {
            applyLauncherAliasChangesLocked(context, target, changes)
        }
    }
}

private fun applySavedLauncherIconLocked(context: Context) {
    val target = resolveSavedTargetAlias(context)
    val changes = computeLauncherAliasChanges(context, target)
    if (changes.isEmpty()) {
        context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(LAST_SYNCED_ALIAS_PREF, target)
            .putBoolean(PENDING_LAUNCHER_ICON_SYNC_PREF, false)
            .putBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, false)
            .apply()
        return
    }
    applyLauncherAliasChangesLocked(context, target, changes)
}

private fun resolveSavedTargetAlias(context: Context): String {
    return resolveAppIconLauncherAlias(
        context.packageName,
        SettingsManager.getEffectiveAppIconSync(context),
        splashIconVisible = SettingsManager.isSplashIconAnimationEnabledSync(context),
        appearance = SettingsManager.getAppIconAppearanceSync(context),
        themeIconIndex = getBiliPaiThemeIconIndexSync(context),
    )
}

private fun computeLauncherAliasChanges(
    context: Context,
    target: String,
): List<Pair<ComponentName, Int>> {
    val pm = context.packageManager
    val changes = mutableListOf<Pair<ComponentName, Int>>()
    val targetComponent = ComponentName(context.packageName, target)
    if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        changes += targetComponent to PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }
    val managed = allManagedAppIconLauncherAliases(context.packageName)
    // 只查询当前可见入口，避免逐个读写整套预置色板的禁用 alias。
    @Suppress("DEPRECATION")
    val active = pm.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
        0,
    )
    for (entry in active) {
        val alias = entry.activityInfo.name
        if (alias != target && alias in managed) {
            changes += ComponentName(context.packageName, alias) to PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
    }
    return changes
}

private fun applyLauncherAliasChangesLocked(
    context: Context,
    target: String,
    changes: List<Pair<ComponentName, Int>>,
) {
    val pm = context.packageManager
    if (Build.VERSION.SDK_INT >= 33) {
        pm.setComponentEnabledSettings(changes.map { (component, state) ->
            PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        })
    } else {
        // 旧版本先启用目标入口，再关闭原入口。
        changes.forEach { (component, state) ->
            pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }
    context.getSharedPreferences(APP_ICON_CACHE_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(LAST_SYNCED_ALIAS_PREF, target)
        .putBoolean(PENDING_LAUNCHER_ICON_SYNC_PREF, false)
        .putBoolean(PENDING_NIGHT_MODE_ICON_REFRESH_PREF, false)
        .apply()
}

private fun refreshActiveAliasForNightModeLocked(
    context: Context,
    currentIcon: String,
    appearance: AppIconAppearance,
) {
    val splashIconVisible = SettingsManager.isSplashIconAnimationEnabledSync(context)
    val alias = resolveAppIconLauncherAlias(
        packageName = context.packageName,
        rawKey = currentIcon,
        splashIconVisible = splashIconVisible,
        appearance = appearance,
    )
    val component = ComponentName(context.packageName, alias)
    val pm = context.packageManager
    var aliasDisabled = false
    try {
        if (pm.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
            Logger.w(TAG, "Launcher icon refresh skipped because alias is disabled: $alias")
            return
        }
        // 同步紧接切换 DISABLED -> ENABLED，不在此期间挂起等待，避免后台进程在零入口窗口期被系统终止导致桌面图标丢失。
        pm.setComponentEnabledSetting(
            component,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        aliasDisabled = true
    } catch (throwable: Exception) {
        Logger.e(TAG, "Failed to invalidate launcher icon after night mode change", throwable)
    } finally {
        if (aliasDisabled) {
            runCatching {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }.onSuccess {
                Logger.d(TAG, "Launcher icon refreshed after night mode change: $alias")
            }.onFailure { throwable ->
                Logger.e(TAG, "Failed to restore launcher icon alias after night mode change", throwable)
            }
        }
    }
}
