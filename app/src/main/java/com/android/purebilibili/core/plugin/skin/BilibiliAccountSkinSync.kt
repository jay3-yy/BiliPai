package com.android.purebilibili.core.plugin.skin

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request

private const val BILIBILI_USER_EQUIP_SKIN_URL =
    "https://api.bilibili.com/x/garb/v2/user/equip?part=skin"

/**
 * Syncs the currently logged-in Bilibili account's equipped official/VIP skin
 * using the user's own session cookies, converting it into a local `.bpskin` package.
 */
object BilibiliAccountSkinSync {
    private val json = Json { ignoreUnknownKeys = true }

    fun isAccountLoggedIn(): Boolean {
        return !TokenManager.sessDataCache.isNullOrBlank() && (TokenManager.midCache ?: 0L) > 0L
    }

    fun isAccountVip(): Boolean {
        return TokenManager.isVipCache
    }

    fun fetchEquippedAccountSkin(
        remotePackageFetcher: (String) -> ByteArray,
    ): Result<UiSkinImportPackage> = runCatching {
        if (!isAccountLoggedIn()) {
            throw IllegalStateException("请先登录 B 站账号后再同步账号装扮")
        }
        val request = Request.Builder()
            .url(BILIBILI_USER_EQUIP_SKIN_URL)
            .header("User-Agent", "Mozilla/5.0 BiliPai")
            .header("Referer", "https://www.bilibili.com/")
            .build()
        val responseBody = NetworkModule.okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("同步账号装扮失败：HTTP ${response.code}")
            }
            response.body.string()
        }
        val normalizedThemeJsonBytes = extractEquippedSkinJsonBytes(responseBody).getOrThrow()
        UiSkinImportPackageResolver.resolve(
            inputBytes = normalizedThemeJsonBytes,
            remotePackageFetcher = remotePackageFetcher,
        ).getOrThrow()
    }

    /**
     * Pure parser for `/x/garb/v2/user/equip?part=skin` response payloads.
     * Extracts the equipped skin JSON object so `UiSkinImportPackageResolver` can convert it.
     */
    fun extractEquippedSkinJsonBytes(rawResponseJson: String): Result<ByteArray> = runCatching {
        val root = json.parseToJsonElement(rawResponseJson).jsonObject
        val code = root["code"]?.jsonPrimitive?.intOrNull ?: -1
        if (code != 0) {
            val message = root["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: "接口返回错误 ($code)"
            throw IllegalStateException("无法获取当前账号装扮：$message")
        }
        val data = root["data"] as? JsonObject
            ?: throw IllegalStateException("当前账号未装备 B 站主题装扮")
        val itemObj = (data["item"] as? JsonObject) ?: data
        val hasProps = itemObj["properties"] is JsonObject
        val hasSuit = itemObj["suit_items"] is JsonObject
        val hasId = itemObj["item_id"] != null || itemObj["id"] != null
        if (!hasProps && !hasSuit && !hasId) {
            throw IllegalStateException("当前账号未装备可同步的主题皮肤（可在 B 站装扮中心装备大会员/已购皮肤后再同步）")
        }
        itemObj.toString().encodeToByteArray()
    }
}
