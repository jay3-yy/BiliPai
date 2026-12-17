package com.android.purebilibili.core.store

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferencesSerializer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecommendationBlockRulesTest {
    private val name = RecommendationBlockField.UP_NAME
    private val title = RecommendationBlockField.TITLE

    @Test
    fun editedNameOnlyMatchesTheUploaderField() {
        val rules = RecommendationBlockRules(upNames = setOf("宝贝"))
        assertEquals(name to "宝贝", rules.firstMatch("测评", "神奇的宝贝"))
        assertEquals(name to "宝贝", rules.firstMatch("日常", "宝贝同学"))
        assertNull(rules.firstMatch("神奇的宝贝", "小明"))
        assertNull(rules.firstMatch("宝贝", "神奇的"))
    }

    @Test
    fun titleDoesNotInspectOwnerAndTreatsPunctuationLiterally() {
        val rules = RecommendationBlockRules(titles = setOf("[A+B]", "新 游戏"))
        assertEquals(title to "[A+B]", rules.firstMatch("开箱 [a+b]", "路人"))
        assertNull(rules.firstMatch("ab", "[A+B]"))
        assertEquals(title to "新 游戏", rules.firstMatch("新\n游戏", ""))
        assertNull(RecommendationBlockRules(upNames = setOf(" ")).firstMatch("内容", "A B"))
    }

    @Test
    fun preferencesSurviveReopeningAndUndoOnlyAffectsOneField(@TempDir dir: File) = runBlocking {
        val file = File(dir, "test.preferences_pb")
        val unrelated = stringPreferencesKey("content.shared_keywords")
        // Windows 上使用 Okio 的原子替换，避免 java.io.File.renameTo 不能覆盖已有文件。
        fun open(job: kotlinx.coroutines.Job) = DataStoreFactory.create(
            storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) { file.toOkioPath() },
            scope = CoroutineScope(Dispatchers.IO + job),
        )
        val writer = SupervisorJob()
        try {
            val store = open(writer)
            store.edit { it[unrelated] = "保留" }
            assertFalse(store.editRecommendationBlocks(name, added = setOf(" ", "\n")))
            assertTrue(store.editRecommendationBlocks(name, added = setOf("  宝贝 ", "ABC")))
            assertFalse(store.editRecommendationBlocks(name, added = setOf("宝贝", "abc")))
            assertTrue(store.editRecommendationBlocks(title, added = setOf("宝贝")))
        } finally {
            writer.cancelAndJoin()
        }
        val reader = SupervisorJob()
        try {
            val store = open(reader)
            val initial = RecommendationBlockRules.read(store.data.first())
            assertEquals(setOf("宝贝", "ABC"), initial.upNames)
            assertEquals(setOf("宝贝"), initial.titles)
            assertTrue(store.editRecommendationBlocks(name, removed = setOf("宝贝")))
            assertFalse(store.editRecommendationBlocks(name, removed = setOf("宝贝")))
            assertTrue(store.editRecommendationBlocks(name, added = setOf("猫"), removed = setOf("abc")))
            val after = store.data.first()
            assertEquals("保留", after[unrelated])
            assertEquals(RecommendationBlockRules(setOf("宝贝"), setOf("猫")), RecommendationBlockRules.read(after))
        } finally {
            reader.cancelAndJoin()
        }
    }
}
