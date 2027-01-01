package com.android.purebilibili.core.player.audio

import java.util.Locale
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class AudioOutputRouteKind(private val defaultLabel: String) {
    BLUETOOTH_A2DP("蓝牙 A2DP"),
    BLUETOOTH_LE_AUDIO("蓝牙 LE Audio"),
    BLUETOOTH_SCO("蓝牙通话"),
    BLUETOOTH_SPEAKER("蓝牙音箱"),
    WIRED_HEADSET("有线耳机"),
    USB_AUDIO("USB 音频"),
    SPEAKER("扬声器"),
    OTHER("其他音频设备"),
    UNKNOWN("输出设备待确认"),;
    val label: String
        get() = when (this) {
            BLUETOOTH_A2DP -> R.string.w17_aud_route_a2dp
            BLUETOOTH_LE_AUDIO -> R.string.w17_aud_route_le
            BLUETOOTH_SCO -> R.string.w17_aud_route_hfp
            BLUETOOTH_SPEAKER -> R.string.w17_aud_route_bt_spk
            WIRED_HEADSET -> R.string.w17_aud_route_wired
            USB_AUDIO -> R.string.w17_aud_route_usb
            SPEAKER -> R.string.w17_aud_route_speaker
            OTHER -> R.string.w17_aud_route_other
            UNKNOWN -> R.string.w17_aud_route_unknown
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
}

internal data class AudioOutputDeviceInfo(
    val kind: AudioOutputRouteKind,
    val productName: String = "",
    val deviceId: Int = 0,
    val address: String = "",
) {
    val isBluetoothMedia: Boolean
        get() = kind == AudioOutputRouteKind.BLUETOOTH_A2DP ||
            kind == AudioOutputRouteKind.BLUETOOTH_LE_AUDIO

    val isBluetoothSco: Boolean
        get() = kind == AudioOutputRouteKind.BLUETOOTH_SCO

    val isBluetooth: Boolean
        get() = isBluetoothMedia || isBluetoothSco || kind == AudioOutputRouteKind.BLUETOOTH_SPEAKER

    val isHeadphoneLike: Boolean
        get() = isBluetoothMedia ||
            kind == AudioOutputRouteKind.WIRED_HEADSET ||
            kind == AudioOutputRouteKind.USB_AUDIO

    /** 用于分设备记忆音效预设的稳定键；蓝牙耳机按有效地址或产品名归一化，外放统一归为 speaker。 */
    fun profileStorageKey(): String? = when {
        isUsableDeviceAddress(address) && kind != AudioOutputRouteKind.SPEAKER &&
            kind != AudioOutputRouteKind.UNKNOWN && !isBluetoothSco -> {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(address.trim().toByteArray(Charsets.UTF_8))
                .take(12).joinToString("") { "%02x".format(Locale.ROOT, it) }
            if (isBluetooth) "bt_$digest" else "${kind.name.lowercase(Locale.ROOT)}_$digest"
        }
        isBluetoothMedia || kind == AudioOutputRouteKind.BLUETOOTH_SPEAKER -> {
            val normalized = productName
                .trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\u4e00-\\u9fa5]+"), "_")
                .trim('_')
                .take(40)
            val fallback = if (kind == AudioOutputRouteKind.BLUETOOTH_SPEAKER) "bt_speaker" else "bt_generic"
            if (normalized.isNotEmpty()) "bt_$normalized" else fallback
        }
        kind == AudioOutputRouteKind.WIRED_HEADSET -> "wired_headset"
        kind == AudioOutputRouteKind.USB_AUDIO -> "usb_audio"
        kind == AudioOutputRouteKind.SPEAKER -> "speaker"
        else -> null
    }

    fun formatBadge(): String {
        val cleanName = productName.trim()
        return when {
            isBluetoothMedia && cleanName.isNotEmpty() -> "$cleanName · ${kind.label}"
            isBluetoothSco && cleanName.isNotEmpty() -> "$cleanName · ${kind.label}"
            kind == AudioOutputRouteKind.USB_AUDIO && cleanName.isNotEmpty() -> "$cleanName · ${kind.label}"
            else -> kind.label
        }
    }

    companion object {
        val UNKNOWN = AudioOutputDeviceInfo(kind = AudioOutputRouteKind.UNKNOWN)
        val SPEAKER = AudioOutputDeviceInfo(kind = AudioOutputRouteKind.SPEAKER)
    }
}

private val PLACEHOLDER_DEVICE_ADDRESSES = setOf(
    "00:00:00:00:00:00",
    "02:00:00:00:00:00",
)

internal fun isUsableDeviceAddress(address: String): Boolean {
    val trimmed = address.trim()
    if (trimmed.isEmpty()) return false
    return trimmed.lowercase(Locale.ROOT) !in PLACEHOLDER_DEVICE_ADDRESSES
}

/**
 * Android 13+ `getAudioDevicesForAttributes` 在 LE Audio 广播、双蓝牙音频共享或双耳助听器等场景下
 * 可能返回多个活跃输出设备；按媒体输出优先级挑选代表设备，避免退化为 UNKNOWN。
 */
internal fun selectPreferredMediaRouteDevice(
    devices: List<AudioOutputDeviceInfo>,
): AudioOutputDeviceInfo {
    if (devices.isEmpty()) return AudioOutputDeviceInfo.UNKNOWN
    if (devices.size == 1) return devices[0]
    return devices.minByOrNull { device ->
        when (device.kind) {
            AudioOutputRouteKind.BLUETOOTH_LE_AUDIO -> 0
            AudioOutputRouteKind.BLUETOOTH_A2DP -> 1
            AudioOutputRouteKind.USB_AUDIO -> 2
            AudioOutputRouteKind.WIRED_HEADSET -> 3
            AudioOutputRouteKind.BLUETOOTH_SPEAKER -> 4
            AudioOutputRouteKind.BLUETOOTH_SCO -> 5
            AudioOutputRouteKind.SPEAKER -> 6
            AudioOutputRouteKind.OTHER -> 7
            AudioOutputRouteKind.UNKNOWN -> 8
        }
    } ?: AudioOutputDeviceInfo.UNKNOWN
}

/** 蓝牙/线控耳机下一曲、上一曲按键在播放器中的语义策略。 */
enum class BluetoothMediaButtonBehavior(
    val storageKey: String,
    private val defaultLabel: String,
    private val defaultDescription: String,
) {
    QUEUE_TRACK(
        storageKey = "queue",
        defaultLabel = "切集 / 切曲（默认）",
        defaultDescription = "双击下一集、三击上一集，保持系统默认习惯",
    ),
    SMART_VIDEO_SEEK(
        storageKey = "smart_seek",
        defaultLabel = "智能适配（长视频快进退 15 秒）",
        defaultDescription = "多 P / 播单内切曲，单视频播放时改为快进 / 后退 15 秒",
    ),
    SEEK_15S(
        storageKey = "seek_15s",
        defaultLabel = "始终快进 / 后退 15 秒",
        defaultDescription = "耳机上下曲按键统一改为 15 秒步进，避免听播客误切视频",
    );
    val label: String
        get() = when (this) {
            QUEUE_TRACK -> R.string.w17_bt_btn_track
            SMART_VIDEO_SEEK -> R.string.w17_bt_btn_smart
            SEEK_15S -> R.string.w17_bt_btn_seek15
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            QUEUE_TRACK -> R.string.pb_enum_media_btn_queue_desc
            SMART_VIDEO_SEEK -> R.string.pb_enum_media_btn_smart_desc
            SEEK_15S -> R.string.pb_enum_media_btn_seek_desc
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromStorageKey(raw: String?): BluetoothMediaButtonBehavior =
            entries.firstOrNull { it.storageKey == raw } ?: QUEUE_TRACK
    }
}

internal enum class BluetoothNavigationAction {
    NEXT_ITEM,
    PREVIOUS_ITEM,
    SEEK_FORWARD_15S,
    SEEK_BACKWARD_15S,
}

internal enum class BluetoothMediaButtonDecision {
    PASS_THROUGH,
    CONSUME_ONLY,
    CONSUME_AND_SEEK,
}

/**
 * 蓝牙/键盘上下曲按键映射为 15 秒快进退时，确保 ACTION_DOWN / ACTION_UP 成对消费，
 * 并忽略长按连发，避免松手时把未配对的 ACTION_UP 泄露给 MediaSession 默认切曲逻辑。
 */
internal class BluetoothMediaButtonSeekTracker {
    private var consumedKeyCode: Int? = null

    fun onKeyEvent(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        isSeekNavigation: Boolean,
    ): BluetoothMediaButtonDecision = when (action) {
        android.view.KeyEvent.ACTION_DOWN -> {
            if (!isSeekNavigation) {
                consumedKeyCode = null
                BluetoothMediaButtonDecision.PASS_THROUGH
            } else {
                consumedKeyCode = keyCode
                if (repeatCount == 0) {
                    BluetoothMediaButtonDecision.CONSUME_AND_SEEK
                } else {
                    BluetoothMediaButtonDecision.CONSUME_ONLY
                }
            }
        }
        android.view.KeyEvent.ACTION_UP -> {
            if (consumedKeyCode == keyCode) {
                consumedKeyCode = null
                BluetoothMediaButtonDecision.CONSUME_ONLY
            } else {
                BluetoothMediaButtonDecision.PASS_THROUGH
            }
        }
        else -> BluetoothMediaButtonDecision.PASS_THROUGH
    }

    fun reset() {
        consumedKeyCode = null
    }
}

internal const val BLUETOOTH_MEDIA_SEEK_STEP_MS = 15_000L
internal const val BLUETOOTH_DISCONNECT_REWIND_MS = 2_500L
internal const val BLUETOOTH_DISCONNECT_MIN_POSITION_MS = 3_000L
internal const val BLUETOOTH_DISCONNECT_RESUME_WINDOW_MS = 10 * 60 * 1000L
internal const val BLUETOOTH_RESUME_FADE_IN_MS = 320L
internal const val BLUETOOTH_AV_SYNC_MIN_OFFSET_MS = -300
internal const val BLUETOOTH_AV_SYNC_MAX_OFFSET_MS = 300
internal const val BLUETOOTH_AV_SYNC_STEP_MS = 25
internal const val BLUETOOTH_CALIBRATOR_BEAT_PERIOD_MS = 800L
internal fun clampBluetoothAvSyncOffsetMs(offsetMs: Int): Int =
    offsetMs.coerceIn(BLUETOOTH_AV_SYNC_MIN_OFFSET_MS, BLUETOOTH_AV_SYNC_MAX_OFFSET_MS)

/** Offset only the position used to schedule video frames; keep the shared media clock intact. */
internal fun adjustVideoPresentationPositionUs(positionUs: Long, offsetMs: Int): Long =
    positionUs + clampBluetoothAvSyncOffsetMs(offsetMs) * 1_000L

/**
 * 分设备音质路由策略：
 * - 开启后，连接蓝牙/有线耳机且当前为「自动」音质时优先尝试 Hi-Res 无损（无 Hi-Res 时由既有链路回落常规最高音质）；
 * - 切回扬声器外放且当前偏好为 Hi-Res / 杜比全景声时，自动回落「自动」常规音轨以节省流量。
 */
internal fun resolveRouteAwareAudioQualityPreference(
    requestedAudioQuality: Int,
    outputDevice: AudioOutputDeviceInfo,
    headphoneHiResPolicyEnabled: Boolean,
    autoQualityId: Int = -1,
    hiResQualityId: Int = 30251,
    dolbyQualityIds: Set<Int> = setOf(30250, 30255),
): Int {
    if (!headphoneHiResPolicyEnabled || outputDevice.kind == AudioOutputRouteKind.UNKNOWN ||
        outputDevice.kind == AudioOutputRouteKind.OTHER || outputDevice.isBluetoothSco
    ) return requestedAudioQuality
    return if (outputDevice.isHeadphoneLike) {
        if (requestedAudioQuality == autoQualityId) hiResQualityId else requestedAudioQuality
    } else {
        if (requestedAudioQuality == hiResQualityId || requestedAudioQuality in dolbyQualityIds) {
            autoQualityId
        } else {
            requestedAudioQuality
        }
    }
}

internal fun formatBluetoothAvSyncOffsetLabel(offsetMs: Int): String {
    val clamped = clampBluetoothAvSyncOffsetMs(offsetMs)
    return when {
        clamped == 0 -> localizedString(R.string.w17_aud_sync_default, "默认同步（0ms）")
        clamped < 0 -> localizedString(R.string.w17_aud_sync_delay_fmt, "声音偏慢 · 画面延后 ${-clamped}ms", -clamped)
        else -> localizedString(R.string.w17_aud_sync_adv_fmt, "声音偏快 · 画面提前 ${clamped}ms", clamped)
    }
}

internal fun formatBluetoothAvSyncBadge(offsetMs: Int): String? {
    val clamped = clampBluetoothAvSyncOffsetMs(offsetMs)
    return when {
        clamped == 0 -> null
        clamped < 0 -> localizedString(R.string.w17_aud_sync_neg_fmt, "同步 ${clamped}ms", clamped)
        else -> localizedString(R.string.w17_aud_sync_pos_fmt, "同步 +${clamped}ms", clamped)
    }
}

/**
 * 决定蓝牙/线控耳机触发「上一曲 / 下一曲」时是切集还是步进快进/快退。
 * 直播流不支持进度回退，始终维持默认切台/队列语义。
 */
internal fun resolveBluetoothNavigationAction(
    isNext: Boolean,
    behavior: BluetoothMediaButtonBehavior,
    hasQueueNavigation: Boolean,
    isLiveMode: Boolean,
): BluetoothNavigationAction {
    if (isLiveMode) {
        return if (isNext) BluetoothNavigationAction.NEXT_ITEM else BluetoothNavigationAction.PREVIOUS_ITEM
    }
    val useSeek = when (behavior) {
        BluetoothMediaButtonBehavior.QUEUE_TRACK -> false
        BluetoothMediaButtonBehavior.SEEK_15S -> true
        BluetoothMediaButtonBehavior.SMART_VIDEO_SEEK -> !hasQueueNavigation
    }
    return when {
        useSeek && isNext -> BluetoothNavigationAction.SEEK_FORWARD_15S
        useSeek -> BluetoothNavigationAction.SEEK_BACKWARD_15S
        isNext -> BluetoothNavigationAction.NEXT_ITEM
        else -> BluetoothNavigationAction.PREVIOUS_ITEM
    }
}

/**
 * 切入耳机/蓝牙设备时若播放器仍开着 >100% 软件增益，自动重置为 100% 防止震耳。
 */
internal fun shouldResetAmplificationForRouteTransition(
    previous: AudioOutputDeviceInfo,
    current: AudioOutputDeviceInfo,
    currentAmplification: Float,
    safeGainEnabled: Boolean,
): Boolean {
    if (!safeGainEnabled) return false
    if (!currentAmplification.isFinite() || currentAmplification <= 1.01f) return false
    if (!current.isHeadphoneLike) return false
    return !previous.isHeadphoneLike || previous.profileStorageKey() != current.profileStorageKey()
}

/** 检测蓝牙媒体耳机断开（从 A2DP / LE Audio 跌回非蓝牙输出）。 */
internal fun isBluetoothDisconnectTransition(
    previous: AudioOutputDeviceInfo,
    current: AudioOutputDeviceInfo,
): Boolean = previous.isBluetoothMedia && !current.isBluetooth &&
    current.kind != AudioOutputRouteKind.UNKNOWN

/** 检测蓝牙通话（SCO / HFP）结束切回高质量蓝牙媒体通道。 */
internal fun isScoToMediaRecovery(
    previous: AudioOutputDeviceInfo,
    current: AudioOutputDeviceInfo,
): Boolean = previous.isBluetoothSco && current.isBluetoothMedia

/**
 * 计算蓝牙断连后恢复播放时的回退目标位置；若进度太靠前或无有效时长则返回 null（仅淡入不回退）。
 */
internal fun resolveDisconnectRewindPositionMs(
    currentPositionMs: Long,
    isLiveMode: Boolean,
    rewindMs: Long = BLUETOOTH_DISCONNECT_REWIND_MS,
): Long? {
    if (isLiveMode) return null
    if (currentPositionMs < BLUETOOTH_DISCONNECT_MIN_POSITION_MS) return null
    return (currentPositionMs - rewindMs).coerceAtLeast(0L)
}

/**
 * 记录一次蓝牙断连导致的暂停窗口；在 10 分钟内重新续播时一次性消费，用于回退 2.5 秒并淡入恢复。
 */
internal class BluetoothDisconnectRewindTracker(
    private val windowMs: Long = BLUETOOTH_DISCONNECT_RESUME_WINDOW_MS,
) {
    private var lastKnownRoute = AudioOutputDeviceInfo.UNKNOWN
    private var bluetoothRouteLostAtMs: Long? = null
    private var pending: PendingResume? = null

    private data class PendingResume(val player: Any, val item: Any, val pausedAtMs: Long)

    fun onRouteChanged(route: AudioOutputDeviceInfo, nowMs: Long) {
        if (route == AudioOutputDeviceInfo.UNKNOWN) return
        if (isBluetoothDisconnectTransition(lastKnownRoute, route)) {
            bluetoothRouteLostAtMs = nowMs
        } else if (route.isBluetoothMedia) {
            bluetoothRouteLostAtMs = null
        }
        lastKnownRoute = route
    }

    fun onNoisyPause(player: Any, item: Any, nowMs: Long) {
        val recentBluetoothExit = bluetoothRouteLostAtMs?.let { nowMs - it in 0L..2_000L } == true
        if (lastKnownRoute.isBluetoothMedia || recentBluetoothExit) {
            pending = PendingResume(player, item, nowMs)
        }
    }

    fun clear() { pending = null }

    fun consumeIfWithinWindow(player: Any, item: Any, nowMs: Long): Boolean {
        val resume = pending ?: return false
        pending = null
        return resume.player === player && resume.item == item && nowMs - resume.pausedAtMs in 0L..windowMs
    }
}
