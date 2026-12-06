package com.android.purebilibili.feature.live.components

import androidx.compose.runtime.Composable
import com.android.purebilibili.feature.share.ContentMessageShareSheet
import com.android.purebilibili.feature.share.buildLiveSharePayload
import com.android.purebilibili.R
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun LiveShareToMessageSheet(
    roomId: Long,
    roomTitle: String,
    onDismiss: () -> Unit,
    onResult: (Boolean, String) -> Unit,
    cover: String = "",
    author: String = "",
    authorId: Long = 0,
) {
    val ctx = LocalContext.current
    ContentMessageShareSheet(buildLiveSharePayload(roomId, roomTitle, cover, author, authorId), onDismiss) {
        onResult(true, ctx.getString(R.string.w12_live_shared_to_count_fmt, it))
    }
}
