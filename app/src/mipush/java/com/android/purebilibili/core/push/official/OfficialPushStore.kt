package com.android.purebilibili.core.push.official

import android.content.Context

/** 官方推送注册结果（SharedPreferences：BroadcastReceiver 里也要能同步读写）。 */
internal object OfficialPushStore {
    private const val PREFS = "official_push"
    private const val KEY_REG_ID = "reg_id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun regId(context: Context): String = prefs(context).getString(KEY_REG_ID, "").orEmpty()

    fun setRegId(context: Context, regId: String) {
        prefs(context).edit().putString(KEY_REG_ID, regId).apply()
    }
}
