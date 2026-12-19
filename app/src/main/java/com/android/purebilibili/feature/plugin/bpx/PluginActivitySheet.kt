@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginFamily
import com.android.purebilibili.core.plugin.PluginLifecycle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.components.AppText
import java.text.DateFormat
import java.util.Date

@Composable
internal fun PluginActivitySheet(onDismiss: () -> Unit) {
    val events by PluginLifecycle.journal.events.collectAsStateWithLifecycle()
    val clock = remember(LocalConfiguration.current) { DateFormat.getTimeInstance(DateFormat.MEDIUM) }
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        AppText(stringResource(R.string.bpx_history), style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .68f)) {
            if (events.isEmpty()) item(key = "empty", contentType = "empty") {
                AppText(stringResource(R.string.bpx_history_empty), modifier = Modifier.padding(20.dp))
            }
            items(events.asReversed(), key = { it.sequence }, contentType = { "event" }) { event ->
                val family = when (event.family) {
                    PluginFamily.BPX -> "BPX"
                    PluginFamily.JS -> "JS"
                    PluginFamily.RULE -> stringResource(R.string.bpx_rule)
                    PluginFamily.BUILTIN -> stringResource(R.string.bpx_builtin)
                    PluginFamily.HOST -> stringResource(R.string.bpx_host)
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    AppText(stringResource(event.change.label()), style = MaterialTheme.typography.bodyLarge)
                    AppText(listOfNotNull(clock.format(Date(event.timestampMs)), family, event.pluginId).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = AppContentColors.secondaryText())
                }
            }
        }
    }
}

internal fun PluginChange.label(): Int = when (this) {
    PluginChange.INSTALLED -> R.string.bpx_installed
    PluginChange.UPDATED -> R.string.bpx_updated
    PluginChange.ENABLED -> R.string.bpx_enabled
    PluginChange.DISABLED -> R.string.bpx_disabled
    PluginChange.REMOVED -> R.string.bpx_removed
    PluginChange.SETTINGS -> R.string.bpx_settings
    PluginChange.TRIPPED -> R.string.bpx_tripped
    PluginChange.ACCOUNT -> R.string.bpx_account
    PluginChange.PAUSED -> R.string.bpx_paused
    PluginChange.RESUMED -> R.string.bpx_resumed
    PluginChange.RESTORED -> R.string.bpx_restored
}
