package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.BuildConfig
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject

class BpxCompatibilityTest {
    @Test
    fun sharedHostAndToolCases() {
        val file = listOf(File("plugins/tools/bpx-cases.json"), File("../plugins/tools/bpx-cases.json")).first { it.isFile }
        for (item in Json.parseToJsonElement(file.readText()).jsonArray) {
            val case = item.jsonObject
            val name = case.getValue("name").jsonPrimitive.content
            val min = case["min"]?.jsonPrimitive?.int
            val manifest = buildJsonObject {
                put("bpxVersion", case.getValue("protocol"))
                put("id", "example.local")
                put("name", name)
                put("version", "1.0.0")
                put("author", buildJsonObject { put("name", "Test") })
                case["requires"]?.let { put("minAppVersionCode", it) }
                putJsonArray("mounts") {
                    addJsonObject {
                        for (key in listOf("slot", "target", "mode")) case[key]?.let { put(key, it) }
                    }
                }
                if (case.getValue("slot").jsonPrimitive.content == "comment.composer") {
                    put("composer", Json.parseToJsonElement("""{"tabs":[{"id":"x","title":"X","keys":[{"label":"A"}]}]}"""))
                }
            }
            // The static literal parser also accepts unquoted JS property names.
            val source = "globalThis.BPX = {manifest: $manifest, handlers: {}}"
            val preview = BpxOfflineCodec.parseBpxSource(source)
            assertEquals(min != null && min <= BuildConfig.VERSION_CODE, preview.isSuccess, name)
            if (min != null) {
                val model = Json.decodeFromJsonElement(BpxManifest.serializer(), manifest)
                assertNull(BpxCompatibility.reason(model, min), name)
                assertNotNull(BpxCompatibility.reason(model, min - 1), name)
            }
        }
    }

    @Test
    fun incompatibleUpdateKeepsInstalledPackage() = runTest {
        val root = createTempDirectory("bpx-compat").toFile()
        try {
            val source = """{"id":"example.old","name":"Old","author":{"name":"A"},"mounts":[{"slot":"feed.pipe"}]}"""
            val old = BpxOfflineCodec.parseBpxSource(source).getOrThrow()
            val installed = BpxInstaller.installToDirectory(root, old, protect = { it }).getOrThrow()
            val update = old.copy(manifest = old.manifest.copy(version = "2.0.0", minAppVersionCode = Int.MAX_VALUE))
            assertTrue(BpxInstaller.installToDirectory(root, update, existing = installed, protect = { it }).isFailure)
            assertEquals(installed, BpxInstaller.listInstalledFromDirectory(root).single())
            assertEquals(source, File(root, installed.sourceFileName).readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun allCookbookPackagesPassInstallationPreview() {
        val directory = listOf(File("plugins/bpx-cookbook"), File("../plugins/bpx-cookbook")).first { it.isDirectory }
        val samples = directory.listFiles().orEmpty().filter { it.name.endsWith(".bpx.js") || it.name.endsWith(".bpx.json") }
        assertTrue(samples.isNotEmpty())
        for (sample in samples) {
            val result = BpxOfflineCodec.parseBpxSource(sample.readText())
            assertTrue(result.isSuccess, sample.name + ": " + result.exceptionOrNull()?.message)
        }
    }

    @Test
    fun releaseOrdering() {
        val ordered = listOf("1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-rc.2", "1.0.0-rc.10", "1.0.0", "1.0.1")
        for ((older, newer) in ordered.zipWithNext()) {
            assertTrue(BpxCompatibility.isNewer(newer, older))
            assertFalse(BpxCompatibility.isNewer(older, newer))
        }
        assertFalse(BpxCompatibility.isNewer("1.0.0+build.2", "v1.0.0+build.1"))
        assertFalse(BpxCompatibility.isNewer("broken", "1.0.0"))
        assertFalse(BpxCompatibility.isNewer("1.0.0", null))
    }
}
