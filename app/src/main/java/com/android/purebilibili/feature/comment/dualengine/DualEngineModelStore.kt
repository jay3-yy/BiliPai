package com.android.purebilibili.feature.comment.dualengine

import android.content.Context
import com.android.purebilibili.core.store.DualEngineDownloadSource
import com.android.purebilibili.data.repository.dualengine.DualEngineAiStore
import com.android.purebilibili.data.repository.dualengine.DualEngineModelPack
import com.android.purebilibili.data.repository.dualengine.ZipCentralDirectory
import com.android.purebilibili.data.repository.dualengine.ZipCentralEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

enum class DualEngineDownloadState { MISSING, DOWNLOADING, READY, FAILED }

data class DualEngineModelStatus(
    val state: DualEngineDownloadState = DualEngineDownloadState.MISSING,
    val progress: Float = 0f,
    val phase: String = "",
    val error: String? = null,
    val runtimeReady: Boolean = false,
    val modelReady: Boolean = false,
    val installedBytes: Long = 0L,
)

object DualEngineModelStore {
    private const val MAX_RANGE_BYTES = 64L * 1024L * 1024L

    private val mutex = Mutex()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Intentionally separate from NetworkModule so Bilibili cookies/auth headers are never sent to Maven/GitHub/mirrors.
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.MINUTES)
        .followRedirects(true)
        .build()

    @Volatile
    lateinit var modelDir: File
        private set

    private val mutableStatus = MutableStateFlow(DualEngineModelStatus())
    val status = mutableStatus.asStateFlow()

    @Volatile
    var downloadSource: DualEngineDownloadSource = DualEngineDownloadSource.OFFICIAL

    fun attach(context: Context) {
        modelDir = DualEngineRuntime.modelDir(context)
        refreshFromDisk()
    }

    fun startDownload() {
        downloadScope.launch { ensureDownloaded() }
    }

    fun startDelete() {
        downloadScope.launch { deleteDownloaded() }
    }

    fun startRedownload() {
        downloadScope.launch {
            deleteDownloaded()
            ensureDownloaded()
        }
    }

    fun refreshFromDisk() {
        if (!::modelDir.isInitialized) return
        val runtimeReady = DualEngineModelPack.isRuntimeReady(modelDir)
        val modelReady = DualEngineModelPack.isModelReady(modelDir)
        val ready = runtimeReady && modelReady
        val bytes = installedBytes()
        mutableStatus.update { current ->
            current.copy(
                state = when {
                    current.state == DualEngineDownloadState.DOWNLOADING -> current.state
                    ready -> DualEngineDownloadState.READY
                    current.state == DualEngineDownloadState.FAILED -> current.state
                    else -> DualEngineDownloadState.MISSING
                },
                runtimeReady = runtimeReady,
                modelReady = modelReady,
                installedBytes = bytes,
                progress = if (ready) 1f else current.progress,
            )
        }
    }

    suspend fun ensureDownloaded(): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            refreshFromDisk()
            if (DualEngineModelPack.isReady(modelDir)) {
                val bytes = installedBytes()
                mutableStatus.update {
                    it.copy(
                        state = DualEngineDownloadState.READY,
                        progress = 1f,
                        phase = "",
                        error = null,
                        runtimeReady = true,
                        modelReady = true,
                        installedBytes = bytes,
                    )
                }
                return@withContext true
            }
            mutableStatus.update {
                it.copy(
                    state = DualEngineDownloadState.DOWNLOADING,
                    progress = 0f,
                    error = null,
                )
            }
            try {
                modelDir.mkdirs()
                if (!DualEngineModelPack.isRuntimeReady(modelDir)) {
                    downloadRuntime()
                }
                if (!DualEngineModelPack.isModelReady(modelDir)) {
                    downloadModel()
                }
                if (!DualEngineModelPack.isReady(modelDir)) error("模型或运行库不完整")
                DualEngineAiStore.clear()
                mutableStatus.value = DualEngineModelStatus(
                    state = DualEngineDownloadState.READY,
                    progress = 1f,
                    runtimeReady = true,
                    modelReady = true,
                    installedBytes = installedBytes(),
                )
                true
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val runtimeReady = DualEngineModelPack.isRuntimeReady(modelDir)
                val modelReady = DualEngineModelPack.isModelReady(modelDir)
                val bytes = installedBytes()
                mutableStatus.update {
                    it.copy(
                        state = DualEngineDownloadState.FAILED,
                        error = t.message ?: "下载失败",
                        runtimeReady = runtimeReady,
                        modelReady = modelReady,
                        installedBytes = bytes,
                    )
                }
                false
            }
        }
    }

    suspend fun deleteDownloaded() = mutex.withLock {
        withContext(Dispatchers.IO) {
            DualEngineLocalOnnx.release()
            if (::modelDir.isInitialized && modelDir.exists()) {
                modelDir.deleteRecursively()
            }
            DualEngineAiStore.clear()
            mutableStatus.value = DualEngineModelStatus()
        }
    }

    private fun downloadRuntime() {
        val abi = DualEngineOrtLoader.preferredAbi()
        if (abi.isBlank()) error("无法识别当前 CPU 架构")
        val runtimeDir = File(modelDir, DualEngineModelPack.RUNTIME_DIR_NAME)
        var lastFailure: Throwable? = null
        for (url in DualEngineModelPack.runtimeDownloadUrls(downloadSource)) {
            try {
                updatePhase("runtime", 0f)
                if (!downloadRuntimeByRange(url, runtimeDir, abi)) {
                    downloadRuntimeFullAar(url, runtimeDir, abi)
                }
                if (!DualEngineModelPack.isRuntimeReady(modelDir)) error("运行库缺少当前架构的 .so 文件")
                return
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: RangeUnsupportedException) {
                lastFailure = t
                try {
                    downloadRuntimeFullAar(url, runtimeDir, abi)
                    if (DualEngineModelPack.isRuntimeReady(modelDir)) return
                } catch (ce: CancellationException) {
                    throw ce
                } catch (fallback: Throwable) {
                    lastFailure = fallback
                }
            } catch (t: Throwable) {
                lastFailure = t
            }
        }
        throw lastFailure ?: IllegalStateException("运行库下载失败")
    }

    /** @return true if Range extraction succeeded. */
    private fun downloadRuntimeByRange(url: String, runtimeDir: File, abi: String): Boolean {
        val fileSize = probeArchiveSize(url) ?: return false
        val tailSize = minOf(fileSize, ZipCentralDirectory.EOCD_TAIL_BYTES.toLong()).toInt()
        val tailOffset = fileSize - tailSize
        val tail = fetchRange(url, tailOffset, fileSize - 1)
        val eocd = try {
            ZipCentralDirectory.findEocd(tail, tailOffset, fileSize)
        } catch (_: Throwable) {
            val wider = minOf(fileSize, ZipCentralDirectory.MAX_EOCD_SCAN_BYTES.toLong()).toInt()
            val widerOffset = fileSize - wider
            ZipCentralDirectory.findEocd(fetchRange(url, widerOffset, fileSize - 1), widerOffset, fileSize)
        }
        updatePhase("runtime", 0.05f)
        val cdBytes = fetchRange(
            url,
            eocd.centralDirectoryOffset,
            eocd.centralDirectoryOffset + eocd.centralDirectorySize - 1,
        )
        val entries = ZipCentralDirectory.parseCentralDirectory(cdBytes)
        val wanted = listOf(DualEngineModelPack.ORT_LIB_NAME, DualEngineModelPack.ORT_JNI_LIB_NAME)
        val expectedTotal = wanted.sumOf { name ->
            ZipCentralDirectory.findEntry(entries, DualEngineModelPack.runtimeLibPath(abi, name)).compressedSize
        }.coerceAtLeast(1L)
        var received = 0L
        runtimeDir.mkdirs()
        for (libName in wanted) {
            val entry = ZipCentralDirectory.findEntry(entries, DualEngineModelPack.runtimeLibPath(abi, libName))
            val raw = downloadAndInflateEntry(url, entry) { chunk ->
                received += chunk
                updatePhase("runtime", (0.08f + 0.90f * (received.toFloat() / expectedTotal.toFloat())).coerceIn(0f, 0.98f))
            }
            DualEngineModelPack.writeRuntimeLib(File(runtimeDir, libName), raw, abi, libName)
        }
        updatePhase("extract-runtime", 1f)
        return DualEngineModelPack.isRuntimeReady(modelDir)
    }

    private fun downloadAndInflateEntry(
        url: String,
        entry: ZipCentralEntry,
        onBytes: (Long) -> Unit,
    ): ByteArray {
        val localPrefix = fetchRange(url, entry.localHeaderOffset, entry.localHeaderOffset + 29)
        val local = ZipCentralDirectory.parseLocalHeader(localPrefix)
        val dataStart = entry.localHeaderOffset + local.headerSize
        val compressed = fetchRange(url, dataStart, dataStart + entry.compressedSize - 1, onBytes)
        return ZipCentralDirectory.inflateEntry(entry, compressed)
    }

    private fun downloadRuntimeFullAar(url: String, runtimeDir: File, abi: String) {
        val aar = File(modelDir, DualEngineModelPack.RUNTIME_AAR_NAME)
        val part = File(aar.absolutePath + ".part")
        try {
            updatePhase("runtime", 0f)
            download(url, part, "runtime")
            if (!part.isFile || part.length() < 1024L * 1024L) error("下载不完整")
            updatePhase("verify-runtime", 1f)
            val digest = DualEngineModelPack.sha256(part)
            if (!digest.equals(DualEngineModelPack.RUNTIME_SHA256, ignoreCase = true)) error("校验失败")
            if (aar.exists()) aar.delete()
            if (!part.renameTo(aar)) {
                part.copyTo(aar, overwrite = true)
                part.delete()
            }
            updatePhase("extract-runtime", 1f)
            DualEngineModelPack.extractRuntime(aar, runtimeDir, abi)
        } finally {
            part.delete()
            aar.delete()
        }
    }

    private fun probeArchiveSize(url: String): Long? {
        val head = Request.Builder().url(url).head().header("User-Agent", "BiliPai").build()
        client.newCall(head).execute().use { response ->
            val length = response.header("Content-Length")?.toLongOrNull()
                ?: response.body?.contentLength()?.takeIf { it > 0L }
            if (response.isSuccessful && length != null && length > 22L) return length
        }
        // Some mirrors reject HEAD; a 1-byte Range still reveals the full size via Content-Range.
        val probe = Request.Builder()
            .url(url)
            .header("User-Agent", "BiliPai")
            .header("Range", "bytes=0-0")
            .build()
        client.newCall(probe).execute().use { response ->
            if (response.code == 200) throw RangeUnsupportedException()
            if (response.code != 206) return null
            val total = response.header("Content-Range")?.substringAfter('/')?.toLongOrNull()
            return total?.takeIf { it > 22L }
        }
    }

    private fun fetchRange(
        url: String,
        start: Long,
        endInclusive: Long,
        onBytes: ((Long) -> Unit)? = null,
    ): ByteArray {
        if (endInclusive < start) error("无效的 Range 区间")
        val lengthLong = endInclusive - start + 1
        if (lengthLong <= 0L || lengthLong > MAX_RANGE_BYTES) error("Range 区间超出允许上限")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "BiliPai")
            .header("Range", "bytes=$start-$endInclusive")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 200) throw RangeUnsupportedException()
            if (response.code != 206) error("HTTP ${response.code}")
            val body = response.body ?: error("空响应")
            val expected = lengthLong.toInt()
            val out = ByteArray(expected)
            var offset = 0
            body.byteStream().use { input ->
                while (offset < expected) {
                    val read = input.read(out, offset, expected - offset)
                    if (read <= 0) break
                    offset += read
                    onBytes?.invoke(read.toLong())
                }
            }
            if (offset != expected) error("Range 下载不完整")
            return out
        }
    }

    private class RangeUnsupportedException : RuntimeException("镜像不支持 HTTP Range")

    private fun downloadModel() {
        val zip = File(modelDir, DualEngineModelPack.MODEL_ZIP_NAME)
        downloadFirstAvailable(
            urls = DualEngineModelPack.modelDownloadUrls(downloadSource),
            target = zip,
            expectedBytes = DualEngineModelPack.MODEL_ZIP_BYTES,
            expectedSha = DualEngineModelPack.MODEL_SHA256,
            phase = "model",
            minBytes = 1024L * 1024L,
        )
        updatePhase("extract-model", 1f)
        DualEngineModelPack.unpackModel(zip, modelDir)
        zip.delete()
        if (!DualEngineModelPack.isModelReady(modelDir)) error("压缩包缺少 model_int8.onnx 或 vocab.txt")
    }

    private fun downloadFirstAvailable(
        urls: List<String>,
        target: File,
        expectedBytes: Long,
        expectedSha: String,
        phase: String,
        minBytes: Long,
    ) {
        val part = File(target.absolutePath + ".part")
        var lastFailure: Throwable? = null
        for (url in urls) {
            try {
                updatePhase(phase, 0f)
                download(url, part, phase)
                if (!part.isFile || part.length() < minBytes) error("下载不完整")
                if (expectedBytes > 0L && part.length() != expectedBytes && part.length() < expectedBytes / 2) {
                    error("下载不完整")
                }
                updatePhase("verify-$phase", 1f)
                val digest = DualEngineModelPack.sha256(part)
                if (!digest.equals(expectedSha, ignoreCase = true)) error("校验失败")
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                return
            } catch (ce: CancellationException) {
                part.delete()
                throw ce
            } catch (t: Throwable) {
                lastFailure = t
                part.delete()
            }
        }
        throw lastFailure ?: IllegalStateException("下载失败")
    }

    private fun download(url: String, target: File, phase: String) {
        val request = Request.Builder().url(url).header("User-Agent", "BiliPai").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("空响应")
            val total = body.contentLength()
            target.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var received = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        received += read
                        val progress = if (total > 0L) (received.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                        updatePhase(phase, progress)
                    }
                }
            }
        }
    }

    private fun updatePhase(phase: String, progress: Float) {
        mutableStatus.update {
            it.copy(
                state = DualEngineDownloadState.DOWNLOADING,
                phase = phase,
                progress = progress,
            )
        }
    }

    private fun installedBytes(): Long {
        if (!::modelDir.isInitialized) return 0L
        return listOf(
            File(modelDir, DualEngineModelPack.ONNX_NAME),
            File(modelDir, DualEngineModelPack.VOCAB_NAME),
            File(modelDir, DualEngineModelPack.META_NAME),
            File(File(modelDir, DualEngineModelPack.RUNTIME_DIR_NAME), DualEngineModelPack.ORT_LIB_NAME),
            File(File(modelDir, DualEngineModelPack.RUNTIME_DIR_NAME), DualEngineModelPack.ORT_JNI_LIB_NAME),
        ).sumOf { if (it.isFile) it.length() else 0L }
    }
}
