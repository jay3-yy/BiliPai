package com.android.purebilibili.feature.video.state

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.android.purebilibili.core.network.PlaybackTransportFailure
import com.android.purebilibili.core.network.PlaybackTransportInfo
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.feature.plugin.BoundedCdnRangeFailure
import com.android.purebilibili.feature.video.viewmodel.PlaybackRecoveryUpdate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = android.app.Application::class)
@OptIn(UnstableApi::class)
class PlaybackNetworkDiagnosticsTest {
    @Test
    fun `report shows the triggering failure and interleaves subsequent requests with recovery steps`() {
        val update = PlaybackRecoveryUpdate("BV1GJ411x7h7", 137649199, "private-account", "切换音频线路", updatedAtMs = 1_100)
            .advance("重新获取播放地址", 1_400)
            .advance("已恢复播放", 1_800, finished = true)
        val timeline = mergePlaybackRecoveryTimeline(
            recoverySteps = update.steps,
            httpEvents = listOf(
                PlaybackDiagnosticEvent(1_300, "http=403 track=audio"),
                PlaybackDiagnosticEvent(1_050, "http=403 track=audio"),
                PlaybackDiagnosticEvent(100, "http=404 track=video"),
            ),
        )
        val report = buildPlaybackNetworkReport(
            bvid = update.bvid, cid = update.cid, quality = 80, networkType = "WiFi",
            playerErrorCode = null, refreshError = null, requests = emptyList(), timeline = timeline,
        )

        assertEquals(
            listOf(
                "+0 ms | http=403 track=audio",
                "+50 ms | 切换音频线路",
                "+250 ms | http=403 track=audio",
                "+350 ms | 重新获取播放地址",
                "+750 ms | 已恢复播放",
            ),
            report.lines().filter { it.startsWith("+") },
        )
        assertFalse("private-account" in report)
        assertFalse("http=404" in report)
    }

    @Test
    fun `copied report keeps request outcomes and excludes media URL and credentials`() {
        val audioUrl = "https://upos-hz-mirrorakam.akamaized.net/private-path/audio.m4s?sig=private-signature"
        val request = DataSpec.Builder()
            .setUri(Uri.parse(audioUrl))
            .setPosition(128)
            .setHttpRequestHeaders(mapOf("Cookie" to "private-cookie"))
            .build()
        val error = HttpDataSource.InvalidResponseCodeException(
            403,
            null,
            null,
            mapOf("Set-Cookie" to listOf("private-response-cookie")),
            request,
            "private-response-body".toByteArray(),
        ).apply {
            addSuppressed(BoundedCdnRangeFailure(416))
            addSuppressed(PlaybackTransportFailure(PlaybackTransportInfo(
                engine = "OkHttp", proxy = "DIRECT", protocol = "h2",
                host = "private-endpoint.example", status = 403, addressFamily = "IPv6",
            )))
        }
        val failure = requireNotNull(error.playbackHttpLoadFailure())
        val report = buildPlaybackNetworkReport(
            bvid = "BV1GJ411x7h7",
            cid = 137649199,
            quality = 80,
            networkType = "WiFi",
            playerErrorCode = "ERROR_CODE_IO_BAD_HTTP_STATUS",
            refreshError = VideoLoadError.ApiError(-403, "private-api-message"),
            requests = listOf(failure.describe(audioUrl = audioUrl)),
            apiTransport = PlaybackTransportInfo(
                engine = "OkHttp", proxy = "HTTP", protocol = "h2", host = "api.bilibili.com", status = 200,
            ),
        )

        assertTrue("http=403 track=audio range=open host=upos-hz-mirrorakam.akamaized.net" in report)
        assertTrue("boundedRetry=failed boundedHttp=416" in report)
        assertTrue("API code: -403" in report)
        assertTrue("proxy=HTTP protocol=h2 endpoint=api.bilibili.com http=200" in report)
        assertTrue("proxy=DIRECT protocol=h2 addressFamily=IPv6 endpoint=external http=403" in report)
        assertFalse("private-" in report)
        assertFalse("audio.m4s" in report)
    }
}
