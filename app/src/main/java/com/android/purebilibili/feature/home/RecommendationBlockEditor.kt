package com.android.purebilibili.feature.home

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.RecommendationBlockField
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.plugin.BiliPaiFeedFilterPlugin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val RecommendationBlockField.actionLabel: Int
    get() = when (this) {
        RecommendationBlockField.TITLE -> R.string.rec_block_title
        RecommendationBlockField.UP_NAME -> R.string.rec_block_up
    }

internal val RecommendationBlockField.settingsLabel: Int
    get() = when (this) {
        RecommendationBlockField.TITLE -> R.string.rec_block_title_rules
        RecommendationBlockField.UP_NAME -> R.string.rec_block_up_rules
    }

internal fun RecommendationBlockField.prefill(video: VideoItem): String = when (this) {
    RecommendationBlockField.TITLE -> video.title
    RecommendationBlockField.UP_NAME -> video.owner.name
}.trim().replace('\r', ' ').replace('\n', ' ')

@Composable
internal fun RecommendationBlockPreference(field: RecommendationBlockField) {
    val context = LocalContext.current
    val snapshot by remember(context) { ContentFilterRules.observeSettings(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val rules = snapshot?.recommendationBlocks?.entries(field)
    var initial by rememberSaveable(field) { mutableStateOf<String?>(null) }
    AppPreference(
        title = stringResource(field.settingsLabel),
        subtitle = stringResource(R.string.rec_block_manage_hint),
        value = rules?.let { stringResource(R.string.rec_block_count, it.size) },
        onClick = rules?.let { words ->
            { initial = words.sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString("\n") }
        },
    )
    initial?.let { original ->
        RecommendationBlockEditor(field, original, quick = false) { initial = null }
    }
}

@Composable
internal fun RecommendationBlockEditor(
    field: RecommendationBlockField,
    initial: String,
    quick: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable(field, initial, quick) { mutableStateOf(initial) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val original = remember(initial, quick) { if (quick) emptySet() else initial.terms() }
    val desired = remember(text) { text.terms() }
    val valid = if (quick) desired.size == 1 else original != desired
    val dismiss = { if (!saving) onDismiss() }
    AppAlertDialog(
        onDismissRequest = dismiss,
        title = { AppText(stringResource(if (quick) field.actionLabel else field.settingsLabel)) },
        text = {
            AppTextField(
                value = text,
                onValueChange = { if (!saving) { text = it; failed = false } },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(if (field == RecommendationBlockField.TITLE)
                    R.string.rec_block_title_contains else R.string.rec_block_up_contains),
                singleLine = quick,
                minLines = if (quick) 1 else 3,
                maxLines = if (quick) 1 else 8,
                isError = failed,
                supportingText = {
                    AppText(stringResource(when {
                        failed -> R.string.w15_save_failed
                        !quick -> R.string.rec_block_lines
                        field == RecommendationBlockField.UP_NAME -> R.string.rec_block_up_hint
                        else -> R.string.rec_block_title_hint
                    }))
                },
            )
        },
        confirmButton = {
            com.android.purebilibili.core.ui.AppDialogAction(enabled = valid && !saving, onClick = {
                if (saving) return@AppDialogAction
                saving = true
                scope.launch {
                    try {
                        val changed = ContentFilterRules.updateRecommendationBlocks(
                            context, field, added = desired - original, removed = original - desired,
                        )
                        val action = if (quick && changed) {
                            undoRecommendationBlock(context.applicationContext, field, desired.single())
                        } else null
                        AppStatusPillBus.showOrToast(context, when {
                            !changed -> R.string.rec_block_unchanged
                            quick -> R.string.rec_block_added
                            else -> R.string.rec_block_saved
                        }, action = action)
                        onDismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        saving = false
                    }
                }
            }) {
                AppText(stringResource(if (quick) R.string.rec_block_confirm else R.string.w15_save))
            }
        },
        dismissButton = {
            com.android.purebilibili.core.ui.AppDialogAction(enabled = !saving, onClick = dismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
    )
}

private fun String.terms() = lineSequence().map(String::trim).filter(String::isNotEmpty).toSet()

private fun undoRecommendationBlock(context: Context, field: RecommendationBlockField, word: String) =
    AppStatusPillAction(context.getString(R.string.w10b_undo)) {
        AppScope.mainScope.launch {
            try {
                ContentFilterRules.updateRecommendationBlocks(context, field, removed = setOf(word))
                AppStatusPillBus.showOrToast(context, R.string.rec_block_undone)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppStatusPillBus.showOrToast(context, R.string.w15_save_failed)
            }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecommendationZoneBlockDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialCandidates = remember(video.tname, video.tid) {
        com.android.purebilibili.feature.plugin.zoneNamesForVideo(video)
    }
    var candidates by remember(video.bvid, video.aid, initialCandidates) { mutableStateOf(initialCandidates) }
    var loading by remember(video.bvid, video.aid, initialCandidates) { mutableStateOf(initialCandidates.isEmpty()) }
    var existing by remember(video.bvid, video.aid) { mutableStateOf<Set<String>>(emptySet()) }
    var selected by remember(video.bvid, video.aid) {
        mutableStateOf(initialCandidates.firstOrNull()?.let(::setOf) ?: emptySet())
    }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(video.bvid, video.aid, initialCandidates) {
        val blocked = BiliPaiFeedFilterPlugin.readZoneBlockKeywords(context)
        existing = blocked
        val resolved = if (initialCandidates.isNotEmpty()) {
            initialCandidates
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val canonicalBvid = IdUtils.resolveCanonicalBvid(video.bvid, video.aid)
                    val resp = when {
                        canonicalBvid != null -> com.android.purebilibili.core.network.NetworkModule.api.getVideoInfo(canonicalBvid)
                        video.aid > 0L -> com.android.purebilibili.core.network.NetworkModule.api.getVideoInfoByAid(video.aid)
                        else -> null
                    }
                    val info = resp?.data
                    if (info != null) {
                        com.android.purebilibili.feature.plugin.zoneNamesForVideo(
                            video.copy(tname = info.tname, tid = info.tid)
                        )
                    } else emptyList()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w("RecommendationBlock", "获取视频分区失败 bvid=${video.bvid} aid=${video.aid}: ${e.message}")
                    emptyList()
                }
            }
        }
        candidates = resolved
        loading = false
        val unblocked = resolved.filter { zone -> blocked.none { it.equals(zone, ignoreCase = true) } }
        selected = unblocked.firstOrNull()?.let(::setOf) ?: emptySet()
    }

    val dismiss = { if (!saving) onDismiss() }
    val newSelections = remember(selected, existing) {
        selected.filter { zone -> existing.none { it.equals(zone, ignoreCase = true) } }
    }

    AppAlertDialog(
        onDismissRequest = dismiss,
        title = { AppText(stringResource(R.string.rec_block_zone)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    loading -> AppText(stringResource(R.string.w15_loading))
                    candidates.isEmpty() -> AppText(stringResource(R.string.rec_block_zone_empty))
                    else -> {
                        AppText(stringResource(if (failed) R.string.w15_save_failed else R.string.rec_block_zone_hint))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            candidates.forEach { zone ->
                                val alreadyBlocked = existing.any { it.equals(zone, ignoreCase = true) }
                                val isSelected = alreadyBlocked || selected.any { it.equals(zone, ignoreCase = true) }
                                AppFilterChip(
                                    selected = isSelected,
                                    enabled = !saving && !alreadyBlocked,
                                    onClick = {
                                        failed = false
                                        selected = if (selected.any { it.equals(zone, ignoreCase = true) }) {
                                            selected.filterNot { it.equals(zone, ignoreCase = true) }.toSet()
                                        } else {
                                            selected + zone
                                        }
                                    },
                                    label = {
                                        AppText(
                                            if (alreadyBlocked) stringResource(R.string.rec_block_zone_already_blocked, zone)
                                            else zone
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            com.android.purebilibili.core.ui.AppDialogAction(
                enabled = !loading && newSelections.isNotEmpty() && !saving,
                onClick = {
                    if (saving) return@AppDialogAction
                    saving = true
                    scope.launch {
                        try {
                            val added = BiliPaiFeedFilterPlugin.addZoneBlockKeywords(context, newSelections)
                            val pluginEnabled = PluginManager.plugins
                                .firstOrNull { it.plugin.id == BuiltinPluginIds.FEED_FILTER }
                                ?.enabled == true
                            val action = if (added.isNotEmpty()) {
                                undoRecommendationZoneBlock(context.applicationContext, added)
                            } else null
                            onDismiss()
                            AppStatusPillBus.showOrToast(
                                context,
                                when {
                                    added.isEmpty() -> R.string.rec_block_unchanged
                                    pluginEnabled -> R.string.rec_block_zone_added
                                    else -> R.string.rec_block_zone_added_plugin_off
                                },
                                action = action,
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            saving = false
                        }
                    }
                },
            ) {
                AppText(stringResource(R.string.rec_block_confirm))
            }
        },
        dismissButton = {
            com.android.purebilibili.core.ui.AppDialogAction(enabled = !saving, onClick = dismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

private fun undoRecommendationZoneBlock(context: Context, words: List<String>) =
    AppStatusPillAction(context.getString(R.string.w10b_undo)) {
        AppScope.mainScope.launch {
            try {
                BiliPaiFeedFilterPlugin.removeZoneBlockKeywords(context, words)
                AppStatusPillBus.showOrToast(context, R.string.rec_block_undone)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppStatusPillBus.showOrToast(context, R.string.w15_save_failed)
            }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecommendationTagBlockDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var candidates by remember(video.bvid, video.aid) { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember(video.bvid, video.aid) { mutableStateOf(true) }
    var existing by remember(video.bvid, video.aid) { mutableStateOf<Set<String>>(emptySet()) }
    var selected by remember(video.bvid, video.aid) { mutableStateOf<Set<String>>(emptySet()) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(video.bvid, video.aid) {
        val blocked = BiliPaiFeedFilterPlugin.readTagBlockKeywords(context)
        existing = blocked
        val canonicalBvid = IdUtils.resolveCanonicalBvid(video.bvid, video.aid)
        val resolved = if (canonicalBvid == null) {
            emptyList()
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val resp = com.android.purebilibili.core.network.NetworkModule.api.getVideoTags(
                        bvid = canonicalBvid,
                        cid = video.cid.takeIf { it > 0L },
                    )
                    if (resp.code != 0) {
                        Logger.w(
                            "RecommendationBlock",
                            "获取视频标签返回非 0: bvid=$canonicalBvid raw=${video.bvid} code=${resp.code} msg=${resp.message}",
                        )
                        emptyList()
                    } else {
                        resp.data.orEmpty()
                            .map { it.tag_name.trim() }
                            .filter(String::isNotEmpty)
                            .distinct()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w("RecommendationBlock", "获取视频标签异常 bvid=$canonicalBvid raw=${video.bvid}: ${e.message}")
                    emptyList()
                }
            }
        }
        candidates = resolved
        loading = false
        val unblocked = resolved.filter { tag -> blocked.none { it.equals(tag, ignoreCase = true) } }
        selected = unblocked.firstOrNull()?.let(::setOf) ?: emptySet()
    }

    val dismiss = { if (!saving) onDismiss() }
    val newSelections = remember(selected, existing) {
        selected.filter { tag -> existing.none { it.equals(tag, ignoreCase = true) } }
    }

    AppAlertDialog(
        onDismissRequest = dismiss,
        title = { AppText(stringResource(R.string.rec_block_tag)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    loading -> AppText(stringResource(R.string.w15_loading))
                    candidates.isEmpty() -> AppText(stringResource(R.string.rec_block_tag_empty))
                    else -> {
                        AppText(stringResource(if (failed) R.string.w15_save_failed else R.string.rec_block_tag_hint))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            candidates.forEach { tag ->
                                val alreadyBlocked = existing.any { it.equals(tag, ignoreCase = true) }
                                val isSelected = alreadyBlocked || selected.any { it.equals(tag, ignoreCase = true) }
                                AppFilterChip(
                                    selected = isSelected,
                                    enabled = !saving && !alreadyBlocked,
                                    onClick = {
                                        failed = false
                                        selected = if (selected.any { it.equals(tag, ignoreCase = true) }) {
                                            selected.filterNot { it.equals(tag, ignoreCase = true) }.toSet()
                                        } else {
                                            selected + tag
                                        }
                                    },
                                    label = {
                                        AppText(
                                            if (alreadyBlocked) stringResource(R.string.rec_block_zone_already_blocked, tag)
                                            else tag
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            com.android.purebilibili.core.ui.AppDialogAction(
                enabled = !loading && newSelections.isNotEmpty() && !saving,
                onClick = {
                    if (saving) return@AppDialogAction
                    saving = true
                    scope.launch {
                        try {
                            val added = BiliPaiFeedFilterPlugin.addTagBlockKeywords(context, newSelections)
                            val pluginEnabled = PluginManager.plugins
                                .firstOrNull { it.plugin.id == BuiltinPluginIds.FEED_FILTER }
                                ?.enabled == true
                            val action = if (added.isNotEmpty()) {
                                undoRecommendationTagBlock(context.applicationContext, added)
                            } else null
                            onDismiss()
                            AppStatusPillBus.showOrToast(
                                context,
                                when {
                                    added.isEmpty() -> R.string.rec_block_unchanged
                                    pluginEnabled -> R.string.rec_block_tag_added
                                    else -> R.string.rec_block_tag_added_plugin_off
                                },
                                action = action,
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            saving = false
                        }
                    }
                },
            ) {
                AppText(stringResource(R.string.rec_block_confirm))
            }
        },
        dismissButton = {
            com.android.purebilibili.core.ui.AppDialogAction(enabled = !saving, onClick = dismiss) {
                AppText(stringResource(R.string.common_cancel))
            }
        },
    )
}

private fun undoRecommendationTagBlock(context: Context, words: List<String>) =
    AppStatusPillAction(context.getString(R.string.w10b_undo)) {
        AppScope.mainScope.launch {
            try {
                BiliPaiFeedFilterPlugin.removeTagBlockKeywords(context, words)
                AppStatusPillBus.showOrToast(context, R.string.rec_block_undone)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppStatusPillBus.showOrToast(context, R.string.w15_save_failed)
            }
        }
    }
