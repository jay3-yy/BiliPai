package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.android.purebilibili.app.PureApplication
import kotlinx.coroutines.flow.first

private val android.content.Context.watchLaterDestinations by preferencesDataStore("watch_later_destinations")

internal object WatchLaterDestination {
    private fun key(mid: Long) = longPreferencesKey("folder_$mid")

    suspend fun read(identity: AccountSessionIdentity): Long? {
        val mid = identity.mid?.takeIf { it > 0 } ?: return null
        return PureApplication.instance.watchLaterDestinations.data.first()[key(mid)]
    }

    suspend fun save(identity: AccountSessionIdentity, folderId: Long?) {
        val mid = requireNotNull(identity.mid)
        require(mid > 0 && (folderId == null || folderId > 0))
        PureApplication.instance.watchLaterDestinations.edit { prefs ->
            check(TokenManager.accountIdentity.value == identity) { "账号已切换，请重试" }
            if (folderId == null) prefs.remove(key(mid)) else prefs[key(mid)] = folderId
        }
    }
}
