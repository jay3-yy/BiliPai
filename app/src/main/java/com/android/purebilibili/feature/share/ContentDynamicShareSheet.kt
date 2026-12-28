package com.android.purebilibili.feature.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.video.viewmodel.CommentMention
import com.android.purebilibili.feature.video.viewmodel.editCommentMentions
import com.android.purebilibili.core.network.DynamicRepostContentItem
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppModalPresentation
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.data.repository.VideoDynamicShareRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

internal fun buildShareRichContents(text: String, mentions: List<CommentMention>): List<DynamicRepostContentItem> =
    buildList {
        var offset = 0
        for (mention in mentions) {
            if (mention.start < offset || !mention.matches(text)) continue
            if (mention.start > offset) add(DynamicRepostContentItem(text.substring(offset, mention.start), 1, ""))
            add(DynamicRepostContentItem(text.substring(mention.start, mention.end), 2, mention.uid.toString()))
            offset = mention.end
        }
        if (offset < text.length) add(DynamicRepostContentItem(text.substring(offset), 1, ""))
    }

internal fun List<DynamicRepostContentItem>.commentMentionIds(): Map<String, Long> = buildMap {
    for (item in this@commentMentionIds) {
        if (item.type != 2 || !item.raw_text.startsWith("@")) continue
        val name = item.raw_text.drop(1).trimEnd()
        val uid = item.biz_id.toLongOrNull() ?: continue
        if (name.isNotBlank() && uid > 0) putIfAbsent(name, uid)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContentDynamicShareSheet(payload: ContentSharePayload, onDismiss: () -> Unit, modifier: Modifier = Modifier, presentationOverride: com.android.purebilibili.core.ui.AppModalPresentation? = null, onSuccess: () -> Unit = {}) {
    val shareAccount = remember(payload.key) { TokenManager.accountIdentity.value }
    var text by remember(payload.key) { mutableStateOf("") }
    var mentions by remember(payload.key) { mutableStateOf<List<CommentMention>>(emptyList()) }
    var alsoComment by remember(payload.key) { mutableStateOf(false) }
    var posting by remember(payload.key) { mutableStateOf(false) }
    var published by remember(payload.key) { mutableStateOf(false) }
    var error by remember(payload.key) { mutableStateOf<String?>(null) }
    var selectedTopic by remember(payload.key) { mutableStateOf<com.android.purebilibili.data.model.response.DynamicCreateTopic?>(null) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val bulletinController = LocalAppBulletinController.current
    val isSideSheet = presentationOverride == AppModalPresentation.SideSheet
    AppModalBottomSheet(
        modifier = modifier,
        presentationOverride = presentationOverride,
        dragHandle = if (isSideSheet) null else ({ BottomSheetDefaults.DragHandle() }),
        onDismissRequest = { if (!posting) onDismiss() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (isSideSheet) {
                    Modifier.fillMaxHeight()
                } else {
                    Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp)
                })
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = if (isSideSheet) 12.dp else 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(R.string.w15_shr_to_dynamic),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                AppText(
                    text = "${text.length}/2000",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            Column(
                Modifier
                    .weight(1f, fill = isSideSheet)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (payload.cover.isNotBlank()) {
                        PageAwareAsyncImage(
                            model = payload.cover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 76.dp, height = 48.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }
                    AppText(
                        text = payload.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = AppContentColors.primaryText(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                AppTextField(value = text, onValueChange = {
                    if (!posting && !published) {
                        val next = it.take(2000)
                        mentions = editCommentMentions(mentions, text, next, next.length)
                        text = next
                    }
                }, placeholder = stringResource(R.string.w15_shr_say_something), singleLine = false, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
                if (!published) ShareRichTextTools(
                    contentKey = payload.key, enabled = !posting,
                    onAppend = { text = (text + it).take(2000) },
                    onMentions = { selected ->
                        val nextText = text + selected.joinToString(separator = "") { "@${it.name} " }
                        if (nextText.length <= 2000) {
                            mentions = editCommentMentions(mentions, text, nextText, nextText.length, selected)
                            text = nextText
                            true
                        } else false
                    },
                    onTopic = { topic -> text = (text + "#${topic.name}# ").take(2000); selectedTopic = com.android.purebilibili.data.model.response.DynamicCreateTopic(topic.id, topic.name) },
                )
                if (payload.replyOid > 0 || payload.bvid.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    AppCheckbox(checked = alsoComment, onCheckedChange = { if (!posting && !published) alsoComment = it })
                    AppText(stringResource(R.string.w15_shr_also_comment), style = MaterialTheme.typography.bodyMedium)
                }
                error?.let {
                    AppText(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
            }
            AppHorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTextButton(onClick = onDismiss, enabled = !posting, modifier = Modifier.weight(1f)) { AppText(stringResource(if (published) R.string.w15_done else R.string.w15_cancel)) }
                AppButton(enabled = !posting, modifier = Modifier.weight(1f), onClick = {
                    if (posting) return@AppButton
                    posting = true
                    error = null
                    scope.launch {
                        try {
                            fun checkAccount() {
                                check(shareAccount == TokenManager.accountIdentity.value) { context.getString(R.string.w13_account_switched) }
                            }
                            checkAccount()
                            check(!TokenManager.csrfCache.isNullOrBlank()) { context.getString(R.string.w15_shr_login_required) }
                            val resource = payload.resourceId.takeIf { it > 0 } ?: if (payload.bvid.isNotBlank()) {
                                val response = NetworkModule.api.getVideoInfo(payload.bvid)
                                check(response.code == 0) { response.message }
                                response.data?.aid ?: kotlin.error(context.getString(R.string.w15_shr_vid_id_unavail))
                            } else kotlin.error(context.getString(R.string.w15_shr_res_id_unavail))
                            checkAccount()
                            val richContents = buildShareRichContents(text, mentions)
                            if (!published) {
                                VideoDynamicShareRepository.shareResource(resource, payload.dynamicType ?: kotlin.error(context.getString(R.string.w15_shr_unsupported_dyn)), text, richContents, selectedTopic?.takeIf { "#${it.name}#" in text }).getOrThrow()
                                checkAccount()
                                published = true
                                onSuccess()
                            }
                            if (alsoComment && text.isNotBlank()) {
                                checkAccount()
                                val result = CommentRepository.addCommentForSubject(
                                    oid = payload.replyOid.takeIf { it > 0 } ?: resource,
                                    type = payload.replyType,
                                    atNameToMid = richContents.commentMentionIds(),
                                    message = text,
                                )
                                checkAccount()
                                result.exceptionOrNull()?.let {
                                    kotlin.error(context.getString(R.string.w15_shr_dyn_ok_cmt_err_fmt, it.message.orEmpty()))
                                }
                            }
                            bulletinController.showOrToast(
                                context = context,
                                message = context.getString(if (alsoComment && text.isNotBlank()) R.string.w15_shr_shared_and_cmted else R.string.w15_shr_shared_ok),
                                tone = AppBulletinTone.Success,
                            )
                            onDismiss()
                        } catch (cancelled: CancellationException) { throw cancelled } catch (failure: Exception) { error = failure.message ?: context.getString(R.string.w15_shr_retry_err) } finally { posting = false }
                    }
                }) { AppText(stringResource(if (posting) R.string.w15_publishing else if (published) R.string.w15_retry_comment else R.string.w15_publish)) }
            }
        }
    }
}
