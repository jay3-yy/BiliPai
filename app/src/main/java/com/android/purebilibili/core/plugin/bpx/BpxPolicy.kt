package com.android.purebilibili.core.plugin.bpx

import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** An unsigned package can identify the same bytes, but cannot authenticate a new release. */
internal fun BpxPreviewPackage.samePublisher(old: InstalledBpxRecord): Boolean =
    manifest.id == old.manifest.id && sourceOrigin == old.sourceOrigin &&
        signerFingerprint == old.signerFingerprint && (sha256 == old.sha256 || signerFingerprint != null)

internal fun BpxPreviewPackage.canInherit(old: InstalledBpxRecord): Boolean =
    samePublisher(old) && old.manifest.permissions == manifest.permissions &&
        old.manifest.mounts.map { it.slot to it.target }.containsAll(manifest.mounts.map { it.slot to it.target })

internal fun BpxPreviewPackage.inheritedSettings(old: InstalledBpxRecord?): Map<String, String> {
    if (old == null || !canInherit(old)) return emptyMap()
    val previousTypes = old.manifest.settings.associate { it.key to it.type }
    val keys = manifest.settings.filter { previousTypes[it.key] == it.type }.map { it.key }.toSet()
    return old.settingValues.filterKeys { it in keys }
}

internal fun BpxPermissions.filterContext(input: JsonObject): JsonObject =
    JsonObject(input.filterKeys { key ->
        when (key) {
            "target", "callback", "keyLabel" -> true
            "draft", "selection" -> draftRead
            "replyTo" -> draftRead || "comments" in videoContext
            "comments", "comment" -> "comments" in videoContext
            "positionMs" -> "playbackPosition" in videoContext
            "subtitles" -> "subtitles" in videoContext
            "candidates" -> "candidates" in videoContext
            "consumedBvids" -> "historySummary" in videoContext
            "bvid", "aid", "cid", "title", "desc", "durationSec", "ownerMid", "ownerName", "url" ->
                "metadata" in videoContext
            else -> false
        }
    })

internal fun BpxPermissions.checkAction(result: BpxActionMenuResult) {
    require(result.copyText.isNullOrBlank() || clipboardWrite) { "扩展未获准写入剪贴板" }
    result.openUri?.takeIf { it.isNotBlank() }?.let { raw ->
        val url = raw.toHttpUrlOrNull()
        require(openExternalLink && url != null && url.isHttps && url.username.isEmpty() &&
            url.password.isEmpty() && !BpxNetworkGuard.isBlockedHostName(url.host)
        ) { "仅允许已授权的外部 HTTPS 链接" }
    }
}

internal fun InstalledBpxRecord.forExport(): InstalledBpxRecord = copy(
    settingValues = BpxSettingsPolicy.stripSensitiveForExport(manifest.settings, settingValues),
    sealedSecrets = null, storageNamespace = "", activationId = "", signerFingerprint = null,
    sourceOrigin = "backup", trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
    lastError = null, lastErrorAtMs = null,
)

internal fun BpxPermissions.checkSheet(sheet: BpxSheetDocument) {
    for (block in sheet.blocks) for (button in block.buttons) {
        checkAction(BpxActionMenuResult(copyText = button.copyText, openUri = button.openUri))
        button.callbackAction?.let { action ->
            require(action.length <= 64) { "回调动作名称过长" }
        }
        button.callbackPayload?.let { payload ->
            require(payload.toByteArray(Charsets.UTF_8).size <= 4 * 1024) { "回调参数超过 4 KiB 限制" }
        }
    }
}
