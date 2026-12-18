package com.android.purebilibili.core.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.android.purebilibili.core.util.Logger
import java.io.File
import java.io.FileOutputStream

private const val TAG = "CustomAppIconStore"
private const val PREFS_NAME = "custom_app_icon_prefs"
private const val KEY_UPDATED_AT = "updated_at"
private const val DIR_NAME = "custom_app_icon"
private const val FILE_NAME = "adaptive_layer.png"

fun customAppIconDir(context: Context): File = File(context.filesDir, DIR_NAME)

fun customAppIconLayerFile(context: Context): File = File(customAppIconDir(context), FILE_NAME)

private fun customAppIconPrefs(context: Context) =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

/** 最近一次保存自定义图标的版本号（毫秒时间戳，单调递增），同时用作快捷方式 ID 后缀。 */
fun getCustomAppIconUpdatedAt(context: Context): Long =
    customAppIconPrefs(context).getLong(KEY_UPDATED_AT, 0L)

fun hasCustomAppIcon(context: Context): Boolean =
    customAppIconLayerFile(context).let { it.isFile && it.length() > 0L }

fun loadCustomAppIconLayer(context: Context): Bitmap? {
    val file = customAppIconLayerFile(context)
    if (!file.isFile) return null
    return try {
        BitmapFactory.decodeFile(file.absolutePath)
    } catch (error: Exception) {
        Logger.w(TAG, "Failed to decode saved custom icon", error)
        null
    }
}

/** 保存 432px 自适应图标图层；先写临时文件再替换，避免写入中断留下损坏图标。 */
fun saveCustomAppIconLayer(context: Context, layer: Bitmap): Boolean {
    val dir = customAppIconDir(context)
    if (!dir.exists() && !dir.mkdirs()) {
        Logger.w(TAG, "Unable to create custom icon directory")
        return false
    }
    val target = File(dir, FILE_NAME)
    val temp = File(dir, "$FILE_NAME.tmp")
    return try {
        FileOutputStream(temp).use { out ->
            if (!layer.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                return false
            }
            out.flush()
        }
        if (target.exists()) {
            target.delete()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        val nextVersion = maxOf(System.currentTimeMillis(), getCustomAppIconUpdatedAt(context) + 1L)
        customAppIconPrefs(context).edit().putLong(KEY_UPDATED_AT, nextVersion).commit()
        true
    } catch (error: Exception) {
        Logger.w(TAG, "Failed to save custom icon layer", error)
        temp.delete()
        false
    }
}

fun clearCustomAppIcon(context: Context): Boolean {
    val file = customAppIconLayerFile(context)
    val deleted = !file.exists() || file.delete()
    customAppIconPrefs(context).edit().remove(KEY_UPDATED_AT).commit()
    return deleted
}
