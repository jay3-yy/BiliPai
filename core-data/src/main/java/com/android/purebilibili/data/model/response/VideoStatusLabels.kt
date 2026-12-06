package com.android.purebilibili.data.model.response

import kotlinx.serialization.Serializable
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

@Serializable
data class VideoContentBadge(val text: String = "")

/** Keep endpoint metadata separate from navigation type and deduplicate server labels. */
fun resolveVideoStatusLabels(
    cooperation: Boolean = false,
    interactive: Boolean = false,
    course: Boolean = false,
    charging: Boolean = false,
    paid: Boolean = false,
    serverLabels: List<String> = emptyList(),
): List<String> = buildList {
    if (charging) add(coreDataLocalizedString(R.string.cd_charging_only, "充电专属")) else if (paid) add(coreDataLocalizedString(R.string.cd_bgm_paid, "付费"))
    if (course) add(coreDataLocalizedString(R.string.cd_classroom, "课堂"))
    if (cooperation) add(coreDataLocalizedString(R.string.cd_badge_coop, "合作"))
    if (interactive) add(coreDataLocalizedString(R.string.cd_badge_interactive, "互动"))
    addAll(serverLabels.map(String::trim).filter(String::isNotBlank).map {
        when (it) {
            coreDataLocalizedString(R.string.cd_course, "课程") -> coreDataLocalizedString(R.string.cd_classroom, "课堂")
            coreDataLocalizedString(R.string.cd_badge_charging, "充电") -> coreDataLocalizedString(R.string.cd_charging_only, "充电专属")
            else -> it
        }
    })
}.distinct()
