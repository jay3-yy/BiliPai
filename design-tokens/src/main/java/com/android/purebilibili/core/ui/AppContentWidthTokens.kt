package com.android.purebilibili.core.ui

import androidx.compose.ui.unit.dp

/**
 * Semantic content max-width tokens shared across adaptive screens.
 *
 * Aligns wide-screen reading comfort (readable content guide) with Material 3
 * canonical layout breakpoints so individual features do not invent ad-hoc caps.
 */
object AppContentWidthTokens {
    /** Focused forms, auth screens, and compact modal flows. */
    val FormDialogMaxWidth = 560.dp

    /** Single-post dynamic detail pane so wide dual-pane layouts stay balanced. */
    val DynamicDetailMaxWidth = 640.dp

    /** Long-form Chinese reading measure (articles, ledger lists). */
    val ReadableArticleMaxWidth = 720.dp

    /** Single-column feed, history, favorites, and list-management streams. */
    val SingleColumnFeedMaxWidth = 840.dp

    /** Multi-column discovery/search container cap on extra-large displays. */
    val WideContentMaxWidth = 1280.dp
}
