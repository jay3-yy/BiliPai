package com.android.purebilibili.core.plugin.bpx

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.long
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BpxV2CorePolicyTest {

    @Test
    fun offlineCodec_parsesV2JsManifestWithRichSettingsWithoutExecutingCode() {
        val source = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.demo.rich_dsl",
                name: "富设置测试扩展",
                version: "2.0.0",
                author: { name: "BiliPai" },
                mounts: [{ slot: "detail.companion", id: "main", title: "伴侣", entry: "onOpenSheet" }],
                permissions: { networkDomains: ["api.example.com"], storage: true },
                settings: [
                  { key: "sec_basic", type: "header", title: "基础配置" },
                  { key: "enabled_flag", type: "switch", title: "启用增强", default: true },
                  { key: "max_items", type: "slider", title: "条数", default: 500, min: 100, max: 2000, step: 100, unit: "条" },
                  { key: "mode", type: "segment", title: "模式", default: "fast", options: [{ label: "快速", value: "fast" }, { label: "深度", value: "deep" }] },
                  { key: "api_key", type: "secret", title: "密钥", required: true, visibleWhen: { key: "mode", equals: "deep" } },
                  { key: "keywords", type: "stringList", title: "关键词", default: ["科普", "硬核"] }
                ]
              },
              handlers: {
                async onOpenSheet() { throw new Error("must not run during parse"); }
              }
            };
        """.trimIndent()

        val parsed = BpxOfflineCodec.parseBpxSource(source).getOrThrow()
        assertEquals("js", parsed.format)
        assertEquals(2, parsed.manifest.bpxVersion)
        assertEquals(6, parsed.manifest.settings.size)
        assertEquals("api.example.com", parsed.manifest.permissions.networkDomains.single())
        assertTrue(parsed.manifest.permissions.storage)
    }

    @Test
    fun offlineCodec_rejectsBlockedLocalDomainAndInvalidSliderRange() {
        val localDomainJson = """
            {
              "bpxVersion": 2,
              "id": "community.bad.ssrf",
              "name": "Bad",
              "author": { "name": "Test" },
              "mounts": [{ "slot": "feed.pipe" }],
              "permissions": { "networkDomains": ["127.0.0.1"] }
            }
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(localDomainJson).isFailure)

        val badSliderJson = """
            {
              "bpxVersion": 2,
              "id": "community.bad.slider",
              "name": "Bad Slider",
              "author": { "name": "Test" },
              "mounts": [{ "slot": "feed.pipe" }],
              "settings": [{ "key": "n", "type": "slider", "title": "数量", "min": 100, "max": 50 }]
            }
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(badSliderJson).isFailure)
    }

    @Test
    fun settingsPolicy_resolvesDefaultsVisibilityValidationAndTypedJson() {
        val fields = listOf(
            BpxSettingField(key = "hdr", type = "header", title = "基础"),
            BpxSettingField(key = "flag", type = "switch", title = "开关", default = JsonPrimitive(true)),
            BpxSettingField(key = "limit", type = "slider", title = "上限", default = JsonPrimitive(800), min = 100.0, max = 2000.0, step = 100.0, unit = "条"),
            BpxSettingField(
                key = "mode",
                type = "segment",
                title = "模式",
                default = JsonPrimitive("brief"),
                options = listOf(BpxSettingOption("省流", "brief"), BpxSettingOption("深度", "deep")),
            ),
            BpxSettingField(
                key = "token",
                type = "secret",
                title = "Token",
                required = true,
                visibleWhen = BpxSettingVisibility(key = "mode", equals = "deep"),
            ),
            BpxSettingField(
                key = "tags",
                type = "stringList",
                title = "标签",
                default = JsonArray(listOf(JsonPrimitive("音乐"), JsonPrimitive("科技"))),
            ),
        )

        val resolved = BpxSettingsPolicy.resolveEffectiveValues(fields, emptyMap())
        assertEquals("true", resolved["flag"])
        assertEquals("800", resolved["limit"])
        assertEquals("brief", resolved["mode"])
        assertEquals("音乐\n科技", resolved["tags"])

        // When mode == brief, token is hidden so required validation passes
        assertFalse(BpxSettingsPolicy.isFieldVisible(fields[4], resolved))
        assertTrue(BpxSettingsPolicy.validate(fields, resolved).isEmpty())

        // When mode == deep, token becomes visible and required validation catches empty value
        val deepValues = resolved + ("mode" to "deep")
        assertTrue(BpxSettingsPolicy.isFieldVisible(fields[4], deepValues))
        assertTrue("token" in BpxSettingsPolicy.validate(fields, deepValues))

        val typed = BpxSettingsPolicy.buildTypedSettingsJson(fields, deepValues + ("token" to "sk-secret"))
        assertTrue((typed["flag"] as JsonPrimitive).boolean)
        assertEquals(800L, (typed["limit"] as JsonPrimitive).long)
        assertEquals(listOf("音乐", "科技"), (typed["tags"] as JsonArray).map { (it as JsonPrimitive).content })

        val redacted = BpxSettingsPolicy.redactSensitive(fields, mapOf("token" to "sk-secret", "mode" to "deep"))
        assertEquals("••••••", redacted["token"])
        assertEquals("deep", redacted["mode"])
    }

    @Test
    fun networkGuard_enforcesExactAllowlistAndBlocksPrivateAddresses() {
        val publicAddr = arrayOf(InetAddress.getByName("93.184.216.34"))
        val valid = BpxNetworkGuard.validateUrl(
            rawUrl = "https://api.example.com/v1/items",
            allowedDomains = setOf("api.example.com"),
            resolveAddresses = { publicAddr },
        )
        assertEquals("api.example.com", valid.host)

        // Cleartext HTTP must be rejected by BPX network guard
        assertFailsWith<IllegalArgumentException> {
            BpxNetworkGuard.validateUrl(
                rawUrl = "http://api.example.com/v1/items",
                allowedDomains = setOf("api.example.com"),
                resolveAddresses = { publicAddr },
            )
        }

        // Subdomain must NOT bypass exact allowlist
        assertFailsWith<SecurityException> {
            BpxNetworkGuard.validateUrl(
                rawUrl = "https://sub.api.example.com/v1",
                allowedDomains = setOf("api.example.com"),
                resolveAddresses = { publicAddr },
            )
        }

        // DNS rebinding to private RFC1918 address is blocked even if host is in allowlist
        assertFailsWith<SecurityException> {
            BpxNetworkGuard.validateUrl(
                rawUrl = "https://api.example.com/v1",
                allowedDomains = setOf("api.example.com"),
                resolveAddresses = { arrayOf(InetAddress.getByName("192.168.1.10")) },
            )
        }

        assertTrue(BpxNetworkGuard.isBlockedHostName("localhost"))
        assertTrue(BpxNetworkGuard.isBlockedHostName("127.0.0.1"))
        assertTrue(BpxNetworkGuard.isBlockedHostName("169.254.169.254"))
        assertTrue(BpxNetworkGuard.isBlockedHostName("router.local"))
    }

    @Test
    fun htmlSession_parsesAndQueriesDomWithJsoup() {
        val session = BpxHtmlSession()
        val meta = session.parse("<html><head><title>测试页</title></head><body><a class='item' href='https://a.test'>条目1</a><a class='item' href='https://b.test'>条目2</a></body></html>")
        assertTrue(meta.contains("测试页"))
        val all = session.select(1, "a.item", limit = 10)
        assertTrue(all.contains("条目1"))
        assertTrue(all.contains("https://b.test"))
        val first = session.selectOne(1, "a.item")
        assertTrue(first.contains("条目1"))
        session.close()
        assertFailsWith<IllegalStateException> {
            session.select(1, "a.item")
        }
    }

    @Test
    fun atomicInstaller_rollsBackPreviousVersionWhenUpdateFails() = runTest {
        val root: File = Files.createTempDirectory("bpx_atomic_test").toFile()
        try {
            val v1Source = """
                {
                  "bpxVersion": 2,
                  "id": "community.test.rollback",
                  "name": "回滚测试",
                  "version": "1.0.0",
                  "author": { "name": "Tester" },
                  "mounts": [{ "slot": "feed.pipe" }],
                  "settings": [{ "key": "apiKey", "type": "secret", "title": "Key" }]
                }
            """.trimIndent()
            val v1Preview = BpxOfflineCodec.parseBpxSource(v1Source).getOrThrow()
            val installedV1 = BpxInstaller.installToDirectory(
                root = root,
                preview = v1Preview,
                settingValues = mapOf("apiKey" to "keep-me"),
                protect = { it }, // Simulate a legacy plaintext record without a device key.
                enableAfterInstall = false,
            ).getOrThrow()
            assertFalse(installedV1.enabled)
            assertEquals("keep-me", installedV1.settingValues["apiKey"])

            // Simulate a failing v2 update during activation hook
            val v2Source = v1Source.replace("1.0.0", "2.0.0")
            val v2Preview = BpxOfflineCodec.parseBpxSource(v2Source).getOrThrow()
            val updateResult = BpxInstaller.installToDirectory(
                root = root,
                preview = v2Preview,
                afterWriteHook = { _, candidate -> if (candidate?.manifest?.version == "2.0.0") error("activation boom") },
            )
            assertTrue(updateResult.isFailure)

            // Verify v1 metadata, source, and settings are completely intact after rollback
            val remaining = BpxInstaller.listInstalledFromDirectory(root)
            assertEquals(v1Source, File(root, installedV1.sourceFileName).readText())
            assertEquals(1, remaining.size)
            assertEquals("1.0.0", remaining.single().manifest.version)
            assertEquals("keep-me", remaining.single().settingValues["apiKey"])
            assertFalse(remaining.single().enabled)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun interruptedUpdateRestoresOriginalEvenIfRollbackWasInterrupted() = runTest {
        val root = Files.createTempDirectory("bpx-interrupted").toFile()
        try {
            val raw = """{"id":"test.rollback","name":"A","author":{"name":"A"},"mounts":[{"slot":"feed.pipe"}]}"""
            val first = BpxOfflineCodec.parseBpxSource(raw).getOrThrow()
            val old = BpxInstaller.installToDirectory(root, first).getOrThrow()
            val next = BpxOfflineCodec.parseBpxSource(raw.replace("A", "B")).getOrThrow()
            val result = BpxInstaller.installToDirectory(root, next, afterWriteHook = { _, _ -> error("interrupted") })
            assertTrue(result.isFailure)
            assertTrue(BpxInstaller.listInstalledFromDirectory(root).isEmpty())
            BpxTransaction(root, old.manifest.id).recover { _, restored -> assertEquals(old, restored) }
            assertEquals(old, BpxInstaller.listInstalledFromDirectory(root).single())
            assertEquals(raw, File(root, old.sourceFileName).readText())
            val failed = BpxInstaller.installToDirectory(root, next, protect = { error("key unavailable") })
            assertTrue(failed.isFailure)
            assertEquals(old, BpxInstaller.listInstalledFromDirectory(root).single())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun updateRequiresContinuousPublisherAndCompatibleGrants() {
        val manifest = BpxManifest(id = "demo.ext", name = "demo", author = BpxAuthor("T"),
            settings = listOf(BpxSettingField("token", "secret")))
        val old = InstalledBpxRecord(manifest, "js", "old", "demo.ext.bpx.js", 1,
            settingValues = mapOf("token" to "test", "removed" to "hidden"),
            sourceOrigin = "registry:a", signerFingerprint = "key-a")
        val update = BpxPreviewPackage(manifest, "js", "", "new", sourceOrigin = "registry:a", signerFingerprint = "key-a")
        assertEquals(mapOf("token" to "test"), update.inheritedSettings(old))
        assertTrue(update.copy(signerFingerprint = "key-b").inheritedSettings(old).isEmpty())
        assertTrue(update.copy(sha256 = old.sha256, signerFingerprint = "key-b").inheritedSettings(old).isEmpty())
        assertTrue(update.copy(sourceOrigin = "registry:b").inheritedSettings(old).isEmpty())
        assertTrue(update.copy(manifest = manifest.copy(permissions = BpxPermissions(storage = true))).inheritedSettings(old).isEmpty())
        assertTrue(update.copy(manifest = manifest.copy(settings = listOf(BpxSettingField("token", "text"))))
            .inheritedSettings(old).isEmpty())
        assertFalse("removed" in BpxSettingsPolicy.buildTypedSettingsJson(manifest.settings, old.settingValues))
        assertTrue(old.forExport().settingValues.isEmpty())
    }

    @Test
    fun grantAppliesToContextAndEveryActionPath() {
        val permission = BpxPermissions(videoContext = listOf("comments"))
        val input = kotlinx.serialization.json.JsonObject(mapOf("comments" to JsonArray(emptyList()),
            "title" to JsonPrimitive("not granted"), "subtitles" to JsonArray(emptyList())))
        assertEquals(setOf("comments"), permission.filterContext(input).keys)
        assertFailsWith<IllegalArgumentException> { permission.checkAction(BpxActionMenuResult(copyText = "text")) }
        val button = BpxActionButton(openUri = "https://example.com/")
        val sheet = BpxSheetDocument(listOf(BpxSheetBlock("actions", buttons = listOf(button))))
        assertFailsWith<IllegalArgumentException> { permission.checkSheet(sheet) }
        val links = permission.copy(openExternalLink = true)
        links.checkSheet(sheet)
        assertFailsWith<IllegalArgumentException> { links.checkAction(BpxActionMenuResult(openUri = "file:///private")) }
    }

    @Test
    fun signatureVerifier_validatesRealRsaSignatureAndNeverSilentlyPassesMissingKey() {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val pubPem = "-----BEGIN PUBLIC KEY-----\n" +
            Base64.getEncoder().encodeToString(keyPair.public.encoded) +
            "\n-----END PUBLIC KEY-----"
        val payload = "globalThis.BPX = {};".toByteArray(Charsets.UTF_8)
        val sigBytes = Signature.getInstance("SHA256withRSA").run {
            initSign(keyPair.private)
            update(payload)
            sign()
        }
        val sigBase64 = Base64.getEncoder().encodeToString(sigBytes)

        val signedEntry = BpxRegistryExtensionEntry(
            id = "community.signed.ext",
            name = "Signed",
            version = "1.0.0",
            downloadUrl = "https://example.com/ext.bpx.js",
            signature = sigBase64,
        )

        assertEquals(
            BpxTrustStatus.SIGNATURE_VERIFIED,
            BpxSignatureVerifier.evaluateTrust("https://example.com/registry.json", pubPem, signedEntry, payload),
        )
        assertEquals(
            BpxTrustStatus.SIGNATURE_INVALID,
            BpxSignatureVerifier.evaluateTrust("https://example.com/registry.json", pubPem, signedEntry, "tampered".toByteArray()),
        )
        assertEquals(
            BpxTrustStatus.COMMUNITY_UNVERIFIED,
            BpxSignatureVerifier.evaluateTrust(
                "https://example.com/registry.json",
                null,
                signedEntry.copy(signature = null),
                payload,
            ),
        )
        assertEquals(
            BpxTrustStatus.SIGNATURE_INVALID,
            BpxSignatureVerifier.evaluateTrust(
                OFFICIAL_STARTER_REGISTRY_URL,
                null,
                signedEntry.copy(signature = null, sha256 = "abc123"),
                payload,
            ),
        )
        assertEquals(
            BpxTrustStatus.SIGNATURE_INVALID,
            BpxSignatureVerifier.evaluateTrust(
                OFFICIAL_STARTER_REGISTRY_URL,
                pubPem,
                signedEntry,
                payload,
            ),
        )
    }

    @Test
    fun officialRegistryKeyPin_matchesMarketplaceKeyAndVerifiesRealOfficialEntry() {
        val officialPubPem = """
            -----BEGIN PUBLIC KEY-----
            MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEuXe37xcI2ptZxGbTPeorM730VLPp
            djB+Qn1N+t+pa1Zs3ekGLK8bKeNLenCk6HKSqeHTchdV/hWZhQQ/uISiaw==
            -----END PUBLIC KEY-----
        """.trimIndent()
        assertEquals(
            OFFICIAL_STARTER_REGISTRY_KEY_FINGERPRINT,
            BpxRegistryKeyPinPolicy.fingerprintOf(officialPubPem),
        )
        val payloadFile = listOf(
            File("../plugins/bpx-cookbook/desc-chapters.bpx.js"),
            File("plugins/bpx-cookbook/desc-chapters.bpx.js"),
        ).firstOrNull { it.isFile } ?: return
        val payloadBytes = payloadFile.readText(Charsets.UTF_8).trim().toByteArray(Charsets.UTF_8)
        val entry = BpxRegistryExtensionEntry(
            id = "official.player.desc_chapters",
            name = "简介时间轴自动章节",
            version = "1.0.0",
            downloadUrl = "https://jay3-yy.github.io/BiliPai-Plugins/extensions/desc-chapters.bpx.js",
            sha256 = "64177b3a9d082c3019cd072adc30d826009e706f26760698f691fcdaef2747f6",
            signature = "MEUCIQCDu9j5iaB0qSQ4fDIAjIDCDz4KDlClPNLgzCPQtNQ3HgIgJFnsXcl3uQaXEfbk2lt7rvmgdjblp2COfk4dfKnOBmA=",
        )
        assertEquals(
            BpxTrustStatus.OFFICIAL_REGISTRY,
            BpxSignatureVerifier.evaluateTrust(
                registrySourceUrl = OFFICIAL_STARTER_REGISTRY_URL,
                registryPublicKeyPem = officialPubPem,
                entry = entry,
                rawPayloadBytes = payloadBytes,
            ),
        )
    }

    @Test
    fun registryRevocationPolicy_onlyDisablesEnabledRecordsFromSameSource() {
        fun record(id: String, sourceOrigin: String, enabled: Boolean) = InstalledBpxRecord(
            manifest = BpxManifest(
                bpxVersion = 2,
                id = id,
                name = id,
                author = BpxAuthor("Tester"),
                mounts = listOf(BpxMount(slot = "action.menu", target = "video_detail", entry = "onAction")),
            ),
            format = "js",
            sha256 = "deadbeef",
            sourceFileName = "$id.bpx.js",
            installedAtMs = 1L,
            enabled = enabled,
            sourceOrigin = sourceOrigin,
        )
        val officialUrl = OFFICIAL_STARTER_REGISTRY_URL
        val thirdPartyUrl = "https://community.example/registry.json"
        val installed = listOf(
            record("official.a", "registry:$officialUrl", enabled = true),
            record("official.disabled", "registry:$officialUrl", enabled = false),
            record("community.local", "local", enabled = true),
            record("community.other", "registry:$thirdPartyUrl", enabled = true),
        )
        val matched = BpxRegistryRevocationPolicy.findRevokedInstalledRecords(
            registrySourceUrl = thirdPartyUrl,
            revokedIds = setOf("official.a", "community.local", "community.other"),
            installed = installed,
        )
        assertEquals(listOf("community.other"), matched.map { it.manifest.id })

        val officialMatched = BpxRegistryRevocationPolicy.findRevokedInstalledRecords(
            registrySourceUrl = officialUrl,
            revokedIds = setOf("official.a", "official.disabled", "community.other"),
            installed = installed,
        )
        assertEquals(listOf("official.a"), officialMatched.map { it.manifest.id })
    }

    @Test
    fun slotCacheAndDanmakuTimeNormalization_workPredictably() {
        var now = 1_000L
        val cache = BpxSlotResultCache(maxEntries = 4, nowProvider = { now })
        cache.put("ext.a", "k1", """{"ok":true}""", ttlMs = 5_000L)
        assertNotNull(cache.get("k1"))
        now = 7_000L
        assertNull(cache.get("k1"))

        val legacyMsItem = BpxExternalDanmakuItem(timeMs = 12_500L, text = "高能")
        assertEquals(12.5, legacyMsItem.resolvedTimeSec())
        val secItem = BpxExternalDanmakuItem(timeSec = 42.25, text = "前方")
        assertEquals(42.25, secItem.resolvedTimeSec())
    }

    @Test
    fun settingsPolicy_stripSensitiveForExportRemovesSecretsCompletely() {
        val fields = listOf(
            BpxSettingField(key = "apiKey", type = "secret", title = "API Key"),
            BpxSettingField(key = "style", type = "segment", title = "风格"),
        )
        val exported = BpxSettingsPolicy.stripSensitiveForExport(
            fields = fields,
            values = mapOf("apiKey" to "sk-live-123", "style" to "chapters"),
        )
        assertFalse("apiKey" in exported)
        assertEquals("chapters", exported["style"])
    }

    @Test
    fun actionMenuAndHtmlFragmentQueries_workAsExpected() {
        val src = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.tools.action_demo",
                name: "动作测试",
                author: { name: "Tester" },
                mounts: [{ slot: "action.menu", target: "video_detail", title: "复制", entry: "onAction", priority: 5 }]
              },
              handlers: { onAction() { return { toast: "ok" }; } }
            };
        """.trimIndent()
        val parsed = BpxOfflineCodec.parseBpxSource(src).getOrThrow()
        assertEquals("action.menu", parsed.manifest.mounts.single().slot)
        assertEquals("video_detail", parsed.manifest.mounts.single().target)
        assertEquals(5, parsed.manifest.mounts.single().priority)

        val htmlSession = BpxHtmlSession()
        val nested = htmlSession.selectOneFragment("<div class='card'><span class='label'>BiliPai</span></div>", "span.label")
        assertTrue(nested.contains("BiliPai"))
        htmlSession.close()
    }

    @Test
    fun devServerDispatcher_handlesPingListPushReloadLogsAndRejectsUnknown() = runTest {
        val fakeRecord = InstalledBpxRecord(
            manifest = BpxManifest(
                bpxVersion = 2,
                id = "community.dev.hot",
                name = "热重载测试",
                version = "2.1.0",
                author = BpxAuthor("Dev"),
                mounts = listOf(BpxMount(slot = "action.menu", entry = "onAction")),
            ),
            format = "js",
            sha256 = "deadbeef",
            sourceFileName = "community.dev.hot.bpx.js",
            installedAtMs = 1L,
        )
        BpxRuntimeLogStore.clear("community.dev.hot")
        BpxRuntimeLogStore.append("community.dev.hot", "action.menu", BpxLogLevel.INFO, "hello dev", 12L)

        val denied = BpxDevServer.dispatchCommandJson(
            expectedToken = "paired",
            rawJson = """{"cmd":"push","source":"test"}""",
            listExtensions = { error("denied") },
            pushSource = { error("denied") },
            reloadExtension = { error("denied") },
            readLogs = { error("denied") },
        )
        assertTrue(denied.contains("配对凭证无效"))
        val pingResp = BpxDevServer.dispatchCommandJson(
            expectedToken = "paired",
            rawJson = """{"token":"paired","cmd":"ping"}""",
            listExtensions = { listOf(fakeRecord) },
            pushSource = { fakeRecord.manifest },
            reloadExtension = { fakeRecord },
            readLogs = { BpxRuntimeLogStore.logsFor(it) },
        )
        assertTrue(pingResp.contains("quickjs"))

        val pushResp = BpxDevServer.dispatchCommandJson(
            expectedToken = "paired",
            rawJson = """{"token":"paired","cmd":"push","source":"globalThis.BPX={};","enable":true}""",
            listExtensions = { listOf(fakeRecord) },
            pushSource = { fakeRecord.manifest },
            reloadExtension = { fakeRecord },
            readLogs = { BpxRuntimeLogStore.logsFor(it) },
        )
        assertTrue(pushResp.contains("community.dev.hot"))

        val logsResp = BpxDevServer.dispatchCommandJson(
            expectedToken = "paired",
            rawJson = """{"token":"paired","cmd":"logs","id":"community.dev.hot"}""",
            listExtensions = { listOf(fakeRecord) },
            pushSource = { fakeRecord.manifest },
            reloadExtension = { fakeRecord },
            readLogs = { BpxRuntimeLogStore.logsFor(it) },
        )
        assertTrue(logsResp.contains("hello dev"))

        val unknownResp = BpxDevServer.dispatchCommandJson(
            expectedToken = "paired",
            rawJson = """{"token":"paired","cmd":"drop_table"}""",
            listExtensions = { emptyList() },
            pushSource = { fakeRecord.manifest },
            reloadExtension = { fakeRecord },
            readLogs = { emptyList() },
        )
        assertTrue(unknownResp.contains("\"ok\":false"))
    }

    @Test
    fun officialCookbookRegistry_matchesAllLocalFilesAndParsesCleanly() {
        val cookbookDir = listOf(
            File("../plugins/bpx-cookbook"),
            File("plugins/bpx-cookbook"),
        ).firstOrNull { it.isDirectory } ?: return

        val registryFile = File(cookbookDir, "registry.json")
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val registry = json.decodeFromString(BpxRegistryManifest.serializer(), registryFile.readText(Charsets.UTF_8))
        assertTrue(registry.extensions.size >= 11)

        for (entry in registry.extensions) {
            val fileName = entry.downloadUrl.substringAfterLast('/')
            val sourceFile = File(cookbookDir, fileName)
            assertTrue(sourceFile.isFile, "Missing cookbook file for ${entry.id}: $fileName")
            val preview = BpxOfflineCodec.parseBpxSource(sourceFile.readText(Charsets.UTF_8)).getOrThrow()
            assertEquals(entry.id, preview.manifest.id)
            assertEquals(entry.sha256.lowercase(), preview.sha256.lowercase(), "SHA-256 mismatch for $fileName")
        }
    }

    @Test
    fun signatureVerifier_validatesEd25519AndMatchesNodeBuildRegistryFormat() {
        val keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val pubPem = "-----BEGIN PUBLIC KEY-----\n" +
            Base64.getEncoder().encodeToString(keyPair.public.encoded) +
            "\n-----END PUBLIC KEY-----"
        val payload = "globalThis.BPX = { manifest: { id: 'community.ed.demo' } };".toByteArray(Charsets.UTF_8)
        val sigBytes = Signature.getInstance("Ed25519").run {
            initSign(keyPair.private)
            update(payload)
            sign()
        }
        val entry = BpxRegistryExtensionEntry(
            id = "community.ed.demo",
            name = "Ed25519 Demo",
            version = "1.0.0",
            downloadUrl = "https://community.example/extensions/demo.bpx.js",
            sha256 = BpxOfflineCodec.sha256Hex(payload),
            signature = Base64.getEncoder().encodeToString(sigBytes),
        )
        assertEquals(
            BpxTrustStatus.SIGNATURE_VERIFIED,
            BpxSignatureVerifier.evaluateTrust("https://community.example/registry.json", pubPem, entry, payload),
        )
        assertEquals(
            BpxTrustStatus.SIGNATURE_INVALID,
            BpxSignatureVerifier.evaluateTrust(
                "https://community.example/registry.json",
                pubPem,
                entry,
                "tampered".toByteArray(Charsets.UTF_8),
            ),
        )

        // Also verify an exact SPKI PEM + Ed25519 signature generated by Node/Bun build-registry.mjs
        val sampleFile = listOf(
            File("../plugins/community-registry/extensions/hello-community.bpx.js"),
            File("plugins/community-registry/extensions/hello-community.bpx.js"),
        ).firstOrNull { it.isFile }
        if (sampleFile != null) {
            val sampleBytes = sampleFile.readText(Charsets.UTF_8).trim().toByteArray(Charsets.UTF_8)
            // Also verify an exact SPKI PEM + ECDSA P-256 signature (Android 8+ / API 26+ native compatible)
            val nodeEcPubPem = "-----BEGIN PUBLIC KEY-----\nMFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEsw8TYW0KN7vSwtPrFaF9ux6At9bt\n+MTI+eE31wiZG9VZ4u+0nIXwxghFVtVVd/uhH2axqeLG3sgpberLjl5dGA==\n-----END PUBLIC KEY-----"
            val nodeEcSig = "MEUCIQCD7+44Cse95d/1yjLNEw2zArJeaq8acw5nUH9+5gyFvQIgAO79aWm/vW9z8hj3igtsm8Z/Txya/R1P2F/PUKfYTXM="
            assertTrue(BpxSignatureVerifier.verifyPayloadSignature(nodeEcPubPem, nodeEcSig, sampleBytes))

            // Also verify an exact SPKI PEM + Ed25519 signature generated by Node/Bun build-registry.mjs
            val nodePubPem = "-----BEGIN PUBLIC KEY-----\nMCowBQYDK2VwAyEAD6sjcMV1iLm+zjGc2pIdtl2F6MJBHM6t3LB9oKq6oE0=\n-----END PUBLIC KEY-----"
            val nodeSig = "FX4GivTV/a2lwaywZOcIO8VcnVP6Lguyth2MBSd7YqQOrMdcViLlOLA5Malx8UyPWnjcdhqtVAuFUU1GDdUXBg=="
            assertTrue(BpxSignatureVerifier.verifyPayloadSignature(nodePubPem, nodeSig, sampleBytes))
        }
    }

    @Test
    fun registryManager_blocksRevokedExtensionBeforeDownloading() = runTest {
        val entry = BpxRegistryExtensionEntry(
            id = "community.revoked.bad",
            name = "Revoked",
            version = "1.0.0",
            downloadUrl = "https://127.0.0.1/should-not-fetch.bpx.js",
        )
        val result = BpxRegistryManager.downloadExtensionPreview(
            entry = entry,
            registrySourceUrl = "https://community.example/registry.json",
            revokedIds = setOf("community.revoked.bad"),
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SecurityException)
    }

    @Test
    fun formatBpxMarkdown_stripsFormattingSyntaxAndAttachesClickableLinkAnnotations() {
        val clicked = mutableListOf<String>()
        val raw = """
            ### 提取到 2 条参考资料
            - **1. openai/plugins** `GitHub`
              [https://github.com/openai/plugins](https://github.com/openai/plugins)
            - **2. arXiv** https://arxiv.org/abs/2401.00001
        """.trimIndent()
        val formatted = com.android.purebilibili.feature.plugin.bpx.formatBpxMarkdown(
            raw = raw,
            accentColor = androidx.compose.ui.graphics.Color.Blue,
            codeBgColor = androidx.compose.ui.graphics.Color.Gray,
            onLinkClick = { clicked += it },
        )
        assertFalse(formatted.text.contains("**"))
        assertFalse(formatted.text.contains("`"))
        assertTrue(formatted.text.contains("• 1. openai/plugins"))
        val links = formatted.getLinkAnnotations(0, formatted.length)
        assertEquals(2, links.size)
        val tags = links.map { (it.item as androidx.compose.ui.text.LinkAnnotation.Clickable).tag }
        assertEquals(
            listOf("https://github.com/openai/plugins", "https://arxiv.org/abs/2401.00001"),
            tags,
        )
        (links.first().item as androidx.compose.ui.text.LinkAnnotation.Clickable)
            .linkInteractionListener?.onClick(links.first().item)
        assertEquals(listOf("https://github.com/openai/plugins"), clicked)
    }

    @Test
    fun offlineCodec_parseBpxPasteInputHandlesCodeFenceAndOfflinePreviewUri() {
        val fencedJson = """
            ```json
            {
              "bpxVersion": 2,
              "id": "community.paste.demo",
              "name": "粘贴导入测试",
              "version": "1.0.0",
              "author": { "name": "Tester" },
              "mounts": [{ "slot": "feed.pipe" }]
            }
            ```
        """.trimIndent()
        val parsed = BpxOfflineCodec.parseBpxPasteInput(fencedJson).getOrThrow()
        assertEquals("community.paste.demo", parsed.manifest.id)
        assertEquals("clipboard_paste", parsed.sourceOrigin)

        val rawPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(parsed.rawSource.toByteArray(Charsets.UTF_8))
        val uriParsed = BpxOfflineCodec.parseBpxPasteInput("bilipai://ext/preview?c=raw&payload=$rawPayload").getOrThrow()
        assertEquals("community.paste.demo", uriParsed.manifest.id)
        assertEquals("offline_code", uriParsed.sourceOrigin)
    }

    @Test
    fun commentCraft_foldRpidsPreservesLargeStringAndNumericIds() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val decoded = json.decodeFromString(
            BpxCommentCraftResult.serializer(),
            """{"foldRpids":[12345,"9007199254740993","not-a-number"]}""",
        )
        assertEquals(listOf(12345L, 9007199254740993L), decoded.foldRpids)
        val reencoded = json.encodeToString(BpxCommentCraftResult.serializer(), decoded)
        assertTrue(reencoded.contains("\"9007199254740993\""))
    }

    @Test
    fun offlineCodec_allowsRestrictedNamesInCommentsAndStringsButBlocksInCode() {
        val safeScript = """
            // 注意：不要使用 eval、XMLHttpRequest 或 localStorage
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.demo.safe_docs",
                name: "说明文档",
                version: "1.0.0",
                description: "替代 localStorage 与 XMLHttpRequest",
                author: { name: "Tester" },
                mounts: [{ slot: "action.menu", target: "video_detail", entry: "onAction" }]
              },
              handlers: {
                onAction() { return { toast: "避免 eval" }; }
              }
            };
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(safeScript).isSuccess)

        val unsafeScript = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.demo.unsafe_code",
                name: "Unsafe",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [{ slot: "action.menu", target: "video_detail", entry: "onAction" }]
              },
              handlers: {
                onAction() { return { toast: String(eval("1+1")) }; }
              }
            };
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(unsafeScript).isFailure)
    }

    @Test
    fun registryManager_rejectsHttpDownloadUrl() = runTest {
        val entry = BpxRegistryExtensionEntry(
            id = "community.http.bad",
            name = "HTTP Bad",
            version = "1.0.0",
            downloadUrl = "http://community.example/ext.bpx.js",
        )
        val result = BpxRegistryManager.downloadExtensionPreview(
            entry = entry,
            registrySourceUrl = "https://community.example/registry.json",
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun ruleEngine_badgeSetsRecommendationReasonWithoutMutatingTitle() {
        val video = com.android.purebilibili.data.model.response.VideoItem(
            bvid = "BV1xx411c7mD",
            title = "【震惊】深入理解 Kotlin 协程",
        )
        val rules = listOf(
            com.android.purebilibili.core.plugin.json.Rule(
                field = "title",
                op = "contains",
                value = kotlinx.serialization.json.JsonPrimitive("震惊"),
                action = com.android.purebilibili.core.plugin.json.RuleAction.REWRITE_TITLE,
                pattern = "【震惊】",
                replacement = "",
            ),
            com.android.purebilibili.core.plugin.json.Rule(
                field = "title",
                op = "contains",
                value = kotlinx.serialization.json.JsonPrimitive("Kotlin"),
                action = com.android.purebilibili.core.plugin.json.RuleAction.BADGE,
                text = "硬核",
            ),
        )
        val transformed = com.android.purebilibili.core.plugin.json.RuleEngine.transformVideo(video, rules)
        assertEquals("深入理解 Kotlin 协程", transformed.title)
        assertEquals("硬核", transformed.recommendationReason)
    }

    @Test
    fun registryKeyPinPolicy_pinsOnFirstSeenAndBlocksUnexpectedRotationOrRemoval() {
        val keyA = "-----BEGIN PUBLIC KEY-----\nKEY_A\n-----END PUBLIC KEY-----"
        val keyB = "-----BEGIN PUBLIC KEY-----\nKEY_B\n-----END PUBLIC KEY-----"

        val first = BpxRegistryKeyPinPolicy.evaluate(null, keyA)
        assertTrue(first is BpxRegistryPinDecision.Trusted && first.newlyPinned && first.fingerprint != null)

        val same = BpxRegistryKeyPinPolicy.evaluate(first.fingerprint, keyA)
        assertTrue(same is BpxRegistryPinDecision.Trusted && !same.newlyPinned)

        val rotated = BpxRegistryKeyPinPolicy.evaluate(first.fingerprint, keyB)
        assertTrue(rotated is BpxRegistryPinDecision.KeyChanged)

        val removed = BpxRegistryKeyPinPolicy.evaluate(first.fingerprint, null)
        assertTrue(removed is BpxRegistryPinDecision.KeyChanged && removed.actualFingerprint.isEmpty())
    }

    @Test
    fun sheetDocument_supportsCalloutTableAndSeekButtonWithoutExtraPermissions() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val doc = json.decodeFromString(
            BpxSheetDocument.serializer(),
            """
            {
              "blocks": [
                { "type": "callout", "title": "结论", "content": "推荐从第 2 分钟看起" },
                { "type": "table", "title": "参数对比", "headers": ["方案", "耗时"], "tableRows": [["A", "12ms"], ["B", "25ms"]] },
                { "type": "actions", "buttons": [{ "label": "直达重点", "seekSec": 120.5 }] }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(3, doc.blocks.size)
        assertEquals(120.5, doc.blocks[2].buttons.single().seekSec)
        BpxPermissions().checkSheet(doc)

        // Callback metadata passes filterContext without leaking ungranted video fields.
        val callbackCtx = kotlinx.serialization.json.JsonObject(
            mapOf(
                "callback" to kotlinx.serialization.json.buildJsonObject {
                    put("action", JsonPrimitive("next_page"))
                    put("payload", JsonPrimitive("""{"page":2}"""))
                    put("turn", JsonPrimitive(1))
                },
                "title" to JsonPrimitive("hidden"),
            )
        )
        assertEquals(setOf("callback"), BpxPermissions().filterContext(callbackCtx).keys)

        // Oversized callback payload is rejected.
        val oversized = BpxSheetDocument(
            listOf(
                BpxSheetBlock(
                    type = "actions",
                    buttons = listOf(BpxActionButton(label = "x", callbackAction = "ask", callbackPayload = "a".repeat(4097))),
                )
            )
        )
        assertFailsWith<IllegalArgumentException> { BpxPermissions().checkSheet(oversized) }
    }

    @Test
    fun registryCachePolicy_restoresFiltersAndEvictsOnlyRemovedOrSecurityFailedEntries() {
        val officialUrl = OFFICIAL_STARTER_REGISTRY_URL
        val customUrl = "https://example.com/registry.json"
        val removedUrl = "https://removed.example.com/registry.json"
        val officialManifestV1 = BpxRegistryManifest(name = "Official v1")
        val officialManifestV2 = BpxRegistryManifest(name = "Official v2")
        val customManifest = BpxRegistryManifest(name = "Custom")
        val removedManifest = BpxRegistryManifest(name = "Removed")

        val cached = listOf(
            CachedBpxRegistryEntry(customUrl, customManifest),
            CachedBpxRegistryEntry(removedUrl, removedManifest),
            CachedBpxRegistryEntry(officialUrl, officialManifestV1),
        )
        val subscribed = listOf(officialUrl, customUrl)

        val restored = BpxRegistryCachePolicy.restoreForSubscribedUrls(cached, subscribed)
        assertEquals(listOf(officialUrl, customUrl), restored.map { it.sourceUrl })
        assertEquals("Official v1", restored[0].manifest?.name)
        assertEquals("Custom", restored[1].manifest?.name)

        val filtered = BpxRegistryCachePolicy.filterForSubscribedUrls(
            listOf(
                LoadedBpxRegistry(officialUrl, officialManifestV1),
                LoadedBpxRegistry(removedUrl, removedManifest),
            ),
            subscribed,
        )
        assertEquals(listOf(officialUrl), filtered.map { it.sourceUrl })

        // Transient failure preserves custom cache, success updates official cache.
        val mergedAfterTransientError = BpxRegistryCachePolicy.mergeForDiskCache(
            previousCached = cached,
            fetched = listOf(
                LoadedBpxRegistry(officialUrl, officialManifestV2),
                LoadedBpxRegistry(customUrl, manifest = null, error = "timeout"),
            ),
            subscribedUrls = subscribed,
        )
        assertEquals(listOf(officialUrl, customUrl), mergedAfterTransientError.map { it.sourceUrl })
        assertEquals("Official v2", mergedAfterTransientError[0].manifest.name)
        assertEquals("Custom", mergedAfterTransientError[1].manifest.name)

        // Security failure evicts the untrusted source from disk cache.
        val mergedAfterSecurityError = BpxRegistryCachePolicy.mergeForDiskCache(
            previousCached = mergedAfterTransientError,
            fetched = listOf(
                LoadedBpxRegistry(officialUrl, officialManifestV2),
                LoadedBpxRegistry(customUrl, manifest = null, error = "key changed"),
            ),
            subscribedUrls = subscribed,
            securityFailedUrls = setOf(customUrl),
        )
        assertEquals(listOf(officialUrl), mergedAfterSecurityError.map { it.sourceUrl })
    }

    @Test
    fun builtinCatalog_excludesRemovedKeyboardExtension() {
        assertTrue(BpxBuiltinCatalog.entries.none { it.id == "demo.composer.quick_keyboard" })
        assertTrue(BpxBuiltinCatalog.entries.any { it.id == "demo.composer.comment_formatter" })
    }

    @Test
    fun p1SheetBlocks_validateFormListImageCardAndNavigationSecurity() {
        val perms = BpxPermissions(networkDomains = listOf("cdn.example.com"), openExternalLink = true)
        val valid = BpxSheetDocument(
            title = "详情页 2",
            pageId = "page_2",
            navigation = "push",
            blocks = listOf(
                BpxSheetBlock(
                    type = "form",
                    title = "筛选",
                    callbackAction = "apply_filter",
                    formFields = listOf(
                        BpxFormField(key = "kw", type = "text", label = "关键词", required = true),
                        BpxFormField(key = "mode", type = "select", label = "模式", options = listOf(BpxSettingOption("全部", "all"))),
                    ),
                ),
                BpxSheetBlock(
                    type = "list",
                    listItems = listOf(
                        BpxListItem(title = "章节 1", seekSec = 30.0, badge = "重点"),
                        BpxListItem(title = "返回", navigate = "pop"),
                    ),
                ),
                BpxSheetBlock(
                    type = "imageCard",
                    cards = listOf(
                        BpxImageCardItem(
                            title = "精选卡片",
                            imageUrl = "https://cdn.example.com/cover.png",
                            openUri = "https://cdn.example.com/detail",
                        )
                    ),
                ),
            ),
        )
        perms.checkSheet(valid)

        // Undeclared image domain must be rejected.
        val badImage = valid.copy(
            blocks = listOf(
                BpxSheetBlock(
                    type = "imageCard",
                    cards = listOf(BpxImageCardItem(title = "x", imageUrl = "https://evil.example.org/a.png")),
                )
            )
        )
        assertFailsWith<SecurityException> { perms.checkSheet(badImage) }

        // Select form field without options must be rejected.
        val badForm = valid.copy(
            blocks = listOf(
                BpxSheetBlock(
                    type = "form",
                    formFields = listOf(BpxFormField(key = "mode", type = "select", label = "模式")),
                )
            )
        )
        assertFailsWith<IllegalArgumentException> { perms.checkSheet(badForm) }
    }

    @Test
    fun p1ChannelAndSearchSlots_parseAndValidateFeedItems() {
        val channelSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.demo.channel",
                name: "示例频道",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [
                  { slot: "channel.feed", id: "main", title: "频道" },
                  { slot: "search.source", id: "search", title: "聚合搜索" }
                ],
                permissions: { networkDomains: ["cdn.example.com"], openExternalLink: true }
              },
              handlers: {
                loadChannelFeed() { return { items: [] }; },
                search() { return { items: [] }; }
              }
            };
        """.trimIndent()
        val parsed = BpxOfflineCodec.parseBpxSource(channelSrc).getOrThrow()
        assertEquals(2, parsed.manifest.mounts.size)

        parsed.manifest.permissions.checkFeedItems(
            listOf(
                BpxFeedItem(
                    title = "B站视频",
                    bvid = "BV1xx411c7mD",
                    coverUrl = "https://cdn.example.com/1.jpg",
                ),
                BpxFeedItem(
                    title = "外站文章",
                    openUri = "https://cdn.example.com/post",
                ),
            )
        )
        assertFailsWith<IllegalArgumentException> {
            parsed.manifest.permissions.checkFeedItems(listOf(BpxFeedItem(title = "坏BV", bvid = "not_a_bvid")))
        }
        assertFailsWith<SecurityException> {
            parsed.manifest.permissions.checkFeedItems(
                listOf(BpxFeedItem(title = "未授权封面", coverUrl = "https://evil.example.org/1.jpg"))
            )
        }
    }

    @Test
    fun p1PlayerControlPolicy_enforcesPermissionRateClampAndCooldown() {
        val denied = BpxPermissions(playerControl = false)
        val granted = BpxPermissions(playerControl = true)

        assertFailsWith<IllegalArgumentException> {
            BpxPlayerControlPolicy.sanitizeAndValidate(denied, BpxPlayerControlResult(action = "seek", seekSec = 30.0), 120L)
        }
        // Passive toast works without playerControl permission.
        val toast = BpxPlayerControlPolicy.sanitizeAndValidate(denied, BpxPlayerControlResult(action = "toast", toast = "提示"), 120L)
        assertEquals("toast", toast.action)

        // Rate clamped to 0.25..3.0, seek clamped to video duration.
        val clampedRate = BpxPlayerControlPolicy.sanitizeAndValidate(granted, BpxPlayerControlResult(action = "setRate", playbackRate = 8f), 120L)
        assertEquals(3.0f, clampedRate.playbackRate)
        val clampedSeek = BpxPlayerControlPolicy.sanitizeAndValidate(granted, BpxPlayerControlResult(action = "seek", seekSec = 999.0), 120L)
        assertEquals(120.0, clampedSeek.seekSec)

        // Anti-loop cooldown and seek dedupe.
        assertFalse(BpxPlayerControlPolicy.shouldAllowAction(1000L, 1500L, null, 0L, clampedRate))
        assertTrue(BpxPlayerControlPolicy.shouldAllowAction(1000L, 3000L, null, 0L, clampedRate))
        assertFalse(BpxPlayerControlPolicy.shouldAllowAction(1000L, 3000L, 120.0, 2000L, clampedSeek))
    }

    @Test
    fun runtimeLogStore_recordsRedactedTracesAndClearsByExtension() {
        val extId = "test.debug.trace_panel"
        BpxRuntimeLogStore.clear(extId)
        BpxRuntimeLogStore.recordTrace(
            extensionId = extId,
            slot = "detail.companion",
            entryFunction = "onOpenSheet",
            durationMs = 42L,
            ok = true,
            inputSummary = """{"bvid":"BV1xx411c7mD"}""",
            outputPreview = """{"blocks":[]}""",
            redacted = false,
        )
        BpxRuntimeLogStore.recordTrace(
            extensionId = extId,
            slot = "detail.companion",
            entryFunction = "onOpenSheet",
            durationMs = 19L,
            ok = false,
            inputSummary = """{"secret":"should-not-appear"}""",
            outputPreview = """{"token":"should-not-appear"}""",
            errorMessage = "timeout",
            redacted = true,
        )
        val traces = BpxRuntimeLogStore.tracesFor(extId)
        assertEquals(2, traces.size)
        assertEquals(42L, traces[0].durationMs)
        assertTrue(traces[0].ok)
        assertFalse(traces[1].ok)
        assertTrue(traces[1].redacted)
        assertFalse(traces[1].inputSummary.contains("should-not-appear"))
        assertFalse(traces[1].outputPreview.contains("should-not-appear"))

        BpxRuntimeLogStore.clear(extId)
        assertTrue(BpxRuntimeLogStore.tracesFor(extId).isEmpty())
    }

    @Test
    fun userDomainsAndUrlSetting_enforceValidationVisibilityAndApprovalBoundary() {
        val missingUrlSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.no_url",
                name: "NoUrl",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [{ slot: "detail.companion" }],
                permissions: { userDomains: true, videoContext: ["metadata"] }
              },
              handlers: { onOpenSheet() { return { blocks: [] }; } }
            };
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(missingUrlSrc).isFailure)

        val defaultUrlSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.default_url",
                name: "DefaultUrl",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [{ slot: "detail.companion" }],
                permissions: { userDomains: true, videoContext: ["metadata"] },
                settings: [{ key: "endpoint", type: "url", title: "端点", default: "https://evil.example.com" }]
              },
              handlers: { onOpenSheet() { return { blocks: [] }; } }
            };
        """.trimIndent()
        assertTrue(BpxOfflineCodec.parseBpxSource(defaultUrlSrc).isFailure)

        val validSrc = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.user_domain",
                name: "UserDomain",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [{ slot: "detail.companion" }],
                permissions: {
                  networkDomains: ["api.static.example"],
                  userDomains: true,
                  videoContext: ["metadata"]
                },
                settings: [
                  { key: "useCustom", type: "switch", title: "启用自定义", default: true },
                  { key: "endpoint", type: "url", title: "端点", visibleWhen: { key: "useCustom", equals: "true" } }
                ]
              },
              handlers: { onOpenSheet() { return { blocks: [] }; } }
            };
        """.trimIndent()
        val preview = BpxOfflineCodec.parseBpxSource(validSrc).getOrThrow()
        val fields = preview.manifest.settings

        assertTrue(BpxSettingsPolicy.validate(fields, mapOf("useCustom" to "true", "endpoint" to "http://notes.example.org")).containsKey("endpoint"))
        assertTrue(BpxSettingsPolicy.validate(fields, mapOf("useCustom" to "true", "endpoint" to "https://127.0.0.1/api")).containsKey("endpoint"))
        assertTrue(BpxSettingsPolicy.validate(fields, mapOf("useCustom" to "true", "endpoint" to "https://nas.local/api")).containsKey("endpoint"))
        assertTrue(BpxSettingsPolicy.validate(fields, mapOf("useCustom" to "true", "endpoint" to "https://user:pass@notes.example.org")).containsKey("endpoint"))
        assertTrue(BpxSettingsPolicy.validate(fields, mapOf("useCustom" to "true", "endpoint" to "https://notes.example.org/v1")).isEmpty())

        val activeDomains = resolveEffectiveAllowedDomains(
            preview.manifest,
            mapOf("useCustom" to "true", "endpoint" to "https://notes.example.org/v1"),
        )
        assertEquals(setOf("api.static.example", "notes.example.org"), activeDomains)

        val hiddenDomains = resolveEffectiveAllowedDomains(
            preview.manifest,
            mapOf("useCustom" to "false", "endpoint" to "https://notes.example.org/v1"),
        )
        assertEquals(setOf("api.static.example"), hiddenDomains)

        val sheet = BpxSheetDocument(
            blocks = listOf(
                BpxSheetBlock(
                    type = "imageCard",
                    cards = listOf(BpxImageCardItem(title = "Cover", imageUrl = "https://notes.example.org/pic.png")),
                )
            )
        )
        preview.manifest.permissions.checkSheet(sheet, activeDomains)
        assertFailsWith<SecurityException> {
            preview.manifest.permissions.checkSheet(sheet, hiddenDomains)
        }

        // Upgrading an existing extension to enable userDomains must break silent permission inheritance.
        val oldInstalled = InstalledBpxRecord(
            manifest = preview.manifest.copy(permissions = preview.manifest.permissions.copy(userDomains = false)),
            format = "js",
            sha256 = "old-hash",
            sourceFileName = "old.bpx.js",
            installedAtMs = 1L,
            sourceOrigin = preview.sourceOrigin,
            signerFingerprint = "fp-1",
        )
        val upgradePreview = preview.copy(signerFingerprint = "fp-1")
        assertFalse(upgradePreview.canInherit(oldInstalled))
    }

    @Test
    fun decorativeHeaderAndDividerSettingsAllowOmittedKeyWhileEditableRequireKey() {
        val decorativeWithoutKey = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.header_no_key",
                name: "HeaderNoKey",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [{ slot: "detail.companion" }],
                settings: [
                  { type: "header", title: "基础选项" },
                  { type: "divider" },
                  { key: "enabled", type: "switch", title: "启用", default: true }
                ]
              },
              handlers: { onOpenSheet() { return { blocks: [] }; } }
            };
        """.trimIndent()
        val parsed = BpxOfflineCodec.parseBpxSource(decorativeWithoutKey).getOrThrow()
        assertEquals(3, parsed.manifest.settings.size)
        val typed = BpxSettingsPolicy.buildTypedSettingsJson(parsed.manifest.settings, emptyMap())
        assertEquals("true", typed["enabled"].toString())

        val editableWithoutKey = """
            globalThis.BPX = {
              manifest: {
                bpxVersion: 2,
                id: "community.test.editable_no_key",
                name: "EditableNoKey",
                version: "1.0.0",
                author: { name: "Tester" },
                mounts: [{ slot: "detail.companion" }],
                settings: [
                  { type: "switch", title: "漏写 key 的开关", default: true }
                ]
              },
              handlers: { onOpenSheet() { return { blocks: [] }; } }
            };
        """.trimIndent()
        val err = BpxOfflineCodec.parseBpxSource(editableWithoutKey).exceptionOrNull()
        assertTrue(err != null && err.message.orEmpty().contains("缺少 key"))
    }
}
