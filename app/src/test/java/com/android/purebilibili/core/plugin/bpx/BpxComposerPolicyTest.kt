package com.android.purebilibili.core.plugin.bpx

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BpxComposerPolicyTest {

    @Test
    fun offlineCodec_parsesCookbookCommentKeyboardExtension() {
        val sampleFile = listOf(
            File("../plugins/bpx-cookbook/comment-keyboard.bpx.json"),
            File("plugins/bpx-cookbook/comment-keyboard.bpx.json"),
        ).firstOrNull { it.isFile }
        assertNotNull(sampleFile)

        val parsed = BpxOfflineCodec.parseBpxSource(sampleFile.readText(Charsets.UTF_8)).getOrThrow()
        assertEquals("json", parsed.format)
        assertEquals("demo.composer.quick_keyboard", parsed.manifest.id)
        assertEquals(3, parsed.manifest.composer?.tabs?.size)
        assertTrue(parsed.slotDisplayLabels().any { it.contains("评论输入扩展") })
    }

    @Test
    fun offlineCodec_rejectsInvalidComposerSchemasAndUndeclaredStickerDomains() {
        val undeclaredSticker = """
            {
              "bpxVersion": 2,
              "id": "demo.composer.bad_sticker",
              "name": "Bad Sticker",
              "author": { "name": "Tester" },
              "mounts": [{ "slot": "comment.composer", "id": "main" }],
              "composer": {
                "tabs": [{
                  "id": "memes",
                  "title": "梗图",
                  "layout": "stickers",
                  "keys": [{ "label": "破防", "imageUrl": "https://cdn.example.com/1.png" }]
                }]
              }
            }
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(undeclaredSticker).isFailure)

        val validSticker = undeclaredSticker.replace(
            "\"mounts\":",
            "\"permissions\": { \"networkDomains\": [\"cdn.example.com\"] },\n  \"mounts\":",
        )
        assertTrue(BpxOfflineCodec.parseBpxSource(validSticker).isSuccess)

        val badSpan = """
            {
              "bpxVersion": 2,
              "id": "demo.composer.bad_span",
              "name": "Bad Span",
              "author": { "name": "Tester" },
              "mounts": [{ "slot": "comment.composer", "id": "main" }],
              "composer": {
                "tabs": [{
                  "id": "keys",
                  "title": "键",
                  "layout": "keyboard",
                  "columns": 3,
                  "keys": [{ "label": "过宽", "insert": "x", "span": 4 }]
                }]
              }
            }
        """.trimIndent()
        assertFailsWith<IllegalArgumentException> {
            BpxOfflineCodec.parseBpxSource(badSpan).getOrThrow()
        }
    }

    @Test
    fun applyKeyAction_supportsPlaceholdersWrappingBackspaceEmojiAndLengthLimit() {
        val wrapped = BpxComposerPolicy.applyKeyAction(
            currentText = "看这个重点不错",
            selectionStart = 3,
            selectionEnd = 5,
            key = BpxComposerKey(label = "括号", insert = "「{{selection}}」{{cursor}}"),
            positionMs = 0L,
        )
        assertEquals("看这个「重点」不错", wrapped?.text)
        assertEquals(7, wrapped?.selectionStart)

        val withTime = BpxComposerPolicy.applyKeyAction(
            currentText = "指路 ",
            selectionStart = 3,
            selectionEnd = 3,
            key = BpxComposerKey(label = "时间", insert = "{{time}}：{{cursor}}"),
            positionMs = 83_000L,
        )
        assertEquals("指路 01:23：", withTime?.text)
        assertEquals(withTime?.text?.length, withTime?.selectionStart)

        val emoji = "好😀"
        val backspaced = BpxComposerPolicy.applyKeyAction(
            currentText = emoji,
            selectionStart = emoji.length,
            selectionEnd = emoji.length,
            key = BpxComposerKey(label = "退格", action = "backspace"),
            positionMs = 0L,
        )
        assertEquals("好", backspaced?.text)
        assertEquals(1, backspaced?.selectionStart)

        val tooLong = BpxComposerPolicy.applyKeyAction(
            currentText = "a".repeat(999),
            selectionStart = 999,
            selectionEnd = 999,
            key = BpxComposerKey(label = "长词", insert = "bc"),
            positionMs = 0L,
        )
        assertNull(tooLong)
    }

    @Test
    fun resolveEnabledTabs_filtersDisabledAndSortsByPriority() {
        fun record(id: String, enabled: Boolean, priority: Int) = InstalledBpxRecord(
            manifest = BpxManifest(
                bpxVersion = 2,
                id = id,
                name = id,
                author = BpxAuthor("Dev"),
                mounts = listOf(BpxMount(slot = "comment.composer", id = "main", priority = priority)),
                composer = BpxComposerSpec(
                    tabs = listOf(BpxComposerTab(id = "t1", title = id, keys = listOf(BpxComposerKey(label = "A", insert = "A")))),
                ),
            ),
            format = "json",
            sha256 = "abc",
            sourceFileName = "$id.bpx.json",
            installedAtMs = 1L,
            enabled = enabled,
        )

        val resolved = BpxComposerPolicy.resolveEnabledTabs(
            listOf(
                record("demo.low", enabled = true, priority = 1),
                record("demo.off", enabled = false, priority = 99),
                record("demo.high", enabled = true, priority = 10),
            ),
        )
        assertEquals(listOf("demo.high", "demo.low"), resolved.map { it.extensionId })
    }

    @Test
    fun packKeyboardRows_wrapsKeysUsingSpan() {
        val keys = listOf(
            BpxComposerKey(label = "A", span = 2),
            BpxComposerKey(label = "B", span = 1),
            BpxComposerKey(label = "C", span = 2),
            BpxComposerKey(label = "D", span = 2),
        )
        val rows = BpxComposerPolicy.packKeyboardRows(keys, columns = 4)
        assertEquals(2, rows.size)
        assertEquals(listOf("A", "B"), rows[0].map { it.value.label })
        assertEquals(listOf("C", "D"), rows[1].map { it.value.label })
    }

    @Test
    fun offlineCodec_validatesSettingsKeyAndVariantsContracts() {
        val badSettingsKey = """
            {
              "bpxVersion": 2,
              "id": "demo.composer.bad_ref",
              "name": "Bad Ref",
              "author": { "name": "Tester" },
              "mounts": [{ "slot": "comment.composer", "id": "main" }],
              "settings": [{ "key": "flag", "type": "switch", "title": "开关" }],
              "composer": {
                "tabs": [{ "id": "t1", "title": "常用语", "settingsKey": "flag", "keys": [] }]
              }
            }
        """.trimIndent()
        assertFailsWith<IllegalArgumentException> {
            BpxOfflineCodec.parseBpxSource(badSettingsKey).getOrThrow()
        }

        val badVariant = """
            {
              "bpxVersion": 2,
              "id": "demo.composer.bad_var",
              "name": "Bad Var",
              "author": { "name": "Tester" },
              "mounts": [{ "slot": "comment.composer", "id": "main" }],
              "composer": {
                "tabs": [{
                  "id": "t1",
                  "title": "变体",
                  "keys": [{ "label": "★", "insert": "★", "variants": [""] }]
                }]
              }
            }
        """.trimIndent()
        assertFailsWith<IllegalArgumentException> {
            BpxOfflineCodec.parseBpxSource(badVariant).getOrThrow()
        }
    }

    @Test
    fun applyKeyAction_supportsReplyToAndDatePlaceholders() {
        val result = BpxComposerPolicy.applyKeyAction(
            currentText = "",
            selectionStart = 0,
            selectionEnd = 0,
            key = BpxComposerKey(label = "模板", insert = "回复 {{replyTo}}（{{date}}）：{{cursor}}"),
            positionMs = 0L,
            replyToName = "蓝雪",
            dateString = "2026-12-19",
        )
        assertEquals("回复 蓝雪（2026-12-19）：", result?.text)
        assertEquals(result?.text?.length, result?.selectionStart)
    }

    @Test
    fun resolveEnabledTabs_expandsStringListSettingLinesWithoutSplittingChineseComma() {
        val record = InstalledBpxRecord(
            manifest = BpxManifest(
                bpxVersion = 2,
                id = "demo.composer.phrases",
                name = "Phrases",
                author = BpxAuthor("Dev"),
                mounts = listOf(BpxMount(slot = "comment.composer", id = "main", priority = 5)),
                settings = listOf(BpxSettingField(key = "phrases", type = "stringList", title = "常用语")),
                composer = BpxComposerSpec(
                    tabs = listOf(
                        BpxComposerTab(
                            id = "p",
                            title = "常用语",
                            layout = "kaomoji",
                            settingsKey = "phrases",
                            keys = listOf(BpxComposerKey(label = "默认", insert = "默认")),
                        ),
                    ),
                ),
            ),
            format = "json",
            sha256 = "abc",
            sourceFileName = "demo.composer.phrases.bpx.json",
            installedAtMs = 1L,
            enabled = true,
            settingValues = mapOf("phrases" to "感谢课代表，已三连！\n\n蹲出处"),
        )
        val keys = BpxComposerPolicy.resolveEnabledTabs(listOf(record)).single().tab.keys
        assertEquals(listOf("感谢课代表，已三连！", "蹲出处", "默认"), keys.map { it.insert })
    }

    @Test
    fun stickerCache_prunesOldestFilesAboveQuotaAndKeepsProtectedFile() {
        val dir = java.nio.file.Files.createTempDirectory("bpx-sticker-lru").toFile()
        try {
            val oldFile = File(dir, "old.png").apply { writeBytes(ByteArray(100)); setLastModified(1_000L) }
            val midFile = File(dir, "mid.png").apply { writeBytes(ByteArray(100)); setLastModified(2_000L) }
            val newFile = File(dir, "new.png").apply { writeBytes(ByteArray(100)); setLastModified(3_000L) }

            val deleted = BpxStickerCache.pruneOldCacheFiles(dir, maxBytes = 180L, protectedFile = newFile)
            assertEquals(2, deleted)
            assertTrue(!oldFile.exists())
            assertTrue(!midFile.exists())
            assertTrue(newFile.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun offlineCodec_parsesJsCommentFormatterAndEnforcesScriptRestrictions() {
        val sampleFile = listOf(
            File("../plugins/bpx-cookbook/comment-formatter.bpx.js"),
            File("plugins/bpx-cookbook/comment-formatter.bpx.js"),
        ).firstOrNull { it.isFile }
        assertNotNull(sampleFile)

        val parsed = BpxOfflineCodec.parseBpxSource(sampleFile.readText(Charsets.UTF_8)).getOrThrow()
        assertEquals("js", parsed.format)
        assertTrue(parsed.manifest.permissions.draftRead)
        assertEquals("formatTimeline", parsed.manifest.composer?.tabs?.first()?.keys?.first()?.entry)

        val jsonScriptRejected = """
            {
              "bpxVersion": 2,
              "id": "demo.composer.bad_json_script",
              "name": "Bad",
              "author": { "name": "Tester" },
              "mounts": [{ "slot": "comment.composer", "id": "main" }],
              "composer": {
                "tabs": [{
                  "id": "t",
                  "title": "脚本",
                  "keys": [{ "label": "运行", "action": "script", "entry": "run" }]
                }]
              }
            }
        """.trimIndent()
        assertFailsWith<IllegalArgumentException> {
            BpxOfflineCodec.parseBpxSource(jsonScriptRejected).getOrThrow()
        }

        val input = kotlinx.serialization.json.buildJsonObject {
            put("keyLabel", kotlinx.serialization.json.JsonPrimitive("排版"))
            put("draft", kotlinx.serialization.json.JsonPrimitive("秘密草稿"))
            put("selection", kotlinx.serialization.json.JsonPrimitive("秘密"))
        }
        val withoutGrant = BpxPermissions().filterContext(input)
        assertEquals(setOf("keyLabel"), withoutGrant.keys)
        val withGrant = BpxPermissions(draftRead = true).filterContext(input)
        assertEquals(setOf("keyLabel", "draft", "selection"), withGrant.keys)
    }

    @Test
    fun applyKeyAction_supportsVideoContextPlaceholdersAndChoiceSerialization() {
        val videoCtx = BpxComposerVideoContext(
            bvid = "BV1xx411c7mD",
            title = "QuickJS 原理",
            ownerName = "BiliPai",
        )
        val result = BpxComposerPolicy.applyKeyAction(
            currentText = "",
            selectionStart = 0,
            selectionEnd = 0,
            key = BpxComposerKey(label = "引用视频", insert = "{{bvid}}《{{title}}》by {{owner}}{{cursor}}"),
            positionMs = 0L,
            videoContext = videoCtx,
        )
        assertEquals("BV1xx411c7mD《QuickJS 原理》by BiliPai", result?.text)

        val decoded = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(
                BpxComposerTransformResult.serializer(),
                """{"toast":"找到 2 个候选","choices":[{"label":"严谨","insertText":"请教一下"},{"label":"梗图","imageUrl":"https://cdn.example.com/a.png"}]}""",
            )
        assertEquals(2, decoded.choices.size)
        assertEquals("https://cdn.example.com/a.png", decoded.choices[1].imageUrl)
    }

    @Test
    fun localStickerUri_acceptsSafePathsAndRejectsTraversalOrInvalidSchemes() {
        assertTrue(BpxLocalStickerPackImporter.validateLocalStickerUri("bpx-local://pack_abc123/s_01.png"))
        assertTrue(!BpxLocalStickerPackImporter.validateLocalStickerUri("bpx-local://../secret/s_01.png"))
        assertTrue(!BpxLocalStickerPackImporter.validateLocalStickerUri("bpx-local://pack_abc123/sub/s_01.png"))
        assertTrue(!BpxLocalStickerPackImporter.validateLocalStickerUri("bpx-local://pack_abc123/s_01.exe"))

        val validLocalPack = """
            {
              "bpxVersion": 2,
              "id": "local.stickers.pack_abc123",
              "name": "本地包",
              "author": { "name": "本地导入" },
              "mounts": [{ "slot": "comment.composer", "id": "stickers" }],
              "composer": {
                "tabs": [{
                  "id": "local_pack",
                  "title": "本地包",
                  "layout": "stickers",
                  "keys": [{ "label": "开心", "imageUrl": "bpx-local://pack_abc123/s_01.png" }]
                }]
              }
            }
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(validLocalPack).isSuccess)

        val traversalPack = validLocalPack.replace("pack_abc123/s_01.png", "../evil/s_01.png")
        assertTrue(BpxOfflineCodec.parseBpxSource(traversalPack).isFailure)
    }

    @Test
    fun builtinCatalog_assetsExistAndParseCleanly() {
        val assetsRoot = listOf(
            File("../app/src/main/assets"),
            File("app/src/main/assets"),
            File("src/main/assets"),
        ).firstOrNull { it.isDirectory }
        assertNotNull(assetsRoot)
        for (entry in BpxBuiltinCatalog.entries) {
            val file = File(assetsRoot, entry.assetPath)
            assertTrue(file.isFile, "Missing builtin asset: ${file.path}")
            val parsed = BpxOfflineCodec.parseBpxSource(file.readText(Charsets.UTF_8)).getOrThrow()
            assertEquals(entry.id, parsed.manifest.id)
            assertEquals(entry.format, parsed.format)
        }
    }

    @Test
    fun stickerCache_detectsImageMagicBytesAndRejectsNonImages() {
        assertEquals("png", BpxStickerCache.detectImageFormat(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))?.extension)
        assertEquals("jpg", BpxStickerCache.detectImageFormat(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()))?.extension)
        assertEquals("gif", BpxStickerCache.detectImageFormat("GIF89a...".toByteArray(Charsets.US_ASCII))?.extension)
        assertEquals("webp", BpxStickerCache.detectImageFormat("RIFF1234WEBP".toByteArray(Charsets.US_ASCII))?.extension)
        assertNull(BpxStickerCache.detectImageFormat("<html>not image</html>".toByteArray(Charsets.UTF_8)))
    }
}
