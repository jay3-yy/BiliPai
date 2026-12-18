@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.bpx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.bpx.BpxActionMenuResult
import com.android.purebilibili.core.plugin.bpx.BpxActionTarget
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxMount
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.bpx.BpxSheetDocument
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.bpx.resolveBpxActions
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl

internal fun openBpxLink(context: Context, uri: String): Boolean {
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri.toHttpUrl().toString())))
        true
    } catch (failure: RuntimeException) {
        AppStatusPillBus.showOrToast(context, context.getString(R.string.bpx_link_failed))
        false
    }
}

internal fun applyBpxAction(context: Context, record: InstalledBpxRecord, mount: BpxMount, result: BpxActionMenuResult) {
    val label = mount.title.ifBlank { record.manifest.name }
    if (!result.copyText.isNullOrBlank()) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, result.copyText))
        } catch (failure: RuntimeException) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_bpx_exec_err))
            return
        }
    }
    if (!result.openUri.isNullOrBlank() && !openBpxLink(context, result.openUri)) return
    val message = result.toast?.takeIf { it.isNotBlank() }
        ?: if (!result.copyText.isNullOrBlank()) context.getString(R.string.w15_bpx_copied_fmt, label) else null
    if (message != null) AppStatusPillBus.showOrToast(context, message)
}

internal class BpxMenu(val showing: Boolean, val showPicker: () -> Unit)

/** Called only from a visible menu. The owning screen keeps its selection while the picker is visible. */
@Composable
internal fun rememberBpxMenu(
    target: BpxActionTarget,
    identity: Any,
    onComplete: () -> Unit,
    input: () -> JsonObject,
): BpxMenu? {
    val context = LocalContext.current
    LaunchedEffect(context) { BpxInstaller.ensureLoaded(context) }
    val records by BpxInstaller.extensionsFlow.collectAsStateWithLifecycle()
    val paused by PluginSafety.paused.collectAsStateWithLifecycle()
    if (paused) return null
    val entries = remember(records, target) { resolveBpxActions(records, target) }
    if (entries.isEmpty()) return null
    val account by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    return key(identity, target, account) {
        var showPicker by remember { mutableStateOf(false) }
        if (showPicker) {
            BpxActionPicker(entries, input, onDismiss = { showPicker = false }, onComplete = {
                showPicker = false
                onComplete()
            })
        }
        BpxMenu(showPicker) { showPicker = true }
    }
}

@Composable
private fun BpxActionPicker(
    entries: List<Pair<InstalledBpxRecord, BpxMount>>,
    input: () -> JsonObject,
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) task?.cancel()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            task?.cancel()
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var document by remember { mutableStateOf<BpxSheetDocument?>(null) }
    var selected by remember { mutableStateOf<Pair<InstalledBpxRecord, BpxMount>?>(null) }
    var lastSnapshot by remember { mutableStateOf<JsonObject?>(null) }
    var callbackTurn by remember { mutableStateOf(0) }
    val selectedEntry = selected

    fun executeAction(
        entry: Pair<InstalledBpxRecord, BpxMount>,
        payload: JsonObject,
        isCallback: Boolean,
    ) {
        val (record, mount) = entry
        val identity = TokenManager.accountIdentity.value
        val generation = PluginSafety.generation
        running = true
        error = null
        task = scope.launch {
            try {
                val result = BpxSandboxRuntime.runActionMenu(context, record, mount, payload)
                if (!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                    identity != TokenManager.accountIdentity.value || generation != PluginSafety.generation ||
                    PluginSafety.paused.value || !BpxInstaller.isCurrent(record)
                ) return@launch
                result.onSuccess {
                    applyBpxAction(context, record, mount, it)
                    if (it.sheet != null) document = it.sheet else if (!isCallback) onComplete()
                }.onFailure {
                    error = it.message ?: context.getString(R.string.w15_bpx_exec_err)
                }
            } finally {
                running = false
            }
        }
    }

    if (selectedEntry != null && document != null && BpxInstaller.isCurrent(selectedEntry.first)) {
        BpxResultSheet(
            record = selectedEntry.first,
            mount = selectedEntry.second,
            sheetLoading = running,
            sheetError = error,
            sheetDoc = document,
            onTimestampClick = null,
            onCallbackClick = { action, payload ->
                val base = lastSnapshot ?: return@BpxResultSheet
                if (running || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@BpxResultSheet
                val nextTurn = callbackTurn + 1
                if (nextTurn > MAX_BPX_CALLBACK_TURNS) {
                    error = context.getString(R.string.w15_bpx_callback_limit_fmt, MAX_BPX_CALLBACK_TURNS)
                    return@BpxResultSheet
                }
                callbackTurn = nextTurn
                task?.cancel()
                executeAction(selectedEntry, base.withBpxCallback(action, payload, nextTurn), isCallback = true)
            },
        ) {
            task?.cancel()
            document = null
            selected = null
            lastSnapshot = null
            callbackTurn = 0
        }
        return
    }
    AppModalBottomSheet(onDismissRequest = { task?.cancel(); onDismiss() }, onDismissStarted = { task?.cancel() }) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .76f)
                .appVerticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(stringResource(R.string.bpx_actions), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            if (running) AppCircularProgressIndicator(modifier = Modifier.padding(horizontal = 20.dp))
            error?.let { AppText(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp)) }
            entries.forEach { entry ->
                val (record, mount) = entry
                key(record.manifest.id, mount.id) {
                    AppPreference(
                        title = mount.title.ifBlank { record.manifest.name },
                        subtitle = record.manifest.name.takeIf { mount.title.isNotBlank() && it != mount.title },
                        showChevron = false,
                        onClick = if (running) null else ({
                            if (!running) {
                                val snapshot = input()
                                selected = entry
                                lastSnapshot = snapshot
                                callbackTurn = 0
                                executeAction(entry, snapshot, isCallback = false)
                            }
                        }),
                    )
                }
            }
        }
    }
}
