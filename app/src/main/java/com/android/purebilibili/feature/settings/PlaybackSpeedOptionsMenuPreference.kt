package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.PlaybackSpeedOptionsPreferenceControl
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

/** All materials use a compact entry; only the editor expands the full option list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackSpeedOptionsMenuPreference(
    options: List<Float>,
    defaultSpeed: Float,
    onAddSpeed: (Float) -> Unit,
    onRemoveSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editorVisible by rememberSaveable { mutableStateOf(false) }
    Box(modifier = modifier) {
        AppPreference(
            icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(com.android.purebilibili.feature.settings.SettingsIconRole.PLAYBACK_SPEED),
            title = stringResource(R.string.w8s_speed_list_title),
            subtitle = stringResource(R.string.w16b_spd_menu_sub),
            value = stringResource(R.string.w16b_count_opts_fmt, options.size),
            onClick = { editorVisible = true },
        )
    }
    if (editorVisible) {
        val maxEditorHeight = (LocalConfiguration.current.screenHeightDp * 0.75f).dp
        AppModalBottomSheet(onDismissRequest = { editorVisible = false }) {
            PlaybackSpeedOptionsPreferenceControl(
                options = options,
                defaultSpeed = defaultSpeed,
                onAddSpeed = onAddSpeed,
                onRemoveSpeed = onRemoveSpeed,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxEditorHeight)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            )
        }
    }
}
