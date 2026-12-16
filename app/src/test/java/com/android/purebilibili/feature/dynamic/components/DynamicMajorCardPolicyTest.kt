package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.BlockedButton
import com.android.purebilibili.data.model.response.BlockedMajor
import com.android.purebilibili.data.model.response.BlockedThemeImage
import com.android.purebilibili.data.model.response.CoursesMajor
import com.android.purebilibili.data.model.response.DynamicMajor
import com.android.purebilibili.data.model.response.DynamicMajorBadge
import com.android.purebilibili.data.model.response.DynamicThemeImage
import com.android.purebilibili.data.model.response.MedialistMajor
import com.android.purebilibili.data.model.response.MusicMajor
import com.android.purebilibili.data.model.response.UpowerCommonMajor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DynamicMajorCardPolicyTest {

    @Test
    fun musicAndCoursesMapToNativeCardContent() {
        val music = resolveDynamicMajorCard(
            DynamicMajor(
                type = "MAJOR_TYPE_MUSIC",
                music = MusicMajor(title = "单曲", label = "音乐人", jump_url = "music-url"),
            ),
            darkTheme = false,
        )
        val course = resolveDynamicMajorCard(
            DynamicMajor(
                type = "MAJOR_TYPE_COURSES",
                courses = CoursesMajor(title = "Compose 课程", sub_title = "12 节", desc = "已更新"),
            ),
            darkTheme = false,
        )

        assertEquals("音乐", music?.kindLabel)
        assertEquals("music-url", music?.jumpUrl)
        assertEquals("12 节 · 已更新", course?.subtitle)
    }

    @Test
    fun upowerChoosesThemeSpecificAsset() {
        val major = DynamicMajor(
            type = "MAJOR_TYPE_UPOWER_COMMON",
            upower_common = UpowerCommonMajor(
                title = "充电专属内容",
                icon = DynamicThemeImage(dark_src = "dark", light_src = "light"),
            ),
        )

        assertEquals("dark", resolveDynamicMajorCard(major, darkTheme = true)?.cover)
        assertEquals("light", resolveDynamicMajorCard(major, darkTheme = false)?.cover)
    }

    @Test
    fun mediaListUsesServerSubtitleAndBadge() {
        val card = resolveDynamicMajorCard(
            DynamicMajor(
                type = "MAJOR_TYPE_MEDIALIST",
                medialist = MedialistMajor(
                    title = "稍后慢慢看",
                    sub_title = "共 12 个视频",
                    badge = DynamicMajorBadge(text = "收藏夹"),
                ),
            ),
            darkTheme = false,
        )

        assertEquals("共 12 个视频", card?.subtitle)
        assertEquals("收藏夹", card?.kindLabel)
    }

    @Test
    fun blockedChargingMajorMapsToChargingHintCard() {
        val major = DynamicMajor(
            type = "MAJOR_TYPE_BLOCKED",
            blocked = BlockedMajor(
                blocked_type = 3,
                hint_message = "充电专属动态，请充电后查看",
                icon = BlockedThemeImage(img_dark = "dark_icon", img_day = "day_icon"),
                button = BlockedButton(text = "立即充电", jump_url = "https://www.bilibili.com/h5/upower/index"),
            ),
        )

        val darkCard = resolveDynamicMajorCard(major, darkTheme = true)
        val lightCard = resolveDynamicMajorCard(major, darkTheme = false)

        assertEquals("充电专属动态，请充电后查看", darkCard?.title)
        assertEquals("充电专属", darkCard?.kindLabel)
        assertEquals("立即充电", darkCard?.actionLabel)
        assertEquals("dark_icon", darkCard?.cover)
        assertEquals("day_icon", lightCard?.cover)
        assertEquals(true, darkCard?.enabled)
    }

    @Test
    fun blockedMajorPreservesSeparateTitleAndHintMessage() {
        val major = DynamicMajor(
            type = "MAJOR_TYPE_BLOCKED",
            blocked = BlockedMajor(
                blocked_type = 1,
                title = "充电专属内容",
                hint_message = "充电后即可查看完整图文",
            ),
        )

        val card = resolveDynamicMajorCard(major, darkTheme = false)

        assertEquals("充电专属内容", card?.title)
        assertEquals("充电后即可查看完整图文", card?.subtitle)
        assertEquals("充电专属", card?.kindLabel)
    }

    @Test
    fun onlyFansWithoutBodyContentFallsBackToChargingPlaceholder() {
        val emptyCard = resolveDynamicMajorCard(
            major = null,
            darkTheme = false,
            isOnlyFans = true,
            hasVisibleBodyContent = false,
        )
        val visibleBodyCard = resolveDynamicMajorCard(
            major = null,
            darkTheme = false,
            isOnlyFans = true,
            hasVisibleBodyContent = true,
        )

        assertEquals("充电专属动态", emptyCard?.title)
        assertEquals("充电专属", emptyCard?.kindLabel)
        assertNull(visibleBodyCard)
    }
}
