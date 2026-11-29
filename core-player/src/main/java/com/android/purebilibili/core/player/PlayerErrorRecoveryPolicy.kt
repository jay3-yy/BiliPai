package com.android.purebilibili.core.player

import androidx.media3.common.PlaybackException

enum class PlayerErrorRecoveryAction {
    FALLBACK_PREMIUM_AUDIO,
    SWITCH_CDN,
    RETRY_NETWORK,
    RETRY_DECODER_FALLBACK,
    RETRY_NON_NETWORK,
    GIVE_UP
}

fun decidePlayerErrorRecovery(
    errorCode: Int,
    hasCdnAlternatives: Boolean,
    retryCount: Int,
    maxRetries: Int,
    cdnSwitchCount: Int,
    maxCdnSwitches: Int,
    isDecoderLikeFailure: Boolean,
    isPremiumAudioFailure: Boolean = false
): PlayerErrorRecoveryAction {
    if (isPremiumAudioFailure) {
        return PlayerErrorRecoveryAction.FALLBACK_PREMIUM_AUDIO
    }
    return if (isNetworkPlaybackError(errorCode)) {
        when {
            hasCdnAlternatives && cdnSwitchCount < maxCdnSwitches -> PlayerErrorRecoveryAction.SWITCH_CDN
            retryCount < maxRetries -> PlayerErrorRecoveryAction.RETRY_NETWORK
            else -> PlayerErrorRecoveryAction.GIVE_UP
        }
    } else {
        when {
            isDecoderLikeFailure && retryCount < 2 -> PlayerErrorRecoveryAction.RETRY_DECODER_FALLBACK
            retryCount < 1 -> PlayerErrorRecoveryAction.RETRY_NON_NETWORK
            else -> PlayerErrorRecoveryAction.GIVE_UP
        }
    }
}

fun isNetworkPlaybackError(errorCode: Int): Boolean {
    return errorCode in listOf(
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
    )
}

fun isDecoderErrorCode(errorCode: Int): Boolean {
    return errorCode in listOf(
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
    )
}

fun isDecoderLikeFailure(
    errorMessage: String?,
    causeClassName: String?,
    errorCode: Int = 0,
): Boolean {
    if (isDecoderErrorCode(errorCode)) return true
    val message = errorMessage.orEmpty().lowercase()
    val cause = causeClassName.orEmpty().lowercase()
    return message.contains("decoder") ||
        message.contains("mediacodec") ||
        message.contains("renderer") ||
        cause.contains("decoder") ||
        cause.contains("mediacodec") ||
        cause.contains("renderer")
}
