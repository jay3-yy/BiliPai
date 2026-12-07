package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.util.HapticType

import com.android.purebilibili.core.ui.AppContentColors
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.ui.Modifier
import androidx.compose.runtime.key
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.repository.ActionRepository
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

@Composable
internal fun CollectionSubscriptionButton(
    collectionId: Long,
    currentBvid: String,
    currentAid: Long,
    immersive: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
) {
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    key(collectionId, accountIdentity) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val subscriptionHaptic = com.android.purebilibili.core.util.rememberVisibleHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
        val cachedSubscription = remember(context, collectionId, accountIdentity) {
            SettingsManager.getCollectionSubscriptionState(context, collectionId)
        }
        val cachedIsSubscribed by cachedSubscription.collectAsStateWithLifecycle(initialValue = null)
        var remoteIsSubscribed by remember(collectionId, accountIdentity) {
            mutableStateOf<Boolean?>(null)
        }
        var isUpdating by remember(collectionId, accountIdentity) { mutableStateOf(false) }
        var queryFailed by remember(accountIdentity) { mutableStateOf(false) }
        var retryRequest by remember(accountIdentity) { mutableStateOf(0) }
        val isSubscribed = remoteIsSubscribed ?: cachedIsSubscribed

        LaunchedEffect(collectionId, currentBvid, currentAid, accountIdentity, isUpdating, retryRequest) {
            if (collectionId <= 0L || currentBvid.isBlank() || isUpdating) return@LaunchedEffect
            val identity = TokenManager.accountIdentity.value
            val result = ActionRepository.checkCollectionSubscriptionStatus(bvid = currentBvid, aid = currentAid)
            currentCoroutineContext().ensureActive()
            if (identity != TokenManager.accountIdentity.value) return@LaunchedEffect
            result
                .onSuccess { subscribed ->
                    if (identity == TokenManager.accountIdentity.value) {
                        remoteIsSubscribed = subscribed
                        SettingsManager.setCollectionSubscription(context, collectionId, subscribed)
                    }
                }
                .onFailure {
                    if (identity == TokenManager.accountIdentity.value) {
                        queryFailed = true
                    }
                }
        }

        AppTextButton(
            enabled = !isUpdating && (isSubscribed != null || queryFailed),
            onClick = {
                if (isSubscribed == null) {
                    queryFailed = false
                    retryRequest += 1
                    return@AppTextButton
                }
                if (collectionId <= 0L) {
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_collection_id_invalid))
                    return@AppTextButton
                }
                if (isUpdating) return@AppTextButton
                val identity = TokenManager.accountIdentity.value
                isUpdating = true
                scope.launch {
                    try {
                        val targetSubscribed = !(isSubscribed ?: return@launch)
                        ActionRepository
                            .setCollectionSubscription(
                                seasonId = collectionId,
                                subscribe = targetSubscribed
                            )
                            .onSuccess { subscribed ->
                                currentCoroutineContext().ensureActive()
                                if (identity != TokenManager.accountIdentity.value) return@onSuccess
                                if (subscribed != isSubscribed) subscriptionHaptic(HapticType.LIGHT)
                                remoteIsSubscribed = subscribed
                                SettingsManager.setCollectionSubscription(context, collectionId, subscribed)
                                AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(if (subscribed) R.string.w10v_collection_subscribed else R.string.w10v_collection_unsubscribed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .onFailure { error ->
                                if (identity != TokenManager.accountIdentity.value) return@onFailure
                                AppStatusPillBus.showOrToast(
                                    context,
                                    error.message ?: context.getString(R.string.w10v_collection_sub_failed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    } finally {
                        if (identity == TokenManager.accountIdentity.value) {
                            isUpdating = false
                        }
                    }
                }
            },
            contentPadding = contentPadding
        ) {
            // 与选集面板订阅动作同一组图标语义：已订阅显示关闭铃铛。
            AppIcon(
                imageVector = if (isSubscribed == true) {
                    Icons.Default.NotificationsOff
                } else {
                    Icons.Default.NotificationsActive
                },
                contentDescription = when {
                    isSubscribed == true -> stringResource(R.string.w10v_unsubscribe_collection)
                    isSubscribed == false -> stringResource(R.string.w10v_subscribe_collection)
                    queryFailed -> stringResource(R.string.w10v_retry_sub_query)
                    else -> null
                },
                tint = if (immersive) {
                    Color.White.copy(alpha = if (isSubscribed == true) 0.92f else 0.78f)
                } else if (isSubscribed == true) {
                    AppContentColors.accent()
                } else {
                    AppContentColors.secondaryText()
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
