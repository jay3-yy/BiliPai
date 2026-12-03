package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.Page
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoLoadPolicyTest {

    @Test
    fun `initial low quality targets do not probe premium tiers`() {
        assertEquals(32, resolveInitialStartQuality(32))
        assertEquals(16, resolveInitialStartQuality(16))
        assertEquals(129, resolveInitialStartQuality(64))
        assertEquals(129, resolveInitialStartQuality(129))
        assertEquals(129, resolveInitialStartQuality(null))
        assertEquals(129, resolveInitialStartQuality(-1))
    }

    @Test
    fun `risk response includes code zero voucher and explicit risk errors`() {
        assertTrue(isPlayUrlRiskControlResponse(0, hasVoucher = true))
        listOf(-351, -352, -412).forEach { code ->
            assertTrue(isPlayUrlRiskControlResponse(code, hasVoucher = false))
        }
        assertFalse(isPlayUrlRiskControlResponse(0, hasVoucher = false))
        assertFalse(isPlayUrlRiskControlResponse(-101, hasVoucher = false))
    }


    @Test
    fun `resolveVideoInfoLookup prefers bv id`() {
        val input = resolveVideoInfoLookupInput(rawBvid = " BV1xx411c7mD ", aid = 0L)

        assertEquals(VideoInfoLookupInput(bvid = "BV1xx411c7mD", aid = 0L), input)
    }

    @Test
    fun `resolveVideoInfoLookup parses av id when aid missing`() {
        val input = resolveVideoInfoLookupInput(rawBvid = "av1129813966", aid = 0L)

        assertEquals(VideoInfoLookupInput(bvid = "", aid = 1129813966L), input)
    }

    @Test
    fun `resolveVideoInfoLookup parses bare numeric id when aid missing`() {
        val input = resolveVideoInfoLookupInput(rawBvid = "1129813966", aid = 0L)

        assertEquals(VideoInfoLookupInput(bvid = "", aid = 1129813966L), input)
    }

    @Test
    fun `resolveVideoInfoLookup falls back to explicit aid`() {
        val input = resolveVideoInfoLookupInput(rawBvid = "", aid = 1756441068L)

        assertEquals(VideoInfoLookupInput(bvid = "", aid = 1756441068L), input)
    }

    @Test
    fun `shouldSkipPlayUrlCache only skips non default audio language`() {
        assertFalse(
            shouldSkipPlayUrlCache(
                isAutoHighestQuality = true,
                isVip = true,
                audioLang = null
            )
        )
        assertTrue(
            shouldSkipPlayUrlCache(
                isAutoHighestQuality = true,
                isVip = true,
                audioLang = "ai-zh"
            )
        )
    }

    @Test
    fun `failed web requests never walk quality tiers or retry empty payloads`() {
        listOf(129, 127, 126, 125, 120, 116, 112, 100, 80, 64, 32).forEach { quality ->
            assertEquals(listOf(quality), buildDashAttemptQualities(quality))
            assertEquals(listOf(0L), resolveDashRetryDelays(quality, isPrimaryAttempt = true))
            assertFalse(shouldRetryOnlyTransientEmptyDashResponse(quality, isPrimaryAttempt = true))
        }
    }

    @Test
    fun `shouldRetryDashTrackRecovery retries when api advertises 1080p but first dash payload is capped at 720p`() {
        assertTrue(
            shouldRetryDashTrackRecovery(
                targetQn = 80,
                returnedQuality = 64,
                acceptQualities = listOf(80, 64, 32),
                dashVideoIds = listOf(64, 32)
            )
        )
    }

    @Test
    fun `shouldRetryDashTrackRecovery skips retry when target quality track already exists`() {
        assertFalse(
            shouldRetryDashTrackRecovery(
                targetQn = 80,
                returnedQuality = 80,
                acceptQualities = listOf(80, 64, 32),
                dashVideoIds = listOf(80, 64, 32)
            )
        )
    }

    @Test
    fun `shouldRetryDashTrackRecovery skips retry when api never advertised target quality`() {
        assertFalse(
            shouldRetryDashTrackRecovery(
                targetQn = 80,
                returnedQuality = 64,
                acceptQualities = listOf(64, 32),
                dashVideoIds = listOf(64, 32)
            )
        )
    }

    @Test
    fun `buildStartQualityDecisionSummary includes auth and quality context`() {
        assertEquals(
            "PLAY_DIAG start_quality bvid=BV1TEST12345 cid=9527 userSetting=116 start=116 autoHighest=false isLoggedIn=true isVip=false auto1080p=true audioLang=default",
            buildStartQualityDecisionSummary(
                bvid = "BV1TEST12345",
                cid = 9527L,
                userSettingQuality = 116,
                startQuality = 116,
                isAutoHighestQuality = false,
                isLoggedIn = true,
                isVip = false,
                auto1080pEnabled = true,
                audioLang = null
            )
        )
    }

    @Test
    fun `buildPlayUrlFetchSummary includes source result and advertised tracks`() {
        assertEquals(
            "PLAY_DIAG fetch_result bvid=BV1TEST12345 cid=9527 source=DASH requested=80 returned=64 accept=[80, 64, 32] dash=[64, 32] hasDurl=false isLoggedIn=true isVip=false audioLang=default",
            buildPlayUrlFetchSummary(
                bvid = "BV1TEST12345",
                cid = 9527L,
                source = PlayUrlSource.DASH,
                requestedQuality = 80,
                returnedQuality = 64,
                acceptQualities = listOf(80, 64, 32),
                dashVideoIds = listOf(64, 32),
                hasDurl = false,
                isLoggedIn = true,
                isVip = false,
                audioLang = null
            )
        )
    }

    @Test
    fun `shouldCallAccessTokenApi respects cooldown`() {
        val now = 1_000L
        assertFalse(shouldCallAccessTokenApi(nowMs = now, cooldownUntilMs = 2_000L, hasAccessToken = true))
        assertTrue(shouldCallAccessTokenApi(nowMs = now, cooldownUntilMs = 500L, hasAccessToken = true))
        assertFalse(shouldCallAccessTokenApi(nowMs = now, cooldownUntilMs = 500L, hasAccessToken = false))
    }

    @Test
    fun `shouldTryAppApiForTargetQuality stays disabled for BiliPai parity playback strategy`() {
        assertFalse(shouldTryAppApiForTargetQuality(targetQn = 80, hasSessionCookie = false))
        assertFalse(shouldTryAppApiForTargetQuality(targetQn = 80, hasSessionCookie = true))
        assertFalse(shouldTryAppApiForTargetQuality(64))
        assertFalse(shouldTryAppApiForTargetQuality(112))
        assertFalse(shouldTryAppApiForTargetQuality(120))
        assertFalse(
            shouldTryAppApiForTargetQuality(
                targetQn = 64,
                hasSessionCookie = true,
                directedTrafficMode = true
            )
        )
    }

    @Test
    fun `shouldAcceptAppApiResultForTargetQuality keeps downgraded playable 1080 response for startup recovery`() {
        assertTrue(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.INITIAL,
                targetQn = 80,
                returnedQuality = 64,
                dashVideoIds = listOf(64, 32)
            )
        )
    }

    @Test
    fun `playback transition accepts another playable tier when next part lacks current quality`() {
        assertTrue(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.PLAYBACK_TRANSITION,
                targetQn = 125,
                returnedQuality = 120,
                dashVideoIds = listOf(126, 120, 116, 80)
            )
        )
    }

    @Test
    fun `shouldCachePlayUrlResult rejects downgraded high quality startup result`() {
        assertFalse(
            shouldCachePlayUrlResult(
                source = PlayUrlSource.DASH,
                audioLang = null,
                requestedQuality = 80,
                returnedQuality = 32,
                dashVideoIds = listOf(32)
            )
        )
        assertTrue(
            shouldCachePlayUrlResult(
                source = PlayUrlSource.DASH,
                audioLang = null,
                requestedQuality = 80,
                returnedQuality = 64,
                dashVideoIds = listOf(80, 64, 32)
            )
        )
    }

    @Test
    fun `shouldEnableDirectedTrafficMode only when enabled on mobile network`() {
        assertTrue(
            shouldEnableDirectedTrafficMode(
                directedTrafficEnabled = true,
                isOnMobileData = true
            )
        )
        assertFalse(
            shouldEnableDirectedTrafficMode(
                directedTrafficEnabled = true,
                isOnMobileData = false
            )
        )
        assertFalse(
            shouldEnableDirectedTrafficMode(
                directedTrafficEnabled = false,
                isOnMobileData = true
            )
        )
    }

    @Test
    fun `directed traffic never changes the web request platform`() {
        val overrides = buildDirectedTrafficWbiOverrides(
            directedTrafficEnabled = true,
            isOnMobileData = true
        )
        assertTrue(overrides.isEmpty())

        assertTrue(
            buildDirectedTrafficWbiOverrides(
                directedTrafficEnabled = false,
                isOnMobileData = true
            ).isEmpty()
        )
    }

    @Test
    fun `buildPlayUrlWbiBaseParams omits try look by default for logged in parity`() {
        val params = buildPlayUrlWbiBaseParams(
            bvid = "BV1TEST12345",
            cid = 9527L,
            qn = 80,
            audioLang = "ja"
        )

        assertEquals("BV1TEST12345", params["bvid"])
        assertEquals("9527", params["cid"])
        assertEquals("80", params["qn"])
        assertEquals("4048", params["fnval"])
        assertEquals("1", params["fourk"])
        assertEquals("1", params["voice_balance"])
        assertEquals("pre-load", params["gaia_source"])
        assertEquals("true", params["isGaiaAvoided"])
        assertEquals("1315873", params["web_location"])
        assertEquals("[]", params["dm_img_list"])
        assertTrue(params["dm_img_str"].orEmpty().isNotBlank())
        assertTrue(params["dm_cover_img_str"].orEmpty().isNotBlank())
        assertEquals("{\"ds\":[],\"wh\":[0,0,0],\"of\":[0,0,0]}", params["dm_img_inter"])
        assertEquals("ja", params["cur_language"])
        assertFalse(params.containsKey("try_look"))
        assertFalse(params.containsKey("session"))
        assertFalse(params.containsKey("high_quality"))
        assertFalse(params.containsKey("platform"))
    }

    @Test
    fun `buildPlayUrlWbiBaseParams includes try look only when explicitly requested`() {
        val params = buildPlayUrlWbiBaseParams(
            bvid = "BV1TEST12345",
            cid = 9527L,
            qn = 80,
            tryLook = true
        )

        assertEquals("1", params["try_look"])
    }

    @Test
    fun `shouldRequestPlayUrlTryLook only enables guest preview 1080 mode`() {
        assertFalse(
            shouldRequestPlayUrlTryLook(
                isLoggedIn = true,
                auto1080pEnabled = true
            )
        )
        assertTrue(
            shouldRequestPlayUrlTryLook(
                isLoggedIn = false,
                auto1080pEnabled = true
            )
        )
        assertFalse(
            shouldRequestPlayUrlTryLook(
                isLoggedIn = false,
                auto1080pEnabled = false
            )
        )
    }

    @Test
    fun `logged in playback stays on one web authorization path`() {
        assertEquals(
            listOf(PlayUrlSource.DASH),
            buildLoggedInPlaybackFallbackOrder()
        )
    }

    @Test
    fun `guest playback stays on one web request path`() {
        assertEquals(
            listOf(PlayUrlSource.DASH),
            buildGuestPlaybackFallbackOrder()
        )
    }

    @Test
    fun `shouldAcceptAppApiResultForTargetQuality rejects downgraded high quality response for explicit selection`() {
        assertFalse(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.EXPLICIT,
                targetQn = 120,
                returnedQuality = 80,
                dashVideoIds = listOf(80, 64)
            )
        )
    }

    @Test
    fun `explicit 4K does not trust response quality without exact playable dash track`() {
        assertFalse(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.EXPLICIT,
                targetQn = 120,
                returnedQuality = 120,
                dashVideoIds = listOf(116, 112, 80)
            )
        )
    }

    @Test
    fun `shouldAcceptAppApiResultForTargetQuality accepts when target exists in dash list`() {
        assertTrue(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.EXPLICIT,
                targetQn = 120,
                returnedQuality = 80,
                dashVideoIds = listOf(120, 80, 64)
            )
        )
    }

    @Test
    fun `resolveVideoPlaybackAuthState requires session cookie for web playurl auth`() {
        assertTrue(resolveVideoPlaybackAuthState(hasSessionCookie = true, hasAccessToken = false))
        assertFalse(resolveVideoPlaybackAuthState(hasSessionCookie = false, hasAccessToken = true))
        assertFalse(resolveVideoPlaybackAuthState(hasSessionCookie = false, hasAccessToken = false))
    }

    @Test
    fun `resolveRequestedVideoCid prefers valid request cid`() {
        val cid = resolveRequestedVideoCid(
            requestCid = 22L,
            infoCid = 11L,
            pages = listOf(Page(cid = 11L), Page(cid = 22L))
        )

        assertEquals(22L, cid)
    }

    @Test
    fun `resolveRequestedVideoCid falls back to info cid when request cid missing in pages`() {
        val cid = resolveRequestedVideoCid(
            requestCid = 33L,
            infoCid = 11L,
            pages = listOf(Page(cid = 11L), Page(cid = 22L))
        )

        assertEquals(11L, cid)
    }

    @Test
    fun `resolveRequestedVideoCid accepts request cid when pages absent`() {
        val cid = resolveRequestedVideoCid(
            requestCid = 33L,
            infoCid = 11L,
            pages = emptyList()
        )

        assertEquals(33L, cid)
    }

    @Test
    fun `buildGuestFallbackQualities prefers 80 before 64`() {
        assertEquals(listOf(80, 64, 32), buildGuestFallbackQualities())
    }

    @Test
    fun `shouldCachePlayUrlResult skips guest source`() {
        assertFalse(shouldCachePlayUrlResult(PlayUrlSource.GUEST, audioLang = null))
        assertTrue(shouldCachePlayUrlResult(PlayUrlSource.DASH, audioLang = null))
        assertFalse(shouldCachePlayUrlResult(PlayUrlSource.DASH, audioLang = "en"))
    }

    @Test
    fun `shouldFetchCommentEmoteMapOnVideoLoad keeps first frame path lean`() {
        assertFalse(shouldFetchCommentEmoteMapOnVideoLoad())
    }

    @Test
    fun `shouldRefreshVipStatusOnVideoLoad keeps first frame path lean`() {
        assertFalse(shouldRefreshVipStatusOnVideoLoad())
    }

    @Test
    fun `exact premium track must have a playable url`() {
        assertFalse(
            hasExactPlayableRequestedTrack(
                requestedTargetQn = 125,
                dashVideos = listOf(
                    DashVideo(id = 125),
                    DashVideo(id = 120, baseUrl = "https://example.com/sdr.m4s")
                )
            )
        )
        assertTrue(
            hasExactPlayableRequestedTrack(
                requestedTargetQn = 125,
                dashVideos = listOf(
                    DashVideo(id = 125, backupUrl = listOf("https://example.com/hdr.m4s"))
                )
            )
        )
    }

    @Test
    fun `only explicit premium requests use strict quality lookup`() {
        assertTrue(isStrictPremiumQualityRequest(PlayUrlRequestKind.EXPLICIT, 125))
        assertTrue(isStrictPremiumQualityRequest(PlayUrlRequestKind.EXPLICIT, 126))
        assertTrue(isStrictPremiumQualityRequest(PlayUrlRequestKind.EXPLICIT, 127))
        assertTrue(isStrictPremiumQualityRequest(PlayUrlRequestKind.EXPLICIT, 120))
        assertTrue(isStrictPremiumQualityRequest(PlayUrlRequestKind.EXPLICIT, 100))
        assertTrue(isStrictPremiumQualityRequest(PlayUrlRequestKind.EXPLICIT, 129))
        assertFalse(isStrictPremiumQualityRequest(PlayUrlRequestKind.INITIAL, 125))
    }

    @Test
    fun `explicit premium result requires the exact playable dash track`() {
        assertFalse(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.EXPLICIT,
                targetQn = 125,
                returnedQuality = 125,
                dashVideoIds = listOf(120, 80)
            )
        )
        assertTrue(
            shouldAcceptAppApiResultForTargetQuality(
                requestKind = PlayUrlRequestKind.EXPLICIT,
                targetQn = 125,
                returnedQuality = 120,
                dashVideoIds = listOf(125, 120)
            )
        )
    }

    @Test
    fun `HDR auto upgrade requires an eligible untouched playback`() {
        val eligible = shouldScheduleHdrAutoUpgrade(
            isInitialRequest = true,
            isAutoHighestQuality = true,
            isVip = true,
            isMobileData = false,
            hasAccessToken = true,
            initialQuality = 120,
            userHasExplicitQualitySelection = false,
            upgradeAlreadyAttempted = false
        )
        val alreadyHasHdr = shouldScheduleHdrAutoUpgrade(
            isInitialRequest = true,
            isAutoHighestQuality = true,
            isVip = true,
            isMobileData = false,
            hasAccessToken = true,
            initialQuality = 125,
            userHasExplicitQualitySelection = false,
            upgradeAlreadyAttempted = false
        )
        val explicitlySelected = shouldScheduleHdrAutoUpgrade(
            isInitialRequest = true,
            isAutoHighestQuality = true,
            isVip = true,
            isMobileData = false,
            hasAccessToken = true,
            initialQuality = 120,
            userHasExplicitQualitySelection = true,
            upgradeAlreadyAttempted = false
        )

        val sdrOnlyDevice = shouldScheduleHdrAutoUpgrade(
            isInitialRequest = true,
            isAutoHighestQuality = true,
            isVip = true,
            isMobileData = false,
            hasAccessToken = true,
            initialQuality = 120,
            userHasExplicitQualitySelection = false,
            upgradeAlreadyAttempted = false,
            isHdrSupported = false,
            isDolbyVisionSupported = false,
        )

        assertTrue(eligible)
        assertFalse(alreadyHasHdr)
        assertFalse(explicitlySelected)
        assertFalse(sdrOnlyDevice)
    }

    @Test
    fun `HDR upgrade retains lower candidates when the highest tier is unavailable`() {
        val advertisedQualities = listOf(129, 126, 125, 120)
        assertEquals(listOf(129, 126, 125), resolveHdrAutoUpgradeCandidates(advertisedQualities, true, true))
        assertEquals(listOf(129, 125), resolveHdrAutoUpgradeCandidates(advertisedQualities, true, false))
        assertEquals(listOf(126), resolveHdrAutoUpgradeCandidates(advertisedQualities, false, true))
        assertEquals(emptyList(), resolveHdrAutoUpgradeCandidates(advertisedQualities, false, false))
        assertEquals(listOf(125), resolveHdrAutoUpgradeCandidates(listOf(120, 80), true, false))
    }

    @Test
    fun `premium upgrade selection must keep the exact requested quality`() {
        assertTrue(isExactRequestedQualitySelected(requestedTargetQn = 125, actualQuality = 125))
        assertFalse(isExactRequestedQualitySelected(requestedTargetQn = 125, actualQuality = 120))
    }

    @Test
    fun `shouldFetchInteractionStatusOnVideoLoad keeps first frame path lean`() {
        assertFalse(shouldFetchInteractionStatusOnVideoLoad())
    }
}
