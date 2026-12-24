package com.android.purebilibili.core.ui.blur

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeBackdropReadinessStructureTest {
    @Test
    fun inboxAndEveryMessageFeedSuspendCaptureDuringSkeletonLoading() {
        listOf("InboxScreen", "feed/AtMeScreen", "feed/LikeMeScreen", "feed/ReplyMeScreen", "feed/SystemNoticeScreen")
            .forEach { screen ->
                assertTrue(screen, source("feature/message/$screen.kt").contains("blurContentReady = !uiState.isLoading"))
            }
    }

    private fun source(path: String): String = listOf(
        File("app/src/main/java/com/android/purebilibili/$path"),
        File("src/main/java/com/android/purebilibili/$path"),
    ).first { it.exists() }.readText()
}
