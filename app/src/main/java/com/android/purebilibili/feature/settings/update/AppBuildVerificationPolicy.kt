package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

enum class AppBuildVerificationStatus {
    VERIFIED,
    LIKELY_VERIFIED,
    UNVERIFIED
}

data class AppBuildVerificationState(
    val status: AppBuildVerificationStatus,
    val summary: String,
    val sourceCommitSha: String? = null,
    val workflowRunId: String? = null,
    val workflowRunUrl: String? = null,
    val releaseTag: String? = null,
    val localApkSha256: String? = null,
    val remoteApkSha256: String? = null,
    val releaseIsImmutable: Boolean? = null,
    val hasAttestation: Boolean = false
)

enum class AppBuildInfoDialogAction {
    VIEW_VERIFICATION,
    VIEW_BUILD_SOURCE,
    VIEW_BUILD_FINGERPRINT
}

data class AppBuildInfoDialogContent(
    val title: String,
    val value: String,
    val body: String,
    val actionLabel: String,
    val action: AppBuildInfoDialogAction
)

internal fun resolveAppBuildVerificationState(
    currentVersion: String,
    localBuildCommitSha: String,
    localWorkflowRunId: String,
    localWorkflowRunUrl: String,
    localReleaseTag: String,
    localApkSha256: String?,
    remoteRelease: AppUpdateCheckResult?
): AppBuildVerificationState {
    val normalizedCurrentVersion = AppUpdateChecker.normalizeVersion(currentVersion)
    val normalizedLocalTag = AppUpdateChecker.normalizeVersion(localReleaseTag)
    val hasEmbeddedProvenance = localBuildCommitSha.isNotBlank() &&
        !localBuildCommitSha.equals("local", ignoreCase = true) &&
        localWorkflowRunId.isNotBlank()

    val preferredRemoteAsset = remoteRelease?.assets?.let(::selectPreferredAppUpdateAsset)
    val remoteDigest = preferredRemoteAsset?.sha256Digest
        ?: remoteRelease?.buildMetadata?.artifacts
            ?.firstOrNull { artifact -> preferredRemoteAsset?.name == artifact.name }
            ?.sha256
    val remoteCommit = remoteRelease?.buildMetadata?.gitCommitSha?.takeIf { it.isNotBlank() }
    val remoteRunId = remoteRelease?.buildMetadata?.workflowRunId?.takeIf { it.isNotBlank() }
    val remoteRunUrl = remoteRelease?.buildMetadata?.workflowRunUrl?.takeIf { it.isNotBlank() }
    val remoteTag = remoteRelease?.buildMetadata?.releaseTag?.takeIf { it.isNotBlank() }
        ?: remoteRelease?.latestVersion?.takeIf { it.isNotBlank() }?.let { "v$it" }
    val hasAttestation = remoteRelease?.verificationMetadata?.attestationUrl?.isNotBlank() == true
    val remoteMatchesCurrentVersion = remoteRelease?.latestVersion == normalizedCurrentVersion
    val digestMatches = localApkSha256 != null && remoteDigest != null &&
        localApkSha256.equals(remoteDigest, ignoreCase = true)
    val metadataMatchesLocalBuild = if (remoteRelease?.buildMetadata != null) {
        remoteCommit == localBuildCommitSha &&
            remoteRunId == localWorkflowRunId &&
            AppUpdateChecker.normalizeVersion(remoteTag.orEmpty()) == normalizedLocalTag
    } else {
        false
    }

    if (
        hasEmbeddedProvenance &&
        remoteRelease != null &&
        !remoteRelease.releaseIsImmutable &&
        remoteMatchesCurrentVersion &&
        metadataMatchesLocalBuild
    ) {
        return AppBuildVerificationState(
            status = AppBuildVerificationStatus.UNVERIFIED,
            summary = if (hasAttestation) {
                localizedString(R.string.w16a_ver_rel_prov_mut, "已找到同版本GitHub Release和provenance，但发布内容仍可修改，暂不能确认。")
            } else {
                localizedString(R.string.w16a_ver_rel_mut, "已找到同版本GitHub Release，但发布内容仍可修改，暂不能确认。")
            },
            sourceCommitSha = remoteCommit ?: localBuildCommitSha,
            workflowRunId = remoteRunId ?: localWorkflowRunId,
            workflowRunUrl = remoteRunUrl ?: localWorkflowRunUrl,
            releaseTag = remoteTag ?: localReleaseTag,
            localApkSha256 = localApkSha256,
            remoteApkSha256 = remoteDigest,
            releaseIsImmutable = false,
            hasAttestation = hasAttestation
        )
    }

    if (
        remoteRelease != null &&
        !remoteRelease.releaseIsImmutable &&
        remoteMatchesCurrentVersion &&
        digestMatches
    ) {
        return AppBuildVerificationState(
            status = AppBuildVerificationStatus.LIKELY_VERIFIED,
            summary = if (hasAttestation) {
                localizedString(R.string.w16a_ver_sha_prov_mut, "安装包 SHA-256与GitHub Release一致，并有provenance；发布内容仍可修改，暂不能确认。")
            } else {
                localizedString(R.string.w16a_ver_sha_mut, "安装包 SHA-256与GitHub Release一致；发布内容仍可修改，暂不能确认。")
            },
            sourceCommitSha = remoteCommit,
            workflowRunId = remoteRunId,
            workflowRunUrl = remoteRunUrl,
            releaseTag = remoteTag,
            localApkSha256 = localApkSha256,
            remoteApkSha256 = remoteDigest,
            releaseIsImmutable = false,
            hasAttestation = hasAttestation
        )
    }

    if (
        hasEmbeddedProvenance &&
        remoteRelease != null &&
        remoteRelease.releaseIsImmutable &&
        remoteMatchesCurrentVersion &&
        digestMatches &&
        metadataMatchesLocalBuild
    ) {
        return AppBuildVerificationState(
            status = AppBuildVerificationStatus.VERIFIED,
            summary = if (hasAttestation) {
                localizedString(R.string.w16a_ver_full_prov_imm, "版本、来源和安装包 SHA-256与GitHub Release一致；发布已锁定，并有provenance。")
            } else {
                localizedString(R.string.w16a_ver_full_imm, "版本、来源和安装包 SHA-256与GitHub Release一致，发布内容已锁定。")
            },
            sourceCommitSha = remoteCommit ?: localBuildCommitSha,
            workflowRunId = remoteRunId ?: localWorkflowRunId,
            workflowRunUrl = remoteRunUrl ?: localWorkflowRunUrl,
            releaseTag = remoteTag ?: localReleaseTag,
            localApkSha256 = localApkSha256,
            remoteApkSha256 = remoteDigest,
            releaseIsImmutable = true,
            hasAttestation = hasAttestation
        )
    }

    if (
        remoteRelease != null &&
        remoteRelease.releaseIsImmutable &&
        remoteMatchesCurrentVersion &&
        digestMatches
    ) {
        return AppBuildVerificationState(
            status = AppBuildVerificationStatus.LIKELY_VERIFIED,
            summary = if (hasAttestation) {
                localizedString(R.string.w16a_ver_sha_prov_imm_nosrc, "安装包 SHA-256与已锁定的GitHub Release一致，并有provenance；包内来源信息不完整，只能核对发布信息。")
            } else {
                localizedString(R.string.w16a_ver_sha_imm_nosrc, "安装包 SHA-256与已锁定的GitHub Release一致；包内来源信息不完整，只能核对发布信息。")
            },
            sourceCommitSha = remoteCommit,
            workflowRunId = remoteRunId,
            workflowRunUrl = remoteRunUrl,
            releaseTag = remoteTag,
            localApkSha256 = localApkSha256,
            remoteApkSha256 = remoteDigest,
            releaseIsImmutable = true,
            hasAttestation = hasAttestation
        )
    }

    if (hasEmbeddedProvenance) {
        val likelySummary = if (remoteRelease?.releaseIsImmutable == false) {
            if (hasAttestation) {
                localizedString(R.string.w16a_ver_src_prov_mut, "已找到版本来源和provenance，但GitHub Release仍可修改，暂不能确认。")
            } else {
                localizedString(R.string.w16a_ver_src_mut, "已找到版本来源，但GitHub Release仍可修改，暂不能确认。")
            }
        } else {
            if (hasAttestation) {
                localizedString(R.string.w16a_ver_src_prov_need_sha, "已有版本来源和provenance，还需核对GitHub Release的安装包 SHA-256。")
            } else {
                localizedString(R.string.w16a_ver_src_need_sha, "已有版本来源，还需核对GitHub Release的安装包 SHA-256。")
            }
        }
        return AppBuildVerificationState(
            status = AppBuildVerificationStatus.LIKELY_VERIFIED,
            summary = likelySummary,
            sourceCommitSha = remoteCommit ?: localBuildCommitSha,
            workflowRunId = remoteRunId ?: localWorkflowRunId,
            workflowRunUrl = remoteRunUrl ?: localWorkflowRunUrl,
            releaseTag = remoteTag ?: localReleaseTag,
            localApkSha256 = localApkSha256,
            remoteApkSha256 = remoteDigest,
            releaseIsImmutable = remoteRelease?.releaseIsImmutable,
            hasAttestation = hasAttestation
        )
    }

    return AppBuildVerificationState(
        status = AppBuildVerificationStatus.UNVERIFIED,
        summary = if (hasAttestation) {
            localizedString(R.string.w16a_ver_prov_insuff, "已有provenance，但GitHub Release信息不足，暂时无法核对安装包。")
        } else {
            localizedString(R.string.w16a_ver_rel_insuff, "GitHub Release信息不足，暂时无法确认源码与安装包是否一致。")
        },
        sourceCommitSha = remoteCommit,
        workflowRunId = remoteRunId,
        workflowRunUrl = remoteRunUrl,
        releaseTag = remoteTag,
        localApkSha256 = localApkSha256,
        remoteApkSha256 = remoteDigest,
        releaseIsImmutable = remoteRelease?.releaseIsImmutable,
        hasAttestation = hasAttestation
    )
}

internal fun resolveAppBuildVerificationLabel(
    status: AppBuildVerificationStatus
): String {
    return when (status) {
        AppBuildVerificationStatus.VERIFIED -> localizedString(R.string.w16a_verified, "已验证")
        AppBuildVerificationStatus.LIKELY_VERIFIED -> localizedString(R.string.w16a_likely_verified, "基本可验证")
        AppBuildVerificationStatus.UNVERIFIED -> localizedString(R.string.about_verification_unverified, "未验证")
    }
}

internal fun resolveBuildSourceValue(
    commitSha: String?,
    fallback: String = localizedString(R.string.settings_build_source_local, "本地构建")
): String {
    val normalized = commitSha?.trim().orEmpty()
    if (normalized.isBlank() || normalized.equals("local", ignoreCase = true)) return fallback
    return normalized.take(7)
}

internal fun resolveBuildSourceSubtitle(
    workflowRunId: String?,
    releaseTag: String?
): String {
    val workflow = workflowRunId?.takeIf { it.isNotBlank() }?.let { "workflow #$it" }
    val tag = releaseTag?.takeIf { it.isNotBlank() }?.let { "tag $it" }
    return listOfNotNull(workflow, tag).joinToString(" · ").ifBlank { localizedString(R.string.w16a_ver_no_rel_tag, "未关联 GitHub GitHub Release") }
}

internal fun resolveBuildFingerprintValue(
    sha256: String?,
    fallback: String = localizedString(R.string.settings_build_fingerprint_unavailable, "未读取")
): String {
    val normalized = sha256?.trim().orEmpty()
    if (normalized.isBlank()) return fallback
    return normalized.take(12)
}

internal fun resolveBuildFingerprintSubtitle(
    localApkSha256: String?,
    remoteApkSha256: String?,
    releaseIsImmutable: Boolean?,
    hasAttestation: Boolean
): String {
    if (localApkSha256.isNullOrBlank()) {
        return localizedString(R.string.w16a_ver_no_local_sha, "尚未读取安装包 SHA-256。")
    }
    if (remoteApkSha256.isNullOrBlank()) {
        return if (hasAttestation) {
            localizedString(R.string.w16a_ver_sha_wait_prov, "这是当前安装包的SHA-256。已有provenance，等待GitHub Release的SHA-256。")
        } else {
            localizedString(R.string.w16a_ver_sha_manual, "这是当前安装包的SHA-256，可与 GitHub 发布页中的SHA-256对照。")
        }
    }

    val digestMatches = localApkSha256.equals(remoteApkSha256, ignoreCase = true)
    if (!digestMatches) {
        return localizedString(R.string.w16a_ver_sha_mismatch, "安装包 SHA-256与GitHub Release不一致，请检查安装包来源。")
    }

    return when (releaseIsImmutable) {
        true -> if (hasAttestation) {
            localizedString(R.string.w16a_ver_dlg_full_prov, "SHA-256与GitHub Release一致；发布已锁定，并有provenance。")
        } else {
            localizedString(R.string.w16a_ver_dlg_full_imm, "SHA-256与GitHub Release一致，发布内容已锁定。")
        }
        false -> if (hasAttestation) {
            localizedString(R.string.w16a_ver_dlg_mut, "SHA-256与当前GitHub Release一致，但发布内容仍可修改。")
        } else {
            localizedString(R.string.w16a_ver_dlg_mut, "SHA-256与当前GitHub Release一致，但发布内容仍可修改。")
        }
        else -> localizedString(R.string.w16a_ver_dlg_need_src, "已读取GitHub Release的SHA-256，还需结合版本来源核对。")
    }
}

internal fun resolveVerificationDialogContent(
    label: String,
    summary: String
): AppBuildInfoDialogContent {
    return AppBuildInfoDialogContent(
        title = localizedString(R.string.about_apk_verification_title, "安装包来源验证"),
        value = label,
        body = summary,
        actionLabel = localizedString(R.string.w16a_ver_act_prov, "查看证明"),
        action = AppBuildInfoDialogAction.VIEW_VERIFICATION
    )
}

internal fun resolveBuildSourceDialogContent(
    value: String,
    subtitle: String
): AppBuildInfoDialogContent {
    return AppBuildInfoDialogContent(
        title = localizedString(R.string.about_build_source_title, "版本来源"),
        value = value,
        body = subtitle,
        actionLabel = localizedString(R.string.w16a_ver_act_src, "查看来源"),
        action = AppBuildInfoDialogAction.VIEW_BUILD_SOURCE
    )
}

internal fun resolveBuildFingerprintDialogContent(
    value: String,
    fullValue: String,
    subtitle: String
): AppBuildInfoDialogContent {
    val resolvedFullValue = fullValue.ifBlank { value }
    val body = buildString {
        append(localizedString(R.string.w16a_ver_full_sha_prefix, "完整 SHA-256："))
        append('\n')
        append(resolvedFullValue)
        if (subtitle.isNotBlank()) {
            append("\n\n")
            append(subtitle)
        }
    }
    return AppBuildInfoDialogContent(
        title = "SHA-256",
        value = value,
        body = body,
        actionLabel = localizedString(R.string.w16a_ver_act_prov, "查看证明"),
        action = AppBuildInfoDialogAction.VIEW_BUILD_FINGERPRINT
    )
}
