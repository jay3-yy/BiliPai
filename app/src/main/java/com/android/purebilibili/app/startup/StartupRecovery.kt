package com.android.purebilibili.app

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.util.Logger
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/** Only minimal platform APIs here: this path must survive failures in normal app setup. */
internal object StartupRecovery {
    private const val MARKER_FILE_NAME = "startup_recovery.marker"
    private const val MARKER_TMP_FILE_NAME = "startup_recovery.marker.tmp"
    private val buildKey: String
        get() = "${BuildConfig.VERSION_CODE}/${BuildConfig.BUILD_TYPE}/${BuildConfig.BUILD_COMMIT_SHA}"

    var isRecoveryMode: Boolean = false
        private set
    private var observingStartup = false
    private val ioLock = Any()
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val asyncWriter by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "BiliPai-StartupRecovery").apply { isDaemon = true }
        }
    }
    private var stableCallback: Runnable? = null

    fun beginLaunch(context: Context) {
        val dir = context.noBackupFilesDir
        val previous = readMarker(dir)
        val now = System.currentTimeMillis()
        val decision = resolveStartupRecovery(
            previousAttempts = previous?.attempts ?: 0,
            previousAttemptPending = previous?.pending ?: false,
            recoveryLatched = previous?.recovery ?: false,
            sameBuild = previous?.buildKey == buildKey,
            previousAttemptAt = previous?.attemptAt ?: 0L,
            now = now,
        )
        isRecoveryMode = decision.recover
        observingStartup = !decision.recover
        // Write a tiny atomic marker file synchronously without SharedPreferences XML/fsync overhead.
        writeMarkerAtomic(
            dir = dir,
            marker = StartupRecoveryMarker(
                buildKey = buildKey,
                attempts = if (decision.recover) decision.failedAttempts else decision.failedAttempts + 1,
                pending = !decision.recover,
                recovery = decision.recover,
                attemptAt = now,
            ),
        )
        Logger.recordStartupStage(if (decision.recover) "recovery_entered" else "application_start")
    }

    fun prepareRetry(context: Context) {
        cancelStableCheck()
        // Keep the recovery latch on disk until success. Only this process leaves recovery;
        // an interrupted explicit retry must return to diagnostics even much later.
        writeMarkerAtomic(
            dir = context.noBackupFilesDir,
            marker = StartupRecoveryMarker(
                buildKey = buildKey,
                attempts = STARTUP_RECOVERY_THRESHOLD,
                pending = true,
                recovery = true,
                attemptAt = System.currentTimeMillis(),
            ),
        )
        isRecoveryMode = false
        observingStartup = true
        Logger.recordStartupStage("recovery_retry")
    }

    fun onMainResumed(activity: Activity) {
        if (!observingStartup || isRecoveryMode) return
        cancelStableCheck()
        Logger.recordStartupStage("main_resumed")
        // Run only after MainActivity has remained resumed long enough for deferred startup.
        stableCallback = Runnable {
            stableCallback = null
            if (!activity.isFinishing && !activity.isDestroyed) {
                completeObservation(activity, "startup_stable")
            }
        }.also { handler.postDelayed(it, STARTUP_STABLE_FOREGROUND_MS) }
    }

    fun onMainPaused(activity: Activity? = null) {
        cancelStableCheck()
        if (observingStartup && !isRecoveryMode && activity?.isFinishing == true) {
            completeObservation(activity, "startup_user_exit")
        }
    }

    fun onMainStopped(activity: Activity) {
        cancelStableCheck()
        if (observingStartup && !activity.isChangingConfigurations && !isRecoveryMode) {
            // Leaving the app normally must not count as another startup crash.
            completeObservation(activity, "startup_left_foreground")
        }
    }

    private fun completeObservation(context: Context, stage: String) {
        observingStartup = false
        val dir = context.noBackupFilesDir
        val cleared = StartupRecoveryMarker(
            buildKey = buildKey,
            attempts = 0,
            pending = false,
            recovery = false,
            attemptAt = System.currentTimeMillis(),
        )
        asyncWriter.execute { writeMarkerAtomic(dir, cleared) }
        Logger.recordStartupStage(stage)
    }

    private fun readMarker(dir: File): StartupRecoveryMarker? = synchronized(ioLock) {
        val file = File(dir, MARKER_FILE_NAME)
        if (!file.isFile) return@synchronized null
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        decodeStartupRecoveryMarker(raw)
    }

    private fun writeMarkerAtomic(dir: File, marker: StartupRecoveryMarker) = synchronized(ioLock) {
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val payload = encodeStartupRecoveryMarker(marker)
            val tmp = File(dir, MARKER_TMP_FILE_NAME)
            val target = File(dir, MARKER_FILE_NAME)
            FileOutputStream(tmp).use { it.write(payload) }
            if (!tmp.renameTo(target)) {
                FileOutputStream(target).use { it.write(payload) }
                tmp.delete()
            }
        }
    }

    private fun cancelStableCheck() {
        stableCallback?.let(handler::removeCallbacks)
        stableCallback = null
    }
}
