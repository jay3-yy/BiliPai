package com.android.purebilibili.feature.settings

import androidx.annotation.DrawableRes
import com.android.purebilibili.R

internal enum class DonationPaymentChannel {
    ALIPAY,
    WECHAT,
    WECHAT_ALT,
}

/** 展示、展开过渡与保存共用当前所选渠道对应的赞赏码原图，默认优先支付宝。 */
@DrawableRes
internal fun donationQrResource(channel: DonationPaymentChannel = DonationPaymentChannel.ALIPAY): Int =
    when (channel) {
        DonationPaymentChannel.ALIPAY -> R.drawable.author_qr_alipay
        DonationPaymentChannel.WECHAT -> R.drawable.sponsor_qr_wechat_alt
        DonationPaymentChannel.WECHAT_ALT -> R.drawable.author_qr_wechat
    }
