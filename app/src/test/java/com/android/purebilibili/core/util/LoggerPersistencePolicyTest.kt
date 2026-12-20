package com.android.purebilibili.core.util

import com.android.purebilibili.core.performance.AbnormalProcessExitException
import com.android.purebilibili.core.performance.encodeNativeExitTrace
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoggerPersistencePolicyTest {

    @Test
    fun verboseRuntimeLogsAllowDebugBuildOrExplicitReleaseOptIn() {
        assertFalse(
            shouldEnableVerboseRuntimeLogs(
                isDebugBuild = false,
                verboseDebugLogsEnabled = true,
                enhancedDiagnosticLoggingEnabled = false,
            )
        )
        assertFalse(
            shouldEnableVerboseRuntimeLogs(
                isDebugBuild = true,
                verboseDebugLogsEnabled = false,
                enhancedDiagnosticLoggingEnabled = false,
            )
        )
        assertTrue(
            shouldEnableVerboseRuntimeLogs(
                isDebugBuild = true,
                verboseDebugLogsEnabled = true,
                enhancedDiagnosticLoggingEnabled = false,
            )
        )
        assertTrue(
            shouldEnableVerboseRuntimeLogs(
                isDebugBuild = false,
                verboseDebugLogsEnabled = false,
                enhancedDiagnosticLoggingEnabled = true,
            )
        )
    }

    @Test
    fun verboseLogcatOutputRemainsDebugOnly() {
        assertTrue(
            shouldEmitVerboseLogcat(
                isDebugBuild = true,
                verboseDebugLogsEnabled = true,
            )
        )
        assertFalse(
            shouldEmitVerboseLogcat(
                isDebugBuild = false,
                verboseDebugLogsEnabled = true,
            )
        )
    }

    @Test
    fun warningsAndErrorsPersistWithoutEnhancedLoggingButVerboseLogsRequireOptIn() {
        assertFalse(
            shouldPersistRuntimeLogEntry(
                level = "D",
                verboseRuntimeLogPersistenceEnabled = false
            )
        )
        assertTrue(
            shouldPersistRuntimeLogEntry(
                level = "W",
                verboseRuntimeLogPersistenceEnabled = false
            )
        )
        assertTrue(
            shouldPersistRuntimeLogEntry(
                level = "E",
                verboseRuntimeLogPersistenceEnabled = false
            )
        )
        assertTrue(
            shouldPersistRuntimeLogEntry(
                level = "D",
                verboseRuntimeLogPersistenceEnabled = true
            )
        )
        assertTrue(
            shouldPersistRuntimeLogEntry(
                level = "E",
                verboseRuntimeLogPersistenceEnabled = true
            )
        )
    }

    @Test
    fun runtimeLogCaptureKeepsWarningsAndErrorsInMemory() {
        assertFalse(
            shouldCaptureRuntimeLogEntry(
                level = "D",
                verboseRuntimeLogsEnabled = false
            )
        )
        assertTrue(
            shouldCaptureRuntimeLogEntry(
                level = "W",
                verboseRuntimeLogsEnabled = false
            )
        )
        assertTrue(
            shouldCaptureRuntimeLogEntry(
                level = "D",
                verboseRuntimeLogsEnabled = true
            )
        )
    }

    @Test
    fun resolvesStableFilePathsUnderLogDirectory() {
        val baseDir = File("/tmp/bilipai")

        assertEquals(
            File("/tmp/bilipai/logs"),
            resolveLogPersistenceDir(baseDir)
        )
        assertEquals(
            File("/tmp/bilipai/logs/basic.log"),
            resolveBasicLogFile(baseDir)
        )
        assertEquals(
            File("/tmp/bilipai/logs/runtime.log"),
            resolveRuntimeLogFile(baseDir)
        )
        assertEquals(
            File("/tmp/bilipai/logs/last_crash_log.txt"),
            resolveCrashSnapshotFile(baseDir)
        )
        assertEquals(
            File("/tmp/bilipai/logs/last_crash_trace.pb"),
            resolveRawCrashTraceFile(baseDir)
        )
        assertEquals(
            File("/tmp/bilipai/logs/pending_crash.marker"),
            resolveCrashSnapshotMarkerFile(baseDir)
        )
        assertEquals(
            "player_diagnostic_20260329_155725.txt",
            resolvePlayerDiagnosticExportFileName(1_774_771_045_000L)
        )
    }

    @Test
    fun exportIncludesCrashOnlyOrSystemOnlyEvidenceWithoutRuntimeEntries() {
        assertTrue(hasExportableDiagnostics(0, true, 0, 0))
        assertTrue(hasExportableDiagnostics(0, false, 1, 0))
        assertTrue(hasExportableDiagnostics(0, false, 0, 1))
        assertTrue(hasExportableDiagnostics(1, false, 0, 0))
        assertFalse(hasExportableDiagnostics(0, false, 0, 0))
    }

    @Test
    fun rollingFilesBoundUtf8BytesAndKeepMostRecentEvidence() {
        val file = File.createTempFile("bilipai-log", ".txt")
        try {
            repeat(30) { appendRollingDiagnosticLog(file, "故障线索-$it\n", 128) }
            val content = file.readText()
            assertTrue(file.length() <= 128)
            assertTrue(content.contains("故障线索-29"))
            assertFalse(content.contains('\uFFFD'))
            // Every retained line after rolling trim must start cleanly at the line prefix.
            assertTrue(content.lines().filter(String::isNotEmpty).all { it.startsWith("故障线索-") })
            appendRollingDiagnosticLog(file, "异常".repeat(200) + "END", 128)
            assertTrue(file.length() <= 128)
            assertTrue(file.readText().endsWith("END"))
            assertFalse(file.readText().contains('\uFFFD'))
        } finally {
            file.delete()
        }
    }

    @Test
    fun dropLeadingOrphanedLogLinesRemovesBrokenFragmentsBeforeFirstTimestamp() {
        val cleaned = dropLeadingOrphanedLogLines(
            listOf(
                "telemetry_init, foreground=true",
                "17:04:20.224] D/VideoInputTrace: broken",
                "[2026-12-17 17:04:20.500] I/StartupDiagnostics: ok",
                "    at Foo.bar(Foo.kt:1)",
            )
        )
        assertEquals(2, cleaned.size)
        assertTrue(cleaned[0].startsWith("[2026-12-17 17:04:20.500]"))
        assertTrue(cleaned[1].contains("Foo.bar"))
    }

    @Test
    fun exportMergesLogSourcesChronologicallyWithoutSplittingExceptionStacks() {
        val basic = groupDiagnosticLogLines(
            listOf(
                "[2026-09-29 03:40:39.932] E/Player: failed",
                "java.lang.IllegalStateException: failed",
                "    at Player.load(Player.kt:42)",
            )
        )
        val verbose = groupDiagnosticLogLines(
            listOf("[2026-09-29 03:40:38.391] I/Startup: ready")
        )
        val merged = mergeDiagnosticLogEntries(basic + verbose, basic)

        assertEquals(2, merged.size)
        assertTrue(merged[0].contains("I/Startup: ready"))
        assertTrue(merged[1].contains("Player.kt:42"))
        assertTrue(merged[1].contains("\njava.lang.IllegalStateException"))
    }

    @Test
    fun pendingCrashSnapshotRequiresMarkerAndSnapshotFile() {
        assertTrue(
            hasPendingCrashSnapshot(
                markerExists = true,
                snapshotExists = true
            )
        )
        assertFalse(
            hasPendingCrashSnapshot(
                markerExists = true,
                snapshotExists = false
            )
        )
        assertFalse(
            hasPendingCrashSnapshot(
                markerExists = false,
                snapshotExists = true
            )
        )
    }

    @Test
    fun crashSnapshotContentIncludesThrowableAndRecentLogs() {
        val entries = listOf(
            LogCollector.LogEntry(
                timestamp = 1_741_334_800_000L,
                level = "D",
                tag = "MainActivity",
                message = "before crash"
            ),
            LogCollector.LogEntry(
                timestamp = 1_741_334_801_000L,
                level = "E",
                tag = "VideoDetailScreen",
                message = "boom soon"
            )
        )

        val content = buildCrashSnapshotContent(
            throwable = IllegalStateException("Player exploded"),
            entries = entries,
            exportedAtMillis = 1_741_334_802_000L,
            appVersionName = "6.9.0",
            versionCode = 103,
            manufacturer = "nubia",
            model = "NX769J",
            androidRelease = "16",
            apiLevel = 36
        )

        assertTrue(content.contains("BiliPai 崩溃日志快照"))
        assertTrue(content.contains("IllegalStateException"))
        assertTrue(content.contains("Player exploded"))
        assertTrue(content.contains("before crash"))
        assertTrue(content.contains("boom soon"))
    }

    @Test
    fun sensitiveValuesAreRemovedBeforeLogsAreStoredOrExported() {
        val sanitized = sanitizeLogMessage(
            "SESSDATA=secret access_token=token123 mid=123456 " +
                "content=private-message keyword=private-search BV1AB411c7mD " +
                "Authorization: Bearer super-secret " +
                "title=这是一个秘密视频标题, aid=115000000000000, auth_key=abc-def-123, " +
                "w_rid=0123456789abcdef0123456789abcdef"
        )

        assertFalse(sanitized.contains("secret"))
        assertFalse(sanitized.contains("token123"))
        assertFalse(sanitized.contains("123456"))
        assertFalse(sanitized.contains("private-message"))
        assertFalse(sanitized.contains("private-search"))
        assertFalse(sanitized.contains("BV1AB411c7mD"))
        assertFalse(sanitized.contains("秘密视频标题"))
        assertFalse(sanitized.contains("115000000000000"))
        assertFalse(sanitized.contains("abc-def-123"))
        assertFalse(sanitized.contains("0123456789abcdef0123456789abcdef"))
        assertTrue(sanitized.contains("content=***"))
        assertTrue(sanitized.contains("title=这是***"))
        assertTrue(sanitized.contains("aid=***"))
        assertTrue(sanitized.contains("auth_key=***"))
        assertTrue(sanitized.contains("w_rid=***"))
    }

    @Test
    fun ipv6RedactionAvoidsCorruptingHexIdsMonotonicNsAndR8MapIds() {
        val sanitized = sanitizeLogMessage(
            "ip1=2001:db8::1 ip2=fe80::1ff:fe23:4567:890a " +
                "at ei0.z(r8-map-id-a1b2c3d4e5f60718:12:34) " +
                "monotonic_ns=1797498260123456 " +
                "clock=17:04:20"
        )

        assertFalse(sanitized.contains("2001:db8::1"))
        assertFalse(sanitized.contains("fe80::1ff:fe23:4567:890a"))
        assertTrue(sanitized.contains("[IPv6已脱敏]"))
        assertTrue(sanitized.contains("r8-map-id-a1b2c3d4e5f60718:12:34"))
        assertTrue(sanitized.contains("monotonic_ns=1797498260123456"))
        assertTrue(sanitized.contains("clock=17:04:20"))
    }

    @Test
    fun diagnosticExportIncludesReadableSummaryLevelCountsAndVersionShift() {
        val content = buildDiagnosticExportContent(
            exportedAtText = "2026-12-17 17:05:10.816",
            appVersionName = "0.14.2",
            versionCode = 681,
            buildType = "release",
            buildCommit = "local",
            manufacturer = "samsung",
            model = "SM-G9860",
            androidRelease = "13",
            apiLevel = 33,
            fingerprint = "fp",
            targetSdkVersion = 37,
            enhancedLoggingEnabled = true,
            crashContent = null,
            recentProcessExits = listOf(
                "1. 2026-12-17 17:00:17.156 · 用户请求停止 · 退出码=0"
            ),
            logEntries = listOf(
                "[2026-12-17 09:02:33.000] I/StartupDiagnostics: stage=application_start, app=0.14.1(680)",
                "[2026-12-17 11:47:17.658] I/StartupDiagnostics: stage=application_start, app=0.14.2(681)",
                "[2026-12-17 15:21:22.399] I/PlayerVM: 画质受省流模式限制：initialReason=DATA_SAVER",
                "[2026-12-17 15:23:54.921] W/MessageBroadcast: 消息实时推送连接被取消（HTTP 200 / gRPC 1）",
                "[2026-12-17 15:24:00.000] E/PlayerVM: boom",
            ),
            hasRawTraceAttachment = false,
            profilingArtifactCount = 0,
            persistedLogTruncated = true,
        )

        assertTrue(content.contains("共 5 条（错误 1 · 警告 1 · 信息 3 · 调试 0）"))
        assertTrue(content.contains("0.14.1(680) → 0.14.2(681)"))
        assertTrue(content.contains("滚动提示"))
        assertTrue(content.contains("错误/PlayerVM ×1"))
        assertTrue(content.contains("警告/MessageBroadcast ×1"))
        assertTrue(content.contains("省流量模式限制画质"))
        assertTrue(content.contains("2026-12-17 09:02:33.000 ~ 2026-12-17 15:24:00.000"))
    }

    @Test
    fun crashSnapshotSanitizesThrowableTextToo() {
        val content = buildCrashSnapshotContent(
            throwable = IllegalStateException("access_token=secret-token mid=123456"),
            entries = emptyList(),
            exportedAtMillis = 1_741_334_802_000L,
            appVersionName = "6.9.0",
            versionCode = 103,
            manufacturer = "nubia",
            model = "NX769J",
            androidRelease = "16",
            apiLevel = 36,
        )

        assertFalse(content.contains("secret-token"))
        assertFalse(content.contains("123456"))
        assertTrue(content.contains("access_token=***"))
    }

    @Test
    fun nativeCrashSnapshotKeepsReadableSummaryWithoutEmbeddingRawProtobuf() {
        val trace = requireNotNull(encodeNativeExitTrace(ByteArray(64) { it.toByte() }.inputStream()))
        val content = buildCrashSnapshotContent(
            throwable = AbnormalProcessExitException("Native 崩溃", trace),
            entries = emptyList(),
            exportedAtMillis = 1_741_334_802_000L,
            appVersionName = "6.9.0",
            versionCode = 103,
            manufacturer = "Google",
            model = "Pixel",
            androidRelease = "17",
            apiLevel = 37,
        )

        assertTrue(content.contains("系统异常回溯摘要"))
        assertTrue(content.contains("原始回溯: 不在本文本内"))
        assertFalse(content.contains("BEGIN TOMBSTONE PROTOBUF BASE64"))
    }

    @Test
    fun legacySnapshotExportRemovesEmbeddedProtobufButKeepsRecentLogs() {
        val legacy = "崩溃摘要\n----- BEGIN TOMBSTONE PROTOBUF BASE64 -----\nBV***\n" +
            "----- END TOMBSTONE PROTOBUF BASE64 -----\n----- Recent Logs -----\n错误记录"
        val cleaned = removeEmbeddedNativeTombstone(legacy)

        assertFalse(cleaned.contains("BV***"))
        assertTrue(cleaned.contains("崩溃摘要"))
        assertTrue(cleaned.contains("错误记录"))
    }

    @Test
    fun logArtifactsToClear_includePrivateFilesAndCacheLogDirs() {
        val filesDir = File("/tmp/bilipai/files")
        val cacheDir = File("/tmp/bilipai/cache")

        assertEquals(
            listOf(
                File("/tmp/bilipai/files/logs"),
                File("/tmp/bilipai/cache/logs")
            ),
            resolveLogArtifactDirsToClear(
                filesDir = filesDir,
                cacheDir = cacheDir
            )
        )
    }
}
