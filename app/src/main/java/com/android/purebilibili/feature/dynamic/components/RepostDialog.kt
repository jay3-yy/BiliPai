package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.video.viewmodel.CommentMention
import com.android.purebilibili.feature.video.viewmodel.editCommentMentions
import com.android.purebilibili.core.network.DynamicRepostContentItem
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.DynamicCreateTopic
import com.android.purebilibili.feature.share.ShareRichTextTools
import com.android.purebilibili.feature.share.buildShareRichContents
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepostDialog(
    onDismiss: () -> Unit,
    contentKey: String = "repost",
    modifier: Modifier = Modifier,
    onRepost: (String, Boolean, List<DynamicRepostContentItem>, DynamicCreateTopic?, (Boolean) -> Unit) -> Unit,
) {
    var text by remember(contentKey) { mutableStateOf("") }
    var mentions by remember(contentKey) { mutableStateOf<List<CommentMention>>(emptyList()) }
    var topic by remember(contentKey) { mutableStateOf<DynamicCreateTopic?>(null) }
    var alsoComment by remember(contentKey) { mutableStateOf(false) }
    var posting by remember(contentKey) { mutableStateOf(false) }
    AppModalBottomSheet(modifier = modifier, onDismissRequest = { if (!posting) onDismiss() }) {
        Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(stringResource(R.string.w11_repost_dynamic))
            AppTextField(value = text, onValueChange = {
                if (!posting) {
                    val next = it.take(2000)
                    mentions = editCommentMentions(mentions, text, next, next.length)
                    text = next
                }
            }, placeholder = stringResource(R.string.w11_repost_hint), singleLine = false, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
            ShareRichTextTools(
                contentKey = contentKey, enabled = !posting,
                onAppend = { text = (text + it).take(2000) },
                onMentions = { selected ->
                    val nextText = text + selected.joinToString(separator = "") { "@${it.name} " }
                    if (nextText.length <= 2000) {
                        mentions = editCommentMentions(mentions, text, nextText, nextText.length, selected)
                        text = nextText
                        true
                    } else false
                },
                onTopic = { selected -> text = (text + "#${selected.name}# ").take(2000); topic = DynamicCreateTopic(selected.id, selected.name) },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppCheckbox(checked = alsoComment, onCheckedChange = { if (!posting) alsoComment = it })
                AppText(stringResource(R.string.w11_also_comment))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(onClick = onDismiss, enabled = !posting, modifier = Modifier.weight(1f)) { AppText(stringResource(R.string.w11_cancel)) }
                AppButton(onClick = {
                    if (!posting) {
                        posting = true
                        onRepost(text, alsoComment, buildShareRichContents(text, mentions), topic?.takeIf { "#${it.name}#" in text }) { success -> if (!success) posting = false }
                    }
                }, enabled = !posting, modifier = Modifier.weight(1f)) { AppText(stringResource(if (posting) R.string.w11_reposting_dots else R.string.w11_forward)) }
            }
        }
    }
}
