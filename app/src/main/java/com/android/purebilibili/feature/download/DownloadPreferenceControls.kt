package com.android.purebilibili.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.store.DownloadPreferences
import com.android.purebilibili.core.store.DownloadPreferencesStore
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppCheckbox
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

@Stable
internal class DownloadPreferenceState(preferences: DownloadPreferences, initialQuality: Int) {
    val initialRememberedQuality: Int? = preferences.quality.takeIf { preferences.rememberSelection }
    var selectedQuality by mutableIntStateOf(initialQuality)
    var includeDanmaku by mutableStateOf(!preferences.rememberSelection || preferences.includeDanmaku)
    var includeSubtitle by mutableStateOf(!preferences.rememberSelection || preferences.includeSubtitle)
    var rememberSelection by mutableStateOf(preferences.rememberSelection)
    var saving by mutableStateOf(false)
        private set

    fun alignQualitySelection(availableQualities: List<Int>, fallbackQuality: Int) {
        if (availableQualities.isEmpty() || selectedQuality in availableQualities) return
        selectedQuality = resolvePreferredDownloadQuality(
            availableQualities = availableQualities,
            preferredQuality = initialRememberedQuality,
            currentQuality = fallbackQuality,
        )
    }

    suspend fun confirm(context: android.content.Context, onConfirm: (Int, DownloadOptions) -> Unit) {
        if (saving) return
        val quality = selectedQuality
        val options = DownloadOptions(
            includeDanmaku = includeDanmaku,
            includeSubtitle = includeSubtitle,
        )
        val preferences = DownloadPreferences(
            rememberSelection = rememberSelection,
            quality = quality,
            includeDanmaku = includeDanmaku,
            includeSubtitle = includeSubtitle,
        )
        saving = true
        try {
            DownloadPreferencesStore.save(context, preferences)
            onConfirm(quality, options)
        } finally {
            saving = false
        }
    }
}

// 优先命中内存缓存，避免弹窗打开时因异步读取 DataStore 出现首帧闪跳；未命中时再异步读取。
@Composable
internal fun rememberDownloadPreferenceState(
    qualityOptions: List<Pair<Int, String>>,
    currentQuality: Int,
): DownloadPreferenceState? {
    val context = LocalContext.current.applicationContext
    val qualityIds = remember(qualityOptions) { qualityOptions.map { it.first } }
    val initialCachedState = remember(context) {
        DownloadPreferencesStore.peekCached()?.let { preferences ->
            DownloadPreferenceState(
                preferences,
                resolvePreferredDownloadQuality(
                    qualityIds,
                    preferences.quality.takeIf { preferences.rememberSelection },
                    currentQuality,
                ),
            )
        }
    }
    val state by produceState(initialCachedState, context) {
        if (value != null) return@produceState
        val preferences = DownloadPreferencesStore.read(context)
        value = DownloadPreferenceState(
            preferences,
            resolvePreferredDownloadQuality(
                qualityIds,
                preferences.quality.takeIf { preferences.rememberSelection },
                currentQuality,
            ),
        )
    }
    LaunchedEffect(state, qualityIds, currentQuality) {
        state?.alignQualitySelection(qualityIds, currentQuality)
    }
    return state
}

@Composable
internal fun DownloadPreferenceControls(state: DownloadPreferenceState, modifier: Modifier = Modifier) {
    Column(modifier) {
        DownloadCheckboxRow(
            checked = state.includeDanmaku,
            onCheckedChange = { state.includeDanmaku = it },
            title = stringResource(R.string.w13_dl_pref_cache_dm),
        )
        DownloadCheckboxRow(
            checked = state.includeSubtitle,
            onCheckedChange = { state.includeSubtitle = it },
            title = stringResource(R.string.w13_dl_pref_cache_sub),
        )
        DownloadCheckboxRow(
            checked = state.rememberSelection,
            onCheckedChange = { state.rememberSelection = it },
            title = stringResource(R.string.w13_dl_pref_remember),
        )
        AppText(
            text = if (state.rememberSelection) {
                stringResource(R.string.w13_dl_pref_remember_on_desc)
            } else {
                stringResource(R.string.w13_dl_pref_remember_off_desc)
            },
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun DownloadCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(checked = checked, onCheckedChange = null)
        AppText(text = title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
