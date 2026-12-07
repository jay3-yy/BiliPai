package com.android.purebilibili.core.util
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** B 站 sex 字段只认这三种公开值；空串/未知值一律不展示。 */
fun resolveUserSexLabel(sex: String?): String? =
    sex?.trim()?.takeIf { it == localizedString(R.string.profile_sex_male, "男") || it == localizedString(R.string.profile_sex_female, "女") || it == localizedString(R.string.profile_sex_secret, "保密") }
