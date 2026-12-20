package com.android.purebilibili.core.performance

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.ProfilingManager
import android.os.ProfilingResult
import android.os.ProfilingTrigger
import androidx.annotation.RequiresApi
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.R
import com.android.purebilibili.core.util.CrashReporter
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.localizedString
import java.io.File
import java.io.PrintStream
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.function.Consumer

internal data class ProfilingArtifactSnapshot(
    val path: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long
)

internal fun resolveProcessExitReasonLabel(reason: Int): String = when (reason) {
    ApplicationExitInfo.REASON_EXIT_SELF -> localizedString(R.string.w18_exit_reason_self, "应用主动退出")
    ApplicationExitInfo.REASON_SIGNALED -> localizedString(R.string.w18_exit_reason_signaled, "收到系统信号")
    ApplicationExitInfo.REASON_LOW_MEMORY -> localizedString(R.string.w18_exit_reason_low_memory, "系统内存不足")
    ApplicationExitInfo.REASON_CRASH -> localizedString(R.string.w18_exit_reason_crash, "Java/Kotlin 崩溃")
    ApplicationExitInfo.REASON_CRASH_NATIVE -> localizedString(R.string.w18_exit_reason_crash_native, "Native 崩溃")
    ApplicationExitInfo.REASON_ANR -> localizedString(R.string.w18_exit_reason_anr, "应用无响应（ANR）")
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> localizedString(R.string.w18_exit_reason_init_fail, "初始化失败")
    ApplicationExitInfo.REASON_PERMISSION_CHANGE -> localizedString(R.string.w18_exit_reason_perm_change, "权限变更")
    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> localizedString(R.string.w18_exit_reason_excessive_res, "资源占用过高")
    ApplicationExitInfo.REASON_USER_REQUESTED -> localizedString(R.string.w18_exit_reason_user_req, "用户请求停止")
    ApplicationExitInfo.REASON_USER_STOPPED -> localizedString(R.string.w18_exit_reason_user_stopped, "用户强制停止")
    ApplicationExitInfo.REASON_DEPENDENCY_DIED -> localizedString(R.string.w18_exit_reason_dep_died, "依赖进程退出")
    ApplicationExitInfo.REASON_OTHER -> localizedString(R.string.w18_exit_reason_other, "其他系统原因")
    ApplicationExitInfo.REASON_FREEZER -> localizedString(R.string.w18_exit_reason_freezer, "系统冻结进程")
    ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> localizedString(R.string.w18_exit_reason_pkg_state, "应用状态变更")
    ApplicationExitInfo.REASON_PACKAGE_UPDATED -> localizedString(R.string.w18_exit_reason_pkg_updated, "应用更新")
    else -> localizedString(R.string.w18_exit_reason_unknown_fmt, "未知原因($reason)", reason)
}

internal fun isAbnormalProcessExitReason(reason: Int): Boolean = reason in setOf(
    ApplicationExitInfo.REASON_CRASH,
    ApplicationExitInfo.REASON_CRASH_NATIVE,
    ApplicationExitInfo.REASON_ANR,
    ApplicationExitInfo.REASON_LOW_MEMORY,
    ApplicationExitInfo.REASON_SIGNALED,
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
)

internal const val APP_UPDATE_EXIT_WINDOW_MILLIS = 30 * 60_000L

/**
 * 应用内安装会杀掉前台进程。部分系统不记 [ApplicationExitInfo.REASON_PACKAGE_UPDATED]，
 * 而是记成 status=9（SIGKILL）。版本已变化，或这次退出落在用户刚拉起的安装器窗口内时，
 * 这种退出是更新换包，不是闪退。Java/Native 崩溃和 ANR 即使发生在更新前后也继续保留。
 */
internal fun isAppUpdateProcessReplacement(
    reason: Int,
    status: Int,
    exitTimestampMillis: Long,
    currentVersionCode: Int,
    exitedVersionCode: Int,
    updateInstallStartedAtMillis: Long,
    description: String? = null,
): Boolean {
    if (
        reason == ApplicationExitInfo.REASON_CRASH ||
        reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
        reason == ApplicationExitInfo.REASON_ANR ||
        reason == ApplicationExitInfo.REASON_INITIALIZATION_FAILURE
    ) {
        return false
    }
    if (
        reason == ApplicationExitInfo.REASON_PACKAGE_UPDATED ||
        reason == ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE
    ) {
        return true
    }
    if (descriptionIndicatesPackageReplacement(description)) return true
    val versionChanged = exitedVersionCode > 0 && exitedVersionCode != currentVersionCode
    val installCoversExit = updateInstallStartedAtMillis > 0L &&
        exitTimestampMillis + 5_000L >= updateInstallStartedAtMillis &&
        exitTimestampMillis - updateInstallStartedAtMillis <= APP_UPDATE_EXIT_WINDOW_MILLIS
    if (!versionChanged && !installCoversExit) return false
    return reason == ApplicationExitInfo.REASON_SIGNALED && status == 9
}

internal fun descriptionIndicatesPackageReplacement(description: String?): Boolean {
    if (description.isNullOrBlank()) return false
    val text = description.lowercase()
    return text.contains("package updated") ||
        text.contains("package_updated") ||
        text.contains("installpackageli") ||
        text.contains("update package") ||
        text.contains("pkg install")
}

/** Some OEMs report cached-process low-memory reclamation as SIGKILL rather than LOW_MEMORY. */
internal fun isBackgroundLowMemoryReclamation(
    reason: Int,
    status: Int,
    importance: Int,
    description: String?,
): Boolean {
    if (reason == ApplicationExitInfo.REASON_LOW_MEMORY) return true
    return reason == ApplicationExitInfo.REASON_SIGNALED && status == 9 &&
        importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED &&
        description?.contains("iAwareF[LowMem]", ignoreCase = true) == true
}

internal data class ProcessExitCandidate(
    val processName: String?,
    val timestamp: Long,
    val reason: Int,
)

/** A normal latest exit must not fall back to an older crash or another process. */
internal fun selectLatestAbnormalMainProcessExitIndex(
    exits: List<ProcessExitCandidate>,
    mainProcessName: String,
): Int? {
    val latestIndex = exits.indices
        .filter { exits[it].processName == mainProcessName }
        .maxByOrNull { exits[it].timestamp }
        ?: return null
    return latestIndex.takeIf { isAbnormalProcessExitReason(exits[it].reason) }
}

internal fun resolveProcessImportanceLabel(importance: Int): String = when (importance) {
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "前台可见 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "前台服务 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "界面可见 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "用户可感知 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "后台服务 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_TOP_SLEEPING -> "息屏前台 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_CANT_SAVE_STATE -> "无法保存状态 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "后台缓存 ($importance)"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_GONE -> "进程已结束 ($importance)"
    else -> "级别 ($importance)"
}

internal fun formatDiagnosticMemoryKb(kb: Long): String = when {
    kb <= 0L -> "0KB"
    kb >= 1_024L -> String.format(Locale.US, "%.1fMB", kb / 1_024.0)
    else -> "${kb}KB"
}

/**
 * 解析 API 31+ 的 ApplicationExitInfo 子原因（subReason）。
 */
internal fun resolveProcessExitSubReasonLabel(subReason: Int): String = when (subReason) {
    0 -> localizedString(R.string.w18_exit_sub_0, "无")
    1 -> localizedString(R.string.w18_exit_sub_1, "等待调试器")
    2 -> localizedString(R.string.w18_exit_sub_2, "缓存进程过多")
    3 -> localizedString(R.string.w18_exit_sub_3, "空进程过多")
    4 -> localizedString(R.string.w18_exit_sub_4, "清理空进程")
    5 -> localizedString(R.string.w18_exit_sub_5, "缓存占用过大")
    6 -> localizedString(R.string.w18_exit_sub_6, "系统内存压力")
    7 -> localizedString(R.string.w18_exit_sub_7, "CPU 占用过高")
    8 -> localizedString(R.string.w18_exit_sub_8, "系统更新完成")
    9 -> localizedString(R.string.w18_exit_sub_9, "清理后台进程")
    10 -> localizedString(R.string.w18_exit_sub_10, "应用包更新")
    11 -> localizedString(R.string.w18_exit_sub_11, "广播未及时交付")
    12 -> localizedString(R.string.w18_exit_sub_12, "冻结中 Binder IOCTL 违规")
    13 -> localizedString(R.string.w18_exit_sub_13, "冻结中 Binder 事务违规")
    14 -> localizedString(R.string.w18_exit_sub_14, "强制停止")
    15 -> localizedString(R.string.w18_exit_sub_15, "移除任务卡片")
    16 -> localizedString(R.string.w18_exit_sub_16, "停止应用")
    17 -> localizedString(R.string.w18_exit_sub_17, "终止 PID")
    18 -> localizedString(R.string.w18_exit_sub_18, "终止 UID")
    19 -> localizedString(R.string.w18_exit_sub_19, "空闲强制待机")
    20 -> localizedString(R.string.w18_exit_sub_20, "隔离进程无需求")
    else -> localizedString(R.string.w18_exit_sub_unknown_fmt, "子原因($subReason)", subReason)
}

/**
 * ApplicationExitInfo.getSubReason() 在公版 SDK 中被 @hide，通过反射在 Android 12+ (API 31+) 安全提取。
 */
internal fun extractApplicationExitSubReason(exitInfo: ApplicationExitInfo): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0
    return runCatching {
        val method = exitInfo.javaClass.getMethod("getSubReason")
        (method.invoke(exitInfo) as? Number)?.toInt() ?: 0
    }.getOrDefault(0)
}

@RequiresApi(Build.VERSION_CODES.R)
private fun readExitProcessContext(exitInfo: ApplicationExitInfo): ProcessExitContext? =
    runCatching { ProcessExitContext.decode(exitInfo.processStateSummary) }.getOrNull()

/**
 * 读取系统记录的历史退出 Trace（含 Native 崩溃的 Tombstone 或 ANR 堆栈）。
 */
@RequiresApi(Build.VERSION_CODES.R)
internal fun readProcessExitTrace(exitInfo: ApplicationExitInfo, maxLines: Int = 120): String? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            exitInfo.reason == ApplicationExitInfo.REASON_CRASH_NATIVE
        ) {
            // Android 12+ returns protobuf here, not a UTF-8 tombstone. Preserve the bytes
            // so debuggerd's tombstone schema can decode the crashing thread offline.
            return@runCatching exitInfo.traceInputStream?.use { stream ->
                encodeNativeExitTrace(stream)
            }
        }
        exitInfo.traceInputStream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
            val lines = mutableListOf<String>()
            var count = 0
            while (count < maxLines) {
                val line = reader.readLine() ?: break
                lines.add(line)
                count++
            }
            if (lines.isEmpty()) null else lines.joinToString("\n")
        }
    }.onFailure { error ->
        Logger.w("Android17Diagnostics", "System exit trace could not be read", error)
    }.getOrNull()
}

/**
 * 包装系统记录的历史进程异常退出（Native 崩溃、ANR、系统信号等）。
 * 清空在当前启动进程中产生的无意义虚假 Java 栈（如 PureApplication.onCreate），
 * 并挂载真实的系统 Tombstone 或 ANR Trace。
 */
class AbnormalProcessExitException(
    message: String,
    val nativeTrace: String? = null,
    val exitTimestampMillis: Long? = null,
    val processContext: String? = null,
) : RuntimeException(message) {
    init {
        // 清空由当前进程启动合成异常时产生的虚假 Java 堆栈，避免排查时误导用户
        stackTrace = emptyArray()
    }

    override fun printStackTrace(s: PrintWriter) {
        s.println(super.toString())
        if (!nativeTrace.isNullOrBlank()) {
            s.println()
            s.println(localizedString(R.string.w18_trace_header, "----- 系统异常回溯 (Tombstone / Trace) -----"))
            s.println(nativeTrace)
        }
    }

    override fun printStackTrace(s: PrintStream) {
        s.println(super.toString())
        if (!nativeTrace.isNullOrBlank()) {
            s.println()
            s.println(localizedString(R.string.w18_trace_header, "----- 系统异常回溯 (Tombstone / Trace) -----"))
            s.println(nativeTrace)
        }
    }
}

internal fun selectProfilingArtifactPathsToKeep(
    artifacts: List<ProfilingArtifactSnapshot>,
    maxArtifacts: Int,
    maxTotalBytes: Long
): Set<String> {
    var keptBytes = 0L
    return artifacts
        .sortedByDescending(ProfilingArtifactSnapshot::lastModifiedMillis)
        .filter { artifact ->
            val canKeep = artifact.sizeBytes >= 0L &&
                artifact.sizeBytes <= maxTotalBytes - keptBytes
            if (canKeep) keptBytes += artifact.sizeBytes
            canKeep
        }
        .take(maxArtifacts.coerceAtLeast(0))
        .mapTo(linkedSetOf(), ProfilingArtifactSnapshot::path)
}

internal object Android17Diagnostics {
    private const val TAG = "Android17Diagnostics"
    private const val PROFILE_DIRECTORY = "android17_profiles"
    private const val MAX_ARTIFACTS = 3
    private const val MAX_TOTAL_BYTES = 128L * 1024L * 1024L
    private const val PREFS_NAME = "android17_diagnostics"
    private const val KEY_LAST_EXIT_TIMESTAMP = "last_exit_timestamp"
    private const val KEY_LAST_CRASH_SNAPSHOT_TIMESTAMP = "last_crash_snapshot_timestamp"
    private const val KEY_LAST_LAUNCHED_VERSION_CODE = "last_launched_version_code"
    private const val KEY_APP_UPDATE_INSTALL_STARTED_AT = "app_update_install_started_at"

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val exitBaselineLock = Any()
    private var exitBaseline: ExitBaseline? = null
    @Volatile private var initialized = false
    private var resultConsumer: Consumer<ProfilingResult>? = null

    fun initialize(context: Context, enabled: Boolean) {
        if (Build.VERSION.SDK_INT < 37) return
        updateEnabled(context.applicationContext, enabled)
    }

    fun updateEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT < 37) {
            if (!enabled) deleteRetainedArtifacts(appContext)
            return
        }
        if (enabled) {
            enableApi37(appContext)
        } else {
            disableApi37(appContext)
        }
    }

    fun retainedArtifacts(context: Context): List<File> =
        profileDirectory(context).listFiles()
            ?.filter(File::isFile)
            ?.sortedByDescending(File::lastModified)
            .orEmpty()

    fun copyRetainedArtifactsTo(context: Context, targetDirectory: File): List<File> {
        targetDirectory.mkdirs()
        return retainedArtifacts(context).mapNotNull { source ->
            runCatching {
                val target = File(targetDirectory, source.name)
                source.inputStream().buffered().use { input ->
                    target.outputStream().buffered().use(input::copyTo)
                }
                target
            }.onFailure { Logger.w(TAG, "Failed to prepare profiling artifact for export", it) }
                .getOrNull()
        }
    }

    /**
     * 返回最近的进程退出记录，补足 Java 未捕获异常处理器看不到的 Native 崩溃、
     * ANR、LMK 和信号退出。只包含系统诊断字段，不读取或导出用户内容。
     */
    fun recentProcessExitSummaries(context: Context, maxCount: Int = 3): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || maxCount <= 0) return emptyList()
        val manager = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        return runCatching {
            manager.getHistoricalProcessExitReasons(context.packageName, 0, maxCount)
                .take(maxCount)
                .mapIndexed { index, exitInfo ->
                    buildString {
                        append(index + 1)
                        append(". ")
                        append(formatter.format(Date(exitInfo.timestamp)))
                        append(" · ")
                        append(resolveProcessExitReasonLabel(exitInfo.reason))
                        append(" · 退出码=")
                        append(exitInfo.status)
                        append(" · 进程状态=")
                        append(resolveProcessImportanceLabel(exitInfo.importance))
                        append(" · 内存=")
                        append(formatDiagnosticMemoryKb(exitInfo.pss))
                        append("(PSS) / ")
                        append(formatDiagnosticMemoryKb(exitInfo.rss))
                        append("(RSS)")
                        readExitProcessContext(exitInfo)?.let {
                            append(" · 退出前=[").append(it.describe()).append(']')
                        }
                        val subReasonCode = extractApplicationExitSubReason(exitInfo)
                        if (subReasonCode != 0) {
                            append(" · 子原因=")
                            append(resolveProcessExitSubReasonLabel(subReasonCode))
                        }
                        exitInfo.description
                            ?.trim()
                            ?.takeIf(String::isNotEmpty)
                            ?.take(240)
                            ?.let { description ->
                                append(" · 系统说明=")
                                append(description.replace('\n', ' ').replace('\r', ' '))
                            }
                    }
                }
        }.onFailure { error ->
            Logger.w(TAG, "Failed to read historical process exit reasons", error)
        }.getOrDefault(emptyList())
    }

    /** 用户已拉起系统安装器。进程若随后被换包杀掉，下次启动不把这次退出当成闪退。 */
    fun markAppUpdateInstallStarted(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_APP_UPDATE_INSTALL_STARTED_AT, System.currentTimeMillis())
            .apply()
    }

    /** 安装器被取消、应用回到前台时清掉标记，避免之后无关的 SIGKILL 被算进这次安装。 */
    fun discardAppUpdateInstallMarker(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_APP_UPDATE_INSTALL_STARTED_AT)
            .apply()
    }

    /**
     * 去掉由应用更新换包写成的崩溃快照。与 [persistLatestAbnormalExitSnapshot] 共用同一次
     * 版本和安装标记读取，避免界面先读到快照、后台又把它清掉时弹窗已经出现。
     */
    fun suppressAppUpdateCrashPrompt(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(ActivityManager::class.java) ?: return
        val baseline = exitBaseline(appContext)
        runCatching {
            val exits = manager.getHistoricalProcessExitReasons(appContext.packageName, 0, 8)
            clearUpdateCrashPrompt(appContext, exits, baseline)
        }.onFailure { error ->
            Logger.w(TAG, "Failed to ignore app update process exit", error)
        }
    }

    /**
     * Persists the previous process' abnormal termination when the Java uncaught handler could
     * not run (native crash, ANR, LMK, or a signal). ApplicationExitInfo is available to ordinary
     * apps through ActivityManager; root is not required. The timestamp gate prevents repeating
     * the same snapshot on every subsequent launch.
     */
    fun persistLatestAbnormalExitSnapshot(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(ActivityManager::class.java) ?: return
        val baseline = exitBaseline(appContext)
        runCatching {
            val exits = manager.getHistoricalProcessExitReasons(appContext.packageName, 0, 8)
            clearUpdateCrashPrompt(appContext, exits, baseline)
            val mainProcessName = appContext.applicationInfo.processName
            val latestMain = exits
                .filter { it.processName == mainProcessName }
                .maxByOrNull { it.timestamp }
            if (latestMain != null && isUpdateExit(latestMain, baseline)) return
            // A Java uncaught handler may already have written a richer snapshot. Preserve it and
            // only synthesize one when the process died before that handler could run.
            if (Logger.hasPendingCrashSnapshot(appContext)) return
            val latestIndex = selectLatestAbnormalMainProcessExitIndex(
                exits = exits.map { ProcessExitCandidate(it.processName, it.timestamp, it.reason) },
                mainProcessName = mainProcessName,
            ) ?: return
            val exitInfo = exits[latestIndex]
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getLong(KEY_LAST_CRASH_SNAPSHOT_TIMESTAMP, 0L) == exitInfo.timestamp) return
            prefs.edit().putLong(KEY_LAST_CRASH_SNAPSHOT_TIMESTAMP, exitInfo.timestamp).apply()

            // Preserve this event in system exit history, but do not present an OEM memory
            // reclamation as a fresh application crash or replace a previous useful crash stack.
            if (isBackgroundLowMemoryReclamation(
                    reason = exitInfo.reason,
                    status = exitInfo.status,
                    importance = exitInfo.importance,
                    description = exitInfo.description,
                )
            ) {
                Logger.d(TAG) {
                    "Background process reclaimed for memory; crash snapshot skipped: " +
                        "reason=${exitInfo.reason}, status=${exitInfo.status}, importance=${exitInfo.importance}"
                }
                return
            }

            val reason = resolveProcessExitReasonLabel(exitInfo.reason)
            val subReasonCode = extractApplicationExitSubReason(exitInfo)
            val subReason = if (subReasonCode != 0) {
                resolveProcessExitSubReasonLabel(subReasonCode)
            } else null
            val trace = readProcessExitTrace(exitInfo)
            val processContext = readExitProcessContext(exitInfo)?.describe()

            val details = buildString {
                append(localizedString(R.string.w18_exit_prev_prefix, "系统记录的上次异常退出："))
                append(reason)
                append(localizedString(R.string.w18_exit_time_kv, "；退出时间="))
                append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
                    .format(Date(exitInfo.timestamp)))
                append("；退出码=")
                append(exitInfo.status)
                append("；进程状态=")
                append(resolveProcessImportanceLabel(exitInfo.importance))
                append("；内存=")
                append(formatDiagnosticMemoryKb(exitInfo.pss))
                append("(PSS) / ")
                append(formatDiagnosticMemoryKb(exitInfo.rss))
                append("(RSS)")
                append(localizedString(R.string.w18_exit_trace_kv, "；系统回溯="))
                append(
                    if (trace.isNullOrBlank()) localizedString(R.string.w18_exit_trace_unavail, "不可用（系统未保留、已覆盖或读取失败）")
                    else localizedString(R.string.w18_exit_trace_ok, "已获取")
                )
                subReason?.let {
                    append("；subReason=")
                    append(it)
                }
                exitInfo.description?.trim()?.takeIf(String::isNotEmpty)?.let {
                    append("；description=")
                    append(it.take(240))
                }
            }
            Logger.persistCrashSnapshot(
                AbnormalProcessExitException(
                    message = details,
                    nativeTrace = trace,
                    exitTimestampMillis = exitInfo.timestamp,
                    processContext = processContext,
                )
            )
        }.onFailure { error ->
            Logger.w(TAG, "Failed to persist historical process exit snapshot", error)
        }
    }

    private data class ExitBaseline(
        val previousVersionCode: Int,
        val updateInstallStartedAtMillis: Long,
    )

    /**
     * 同一次进程启动只读一次「上次版本」和「安装标记」，随后把版本写成当前版本并清掉已消费的标记。
     * 界面线程和快照线程都会进来，必须看到同一份基线，否则后到的一方会把更新误写成新的崩溃快照。
     */
    private fun exitBaseline(context: Context): ExitBaseline {
        synchronized(exitBaselineLock) {
            exitBaseline?.let { return it }
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val created = ExitBaseline(
                previousVersionCode = prefs.getInt(KEY_LAST_LAUNCHED_VERSION_CODE, 0),
                updateInstallStartedAtMillis = prefs.getLong(KEY_APP_UPDATE_INSTALL_STARTED_AT, 0L),
            )
            val editor = prefs.edit().putInt(KEY_LAST_LAUNCHED_VERSION_CODE, BuildConfig.VERSION_CODE)
            if (
                created.updateInstallStartedAtMillis != 0L &&
                prefs.getLong(KEY_APP_UPDATE_INSTALL_STARTED_AT, 0L) == created.updateInstallStartedAtMillis
            ) {
                editor.remove(KEY_APP_UPDATE_INSTALL_STARTED_AT)
            }
            editor.apply()
            exitBaseline = created
            return created
        }
    }

    private fun clearUpdateCrashPrompt(
        context: Context,
        exits: List<ApplicationExitInfo>,
        baseline: ExitBaseline,
    ) {
        if (!Logger.hasPendingCrashSnapshot(context)) return
        val mainProcessName = context.applicationInfo.processName
        val recordedAt = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CRASH_SNAPSHOT_TIMESTAMP, 0L)
        val candidates = buildList {
            exits.filter { it.processName == mainProcessName }.maxByOrNull { it.timestamp }?.let(::add)
            if (recordedAt != 0L) {
                exits.firstOrNull { it.timestamp == recordedAt && it.processName == mainProcessName }?.let(::add)
            }
        }
        val belongsToUpdate = candidates.any { exitInfo ->
            isUpdateExit(exitInfo, baseline) && snapshotContainsExitTime(context, exitInfo.timestamp)
        }
        if (belongsToUpdate) Logger.clearPendingCrashSnapshot(context)
    }

    private fun snapshotContainsExitTime(context: Context, exitTimestampMillis: Long): Boolean {
        val file = com.android.purebilibili.core.util.resolveCrashSnapshotFile(context.filesDir)
        if (!file.isFile) return false
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
            .format(Date(exitTimestampMillis))
        return runCatching {
            file.bufferedReader().useLines { lines -> lines.any { stamp in it } }
        }.getOrDefault(false)
    }

    private fun isUpdateExit(exitInfo: ApplicationExitInfo, baseline: ExitBaseline): Boolean {
        val exitedVersion = readExitProcessContext(exitInfo)?.versionCode?.takeIf { it > 0 }
            ?: baseline.previousVersionCode
        return isAppUpdateProcessReplacement(
            reason = exitInfo.reason,
            status = exitInfo.status,
            exitTimestampMillis = exitInfo.timestamp,
            currentVersionCode = BuildConfig.VERSION_CODE,
            exitedVersionCode = exitedVersion,
            updateInstallStartedAtMillis = baseline.updateInstallStartedAtMillis,
            description = exitInfo.description,
        )
    }

    @RequiresApi(37)
    private fun enableApi37(context: Context) {
        if (initialized) return
        val manager = context.getSystemService(ProfilingManager::class.java) ?: return
        val consumer = Consumer<ProfilingResult> { result ->
            executor.execute { handleProfilingResult(context, result) }
        }
        resultConsumer = consumer
        manager.registerForAllProfilingResults(executor, consumer)
        manager.clearProfilingTriggers()
        manager.addProfilingTriggers(
            listOf(
                ProfilingTrigger.Builder(ProfilingTrigger.TRIGGER_TYPE_OOM)
                    .setRateLimitingPeriodHours(24)
                    .build(),
                ProfilingTrigger.Builder(ProfilingTrigger.TRIGGER_TYPE_ANOMALY)
                    .setRateLimitingPeriodHours(24)
                    .build(),
                ProfilingTrigger.Builder(ProfilingTrigger.TRIGGER_TYPE_KILL_EXCESSIVE_CPU_USAGE)
                    .setRateLimitingPeriodHours(24)
                    .build()
            )
        )
        initialized = true
        executor.execute { recordMemoryLimiterExitIfPresent(context) }
        Logger.i(TAG, "Android 17 profiling triggers enabled")
    }

    @RequiresApi(37)
    private fun disableApi37(context: Context) {
        context.getSystemService(ProfilingManager::class.java)?.let { manager ->
            resultConsumer?.let(manager::unregisterForAllProfilingResults)
            manager.clearProfilingTriggers()
        }
        resultConsumer = null
        initialized = false
        executor.execute { deleteRetainedArtifacts(context) }
        Logger.i(TAG, "Android 17 profiling triggers disabled and local artifacts cleared")
    }

    @RequiresApi(37)
    private fun handleProfilingResult(context: Context, result: ProfilingResult) {
        if (result.errorCode != ProfilingResult.ERROR_NONE) {
            Logger.w(TAG, "Profiling failed: code=${result.errorCode}, trigger=${result.triggerType}")
            return
        }
        val sourcePath = result.resultFilePath?.takeIf(String::isNotBlank) ?: return
        val source = File(sourcePath).takeIf(File::isFile) ?: return
        val safeExtension = source.extension.take(16).filter { it.isLetterOrDigit() || it == '-' }
        val targetName = buildString {
            append("profile_")
            append(result.triggerType)
            append('_')
            append(System.currentTimeMillis())
            if (safeExtension.isNotBlank()) append('.').append(safeExtension)
        }
        val directory = profileDirectory(context).apply { mkdirs() }
        val temporary = File(directory, "$targetName.tmp")
        val target = File(directory, targetName)
        runCatching {
            source.inputStream().buffered().use { input ->
                temporary.outputStream().buffered().use(input::copyTo)
            }
            check(temporary.renameTo(target)) { "Unable to finalize profiling artifact" }
            if (source.absolutePath != target.absolutePath) source.delete()
            trimRetainedArtifacts(directory)
            CrashReporter.setCustomKey("android17_profile_trigger", result.triggerType)
            CrashReporter.setCustomKey("android17_profile_timestamp_ms", target.lastModified())
            CrashReporter.setCustomKey("android17_profile_size_bytes", target.length())
            CrashReporter.setCustomKey("android17_profile_app_version", BuildConfig.VERSION_NAME)
            val activityManager = context.getSystemService(ActivityManager::class.java)
            CrashReporter.setCustomKey(
                "android17_profile_memory_class_mb",
                activityManager?.memoryClass ?: 0
            )
            Logger.i(TAG, "Stored private profiling artifact: trigger=${result.triggerType}, bytes=${target.length()}")
        }.onFailure { error ->
            temporary.delete()
            Logger.w(TAG, "Failed to retain profiling artifact", error)
        }
    }

    @RequiresApi(37)
    private fun recordMemoryLimiterExitIfPresent(context: Context) {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return
        val latest = manager.getHistoricalProcessExitReasons(context.packageName, 0, 10)
            .asSequence()
            .filter { it.reason == ApplicationExitInfo.REASON_OTHER }
            .firstOrNull { it.description?.contains("MemoryLimiter:AnonSwap", ignoreCase = true) == true }
            ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (latest.timestamp <= prefs.getLong(KEY_LAST_EXIT_TIMESTAMP, 0L)) return
        prefs.edit().putLong(KEY_LAST_EXIT_TIMESTAMP, latest.timestamp).apply()
        CrashReporter.setCustomKey("android17_memory_limiter_exit", true)
        CrashReporter.setCustomKey("android17_memory_limiter_pss_kb", latest.pss)
        CrashReporter.setCustomKey("android17_memory_limiter_rss_kb", latest.rss)
        Logger.w(
            TAG,
            "Previous process was stopped by Android 17 memory limiter; pssKb=${latest.pss}, rssKb=${latest.rss}"
        )
    }

    private fun trimRetainedArtifacts(directory: File) {
        val files = directory.listFiles()?.filter(File::isFile).orEmpty()
        val pathsToKeep = selectProfilingArtifactPathsToKeep(
            artifacts = files.map { file ->
                ProfilingArtifactSnapshot(file.absolutePath, file.length(), file.lastModified())
            },
            maxArtifacts = MAX_ARTIFACTS,
            maxTotalBytes = MAX_TOTAL_BYTES
        )
        files.forEach { file ->
            if (file.absolutePath !in pathsToKeep) file.delete()
        }
    }

    private fun deleteRetainedArtifacts(context: Context) {
        profileDirectory(context).listFiles()?.forEach(File::delete)
        profileDirectory(context).delete()
    }

    private fun profileDirectory(context: Context): File = File(context.filesDir, PROFILE_DIRECTORY)
}
