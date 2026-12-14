package com.android.purebilibili.core.lifecycle

import android.graphics.Canvas
import coil3.Image
import coil3.memory.MemoryCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundImageCacheBudgetTest {
    private val mib = 1024L * 1024

    @Test
    fun backgroundImmediatelyEvictsOverBudgetAndForegroundRestoresCapacity() {
        val cache = MemoryCache.Builder().maxSizeBytes(96 * mib).build()
        val budget = BackgroundImageCacheBudget(cache)
        fun writeImages() {
            repeat(12) { cache[MemoryCache.Key("cover-$it")] = MemoryCache.Value(SizedImage(4 * mib)) }
        }
        writeImages()
        assertTrue(cache.size > BACKGROUND_IMAGE_CACHE_MAX_BYTES)
        budget.background()
        assertEquals(BACKGROUND_IMAGE_CACHE_MAX_BYTES, cache.maxSize)
        assertTrue(cache.size <= BACKGROUND_IMAGE_CACHE_MAX_BYTES)
        writeImages()
        assertTrue(cache.size <= BACKGROUND_IMAGE_CACHE_MAX_BYTES)
        val retainedBytes = cache.size
        budget.foreground()
        assertEquals(96 * mib, cache.maxSize)
        assertEquals(retainedBytes, cache.size)
    }

    @Test
    fun backgroundNeverRaisesASmallDeviceCacheBudget() {
        val cache = MemoryCache.Builder().maxSizeBytes(8 * mib).build()
        val budget = BackgroundImageCacheBudget(cache)
        budget.background()
        assertEquals(8 * mib, cache.maxSize)
        budget.foreground()
        assertEquals(8 * mib, cache.maxSize)
    }

    // 使用真实 MemoryCache 的写入与淘汰行为，不分配大位图。
    private class SizedImage(override val size: Long) : Image {
        override val width = 1
        override val height = 1
        override val shareable = true
        override fun draw(canvas: Canvas) = Unit
    }
}
