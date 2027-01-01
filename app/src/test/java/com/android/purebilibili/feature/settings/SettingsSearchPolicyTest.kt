package com.android.purebilibili.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsSearchPolicyTest {

    @Test
    fun realtimeDataQueriesFindPlaybackInformationControl() {
        listOf("实时数据", "关闭实时数据", "隐藏实时数据").forEach { query ->
            val result = resolveSettingsSearchResults(query).first()

            assertEquals("playback.player_insight_mode", result.settingId)
            assertEquals("显示播放信息", result.title)
            assertEquals(SettingsSearchFocusIds.PLAYBACK_DEBUG, result.focusId)
            assertEquals(SettingsRootCategory.PLAYER_DIAGNOSTICS, result.page)
        }
    }

    @Test
    fun dynamicCommentPreviewTitleAndAliasesOpenHomeCategory() {
        listOf("显示动态评论提示", "动态评论摘要", "动态评论预览", "相关评论").forEach { query ->
            val result = resolveSettingsSearchResults(query)
                .first { it.settingId == "home.dynamic_comment_preview_visible" }

            assertEquals(SettingsSearchTarget.HOME_FEED, result.target)
            assertEquals(SettingsRootCategory.HOME_RECOMMENDATION, result.page)
            assertEquals("home_options", result.focusId)
            assertEquals(
                com.android.purebilibili.navigation3.BiliPaiNavKey.SettingsCategory(SettingsRootCategory.HOME_RECOMMENDATION),
                resolveSettingsSearchNavigation(result),
            )
        }
    }

    @Test
    fun blankQuery_returnsEmptyList() {
        val results = resolveSettingsSearchResults("   ")

        assertTrue(results.isEmpty())
    }

    @Test
    fun commentSortBlurToggleIsSearchableByTitleAndSkeletonAlias() {
        listOf("评论区切换模糊动画", "评论区模糊", "评论骨架屏").forEach { query ->
            val result = resolveSettingsSearchResults(query)
                .first { it.settingId == "animation.comment_sort_blur_enabled" }

            assertEquals(SettingsSearchTarget.ANIMATION, result.target)
            assertEquals("animation_page", result.focusId)
        }
    }

    @Test
    fun queryByChineseKeyword_hitsExpectedSetting() {
        val results = resolveSettingsSearchResults("缓存")

        assertTrue(results.any { it.target == SettingsSearchTarget.CLEAR_CACHE })
    }

    @Test
    fun personalizationSwitchRemainsSearchable() {
        assertEquals(
            SettingsSearchTarget.PRIVACY_PERMISSION,
            resolveSettingsSearchResults("个性化搜索推荐").firstOrNull()?.target
        )
    }

    @Test
    fun queryByMessageNotificationTitleOrAlias_hitsMessageNotificationSetting() {
        val byTitle = resolveSettingsSearchResults("消息通知")
        val byAlias = resolveSettingsSearchResults("后台消息")

        assertEquals(
            SettingsSearchTarget.MESSAGE_NOTIFICATION,
            byTitle.firstOrNull()?.target
        )
        assertEquals(
            SettingsSearchTarget.MESSAGE_NOTIFICATION,
            byAlias.firstOrNull()?.target
        )
    }

    @Test
    fun naturalLanguageQueryContainingSettingName_hitsExpectedSetting() {
        val results = resolveSettingsSearchResults("怎么清除应用缓存释放空间")

        assertEquals(SettingsSearchTarget.CLEAR_CACHE, results.firstOrNull()?.target)
    }

    @Test
    fun queryByEnglishAlias_isCaseInsensitive() {
        val results = resolveSettingsSearchResults("gItHuB")

        assertTrue(results.any { it.target == SettingsSearchTarget.OPEN_SOURCE_HOME })
    }

    @Test
    fun prefixMatch_ranksBeforeGenericContains() {
        val results = resolveSettingsSearchResults("检查")

        assertEquals(SettingsSearchTarget.CHECK_UPDATE, results.firstOrNull()?.target)
    }

    @Test
    fun limit_isRespected() {
        val results = resolveSettingsSearchResults("设", maxResults = 3)

        assertEquals(3, results.size)
    }

    @Test
    fun queryByShareKeyword_hitsSettingsShareEntry() {
        val results = resolveSettingsSearchResults("导入")

        assertTrue(results.any { it.target == SettingsSearchTarget.SETTINGS_SHARE })
    }

    @Test
    fun queryByGlassKeyword_hitsAnimationOrAppearanceEntry() {
        val results = resolveSettingsSearchResults("玻璃")

        assertTrue(results.any { it.target == SettingsSearchTarget.ANIMATION || it.target == SettingsSearchTarget.APPEARANCE })
    }

    @Test
    fun separateCardEffectsSearchIntoHomeSettings() {
        val glass = resolveSettingsSearchResults("卡片毛玻璃")
        val tint = resolveSettingsSearchResults("卡片动态取色")

        assertEquals(SettingsSearchTarget.HOME_FEED, glass.firstOrNull()?.target)
        assertEquals(SettingsSearchTarget.HOME_FEED, tint.firstOrNull()?.target)
    }

    @Test
    fun queryByUpBadgeKeyword_hitsHomeEntry() {
        val results = resolveSettingsSearchResults("UP主标识")

        assertTrue(results.any { it.target == SettingsSearchTarget.HOME_FEED })
    }

    @Test
    fun queryByHomeFeedCardWidth_hitsHomeEntry() {
        val results = resolveSettingsSearchResults("推荐流卡片宽度")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.HOME_FEED &&
                    it.focusId == SettingsSearchFocusIds.HOME_OVERVIEW
            }
        )
    }

    @Test
    fun queryByRetiredHomeGlassBadges_returnsNoSettingsResult() {
        val results = resolveSettingsSearchResults("封面玻璃样式") +
            resolveSettingsSearchResults("信息区玻璃样式")

        assertTrue(
            results.none {
                it.target == SettingsSearchTarget.HOME_FEED &&
                    it.focusId == SettingsSearchFocusIds.HOME_OVERVIEW
            }
        )
    }

    @Test
    fun queryByMd3Alias_hitsAppearanceEntry() {
        val results = resolveSettingsSearchResults("md3")

        assertTrue(results.any { it.target == SettingsSearchTarget.APPEARANCE })
    }

    @Test
    fun queryByCustomMd3Color_focusesAppearanceThemeSection() {
        val results = resolveSettingsSearchResults("自定义md3颜色")

        assertEquals("自定义主题颜色", results.firstOrNull()?.title)
        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.APPEARANCE &&
                    it.focusId == "appearance_theme_color"
            }
        )
    }

    @Test
    fun queryByAndroidNativeLiquidGlass_focusesAnimationGlassSection() {
        val result = resolveSettingsSearchResults("安卓原生液态玻璃").firstOrNull()

        assertEquals(SettingsSearchTarget.ANIMATION, result?.target)
        assertEquals("animation_glass", result?.focusId)
    }

    @Test
    fun queryByRefreshRate_focusesAppearanceDisplayMode() {
        val result = resolveSettingsSearchResults("刷新率").firstOrNull()

        assertEquals("屏幕刷新率", result?.title)
        assertEquals(SettingsSearchTarget.APPEARANCE, result?.target)
        assertEquals("appearance_screen", result?.focusId)
    }

    @Test
    fun queryByClearBottomBarGlass_noLongerFocusesBottomBarPreset() {
        val results = resolveSettingsSearchResults("通透玻璃")

        assertTrue(
            results.none {
                it.target == SettingsSearchTarget.ANIMATION &&
                    it.focusId == SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS
            }
        )
    }

    @Test
    fun queryByBottomBarLiquidGlass_focusesGlobalAppearanceEntry() {
        val result = resolveSettingsSearchResults("底栏液态玻璃").firstOrNull()

        assertEquals(SettingsSearchTarget.ANIMATION, result?.target)
        assertEquals("animation_glass", result?.focusId)
    }

    @Test
    fun queryByTopDockLiquidGlass_focusesGlobalAppearanceEntry() {
        val result = resolveSettingsSearchResults("顶部dock栏液态玻璃").firstOrNull()

        assertEquals(SettingsSearchTarget.ANIMATION, result?.target)
        assertEquals("animation_glass", result?.focusId)
    }

    @Test
    fun queryByHomeSearchLiquidGlass_focusesGlobalAppearanceEntry() {
        val result = resolveSettingsSearchResults("首页搜索框液态玻璃").firstOrNull()

        assertEquals(SettingsSearchTarget.ANIMATION, result?.target)
        assertEquals("animation_glass", result?.focusId)
    }

    @Test
    fun queryByOldBackdropNativeName_returnsNoSettingsResult() {
        val legacyQuery = listOf("Back", "drop", " 原生").joinToString("")
        val results = resolveSettingsSearchResults(legacyQuery)

        assertTrue(results.none { it.target == SettingsSearchTarget.ANIMATION })
    }

    @Test
    fun queryByPinyin_hitsChineseAlias() {
        val results = resolveSettingsSearchResults("waiguan")

        assertTrue(results.any { it.target == SettingsSearchTarget.APPEARANCE })
    }

    @Test
    fun queryByRemovedBackPreview_noLongerHitsSettingsEntry() {
        val results = resolveSettingsSearchResults("预测性返回")

        assertTrue(results.none { it.target == SettingsSearchTarget.ANIMATION })
    }

    @Test
    fun queryByRemovedBackPreviewAlias_noLongerHitsSettingsEntry() {
        val results = resolveSettingsSearchResults("预测性返回预览")

        assertTrue(results.none { it.target == SettingsSearchTarget.ANIMATION })
    }

    @Test
    fun queryByPictureInPicture_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("画中画")

        assertTrue(results.any { it.target == SettingsSearchTarget.PLAYBACK })
    }

    @Test
    fun queryByPlayedVideoLocatePrompt_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("刚刚看过")

        assertTrue(results.any { it.target == SettingsSearchTarget.PLAYBACK })
    }

    @Test
    fun queryByAttentionDanmaku_hitsPlaybackInteractionEntry() {
        val results = resolveSettingsSearchResults("关注点赞弹幕")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_COMMENTS
            }
        )
    }

    @Test
    fun queryByDisableEntryAutoplay_hitsPlaybackInteractionEntry() {
        val results = resolveSettingsSearchResults("进入视频不要自动播放")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_INTERACTION
            }
        )
    }

    @Test
    fun queryByVideoInfoDefaultExpanded_hitsPlaybackInteractionEntry() {
        val results = resolveSettingsSearchResults("默认展开视频简介")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_COMMENTS
            }
        )
    }

    @Test
    fun queryByVideoNote_hitsPlaybackInteractionEntry() {
        val results = resolveSettingsSearchResults("默认折叠视频笔记")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_COMMENTS
            }
        )
    }

    @Test
    fun queryBySubReply_hitsPlaybackFullscreenEntry() {
        val results = resolveSettingsSearchResults("楼中楼")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            }
        )
    }

    @Test
    fun queryByDoubleTapSeek_hitsPlaybackInteractionEntry() {
        val results = resolveSettingsSearchResults("取消双击跳转")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_INTERACTION
            }
        )
    }

    @Test
    fun queryByAutoRotate_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("自动横竖屏")

        assertTrue(results.any { it.target == SettingsSearchTarget.PLAYBACK })
    }

    @Test
    fun queryByHideVideoPageStatusBar_hitsPlaybackFullscreenEntry() {
        val results = resolveSettingsSearchResults("播放页隐藏状态栏")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            }
        )
    }

    @Test
    fun queryByTabletCommentPanelWidth_hitsPlaybackFullscreenEntry() {
        val results = resolveSettingsSearchResults("平板评论区宽度")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            }
        )
    }

    @Test
    fun queryByCommentFraudDetection_hitsPlaybackFullscreenEntry() {
        val results = resolveSettingsSearchResults("发评反诈")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            }
        )
    }

    @Test
    fun queryByCommentDecorations_hitsPlaybackFullscreenEntry() {
        val results = resolveSettingsSearchResults("个性装扮")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            }
        )
    }

    @Test
    fun queryByCommentCollapsedPreviewLimit_hitsPlaybackFullscreenEntry() {
        val results = resolveSettingsSearchResults("评论折叠数量")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            }
        )
    }

    @Test
    fun queryByImagePreviewLongPressSave_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("图片长按保存")

        assertTrue(results.any { it.target == SettingsSearchTarget.PLAYBACK })
    }

    @Test
    fun queryByImageSaveLocation_hitsImageSavePathEntry() {
        val results = resolveSettingsSearchResults("图片保存位置")

        assertTrue(results.any { it.target == SettingsSearchTarget.IMAGE_SAVE_PATH })
    }

    @Test
    fun queryByAppScreenshotGesture_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("应用内干净截图")

        assertTrue(results.any { it.target == SettingsSearchTarget.FULLSCREEN_GESTURE })
    }

    @Test
    fun queryByRegionScreenshot_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("手选区域")

        assertTrue(results.any { it.target == SettingsSearchTarget.FULLSCREEN_GESTURE })
    }

    @Test
    fun queryByQualityDowngradeDialog_hitsPlaybackEntry() {
        val results = resolveSettingsSearchResults("仅弹窗一次")

        assertTrue(results.any { it.target == SettingsSearchTarget.DIAGNOSTICS })
    }

    @Test
    fun sceneQueries_hitDedicatedRootEntries() {
        assertTrue(resolveSettingsSearchResults("顶部标签").any { it.target == SettingsSearchTarget.NAVIGATION })
        assertTrue(resolveSettingsSearchResults("首页壁纸").any { it.target == SettingsSearchTarget.HOME_FEED })
        assertTrue(resolveSettingsSearchResults("评论装扮").any { it.target == SettingsSearchTarget.INTERACTION_COMMENT })
        assertTrue(resolveSettingsSearchResults("IP属地").any { it.settingId == "playback.comment_ip_location_enabled" })
        assertTrue(resolveSettingsSearchResults("显示性别").any { it.settingId == "playback.comment_sex_enabled" })
        assertTrue(resolveSettingsSearchResults("WebDAV").any { it.target == SettingsSearchTarget.DATA_BACKUP })
    }

    @Test
    fun queryByAutoCheckUpdate_hitsCheckUpdateEntry() {
        val results = resolveSettingsSearchResults("自动检查更新")

        assertTrue(results.any { it.target == SettingsSearchTarget.CHECK_UPDATE })
    }

    @Test
    fun queryByBottomBar_hitsBottomBarSettingsEntry() {
        assertTrue(resolveSettingsSearchResults("底栏").any { it.target == SettingsSearchTarget.BOTTOM_BAR })
    }

    @Test
    fun queryByHomeTopRightMessage_hitsTopTabManagementEntry() {
        val first = resolveSettingsSearchResults("首页右上角消息").firstOrNull()

        assertEquals(SettingsSearchTarget.BOTTOM_BAR, first?.target)
        assertEquals(SettingsSearchFocusIds.BOTTOM_BAR_TOP_TABS, first?.focusId)
    }

    @Test
    fun queryBySidebarNavigation_hitsNavigationSettingsEntry() {
        val result = resolveSettingsSearchResults("侧边导航栏").firstOrNull {
            it.target == SettingsSearchTarget.BOTTOM_BAR &&
                it.focusId == SettingsSearchFocusIds.BOTTOM_BAR_TABLET
        }

        assertEquals("平板侧边导航栏", result?.title)
        assertEquals("导航设置", result?.section)
    }
    @Test
    fun allRestoredCommentSettingsHaveConcreteSearchDestinations() {
        val restored = settingsItemDirectory.filter { it.page == SettingsRootCategory.COMMENTS_CONTENT }
        assertEquals(17, restored.size)
        restored.forEach { item ->
            val result = resolveSettingsSearchResults(item.title)
                .first { it.settingId == item.settingId }
            assertEquals(SettingsSearchFocusIds.PLAYBACK_COMMENTS, result.focusId)
            assertEquals(com.android.purebilibili.navigation3.BiliPaiNavKey.PlaybackSettings,
                resolveSettingsSearchNavigation(result))
            assertTrue(result.path.contains("播放设置 / 互动与评论"))
        }
        assertTrue(resolveSettingsSearchResults("隐藏三连").any {
            it.settingId == "playback.hide_interactive_command_danmaku"
        })
    }

    @Test
    fun queryByRemovedDanmakuCloudSync_returnsNoSettingResult() {
        listOf("同步弹幕设置到账号", "弹幕云同步", "弹幕设置同步").forEach { query ->
            val results = resolveSettingsSearchResults(query, Int.MAX_VALUE)
            assertTrue(
                results.none {
                    it.settingId == "playback.danmaku_cloud_sync_enabled" ||
                        it.focusId == SettingsSearchFocusIds.PLAYBACK_INTERACTION
                },
                "Unexpected result for removed setting query: $query -> $results"
            )
        }
    }

    @Test
    fun queryByGamepadKeywords_hitsGamepadControlModule() {
        listOf("手柄", "PS5", "Switch", "隐藏提示栏", "自定义键位").forEach { query ->
            assertTrue(
                resolveSettingsSearchResults(query).any { it.target == SettingsSearchTarget.GAMEPAD_CONTROL },
                "Expected query '$query' to match GAMEPAD_CONTROL",
            )
        }
        assertTrue(
            resolveSettingsSearchResults("隐藏底部显示键位").any {
                it.target == SettingsSearchTarget.GAMEPAD_CONTROL &&
                    it.settingId == "gamepad.hide_bottom_key_hints"
            },
            "Expected query '隐藏底部显示键位' to hit gamepad.hide_bottom_key_hints",
        )
    }

    @Test
    fun playbackSettingsPathsDeduplicateRepeatedOwnerAndPageSegments() {
        val result = resolveSettingsSearchResults("全屏")
            .first { it.settingId == "playback.fullscreen_action_counts" }
        assertEquals("设置 / 播放设置 / 全屏与手势", result.path)
    }

    @Test
    fun unifiedEndScreenNextPromptMatchesLegacyAliasesAndRemovesRetiredId() {
        listOf(
            "片尾下一集提示",
            "接下来观看",
            "接下来观看卡片",
            "片尾即将播放倒计时",
            "片尾推荐",
            "即将播放浮卡",
            "连播倒计时",
        ).forEach { query ->
            val results = resolveSettingsSearchResults(query, Int.MAX_VALUE)
            assertTrue(
                results.any {
                    it.settingId == "playback.next_watch_hint_enabled" &&
                        it.focusId == SettingsSearchFocusIds.PLAYBACK_INTERACTION
                },
                "Expected '$query' to resolve to playback.next_watch_hint_enabled, got $results",
            )
            assertTrue(
                results.none { it.settingId == "playback.end_screen_next_countdown_enabled" },
                "Retired settingId should not appear for '$query'",
            )
        }
    }

    @Test
    fun completionKeepsakePromptSettingIsSearchableByTitleAndAliases() {
        listOf("完结纪念弹窗", "完结短评", "完结撒花", "播完弹窗", "合集完结", "追番完结").forEach { query ->
            val results = resolveSettingsSearchResults(query, Int.MAX_VALUE)
            assertTrue(
                results.any {
                    it.settingId == "playback.completion_keepsake_prompt_enabled" &&
                        it.focusId == SettingsSearchFocusIds.PLAYBACK_INTERACTION
                },
                "Expected '$query' to match playback.completion_keepsake_prompt_enabled, got $results",
            )
        }
    }

    @Test
    fun sceneSearchEntriesWithoutDetailFocusNavigateToOwningCategory() {
        val backup = resolveSettingsSearchResults("下载与备份").first { it.target == SettingsSearchTarget.DATA_BACKUP }
        assertEquals(
            com.android.purebilibili.navigation3.BiliPaiNavKey.SettingsCategory(SettingsRootCategory.STORAGE_BACKUP),
            resolveSettingsSearchNavigation(backup),
        )

        val privacy = resolveSettingsSearchResults("隐私与权限").first { it.target == SettingsSearchTarget.PRIVACY_PERMISSION }
        assertEquals(
            com.android.purebilibili.navigation3.BiliPaiNavKey.SettingsCategory(SettingsRootCategory.PRIVACY_PERMISSION),
            resolveSettingsSearchNavigation(privacy),
        )

        val diagnostics = resolveSettingsSearchResults("诊断与日志").first { it.settingId == "legacy.011" }
        assertEquals(
            com.android.purebilibili.navigation3.BiliPaiNavKey.SettingsCategory(SettingsRootCategory.SYSTEM_ABOUT),
            resolveSettingsSearchNavigation(diagnostics),
        )

        val blockedList = resolveSettingsSearchResults("黑名单管理").first { it.target == SettingsSearchTarget.BLOCKED_LIST }
        assertEquals(
            com.android.purebilibili.navigation3.BiliPaiNavKey.BlockedListSettings,
            resolveSettingsSearchNavigation(blockedList),
        )

        val commentCheckHistory = resolveSettingsSearchResults("评论检查记录").first { it.settingId == "privacy.comment_fraud_history" }
        assertEquals(
            com.android.purebilibili.navigation3.BiliPaiNavKey.CommentFraudHistorySettings,
            resolveSettingsSearchNavigation(commentCheckHistory),
        )
    }

    @Test
    fun multilingualQuickTopicQueriesMatchInEnglishAndTraditionalChinese() {
        val expectedTargets = listOf(
            "Liquid Glass" to SettingsSearchTarget.ANIMATION,
            "液態玻璃" to SettingsSearchTarget.ANIMATION,
            "Ambient Light" to SettingsSearchTarget.PLAYBACK,
            "動態環境光" to SettingsSearchTarget.PLAYBACK,
            "Loudness" to SettingsSearchTarget.PLAYBACK,
            "響度均衡" to SettingsSearchTarget.PLAYBACK,
            "Speed Lock" to SettingsSearchTarget.PLAYBACK,
            "長按鎖倍速" to SettingsSearchTarget.PLAYBACK,
            "App Icon" to SettingsSearchTarget.APPEARANCE,
            "應用圖示" to SettingsSearchTarget.APPEARANCE,
            "Mini Player" to SettingsSearchTarget.PLAYBACK,
            "Background Play" to SettingsSearchTarget.PLAYBACK,
            "SponsorBlock" to SettingsSearchTarget.PLUGINS,
            "Quality" to SettingsSearchTarget.PLAYBACK,
            "畫質" to SettingsSearchTarget.PLAYBACK,
            "Danmaku" to SettingsSearchTarget.PLAYBACK,
            "彈幕" to SettingsSearchTarget.PLAYBACK,
            "Bottom Bar" to SettingsSearchTarget.BOTTOM_BAR,
            "Theme Color" to SettingsSearchTarget.APPEARANCE,
            "主題色" to SettingsSearchTarget.APPEARANCE,
        )
        expectedTargets.forEach { (query, expectedTarget) ->
            val results = resolveSettingsSearchResults(query, Int.MAX_VALUE)
            assertTrue(
                results.any { it.target == expectedTarget },
                "Expected '$query' to return $expectedTarget, got $results",
            )
        }
    }

}
