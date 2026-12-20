package com.android.purebilibili.data.repository.dualengine

import com.android.purebilibili.core.store.AiReplyEngineMode
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyLevelInfo
import com.android.purebilibili.data.model.response.ReplyMember
import com.android.purebilibili.data.repository.ReplyContentFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DualEngineFilterTest {
    @After
    fun tearDown() {
        DualEngineAiStore.scorer = null
        DualEngineAiStore.readyChecker = { DualEngineAiStore.scorer != null }
        DualEngineAiStore.clear()
    }

    @Test
    fun defaultEngineModeKeepsHeuristicDetector() {
        val snapshot = ContentFilterSnapshot()
        assertEquals(true, snapshot.hideAiReplies)
        assertEquals(com.android.purebilibili.core.store.AiReplyDisplayMode.FOLD, snapshot.aiReplyDisplayMode)
        assertEquals(AiReplyEngineMode.HEURISTIC, snapshot.aiReplyEngineMode)
        assertEquals(AiReplyEngineMode.HEURISTIC, AiReplyEngineMode.fromPref(null))
        assertEquals(AiReplyEngineMode.DUAL_ENGINE, AiReplyEngineMode.fromPref("dual_engine"))
        assertEquals(0.50f, snapshot.dualEngineAiThreshold)
        assertEquals(0.50f, DualEngineFilterConfig.DEFAULT_AI_THRESHOLD)
        assertEquals(0.50f, DualEngineFilterConfig.clampAiThreshold(0.20f))
        assertEquals(0.50f, DualEngineFilterConfig().normalized().aiThreshold)
        assertEquals(0.95f, DualEngineFilterConfig.clampAiThreshold(1.20f))
        assertEquals(
            com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL,
            snapshot.dualEngineDownloadSource,
        )
    }

    @Test
    fun downloadSourceUrlOrderingPrefersOfficialThenMirror() {
        val officialRuntime = DualEngineModelPack.runtimeDownloadUrls(
            com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL,
        )
        val mirrorRuntime = DualEngineModelPack.runtimeDownloadUrls(
            com.android.purebilibili.core.store.DualEngineDownloadSource.MIRROR,
        )
        val officialModel = DualEngineModelPack.modelDownloadUrls(
            com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL,
        )
        val mirrorModel = DualEngineModelPack.modelDownloadUrls(
            com.android.purebilibili.core.store.DualEngineDownloadSource.MIRROR,
        )
        assertTrue(officialRuntime.first().contains("repo1.maven.org"))
        assertTrue(officialRuntime[1].contains("repo.maven.apache.org"))
        assertTrue(officialRuntime.none { it.contains("aliyun") || it.contains("gh-proxy") })
        assertTrue(mirrorRuntime.first().startsWith("https://maven.aliyun.com/repository/central/"))
        assertTrue(mirrorRuntime.any { it.contains("tencent") })
        assertTrue(mirrorRuntime.any { it.contains("huaweicloud") })
        assertTrue(officialModel.first().contains("raw.githubusercontent.com"))
        assertTrue(officialModel.any { it.contains("github.com") })
        assertTrue(mirrorModel.first().contains("gh-proxy.org"))
        assertTrue(mirrorModel.any { it.contains("gh-proxy.com") })
        assertEquals(
            com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL,
            com.android.purebilibili.core.store.DualEngineDownloadSource.fromPref(null),
        )
        assertEquals(
            com.android.purebilibili.core.store.DualEngineDownloadSource.MIRROR,
            com.android.purebilibili.core.store.DualEngineDownloadSource.fromPref("mirror"),
        )
        assertEquals(
            com.android.purebilibili.core.store.DualEngineDownloadSource.MIRROR,
            com.android.purebilibili.core.store.DualEngineDownloadSource.fromDialogSelection(
                selectedPref = "mirror",
                fallback = com.android.purebilibili.core.store.DualEngineDownloadSource.OFFICIAL,
            ),
        )
    }

    @Test
    fun foldAndDirectHideWorkForRuleAndDualEngineModes() {
        val bot = reply(1, 11, "小林的大肥鱼", "本鲸看完了（甩甩尾巴）@小林 这期可以看看")
        val human = reply(2, 22, "普通用户", "请问这个模型为什么老是自称本鲸？")
        val folded = ReplyContentFilter(
            ContentFilterSnapshot(hideAiReplies = true),
            sequenceOf(bot, human),
            currentMid = 0,
            foldAiReplies = true,
        ).filter(listOf(bot, human))
        assertEquals(bot.copy(aiBotFolded = true), folded.single { it.rpid == 1L })
        assertEquals(human, folded.single { it.rpid == 2L })

        val hidden = ReplyContentFilter(
            ContentFilterSnapshot(
                hideAiReplies = true,
                aiReplyDisplayMode = com.android.purebilibili.core.store.AiReplyDisplayMode.HIDE,
            ),
            sequenceOf(bot, human),
            currentMid = 0,
            foldAiReplies = false,
        ).filter(listOf(bot, human))
        assertEquals(listOf(human), hidden)

        val dualBot = reply(3, 33, "测试号", "不是运气，而是长期重复练习后留下来的肌肉记忆。真正的进步从来不是一次爆发。")
        val dualHidden = ReplyContentFilter(
            ContentFilterSnapshot(
                hideAiReplies = true,
                aiReplyEngineMode = AiReplyEngineMode.DUAL_ENGINE,
                aiReplyDisplayMode = com.android.purebilibili.core.store.AiReplyDisplayMode.HIDE,
            ),
            sequenceOf(dualBot, human),
            currentMid = 0,
            foldAiReplies = false,
        ).filter(listOf(dualBot, human))
        assertEquals(listOf(human), dualHidden)
    }

    @Test
    fun hybridHeuristicFoldsHighScoreFishComment() {
        val meta = CommentMeta(
            authorName = "小林的大肥鱼",
            message = "看似随便聊聊，实则已经把这期视频的核心讲完了。真正的陪伴从来不是热闹。",
            authorLevel = 2,
            authorMid = 11,
        )
        val evaluation = CommentFilterEngine.evaluateHybrid(meta)
        assertTrue(evaluation.blocked)
        assertEquals(DualEngineMatchReason.HEURISTIC_SCORE, evaluation.reason)
        assertTrue(evaluation.heuristicScore >= 3.0f)
    }

    @Test
    fun grayZoneUsesLocalModelProbabilityAndAccountPrior() {
        val meta = CommentMeta(
            authorName = "路过的观众",
            message = "这条评论写得很工整，而且用了书面语气来总结这一期的内容。",
            authorLevel = 5,
            authorMid = 22,
        )
        val evaluation = CommentFilterEngine.evaluateHybrid(meta)
        assertFalse(evaluation.blocked)
        assertTrue(evaluation.inAiGrayZone)
        val blocked = CommentFilterEngine.applyAiProbability(evaluation, meta, 0.99f)
        val allowed = CommentFilterEngine.applyAiProbability(evaluation, meta, 0.01f)
        assertTrue(blocked.blocked)
        assertEquals(DualEngineMatchReason.LOCAL_AI_MODEL, blocked.reason)
        assertFalse(allowed.blocked)
    }

    @Test
    fun dualEngineFilterFoldsHeuristicHitsAndFallsBackWhenModelMissing() {
        DualEngineAiStore.scorer = null
        val bot = reply(1, 11, "测试号", "不是运气，而是长期重复练习后留下来的肌肉记忆。真正的进步从来不是一次爆发。")
        val human = reply(2, 22, "普通用户", "哈哈哈哈笑死我了[doge]")
        val rules = ContentFilterSnapshot(hideAiReplies = true, aiReplyEngineMode = AiReplyEngineMode.DUAL_ENGINE)
        val filter = ReplyContentFilter(rules, sequenceOf(bot, human), currentMid = 0, foldAiReplies = true)
        val displayed = filter.filter(listOf(bot, human))
        assertEquals(human, displayed.single { it.rpid == 2L })
        assertTrue(displayed.single { it.rpid == 1L }.aiBotFolded)
    }

    @Test
    fun dualEngineUsesCachedModelVerdictWithoutBlockingUiPath() {
        val gray = reply(
            3, 33, "路过的观众",
            "这条评论写得很工整，而且用了书面语气来总结这一期的内容。",
        )
        val meta = with(DualEngineReplyDetector) { gray.toCommentMeta() }
        val evaluation = CommentFilterEngine.evaluateHybrid(meta)
        assertTrue(evaluation.inAiGrayZone)
        DualEngineAiStore.scorer = DualEngineAiScorer { FloatArray(it.size) { 0.99f } }
        DualEngineAiStore.readyChecker = { true }
        val beforeRevision = DualEngineAiStore.revision.value
        DualEngineAiStore.evaluateBlocking(
            listOf(
                DualEngineGrayComment(
                    rpid = gray.rpid,
                    fingerprint = DualEngineAiStore.fingerprint(gray),
                    meta = meta,
                    evaluation = evaluation,
                )
            )
        )
        assertTrue(DualEngineAiStore.revision.value > beforeRevision)
        val rules = ContentFilterSnapshot(hideAiReplies = true, aiReplyEngineMode = AiReplyEngineMode.DUAL_ENGINE)
        val folded = ReplyContentFilter(rules, sequenceOf(gray), currentMid = 0, foldAiReplies = true)
            .filter(listOf(gray))
            .single()
        assertTrue(folded.aiBotFolded)
    }

    @Test
    fun aiStoreCacheIsBoundedAndEvictsOldestEntries() {
        DualEngineAiStore.scorer = DualEngineAiScorer { FloatArray(it.size) { 0.8f } }
        DualEngineAiStore.readyChecker = { true }
        val total = DualEngineAiStore.MAX_CACHE_ENTRIES + 64
        val comments = (1..total).map { index ->
            val r = reply(index.toLong(), index.toLong(), "用户$index", "这是一条用来测试缓存上限的普通评论内容。")
            val meta = with(DualEngineReplyDetector) { r.toCommentMeta() }
            DualEngineGrayComment(
                rpid = r.rpid,
                fingerprint = DualEngineAiStore.fingerprint(r),
                meta = meta,
                evaluation = DualEngineEvaluation(blocked = false, reason = DualEngineMatchReason.NONE, inAiGrayZone = true),
            )
        }
        DualEngineAiStore.evaluateBlocking(comments)
        assertEquals(DualEngineAiStore.MAX_CACHE_ENTRIES, DualEngineAiStore.cacheSizeForTest())
        assertEquals(null, DualEngineAiStore.cachedProbability(comments.first().fingerprint))
        assertTrue(DualEngineAiStore.cachedProbability(comments.last().fingerprint) != null)
    }

    @Test
    fun tokenizerSplitsChineseCharactersAndKeepsSpecialIds() {
        val vocab = listOf("[PAD]", "[UNK]", "[CLS]", "[SEP]", "你", "好", "世", "界")
        val tokenizer = WordPieceTokenizer(vocab, maxLength = 16, doLowerCase = false)
        val tokens = tokenizer.tokenize("你好")
        assertEquals(listOf(4L, 5L), tokens)
        assertEquals(0L, tokenizer.padId)
        assertEquals(2L, tokenizer.clsId)
        assertEquals(3L, tokenizer.sepId)
    }

    @Test
    fun modelPackUnpacksOnnxVocabAndRuntimeAbi() {
        val root = kotlin.io.path.createTempDirectory(prefix = "dual-engine-pack").toFile()
        try {
            val zip = File(root, DualEngineModelPack.MODEL_ZIP_NAME)
            ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(ZipEntry("model_int8.onnx"))
                out.write(ByteArray(2048) { 1 })
                out.closeEntry()
                out.putNextEntry(ZipEntry("vocab.txt"))
                out.write(ByteArray(512) { 'a'.code.toByte() })
                out.closeEntry()
                out.putNextEntry(ZipEntry("meta.json"))
                out.write("{}".toByteArray())
                out.closeEntry()
            }
            val modelDir = File(root, "model")
            DualEngineModelPack.unpackModel(zip, modelDir)
            assertTrue(DualEngineModelPack.isModelReady(modelDir))

            val aar = File(root, DualEngineModelPack.RUNTIME_AAR_NAME)
            ZipOutputStream(aar.outputStream()).use { out ->
                out.putNextEntry(ZipEntry("jni/arm64-v8a/${DualEngineModelPack.ORT_LIB_NAME}"))
                out.write(ByteArray(2048) { 2 })
                out.closeEntry()
                out.putNextEntry(ZipEntry("jni/arm64-v8a/${DualEngineModelPack.ORT_JNI_LIB_NAME}"))
                out.write(ByteArray(2048) { 3 })
                out.closeEntry()
                out.putNextEntry(ZipEntry("jni/custom-test/${DualEngineModelPack.ORT_LIB_NAME}"))
                out.write(ByteArray(2048) { 2 })
                out.closeEntry()
                out.putNextEntry(ZipEntry("jni/custom-test/${DualEngineModelPack.ORT_JNI_LIB_NAME}"))
                out.write(ByteArray(2048) { 3 })
                out.closeEntry()
            }
            val runtimeDir = File(modelDir, DualEngineModelPack.RUNTIME_DIR_NAME)
            val rejected = runCatching {
                DualEngineModelPack.extractRuntime(aar, runtimeDir, "arm64-v8a")
            }.isFailure
            assertTrue("Pinned ABI with mismatched size must be rejected", rejected)
            assertFalse(DualEngineModelPack.isRuntimeReady(modelDir))

            val targetSo = File(runtimeDir, DualEngineModelPack.ORT_JNI_LIB_NAME)
            val pinnedJniSize = DualEngineModelPack.pinnedRuntimeUncompressedBytes(
                "arm64-v8a",
                DualEngineModelPack.ORT_JNI_LIB_NAME,
            )!!.toInt()
            val badHashRejected = runCatching {
                DualEngineModelPack.writeRuntimeLib(
                    targetSo,
                    ByteArray(pinnedJniSize) { 0x5A },
                    "arm64-v8a",
                    DualEngineModelPack.ORT_JNI_LIB_NAME,
                )
            }.isFailure
            assertTrue("Pinned ABI with matching size but wrong SHA-256 must be rejected", badHashRejected)
            assertFalse(targetSo.exists())

            DualEngineModelPack.extractRuntime(aar, runtimeDir, "custom-test")
            assertTrue(DualEngineModelPack.isRuntimeReady(modelDir))
            assertEquals("7.2 MB", DualEngineModelPack.formatSize(DualEngineModelPack.MODEL_ZIP_BYTES))
            assertEquals("6.3 MB", DualEngineModelPack.formatSize(DualEngineModelPack.RUNTIME_ARM64_COMPRESSED_BYTES))
            assertEquals("13.5 MB", DualEngineModelPack.formatSize(
                DualEngineModelPack.RUNTIME_ARM64_COMPRESSED_BYTES + DualEngineModelPack.MODEL_ZIP_BYTES,
            ))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun reply(rpid: Long, uid: Long, name: String, text: String) = ReplyItem(
        rpid = rpid,
        mid = uid,
        member = ReplyMember(mid = uid.toString(), uname = name, levelInfo = ReplyLevelInfo(currentLevel = 2)),
        content = ReplyContent(text),
    )
}
