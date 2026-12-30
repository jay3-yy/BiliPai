package com.android.purebilibili.core.performance

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.IOException
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** 调用方在 IO 线程持有报告文件锁；每次采集固定一个文件，检查点只更新本次记录。 */
internal class PerformanceHistoryStore(private val directory: File) {
    private val latest = File(directory, "latest.json")
    private val history = File(directory, "history")

    private fun ensureHistory() {
        if (history.exists()) return
        // 首次启用历史时保留升级前的最近报告，不改写其 schema 与测量说明。
        val bytes = if (latest.exists()) AtomicFile(latest).readFully() else null
        val previousId = bytes?.let {
            try {
                performanceHistoryId(JSONObject(it.toString(Charsets.UTF_8)))
            } catch (error: org.json.JSONException) {
                throw IOException(localizedString(R.string.w17_perf_corrupt_kept, "已有性能报告无法解析，未覆盖原数据"), error)
            }
        }
        history.mkdirs()
        if (bytes != null) writeAtomic(File(history, "$previousId.json"), bytes)
    }

    fun writeCheckpoint(report: JSONObject) {
        ensureHistory()
        val bytes = report.toString(2).toByteArray(Charsets.UTF_8)
        val target = File(history, "${performanceHistoryId(report)}.json")
        writeAtomic(latest, bytes)
        writeAtomic(target, bytes)
        val files = historyFiles()
        files.filter { it != target }.sortedBy { it.name }.take((files.size - PERFORMANCE_HISTORY_LIMIT).coerceAtLeast(0))
            .forEach { file ->
                if (!file.delete()) throw IOException(localizedString(R.string.w17_perf_prune_fail_fmt, "无法清理过期性能记录：${file.name}", file.name))
            }
    }

    fun read(): List<PerformanceHistoryEntry> {
        ensureHistory()
        return historyFiles().map { file ->
            parsePerformanceHistory(JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8)))
        }.sortedByDescending { it.startedWallMs }
    }

    fun readRaw(historyId: String? = null): JSONObject? {
        val file = resolveReportFile(historyId) ?: return null
        if (!file.exists()) return null
        return JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8))
    }

    /** 原地更新指定报告的补充说明/派生诊断，不改变其原始采样指标与 schema。 */
    fun writeUpdatedReport(report: JSONObject, historyId: String? = null) {
        ensureHistory()
        val bytes = report.toString(2).toByteArray(Charsets.UTF_8)
        val targetId = historyId ?: if (report.has("startedWallMs") && report.has("startedMonotonicNs")) {
            performanceHistoryId(report)
        } else {
            null
        }
        if (targetId != null) {
            val historyFile = File(history, "$targetId.json")
            if (historyFile.exists() || historyId != null) {
                writeAtomic(historyFile, bytes)
            }
        }
        val shouldUpdateLatest = historyId == null || (latest.exists() && runCatching {
            performanceHistoryId(JSONObject(AtomicFile(latest).readFully().toString(Charsets.UTF_8))) == targetId
        }.getOrDefault(false))
        if (shouldUpdateLatest) {
            writeAtomic(latest, bytes)
        }
    }

    private fun resolveReportFile(historyId: String?): File? {
        if (historyId == null) return latest
        ensureHistory()
        val safeName = historyId.replace(Regex("[^A-Za-z0-9._-]"), "")
        if (safeName.isEmpty()) return null
        val candidate = File(history, "$safeName.json")
        if (candidate.exists()) return candidate
        if (latest.exists()) {
            val latestReport = runCatching {
                JSONObject(AtomicFile(latest).readFully().toString(Charsets.UTF_8))
            }.getOrNull()
            if (latestReport != null && performanceHistoryId(latestReport) == historyId) return latest
        }
        return null
    }

    private fun historyFiles(): List<File> =
        (history.listFiles() ?: throw IOException(localizedString(R.string.w17_perf_dir_unreadable, "无法读取性能历史目录"))).filter { it.extension == "json" }

    private fun writeAtomic(file: File, bytes: ByteArray) {
        file.parentFile!!.mkdirs()
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(bytes)
            atomic.finishWrite(stream)
        } catch (error: IOException) {
            atomic.failWrite(stream)
            throw error
        }
    }
}
