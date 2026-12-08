package com.android.purebilibili.data.model.response

import com.android.purebilibili.core.network.cdn.CdnUrlClassifier

fun isBiliMcdnTfResource(url: String): Boolean = CdnUrlClassifier.isMcdnTfResource(url)

fun biliMcdnTfProxyUrl(url: String): String? = CdnUrlClassifier.toMcdnTfProxyUrl(url)

fun biliMediaResourcePath(url: String): String? = CdnUrlClassifier.extractMediaResourcePath(url)
