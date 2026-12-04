package com.android.purebilibili.feature.home

import java.io.File
import kotlinx.coroutines.test.runTest
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeUpAvatarCacheStoreTest {

    @Test
    fun persistedFacesSurviveInMemoryReloadAndIgnoreBlankOrInvalidMids() = runTest {
        val dir = createTempDirectory("avatar-cache-test").toFile()
        val cacheFile = File(dir, "avatars.json")
        try {
            HomeUpAvatarCacheStore.clearMemoryForTest()
            HomeUpAvatarCacheStore.putFacesToFile(
                targetFile = cacheFile,
                faces = mapOf(
                    100L to "https://example.com/100.jpg",
                    0L to "https://example.com/invalid.jpg",
                    200L to "",
                ),
                nowMs = 1_000L,
            )

            // 清空内存镜像，验证真实磁盘持久化与反序列化
            HomeUpAvatarCacheStore.clearMemoryForTest()
            val loaded = HomeUpAvatarCacheStore.readFacesFromFile(
                targetFile = cacheFile,
                mids = listOf(100L, 0L, 200L, 300L),
                nowMs = 2_000L,
            )

            assertEquals(mapOf(100L to "https://example.com/100.jpg"), loaded)
        } finally {
            HomeUpAvatarCacheStore.clearMemoryForTest()
            dir.deleteRecursively()
        }
    }

    @Test
    fun expiredEntriesAreEvictedOnRead() = runTest {
        val dir = createTempDirectory("avatar-cache-expire-test").toFile()
        val cacheFile = File(dir, "avatars.json")
        try {
            HomeUpAvatarCacheStore.clearMemoryForTest()
            HomeUpAvatarCacheStore.putFacesToFile(
                targetFile = cacheFile,
                faces = mapOf(100L to "https://example.com/100.jpg"),
                nowMs = 1_000L,
            )

            val expired = HomeUpAvatarCacheStore.readFacesFromFile(
                targetFile = cacheFile,
                mids = listOf(100L),
                nowMs = 1_000L + HomeUpAvatarCacheStore.MAX_AGE_MS + 1L,
            )

            assertTrue(expired.isEmpty())
        } finally {
            HomeUpAvatarCacheStore.clearMemoryForTest()
            dir.deleteRecursively()
        }
    }

    @Test
    fun lruEvictionKeepsRecentlyReadEntryWhenExceedingLimit() = runTest {
        val dir = createTempDirectory("avatar-cache-lru-test").toFile()
        val cacheFile = File(dir, "avatars.json")
        try {
            HomeUpAvatarCacheStore.clearMemoryForTest()
            HomeUpAvatarCacheStore.putFacesToFile(
                targetFile = cacheFile,
                faces = linkedMapOf(
                    1L to "https://example.com/1.jpg",
                    2L to "https://example.com/2.jpg",
                ),
                nowMs = 1_000L,
                maxEntries = 2,
            )

            // 访问 1L 使其变成最近使用，2L 变为最老未访问
            HomeUpAvatarCacheStore.readFacesFromFile(cacheFile, listOf(1L), nowMs = 1_100L)

            HomeUpAvatarCacheStore.putFacesToFile(
                targetFile = cacheFile,
                faces = mapOf(3L to "https://example.com/3.jpg"),
                nowMs = 1_200L,
                maxEntries = 2,
            )

            HomeUpAvatarCacheStore.clearMemoryForTest()
            val remaining = HomeUpAvatarCacheStore.readFacesFromFile(
                targetFile = cacheFile,
                mids = listOf(1L, 2L, 3L),
                nowMs = 1_300L,
            )

            assertEquals("https://example.com/1.jpg", remaining[1L])
            assertFalse(remaining.containsKey(2L))
            assertEquals("https://example.com/3.jpg", remaining[3L])
        } finally {
            HomeUpAvatarCacheStore.clearMemoryForTest()
            dir.deleteRecursively()
        }
    }
}
