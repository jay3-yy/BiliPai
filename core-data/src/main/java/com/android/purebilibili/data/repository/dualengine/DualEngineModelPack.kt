package com.android.purebilibili.data.repository.dualengine

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Shared constants and archive extraction for the on-demand ONNX runtime and model. */
object DualEngineModelPack {
    const val MODEL_ZIP_NAME = "builtin_yubagu_onnx_v4.zip"
    const val MODEL_SHA256 = "7bd9478c2fc6b47226a3f1bca0eb0c0d66cc341968801aa30a5633d6655b6498"
    const val MODEL_ZIP_BYTES = 7_509_956L
    const val RUNTIME_VERSION = "1.20.0"
    const val RUNTIME_AAR_NAME = "onnxruntime-android-1.20.0.aar"
    const val RUNTIME_SHA256 = "07a8f71ef890afed8c6087a56220e6d558a492804276ee2dd7cb7f6262242027"
    const val RUNTIME_AAR_BYTES = 27_867_924L
    const val RUNTIME_ARM64_COMPRESSED_BYTES = 6_594_063L
    const val ONNX_NAME = "model_int8.onnx"
    const val VOCAB_NAME = "vocab.txt"
    const val META_NAME = "meta.json"
    const val RUNTIME_DIR_NAME = "runtime"
    const val ORT_LIB_NAME = "libonnxruntime.so"
    const val ORT_JNI_LIB_NAME = "libonnxruntime4j_jni.so"
    const val MODEL_DIR_NAME = "yubagu_model"

    val OFFICIAL_MODEL_DOWNLOAD_URLS = listOf(
        "https://raw.githubusercontent.com/Tomorisuki2333/io.github.tomorisuki2333.blockerai/main/app/src/main/assets/builtin_yubagu_onnx_v4.zip",
        "https://github.com/Tomorisuki2333/io.github.tomorisuki2333.blockerai/raw/main/app/src/main/assets/builtin_yubagu_onnx_v4.zip",
    )

    val MIRROR_MODEL_DOWNLOAD_URLS = listOf(
        "https://gh-proxy.org/https://raw.githubusercontent.com/Tomorisuki2333/io.github.tomorisuki2333.blockerai/main/app/src/main/assets/builtin_yubagu_onnx_v4.zip",
        "https://gh-proxy.com/https://raw.githubusercontent.com/Tomorisuki2333/io.github.tomorisuki2333.blockerai/main/app/src/main/assets/builtin_yubagu_onnx_v4.zip",
    )

    val OFFICIAL_RUNTIME_DOWNLOAD_URLS = listOf(
        "https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar",
        "https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar",
    )

    val MIRROR_RUNTIME_DOWNLOAD_URLS = listOf(
        "https://maven.aliyun.com/repository/central/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar",
        "https://mirrors.cloud.tencent.com/nexus/repository/maven-public/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar",
        "https://repo.huaweicloud.com/repository/maven/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar",
    )

    fun modelDownloadUrls(source: com.android.purebilibili.core.store.DualEngineDownloadSource): List<String> =
        when (source) {
            com.android.purebilibili.core.store.DualEngineDownloadSource.MIRROR -> MIRROR_MODEL_DOWNLOAD_URLS
            com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL -> OFFICIAL_MODEL_DOWNLOAD_URLS
        }

    fun runtimeDownloadUrls(source: com.android.purebilibili.core.store.DualEngineDownloadSource): List<String> =
        when (source) {
            com.android.purebilibili.core.store.DualEngineDownloadSource.MIRROR -> MIRROR_RUNTIME_DOWNLOAD_URLS
            com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL -> OFFICIAL_RUNTIME_DOWNLOAD_URLS
        }

    fun runtimeLibPath(abi: String, libName: String): String = "jni/$abi/$libName"

    fun runtimeDownloadBytes(abi: String): Long = when (abi) {
        "arm64-v8a" -> RUNTIME_ARM64_COMPRESSED_BYTES
        "armeabi-v7a" -> 5_827_049L + 295_541L
        "x86" -> 7_198_509L + 288_448L
        "x86_64" -> 7_153_065L + 307_522L
        else -> RUNTIME_ARM64_COMPRESSED_BYTES
    }

    fun pinnedRuntimeSha256(abi: String, libName: String): String? = when ("$abi/$libName") {
        "arm64-v8a/$ORT_LIB_NAME" -> "52329b7c8e5fcd5c1aa88b01093215faaef362e3f3d0e374cb8b10d1e4704677"
        "arm64-v8a/$ORT_JNI_LIB_NAME" -> "ac94a0df9d6f2e4eb2a18723807e4cb2e38b5a78bceb9c367bcbf84633171649"
        "armeabi-v7a/$ORT_LIB_NAME" -> "634fc9868e3ac188f78feb75c9fd8bfe6cb5f52bda84df0863fbaebe083e6350"
        "armeabi-v7a/$ORT_JNI_LIB_NAME" -> "bd95ce75c1e0ec91b563c9953b52b595a2edfc5fb4ca6e5f0ca30f0935824838"
        "x86/$ORT_LIB_NAME" -> "68f5b87ba19f4a1e5b145b24b5c6bf4b37a0fb6b3127afe2ee893d112226323a"
        "x86/$ORT_JNI_LIB_NAME" -> "e4933873aece8912968767f4ce6f8a3e5f43fe4e51f576b568e9dbc951f17042"
        "x86_64/$ORT_LIB_NAME" -> "047705ab42981a4884eec435f60cc1a311e40414cd52fa2f252da2b473756844"
        "x86_64/$ORT_JNI_LIB_NAME" -> "c09ed0c68d026b6320c5505fd78c3b0a1c52c1c94d3911566ccf6a94b55ac2e9"
        else -> null
    }

    fun pinnedRuntimeUncompressedBytes(abi: String, libName: String): Long? = when ("$abi/$libName") {
        "arm64-v8a/$ORT_LIB_NAME" -> 17_571_160L
        "arm64-v8a/$ORT_JNI_LIB_NAME" -> 915_968L
        "armeabi-v7a/$ORT_LIB_NAME" -> 12_294_888L
        "armeabi-v7a/$ORT_JNI_LIB_NAME" -> 778_216L
        "x86/$ORT_LIB_NAME" -> 20_273_844L
        "x86/$ORT_JNI_LIB_NAME" -> 757_940L
        "x86_64/$ORT_LIB_NAME" -> 20_290_904L
        "x86_64/$ORT_JNI_LIB_NAME" -> 893_360L
        else -> null
    }

    fun writeRuntimeLib(target: File, bytes: ByteArray, abi: String, libName: String) {
        val expected = pinnedRuntimeSha256(abi, libName)
        val expectedSize = pinnedRuntimeUncompressedBytes(abi, libName)
        if (expectedSize != null && bytes.size.toLong() != expectedSize) {
            error("$libName 文件大小校验失败: expected=$expectedSize actual=${bytes.size}")
        }
        if (expected != null && !sha256(bytes).equals(expected, ignoreCase = true)) {
            error("$libName SHA-256 校验失败")
        }
        target.parentFile?.mkdirs()
        val part = File(target.absolutePath + ".part")
        try {
            part.writeBytes(bytes)
            part.setReadable(true, false)
            part.setWritable(false, false)
            part.setExecutable(true, false)
            if (target.exists() && !target.delete()) {
                error("无法替换旧运行库文件: ${target.name}")
            }
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
                target.setReadable(true, false)
                target.setWritable(false, false)
                target.setExecutable(true, false)
            }
        } catch (t: Throwable) {
            part.delete()
            throw t
        }
    }

    fun formatSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes)
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    fun isModelReady(modelDir: File): Boolean {
        val onnx = File(modelDir, ONNX_NAME)
        val vocab = File(modelDir, VOCAB_NAME)
        return onnx.isFile && onnx.length() > 1024L && vocab.isFile && vocab.length() > 256L
    }

    fun isRuntimeReady(modelDir: File): Boolean {
        val dir = File(modelDir, RUNTIME_DIR_NAME)
        val ort = File(dir, ORT_LIB_NAME)
        val jni = File(dir, ORT_JNI_LIB_NAME)
        return ort.isFile && ort.length() > 1024L && jni.isFile && jni.length() > 1024L
    }

    fun isReady(modelDir: File): Boolean = isModelReady(modelDir) && isRuntimeReady(modelDir)

    fun unpackModel(zipFile: File, modelDir: File) {
        modelDir.mkdirs()
        var wroteOnnx = false
        var wroteVocab = false
        ZipFile(zipFile).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.forEach { entry ->
                val base = entry.name.substringAfterLast('/').substringAfterLast('\\').lowercase()
                val targetName = when {
                    base.endsWith(".onnx") -> ONNX_NAME
                    base == VOCAB_NAME -> VOCAB_NAME
                    base == META_NAME -> META_NAME
                    else -> null
                } ?: return@forEach
                zip.getInputStream(entry).use { input ->
                    File(modelDir, targetName).outputStream().use { output -> input.copyTo(output) }
                }
                if (targetName == ONNX_NAME) wroteOnnx = true
                if (targetName == VOCAB_NAME) wroteVocab = true
            }
        }
        if (!wroteOnnx || !wroteVocab) error("压缩包缺少 model_int8.onnx 或 vocab.txt")
    }

    fun extractRuntime(aarFile: File, runtimeDir: File, abi: String) {
        runtimeDir.mkdirs()
        var wroteOrt = false
        var wroteJni = false
        ZipFile(aarFile).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.forEach { entry ->
                val name = entry.name.replace('\\', '/')
                val target = when (name) {
                    "jni/$abi/$ORT_LIB_NAME" -> File(runtimeDir, ORT_LIB_NAME)
                    "jni/$abi/$ORT_JNI_LIB_NAME" -> File(runtimeDir, ORT_JNI_LIB_NAME)
                    else -> null
                } ?: return@forEach
                if (target.exists()) target.delete()
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                writeRuntimeLib(target, bytes, abi, target.name)
                if (target.name == ORT_LIB_NAME) wroteOrt = true
                if (target.name == ORT_JNI_LIB_NAME) wroteJni = true
            }
        }
        if (!wroteOrt || !wroteJni) error("运行库不包含 $abi 架构")
    }
}
