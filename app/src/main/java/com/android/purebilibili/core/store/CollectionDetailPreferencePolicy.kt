package com.android.purebilibili.core.store

import androidx.compose.runtime.Immutable

/** 合集详情页单独记忆的窗口分档，不写入首页网格列数。 */
internal enum class CollectionDetailColumnSlot {
    COMPACT,
    WIDE_PORTRAIT,
    WIDE_LANDSCAPE,
}

/** 未捏合过的分档保持 null，打开时走自动列数，而不是首页已保存的列数。 */
@Immutable
internal data class CollectionDetailGridColumnMemory(
    val compact: Int? = null,
    val widePortrait: Int? = null,
    val wideLandscape: Int? = null,
) {
    fun column(slot: CollectionDetailColumnSlot): Int? = when (slot) {
        CollectionDetailColumnSlot.COMPACT -> compact
        CollectionDetailColumnSlot.WIDE_PORTRAIT -> widePortrait
        CollectionDetailColumnSlot.WIDE_LANDSCAPE -> wideLandscape
    }

    fun withColumn(slot: CollectionDetailColumnSlot, count: Int): CollectionDetailGridColumnMemory {
        val stored = count.coerceIn(1, 7)
        return when (slot) {
            CollectionDetailColumnSlot.COMPACT -> copy(compact = stored)
            CollectionDetailColumnSlot.WIDE_PORTRAIT -> copy(widePortrait = stored)
            CollectionDetailColumnSlot.WIDE_LANDSCAPE -> copy(wideLandscape = stored)
        }
    }
}

internal enum class CollectionArchiveOrder {
    ASCENDING,
    DESCENDING,
}

/** 合集、系列和订阅合集详情使用自己的列数，不跟随首页「跨页面共用列数」。 */
internal fun usesIndependentCollectionGrid(type: String?): Boolean {
    return when (type?.trim()?.lowercase()) {
        "season", "series", "favorite_season" -> true
        else -> false
    }
}

/** 系列接口默认 desc；合集与订阅合集默认不反转，和当前列表顺序一致。 */
internal fun defaultCollectionArchiveOrder(type: String): CollectionArchiveOrder {
    return if (type.trim().lowercase() == "series") {
        CollectionArchiveOrder.DESCENDING
    } else {
        CollectionArchiveOrder.ASCENDING
    }
}

/** seasons_archives_list 的 sort_reverse：倒序才反转。 */
internal fun collectionSeasonSortReverse(order: CollectionArchiveOrder): Boolean {
    return order == CollectionArchiveOrder.DESCENDING
}

internal fun collectionSeriesSortQuery(order: CollectionArchiveOrder): String {
    return if (order == CollectionArchiveOrder.ASCENDING) "asc" else "desc"
}

internal fun collectionArchiveOrderStorageKey(type: String, id: Long): String? {
    if (id <= 0L || !usesIndependentCollectionGrid(type)) return null
    return "${type.trim().lowercase()}:$id"
}

internal fun decodeCollectionArchiveOrders(raw: String?): Map<String, CollectionArchiveOrder> {
    if (raw.isNullOrBlank()) return emptyMap()
    return raw.split(',').mapNotNull { entry ->
        val parts = entry.split('=')
        if (parts.size != 2 || parts[0].isBlank()) return@mapNotNull null
        val order = when (parts[1]) {
            "asc" -> CollectionArchiveOrder.ASCENDING
            "desc" -> CollectionArchiveOrder.DESCENDING
            else -> return@mapNotNull null
        }
        parts[0] to order
    }.toMap()
}

internal fun encodeCollectionArchiveOrders(orders: Map<String, CollectionArchiveOrder>): String {
    return orders.entries.sortedBy { it.key }.joinToString(",") { (key, order) ->
        val token = if (order == CollectionArchiveOrder.ASCENDING) "asc" else "desc"
        "$key=$token"
    }
}

/** 与该合集默认顺序相同的选择不落盘，避免把「从未改过」写成显式值。 */
internal fun upsertCollectionArchiveOrder(
    current: Map<String, CollectionArchiveOrder>,
    type: String,
    id: Long,
    order: CollectionArchiveOrder,
): Map<String, CollectionArchiveOrder> {
    val key = collectionArchiveOrderStorageKey(type, id) ?: return current
    return if (order == defaultCollectionArchiveOrder(type)) {
        current - key
    } else {
        current + (key to order)
    }
}

internal fun resolveStoredCollectionArchiveOrder(
    raw: String?,
    type: String,
    id: Long,
): CollectionArchiveOrder {
    val key = collectionArchiveOrderStorageKey(type, id) ?: return defaultCollectionArchiveOrder(type)
    return decodeCollectionArchiveOrders(raw)[key] ?: defaultCollectionArchiveOrder(type)
}

/** 手势或已保存列数只在自定义开启时生效；临时窄窗只限制当次显示。 */
internal fun resolveCollectionDetailGridColumns(
    customizationEnabled: Boolean,
    automaticColumns: Int,
    selectedColumns: Int?,
    bounds: IntRange,
): Int {
    val requested = if (customizationEnabled) selectedColumns ?: automaticColumns else automaticColumns
    val upper = bounds.last.coerceAtLeast(bounds.first)
    return requested.coerceIn(bounds.first, upper)
}
