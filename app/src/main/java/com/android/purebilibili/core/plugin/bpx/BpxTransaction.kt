package com.android.purebilibili.core.plugin.bpx

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal fun File.replaceAtomically(text: String) {
    val tmp = Files.createTempFile(parentFile!!.toPath(), ".write-", ".tmp").toFile()
    try {
        tmp.outputStream().use { out ->
            out.write(text.toByteArray())
            out.fd.sync()
        }
        Files.move(tmp.toPath(), toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
    } finally {
        tmp.delete()
    }
}

/** Only a completely written journal can become pending. Recovery itself is restartable. */
internal class BpxTransaction(private val root: File, private val id: String) {
    private val journal = File(root, ".pending-$id")
    private val meta = File(root, "$id.meta.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val sources = listOf("$id.bpx.js", "$id.bpx.json")
    private val previousSource = File(root, "$id.previous")
    private val names = sources + listOf(meta.name, previousSource.name)

    init {
        require(id.matches(Regex("[a-z0-9]+(\\.[a-z0-9_]+){1,4}")))
    }

    suspend fun commit(
        source: String?,
        next: InstalledBpxRecord?,
        activate: suspend (InstalledBpxRecord?, InstalledBpxRecord?) -> Unit,
    ) {
        check(!journal.exists()) { "上次更新尚未恢复" }
        val old = readRecord(meta)
        require(next == null || (next.manifest.id == id && next.sourceFileName in sources))
        val stage = Files.createTempDirectory(root.toPath(), ".prepare-").toFile()
        try {
            for (name in names) {
                val file = File(root, name)
                if (file.isFile) file.copyTo(File(stage, name))
            }
            if (next != null) {
                File(stage, "next").replaceAtomically(json.encodeToString(InstalledBpxRecord.serializer(), next))
                File(stage, "source").replaceAtomically(requireNotNull(source))
            }
            Files.move(stage.toPath(), journal.toPath(), ATOMIC_MOVE)
        } finally {
            stage.deleteRecursively()
        }
        try {
            if (next == null) {
                names.forEach { Files.deleteIfExists(File(root, it).toPath()) }
            } else {
                if (old != null && old.sha256 != next.sha256) {
                    val previous = File(journal, old.sourceFileName)
                    if (previous.isFile && BpxOfflineCodec.sha256Hex(previous.readBytes()) == old.sha256) {
                        previousSource.replaceAtomically(previous.readText())
                    }
                }
                File(root, next.sourceFileName).replaceAtomically(File(journal, "source").readText())
                meta.replaceAtomically(File(journal, "next").readText())
                sources.filterNot { it == next.sourceFileName }
                    .forEach { Files.deleteIfExists(File(root, it).toPath()) }
            }
            activate(old, next)
            finish()
        } catch (error: Throwable) {
            withContext(NonCancellable) {
                try {
                    recover(activate)
                } catch (rollback: Throwable) {
                    error.addSuppressed(rollback)
                }
            }
            throw error
        }
    }

    suspend fun recover(activate: suspend (InstalledBpxRecord?, InstalledBpxRecord?) -> Unit) {
        if (!journal.isDirectory) return
        val previous = readRecord(File(journal, meta.name))
        val attempted = readRecord(File(journal, "next"))
        for (name in names) {
            val saved = File(journal, name)
            val target = File(root, name)
            if (saved.isFile) target.replaceAtomically(saved.readText())
            else Files.deleteIfExists(target.toPath())
        }
        activate(attempted, previous)
        finish()
    }

    private fun readRecord(file: File): InstalledBpxRecord? = if (file.isFile) {
        json.decodeFromString(InstalledBpxRecord.serializer(), file.readText()).also {
            require(it.manifest.id == id && it.sourceFileName in sources)
        }
    } else null

    private fun finish() {
        val done = File(root, ".done-${java.util.UUID.randomUUID()}")
        Files.move(journal.toPath(), done.toPath(), ATOMIC_MOVE)
        done.deleteRecursively()
    }
}
