package com.android.purebilibili.core.push.official

/**
 * B 站官方推送接入所需的客户端凭据（取自官方客户端 9.25.0 / tv.danmaku.bili）：
 * - 小米推送 AppId/AppKey：manifest 的 BILI_XIAOMI_APPID / BILI_XIAOMI_APPKEY（读取时去掉尾部 L）；
 * - 推送服务 app/appkey/appsec：官方 gripper 的 pushAppId / pushAppKey / pushSecretKey。
 */
internal object OfficialPushConfig {
    const val XIAOMI_APP_ID = "2882303761517136414"
    const val XIAOMI_APP_KEY = "5701713650414"

    const val PUSH_APP = "1"
    const val PUSH_APP_KEY = "64ddfe85dc62eaa4770891a79ae21191"
    const val PUSH_SECRET_KEY = "b0d638a110e7352cc6764bc08f24e550"

    const val MOBI_APP = "android"
    const val APP_VERSION_CODE = 9250300
    const val PUSH_SDK_TYPE_XIAOMI = "2"

    const val TOKEN_URL = "https://api.bilibili.com/x/push/token"
    const val USER_AGENT =
        "Mozilla/5.0 BiliDroid/9.25.0 (bbcallen@gmail.com) os/android model/Android mobi_app/android " +
            "build/9250300 channel/bili innerVer/9250300 osVer/17 network/2"
}
