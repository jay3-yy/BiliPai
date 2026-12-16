package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.DynamicCardButton
import com.android.purebilibili.data.model.response.DynamicMajor

internal data class DynamicMajorCardModel(
    val title: String,
    val subtitle: String,
    val cover: String,
    val jumpUrl: String,
    val kindLabel: String,
    val actionLabel: String = "",
    val enabled: Boolean = true,
)

internal fun resolveDynamicMajorCard(
    major: DynamicMajor?,
    darkTheme: Boolean,
    isOnlyFans: Boolean = false,
    hasVisibleBodyContent: Boolean = false,
): DynamicMajorCardModel? {
    if (major != null) {
        major.common?.takeIf { it.title.isNotBlank() || it.desc.isNotBlank() }?.let { common ->
            return DynamicMajorCardModel(
                title = common.title.ifBlank { common.desc },
                subtitle = common.desc.takeUnless { it == common.title }.orEmpty(),
                cover = common.cover,
                jumpUrl = common.jump_url,
                kindLabel = common.badge?.text.orEmpty().ifBlank { common.label.ifBlank { com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_related_content, "相关内容") } },
            )
        }
        major.music?.takeIf { it.title.isNotBlank() }?.let { music ->
            return DynamicMajorCardModel(
                title = music.title,
                subtitle = music.label,
                cover = music.cover,
                jumpUrl = music.jump_url,
                kindLabel = com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_music, "音乐"),
            )
        }
        major.courses?.takeIf { it.title.isNotBlank() }?.let { courses ->
            return DynamicMajorCardModel(
                title = courses.title,
                subtitle = listOf(courses.sub_title, courses.desc)
                    .filter(String::isNotBlank)
                    .distinct()
                    .joinToString(" · "),
                cover = courses.cover,
                jumpUrl = courses.jump_url,
                kindLabel = courses.badge?.text.orEmpty().ifBlank { com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_course, "课程") },
            )
        }
        major.medialist?.takeIf { it.title.isNotBlank() }?.let { medialist ->
            return DynamicMajorCardModel(
                title = medialist.title,
                subtitle = medialist.sub_title.ifBlank { com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_favorites_folder, "收藏夹") },
                cover = medialist.cover,
                jumpUrl = medialist.jump_url,
                kindLabel = medialist.badge?.text.orEmpty().ifBlank { com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_favorites_folder, "收藏夹") },
            )
        }
        major.upower_common?.takeIf { it.title.isNotBlank() }?.let { upower ->
            val icon = if (darkTheme) upower.icon?.dark_src else upower.icon?.light_src
            return DynamicMajorCardModel(
                title = upower.title,
                subtitle = upower.title_prefix,
                cover = icon.orEmpty().ifBlank {
                    if (darkTheme) upower.background?.dark_src.orEmpty() else upower.background?.light_src.orEmpty()
                },
                jumpUrl = upower.jump_url.ifBlank { upower.button?.jump_url.orEmpty() },
                kindLabel = com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属"),
                actionLabel = resolveDynamicCardButtonLabel(upower.button),
            )
        }
        if (major.blocked != null || major.type == "MAJOR_TYPE_BLOCKED") {
            val blocked = major.blocked
            val rawTitle = blocked?.title?.trim().orEmpty()
            val hintMessage = blocked?.hint_message?.trim().orEmpty()
            val isChargingBlocked = isOnlyFans ||
                blocked?.blocked_type == 1 ||
                blocked?.blocked_type == 3 ||
                blocked?.blocked_type == 4 ||
                rawTitle.contains("充电") ||
                hintMessage.contains("充电")
            val defaultTitle = if (isChargingBlocked) {
                com.android.purebilibili.feature.dynamic.w11DynStr(
                    com.android.purebilibili.R.string.w11_charging_dynamic_title,
                    "充电专属动态",
                )
            } else {
                com.android.purebilibili.feature.dynamic.w11DynStr(
                    com.android.purebilibili.R.string.w11_content_unavail_temp,
                    "内容暂不可用",
                )
            }
            val defaultSubtitle = if (isChargingBlocked) {
                com.android.purebilibili.feature.dynamic.w11DynStr(
                    com.android.purebilibili.R.string.w11_charging_dynamic_hint,
                    "该内容为充电专属动态，充电后可查看完整内容",
                )
            } else {
                ""
            }
            val resolvedTitle = when {
                rawTitle.isNotBlank() -> rawTitle
                hintMessage.isNotBlank() -> hintMessage
                else -> defaultTitle
            }
            val resolvedSubtitle = when {
                rawTitle.isNotBlank() && hintMessage.isNotBlank() && hintMessage != rawTitle -> hintMessage
                rawTitle.isBlank() && hintMessage.isBlank() -> defaultSubtitle
                isChargingBlocked && !resolvedTitle.contains("充电") -> defaultTitle
                else -> ""
            }
            val icon = if (darkTheme) blocked?.icon?.img_dark else blocked?.icon?.img_day
            val bg = if (darkTheme) blocked?.bg_img?.img_dark else blocked?.bg_img?.img_day
            val jumpUrl = blocked?.button?.jump_url?.trim().orEmpty()
            return DynamicMajorCardModel(
                title = resolvedTitle,
                subtitle = resolvedSubtitle,
                cover = icon.orEmpty().ifBlank { bg.orEmpty() },
                jumpUrl = jumpUrl,
                kindLabel = if (isChargingBlocked) {
                    com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属")
                } else {
                    com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_tip_badge, "提示")
                },
                actionLabel = blocked?.button?.text?.trim().orEmpty(),
                enabled = jumpUrl.isNotBlank(),
            )
        }
        major.none?.tips?.takeIf(String::isNotBlank)?.let { tips ->
            return DynamicMajorCardModel(
                title = tips,
                subtitle = com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_content_unavail_temp, "内容暂不可用"),
                cover = "",
                jumpUrl = "",
                kindLabel = com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_tip_badge, "提示"),
                enabled = false,
            )
        }
    }

    if (isOnlyFans && !hasVisibleBodyContent && major?.archive == null) {
        return DynamicMajorCardModel(
            title = com.android.purebilibili.feature.dynamic.w11DynStr(
                com.android.purebilibili.R.string.w11_charging_dynamic_title,
                "充电专属动态",
            ),
            subtitle = com.android.purebilibili.feature.dynamic.w11DynStr(
                com.android.purebilibili.R.string.w11_charging_dynamic_hint,
                "该内容为充电专属动态，充电后可查看完整内容",
            ),
            cover = "",
            jumpUrl = "",
            kindLabel = com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属"),
            enabled = false,
        )
    }

    return null
}

internal fun resolveDynamicCardButtonLabel(button: DynamicCardButton?): String {
    if (button == null) return ""
    return when (button.status) {
        2 -> button.check?.text
        else -> button.uncheck?.text
    }.orEmpty().ifBlank { button.jump_style?.text.orEmpty() }
}
