package com.android.purebilibili.feature.comment

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommentLikeFeedbackPolicyTest {

    @Test
    fun failureAlwaysShowsReminderRegardlessOfBannerSetting() {
        assertTrue(shouldShowLikeFeedbackMessage(success = false, bannerEnabled = false))
        assertTrue(shouldShowLikeFeedbackMessage(success = false, bannerEnabled = true))
    }

    @Test
    fun successIsSilentByDefaultAndOnlyShowsWhenBannerExplicitlyEnabled() {
        assertFalse(shouldShowLikeFeedbackMessage(success = true, bannerEnabled = false))
        assertTrue(shouldShowLikeFeedbackMessage(success = true, bannerEnabled = true))
    }
}
