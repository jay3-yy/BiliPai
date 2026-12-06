package com.android.purebilibili.core.util

import androidx.annotation.StringRes
import com.android.purebilibili.core.network.NetworkModule

internal fun coreDataLocalizedString(
    @StringRes id: Int,
    fallback: String,
    vararg args: Any,
): String {
    val ctx = NetworkModule.appContext ?: return fallback
    return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *args)
}
