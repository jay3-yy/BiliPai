package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.feature.video.ui.section.fullscreenDrawerRelatedVideos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FullscreenRelatedVisibilityPolicyTest {
    private val recommendations = listOf("one", "two")

    @Test fun disabledHidesRecommendations() {
        assertTrue(fullscreenDrawerRelatedVideos(false, recommendations).isEmpty())
    }

    @Test fun loadingPreferenceHidesRecommendations() {
        assertTrue(fullscreenDrawerRelatedVideos(null, recommendations).isEmpty())
    }

    @Test fun enabledPreservesRecommendations() {
        assertEquals(recommendations, fullscreenDrawerRelatedVideos(true, recommendations))
    }
}
