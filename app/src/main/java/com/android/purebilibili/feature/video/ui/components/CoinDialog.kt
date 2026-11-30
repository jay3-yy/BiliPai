package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key

internal fun canGiveCoins(count: Int, current: Int, cap: Int, balance: Double?): Boolean =
    count in 1..(cap - current).coerceAtLeast(0) &&
        (balance == null || (balance >= 0 && balance >= count))

@Composable
fun CoinDialog(
    visible: Boolean,
    currentCoinCount: Int,
    userBalance: Double?,
    maxCoins: Int = 2,
    onDismiss: () -> Unit,
    onConfirm: (count: Int, alsoLike: Boolean) -> Unit,
    contentKey: Any? = null,
) {
    if (!visible) return
    key(contentKey) {
        CoinTossDialog(currentCoinCount, userBalance, maxCoins, onDismiss, onConfirm)
    }
}
