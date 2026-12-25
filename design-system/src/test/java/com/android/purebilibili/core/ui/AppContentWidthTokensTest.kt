package com.android.purebilibili.core.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppContentWidthTokensTest {

    @Test
    fun contentWidthTokens_keepSemanticHierarchyAndValues() {
        assertEquals(560.dp, AppContentWidthTokens.FormDialogMaxWidth)
        assertEquals(640.dp, AppContentWidthTokens.DynamicDetailMaxWidth)
        assertEquals(720.dp, AppContentWidthTokens.ReadableArticleMaxWidth)
        assertEquals(840.dp, AppContentWidthTokens.SingleColumnFeedMaxWidth)
        assertEquals(1280.dp, AppContentWidthTokens.WideContentMaxWidth)

        assertTrue(AppContentWidthTokens.FormDialogMaxWidth < AppContentWidthTokens.DynamicDetailMaxWidth)
        assertTrue(AppContentWidthTokens.DynamicDetailMaxWidth < AppContentWidthTokens.ReadableArticleMaxWidth)
        assertTrue(AppContentWidthTokens.ReadableArticleMaxWidth < AppContentWidthTokens.SingleColumnFeedMaxWidth)
        assertTrue(AppContentWidthTokens.SingleColumnFeedMaxWidth < AppContentWidthTokens.WideContentMaxWidth)
    }
}
