package com.android.purebilibili.core.ui

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import java.util.concurrent.ConcurrentHashMap

private data class CachedSymbolVectorKey(
    val symbol: VariableSymbol,
    val weight: Float,
)

private val cachedSymbolVectors = ConcurrentHashMap<CachedSymbolVectorKey, ImageVector>()

/**
 * 将 `miuix-icons-symbol` 的可变符号缓存为静态 [ImageVector]，避免在重组或列表渲染中重复解码轮廓。
 */
fun VariableSymbol.toCachedImageVector(weight: Float = defaultWeight): ImageVector =
    cachedSymbolVectors.computeIfAbsent(CachedSymbolVectorKey(this, weight)) {
        toImageVector(weight = weight)
    }
