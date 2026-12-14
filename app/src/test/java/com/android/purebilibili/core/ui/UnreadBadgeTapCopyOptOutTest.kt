package com.android.purebilibili.core.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 未读数角标是入口上的装饰计数，点它等于点入口。
 * 全局点按复制一旦挂在角标文字上，点消息入口就会把数字写进剪贴板。
 */
class UnreadBadgeTapCopyOptOutTest {

    @Test
    fun homeTopUnreadBadge_doesNotTakePartInGlobalTapCopy() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/home/components/HomeTopControls.kt")
        val badgeSource = source.substringAfter("internal fun HomeTopUnreadBadge(")
            .substringBefore("\n@Composable")

        assertTrue(badgeSource.contains("tapToCopyEnabled = false"))
    }

    @Test
    fun messageUnreadBadge_doesNotTakePartInGlobalTapCopy() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/message/InboxScreen.kt")
        val badgeSource = source.substringAfter("private fun MessageUnreadBadge(")
            .substringBefore("\n@Composable")

        assertTrue(badgeSource.contains("tapToCopyEnabled = false"))
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        return listOf(File(path), File(normalizedPath), File("../$path"))
            .firstOrNull(File::exists)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Cannot locate $path from ${File(".").absolutePath}")
    }
}
