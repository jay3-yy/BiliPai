package com.android.purebilibili.navigation3

import com.android.purebilibili.feature.settings.SettingsRootCategory
import kotlin.test.Test
import kotlin.test.assertEquals

class BiliPaiNavBackStackPolicyTest {

    @Test
    fun animationOpenedFromAppearance_returnsToAppearance() {
        val appearanceStack = listOf(
            BiliPaiNavKey.MainHost,
            BiliPaiNavKey.Settings,
            BiliPaiNavKey.AppearanceSettings,
        )
        val animationStack = pushBiliPaiNavKey(appearanceStack, BiliPaiNavKey.AnimationSettings)
        assertEquals(appearanceStack, popBiliPaiNavKey(animationStack))
    }

    @Test
    fun animationOpenedFromSearch_returnsToSearch() {
        val searchStack = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.SettingsSearch)
        assertEquals(
            searchStack,
            popBiliPaiNavKey(pushBiliPaiNavKey(searchStack, BiliPaiNavKey.AnimationSettings)),
        )
    }

    @Test
    fun initialBackStack_usesMainHostForMainApp() {
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            resolveInitialBiliPaiBackStack()
        )
    }

    @Test
    fun initialBackStack_opensPortraitFeedOnStartupWhenEnabled() {
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Story()),
            resolveInitialBiliPaiBackStack(openPortraitFeedOnStartup = true)
        )
    }

    @Test
    fun push_skipsDuplicateTopEntry() {
        val stack = listOf(BiliPaiNavKey.MainHost)

        assertEquals(stack, pushBiliPaiNavKey(stack, BiliPaiNavKey.MainHost))
    }

    @Test
    fun push_existingSearchPopsToItsUniqueBackStackInstance() {
        val stack = listOf(
            BiliPaiNavKey.MainHost,
            BiliPaiNavKey.Search(),
            BiliPaiNavKey.VideoDetail("BV1", sourceRoute = "search", openId = 1L),
        )

        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Search()),
            pushBiliPaiNavKey(stack, BiliPaiNavKey.Search()),
        )
    }

    @Test
    fun push_sameUpSpaceIgnoresTransientTargetVideoAndPopsVideoDetail() {
        val originalSpace = BiliPaiNavKey.Space(mid = 42L)
        val video = BiliPaiNavKey.VideoDetail(
            bvid = "BV1",
            sourceRoute = originalSpace.toLegacyRoute(),
            openId = 1L,
        )

        assertEquals(
            listOf(BiliPaiNavKey.MainHost, originalSpace),
            pushBiliPaiNavKey(
                currentStack = listOf(BiliPaiNavKey.MainHost, originalSpace, video),
                key = BiliPaiNavKey.Space(mid = 42L, targetBvid = "BV1"),
            ),
        )
    }

    @Test
    fun push_differentUpSpaceStillAppends() {
        val originalSpace = BiliPaiNavKey.Space(mid = 42L)
        val video = BiliPaiNavKey.VideoDetail("BV1", openId = 1L)
        val otherSpace = BiliPaiNavKey.Space(mid = 84L, targetBvid = "BV1")

        assertEquals(
            listOf(BiliPaiNavKey.MainHost, originalSpace, video, otherSpace),
            pushBiliPaiNavKey(
                currentStack = listOf(BiliPaiNavKey.MainHost, originalSpace, video),
                key = otherSpace,
            ),
        )
    }

    @Test
    fun push_distinctInstanceKeyStillAppends() {
        val first = BiliPaiNavKey.VideoDetail("BV1", sourceRoute = "search", openId = 1L)
        val second = first.copy(openId = 2L)

        assertEquals(
            listOf(BiliPaiNavKey.MainHost, first, second),
            pushBiliPaiNavKey(listOf(BiliPaiNavKey.MainHost, first), second),
        )
    }

    @Test
    fun push_liveAreaDetailReentryKeepsDistinctInstances() {
        // 回归：同一直播分区经同级 chips 互跳后再次进入时，openId 使每次 push 的
        // contentKey 实例唯一，避免 Miuix 抛出 Duplicate contentKey 崩溃。
        val first = BiliPaiNavKey.LiveAreaDetail(parentAreaId = 1, areaId = 145, title = "颜值", openId = 100L)
        val reentry = BiliPaiNavKey.LiveAreaDetail(parentAreaId = 1, areaId = 145, title = "颜值", openId = 101L)

        val stack = pushBiliPaiNavKey(listOf(BiliPaiNavKey.MainHost, first), reentry)

        assertEquals(listOf(BiliPaiNavKey.MainHost, first, reentry), stack)
    }

    @Test
    fun pop_keepsRootEntry() {
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popBiliPaiNavKey(listOf(BiliPaiNavKey.MainHost))
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popBiliPaiNavKey(listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.VideoDetail("BV1")))
        )
    }

    @Test
    fun popToRoot_dropsAllEntriesAboveMainHost() {
        // 「返回首页」按钮：[MainHost, Search, VideoDetail] → [MainHost]，
        // 让 popTransitionSpec 一次性播放横向过渡。
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popBiliPaiNavKeyToRoot(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.Search(),
                    BiliPaiNavKey.VideoDetail("BV1", sourceRoute = "search")
                )
            )
        )
    }

    @Test
    fun popToRoot_isIdempotentAtMainHost() {
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popBiliPaiNavKeyToRoot(listOf(BiliPaiNavKey.MainHost))
        )
    }

    @Test
    fun popToRoot_preservesNonMainHostRoot() {
        // Onboarding 流程或异常态：栈底不是 MainHost 时不应误删。
        val stack = listOf(BiliPaiNavKey.Onboarding, BiliPaiNavKey.VideoDetail("BV1"))

        assertEquals(stack, popBiliPaiNavKeyToRoot(stack))
    }

    @Test
    fun popToRoot_handlesEmptyStack() {
        assertEquals(emptyList(), popBiliPaiNavKeyToRoot(emptyList()))
    }

    @Test
    fun settingsSearch_reopeningPlaybackQualityReturnsToExistingPage() {
        val quality = BiliPaiNavKey.SettingsCategory(SettingsRootCategory.PLAYBACK_QUALITY)
        val original = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, quality)
        val searchStack = pushBiliPaiNavKey(original, BiliPaiNavKey.SettingsSearch)

        val result = pushOrReplaceSettingsCategoryNavKey(searchStack, quality)

        assertEquals(original, result)
        assertEquals(1, result.count { it == quality })
        assertEquals(listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings), popBiliPaiNavKey(result))
    }

    @Test
    fun settingsCategory_reusesBuriedPageBeforeAnyReplaceOrAppendBranch() {
        val quality = BiliPaiNavKey.SettingsCategory(SettingsRootCategory.PLAYBACK_QUALITY)
        val original = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, quality)
        val tails = listOf(
            listOf(BiliPaiNavKey.SettingsSearch, BiliPaiNavKey.SettingsCategory(SettingsRootCategory.SYSTEM_ABOUT)),
            listOf(BiliPaiNavKey.AppearanceSettings),
            listOf(BiliPaiNavKey.VideoDetail("BV1", openId = 1L)),
        )

        tails.forEach { tail ->
            val result = pushOrReplaceSettingsCategoryNavKey(original + tail, quality)
            assertEquals(original, result, "Reopening from $tail should return to the existing category")
            assertEquals(result.size, result.distinct().size)
        }
    }

    @Test
    fun settingsCategory_alreadyOnTopDoesNotAddOrRemovePages() {
        val quality = BiliPaiNavKey.SettingsCategory(SettingsRootCategory.PLAYBACK_QUALITY)
        val original = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, quality)

        assertEquals(original, pushOrReplaceSettingsCategoryNavKey(original, quality))
    }

    @Test
    fun settingsSearch_openingNewCategoryPreservesReturnToSearch() {
        val searchStack = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, BiliPaiNavKey.SettingsSearch)
        val quality = BiliPaiNavKey.SettingsCategory(SettingsRootCategory.PLAYBACK_QUALITY)

        val result = pushOrReplaceSettingsCategoryNavKey(searchStack, quality)

        assertEquals(searchStack + quality, result)
        assertEquals(searchStack, popBiliPaiNavKey(result))
    }

    @Test
    fun pushOrReplaceSettingsCategory_replacesSiblingCategory() {
        val a = BiliPaiNavKey.SettingsCategory(com.android.purebilibili.feature.settings.SettingsRootCategory.APPEARANCE_INTERACTION)
        val b = BiliPaiNavKey.SettingsCategory(com.android.purebilibili.feature.settings.SettingsRootCategory.CONTENT_PLAYBACK)
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, b),
            pushOrReplaceSettingsCategoryNavKey(listOf(BiliPaiNavKey.MainHost, a), b)
        )
    }

    @Test
    fun pushOrReplaceSettingsCategory_replacesDetailChainOnTabletSwitch() {
        val category = BiliPaiNavKey.SettingsCategory(
            com.android.purebilibili.feature.settings.SettingsRootCategory.CONTENT_PLAYBACK
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, category),
            pushOrReplaceSettingsCategoryNavKey(
                listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.AppearanceSettings),
                category,
            )
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, category),
            pushOrReplaceSettingsCategoryNavKey(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.SettingsCategory(
                        com.android.purebilibili.feature.settings.SettingsRootCategory.APPEARANCE_INTERACTION
                    ),
                    BiliPaiNavKey.AppearanceSettings,
                ),
                category,
            )
        )
    }

    @Test
    fun pushOrReplaceSettingsRootDestination_replacesDirectCategoryKeysOnTabletSwitch() {
        val initial = listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings)
        val afterAppearance = pushOrReplaceSettingsRootDestinationNavKey(
            initial,
            BiliPaiNavKey.AppearanceSettings,
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, BiliPaiNavKey.AppearanceSettings),
            afterAppearance,
        )
        val afterPlayback = pushOrReplaceSettingsRootDestinationNavKey(
            afterAppearance,
            BiliPaiNavKey.PlaybackSettings,
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, BiliPaiNavKey.PlaybackSettings),
            afterPlayback,
        )
        val afterNestedThenAnimation = pushOrReplaceSettingsRootDestinationNavKey(
            afterPlayback + BiliPaiNavKey.SettingsSection(com.android.purebilibili.feature.settings.SettingsDetail.Speed),
            BiliPaiNavKey.AnimationSettings,
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, BiliPaiNavKey.AnimationSettings),
            afterNestedThenAnimation,
        )
    }

    @Test
    fun pushOrReplaceSettingsCategory_pushesOnSettingsRoot() {
        val category = BiliPaiNavKey.SettingsCategory(
            com.android.purebilibili.feature.settings.SettingsRootCategory.SYSTEM_ABOUT
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings, category),
            pushOrReplaceSettingsCategoryNavKey(
                listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings),
                category,
            )
        )
    }

    @Test
    fun pushBiliPaiNavKey_prunesOldestIntermediateHeavyDetailEntriesBeyondLimit() {
        var stack: List<BiliPaiNavKey> = listOf(BiliPaiNavKey.MainHost)
        val totalPushes = MAX_RETAINED_HEAVY_DETAIL_ENTRIES + 3
        for (i in 1..totalPushes) {
            stack = pushBiliPaiNavKey(stack, BiliPaiNavKey.VideoDetail("BV$i", openId = i.toLong()))
        }
        assertEquals(BiliPaiNavKey.MainHost, stack.first())
        assertEquals(MAX_RETAINED_HEAVY_DETAIL_ENTRIES + 1, stack.size)
        assertEquals("BV$totalPushes", (stack.last() as BiliPaiNavKey.VideoDetail).bvid)
        assertEquals("BV4", (stack[1] as BiliPaiNavKey.VideoDetail).bvid)
    }

    @Test
    fun popAudioModeToNowPlayingBackStack_skipsIntermediateVideoDetailsAndReturnsToHost() {
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popAudioModeToNowPlayingBackStack(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.VideoDetail("BV1A", openId = 1L),
                    BiliPaiNavKey.AudioMode(sourceBvid = "BV1A", sourceCid = 100L),
                )
            )
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popAudioModeToNowPlayingBackStack(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.AudioMode(sourceBvid = "BV1A", sourceCid = 100L),
                )
            )
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popAudioModeToNowPlayingBackStack(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.VideoDetail("BV1A", openId = 1L),
                    BiliPaiNavKey.VideoDetail("BV1B", openId = 2L),
                    BiliPaiNavKey.AudioMode(sourceBvid = "BV1B", sourceCid = 200L),
                )
            )
        )
    }

    @Test
    fun popAudioModeToNowPlayingBackStack_preservesBrowsableSearchAndSkipsConflictingBottomBarPages() {
        assertEquals(
            listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Search()),
            popAudioModeToNowPlayingBackStack(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.Search(),
                    BiliPaiNavKey.VideoDetail("BV1A", openId = 1L),
                    BiliPaiNavKey.AudioMode(sourceBvid = "BV1A", sourceCid = 100L),
                )
            )
        )
        assertEquals(
            listOf(BiliPaiNavKey.MainHost),
            popAudioModeToNowPlayingBackStack(
                listOf(
                    BiliPaiNavKey.MainHost,
                    BiliPaiNavKey.DynamicDetail("12345"),
                    BiliPaiNavKey.VideoDetail("BV1A", openId = 1L),
                    BiliPaiNavKey.AudioMode(sourceBvid = "BV1A", sourceCid = 100L),
                )
            )
        )
    }

    @Test
    fun popAudioModeToNowPlayingBackStack_returnsDetachedCopySafeForClearAndAddAll() {
        val mutableStack = mutableListOf<BiliPaiNavKey>(
            BiliPaiNavKey.MainHost,
            BiliPaiNavKey.VideoDetail("BV1A", openId = 1L),
            BiliPaiNavKey.AudioMode(sourceBvid = "BV1A", sourceCid = 100L),
        )
        val replacement = popAudioModeToNowPlayingBackStack(mutableStack)
        mutableStack.clear()
        mutableStack.addAll(replacement)
        assertEquals(listOf<BiliPaiNavKey>(BiliPaiNavKey.MainHost), mutableStack.toList())
    }
}
