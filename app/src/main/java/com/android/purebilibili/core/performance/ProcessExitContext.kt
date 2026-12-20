package com.android.purebilibili.core.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.util.LogCollector
import com.android.purebilibili.core.util.describeStartupStage
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal fun formatDiagnosticDuration(millis: Long): String {
    if (millis < 0L) return "未知"
    if (millis < 1_000L) return "${millis}ms"
    val totalSeconds = millis / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}小时${minutes}分${seconds}秒"
        minutes > 0L -> "${minutes}分${seconds}秒"
        else -> String.format(Locale.US, "%.1f秒", millis / 1_000.0)
    }
}

internal fun describeProcessScreen(screen: String): String = when (screen) {
    "HomeScreen" -> "首页"
    "ProfileScreen" -> "我的"
    "SearchScreen" -> "搜索页"
    "VideoDetailScreen" -> "视频详情页"
    "DynamicScreen" -> "动态页"
    "SettingsScreen" -> "设置页"
    "unknown" -> "未知页面"
    "other" -> "其他页面"
    else -> screen
}

internal fun describeProcessEvent(event: String): String = when (event) {
    "screen_view" -> "浏览页面"
    "video_play" -> "播放视频"
    "search" -> "搜索"
    "app_open" -> "打开应用"
    "login" -> "登录"
    "logout" -> "退出登录"
    "setting_change" -> "修改设置"
    "video_error" -> "视频异常"
    "live_error" -> "直播异常"
    "app_foreground" -> "切回前台"
    "app_background" -> "切到后台"
    "daily_active" -> "日活记录"
    "analytics_on" -> "开启统计"
    "analytics_off" -> "关闭统计"
    "unknown" -> "未知事件"
    "other" -> "其他事件"
    else -> event
}

internal fun compactProcessStageId(raw: String): String {
    val mapped = when (raw) {
        "plugin_manager_context_init" -> "plugin_ctx_init"
        "player_settings_cache_init" -> "player_cfg_cache"
        "notification_channel_init" -> "notify_channel_init"
        "message_notification_sync" -> "msg_notify_sync"
        else -> raw
    }
    return mapped.takeIf {
        it.length <= 24 && it.all { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' }
    } ?: "other"
}

private fun expandProcessStageLabel(compactStage: String): String = when (compactStage) {
    "plugin_ctx_init" -> describeStartupStage("plugin_manager_context_init")
    "player_cfg_cache" -> describeStartupStage("player_settings_cache_init")
    "notify_channel_init" -> describeStartupStage("notification_channel_init")
    "msg_notify_sync" -> describeStartupStage("message_notification_sync")
    "unknown" -> "未知阶段"
    "other" -> "其他阶段"
    else -> describeStartupStage(compactStage)
}

/** Versioned, ASCII-only state; never store content IDs, titles, URLs or input here. */
internal data class ProcessExitContext(
    val versionCode: Int,
    val versionName: String,
    val commit: String,
    val screen: String = "unknown",
    val event: String = "unknown",
    val stage: String = "unknown",
    val foreground: Boolean? = null,
    val updatedAtMillis: Long = 0,
    val processAgeMillis: Long = 0,
) {
    fun encode(): ByteArray = ByteArrayOutputStream().also { bytes ->
        DataOutputStream(bytes).use { output ->
            output.writeInt(0x42504431) // BPD1
            output.writeInt(versionCode)
            output.writeUTF(token(versionName, 12))
            output.writeUTF(token(commit, 12))
            output.writeUTF(token(screen, 24))
            output.writeUTF(token(event, 20))
            output.writeUTF(token(stage, 24))
            output.writeByte(when (foreground) { true -> 1; false -> 0; null -> 2 })
            output.writeLong(updatedAtMillis)
            output.writeLong(processAgeMillis)
        }
    }.toByteArray().also { require(it.size <= 128) }

    fun describe(): String {
        val foregroundLabel = when (foreground) {
            true -> "前台"
            false -> "后台"
            null -> "未知"
        }
        val updatedAtLabel = if (updatedAtMillis > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(updatedAtMillis))
        } else "未记录"
        val stageLabel = expandProcessStageLabel(stage)
        val screenLabel = describeProcessScreen(screen)
        val eventLabel = describeProcessEvent(event)
        return "版本=$versionName($versionCode), 提交=$commit, " +
            "页面=$screenLabel($screen), 事件=$eventLabel($event), " +
            "阶段=$stageLabel($stage), 状态=$foregroundLabel, " +
            "记录于=$updatedAtLabel, 进程已运行=${formatDiagnosticDuration(processAgeMillis)}"
    }

    companion object {
        private fun token(value: String, limit: Int): String =
            value.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "_.-" }
                .take(limit)

        fun decode(bytes: ByteArray?): ProcessExitContext? {
            if (bytes == null || bytes.size > 128) return null
            return runCatching {
                DataInputStream(bytes.inputStream()).use { input ->
                    require(input.readInt() == 0x42504431)
                    val code = input.readInt()
                    val version = input.readUTF()
                    val commit = input.readUTF()
                    val screen = input.readUTF()
                    val event = input.readUTF()
                    val stage = input.readUTF()
                    val foreground = when (input.readUnsignedByte()) {
                        0 -> false
                        1 -> true
                        2 -> null
                        else -> error("Invalid foreground state")
                    }
                    ProcessExitContext(code, version, commit, screen, event, stage, foreground,
                        input.readLong(), input.readLong()).also {
                        require(input.available() == 0)
                        require(it.encode().contentEquals(bytes))
                    }
                }
            }.getOrNull()
        }
    }
}

/** Local diagnostics are independent of remote analytics/crash collection settings. */
internal object ProcessExitContextRecorder {
    private val lock = Any()
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private val startedAt = SystemClock.elapsedRealtime()
    private var manager: ActivityManager? = null
    private var scheduled = false
    private var lastAttemptAt = -2_000L
    private var state = ProcessExitContext(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME,
        BuildConfig.BUILD_COMMIT_SHA.take(12))

    fun initialize(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        synchronized(lock) {
            manager = context.applicationContext.getSystemService(ActivityManager::class.java)
            scheduleLocked()
        }
    }

    fun screen(name: String) {
        // Fixed application screen categories only, including for unrecognized callers.
        val safe = name.takeIf { it in setOf("HomeScreen", "ProfileScreen", "SearchScreen",
            "VideoDetailScreen", "DynamicScreen", "SettingsScreen") } ?: "other"
        update { copy(screen = safe) }
    }

    fun event(name: String) {
        val category = when (name) {
            "analytics_collection_enabled" -> "analytics_on"
            "analytics_collection_disabled" -> "analytics_off"
            else -> name.substringBefore(':')
        }
        val safe = category.takeIf { it in setOf("screen_view", "video_play",
            "search", "app_open", "login", "logout", "setting_change", "video_error",
            "live_error", "app_foreground", "app_background", "daily_active",
            "analytics_on", "analytics_off") } ?: "other"
        update { copy(event = safe) }
    }

    fun stage(name: String) = update(logRuntimeContext = false) {
        copy(stage = compactProcessStageId(name))
    }

    fun foreground(value: Boolean) = update { copy(foreground = value) }

    private fun update(
        logRuntimeContext: Boolean = true,
        change: ProcessExitContext.() -> ProcessExitContext,
    ) {
        synchronized(lock) {
            val next = state.change()
            if (next == state) return
            state = next.copy(updatedAtMillis = System.currentTimeMillis(),
                processAgeMillis = SystemClock.elapsedRealtime() - startedAt)
            if (logRuntimeContext) {
                val foregroundLabel = when (state.foreground) {
                    true -> "前台"
                    false -> "后台"
                    null -> "未知"
                }
                LogCollector.add(
                    level = "I",
                    tag = "ProcessContext",
                    message = "页面=${describeProcessScreen(state.screen)}(${state.screen}) · " +
                        "事件=${describeProcessEvent(state.event)}(${state.event}) · " +
                        "阶段=${expandProcessStageLabel(state.stage)}(${state.stage}) · " +
                        "状态=$foregroundLabel",
                    basicDiagnostic = true,
                )
            }
            scheduleLocked()
        }
    }

    private fun scheduleLocked() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || manager == null || scheduled) return
        scheduled = true
        val delay = (2_000L - (SystemClock.elapsedRealtime() - lastAttemptAt)).coerceAtLeast(0L)
        executor.schedule({
            val snapshot = synchronized(lock) {
                scheduled = false
                lastAttemptAt = SystemClock.elapsedRealtime()
                state
            }
            runCatching { manager?.setProcessStateSummary(snapshot.encode()) }
                .onFailure {
                    Log.w("ProcessExitContext", "System state summary unavailable", it)
                    LogCollector.add("W", "ProcessExitContext",
                        "System state summary unavailable: ${it.javaClass.simpleName}")
                }
        }, delay, TimeUnit.MILLISECONDS)
    }
}
