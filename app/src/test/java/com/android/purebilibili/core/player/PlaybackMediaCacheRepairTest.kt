@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.android.purebilibili.feature.video.viewmodel.isTruncatedMediaCacheFailure
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.EOFException
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = android.app.Application::class)
class PlaybackMediaCacheRepairTest {
    private val context = org.robolectric.RuntimeEnvironment.getApplication()
    private val url = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3-1-30280.m4s?sign=a"
    private var body = ByteArray(4)

    @After
    fun tearDown() {
        PlaybackMediaCache.clear(context)
    }

    @Test
    fun `removing a track forgets a short recorded length`() {
        val factory = PlaybackMediaCache.buildCachedDataSourceFactory(context, DataSource.Factory { FakeUpstream() })
        readAll(factory.createDataSource(), position = 0)

        body = ByteArray(20) { it.toByte() }
        val failure = runCatching { readAll(factory.createDataSource(), position = 10) }.exceptionOrNull()
        assertTrue(failure is DataSourceException &&
            failure.reason == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)

        PlaybackMediaCache.removeResources(context, listOf(buildPlaybackCacheKey(rawUri = url, explicitKey = null)))
        assertEquals(10, readAll(factory.createDataSource(), position = 10))
    }

    @Test
    fun `only end-of-media failures count as a truncated cache`() {
        fun failure(code: Int, cause: Throwable?) = PlaybackException("Source error", cause, code)
        assertTrue(isTruncatedMediaCacheFailure(
            failure(PlaybackException.ERROR_CODE_IO_UNSPECIFIED, EOFException()),
        ))
        assertFalse(isTruncatedMediaCacheFailure(
            failure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, IOException(EOFException())),
        ))
        assertTrue(isTruncatedMediaCacheFailure(
            failure(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE, null),
        ))
        assertFalse(isTruncatedMediaCacheFailure(
            failure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, IOException()),
        ))
    }

    private fun readAll(source: DataSource, position: Long): Int {
        source.open(DataSpec.Builder().setUri(Uri.parse(url)).setPosition(position).build())
        try {
            val buffer = ByteArray(64)
            var total = 0
            while (true) {
                val read = source.read(buffer, 0, buffer.size)
                if (read == C.RESULT_END_OF_INPUT) return total
                total += read
            }
        } finally {
            source.close()
        }
    }

    /** An upstream that never declares its length, like a chunked or cut-short response. */
    private inner class FakeUpstream : BaseDataSource(true) {
        private var offset = 0
        private var uri: Uri? = null

        override fun open(dataSpec: DataSpec): Long {
            uri = dataSpec.uri
            offset = dataSpec.position.toInt()
            return C.LENGTH_UNSET.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (this.offset >= body.size) return C.RESULT_END_OF_INPUT
            val count = minOf(length, body.size - this.offset)
            body.copyInto(buffer, offset, this.offset, this.offset + count)
            this.offset += count
            return count
        }

        override fun getUri(): Uri? = uri

        override fun close() = Unit
    }
}
