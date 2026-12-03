package yz.li.core_player

/**
 * 播放顺序解析器。
 *
 * 支持两种顺序来源：
 * 1. [orderIds]：业务显式传入的 id 顺序，优先级最高；
 * 2. [PlayItem.order]：业务未指定 id 顺序时，按播放项自带排序值升序排列。
 *
 * orderIds 中未出现的播放项会追加到队列尾部，并按 order 排序。
 */
internal object PlaylistOrderResolver {

    fun resolve(
        items: List<PlayItem>,
        orderIds: List<String>?
    ): List<PlayItem> {
        // 相同 id 只保留第一项，避免队列中出现重复播放项。
        val distinct = items.distinctBy { it.id }

        if (orderIds.isNullOrEmpty()) {
            return distinct.sortedBy { it.order }
        }

        val byId = distinct.associateBy { it.id }
        val orderedHead = orderIds.distinct().mapNotNull { byId[it] }
        val remaining = distinct.filter { it.id !in orderIds }.sortedBy { it.order }
        return orderedHead + remaining
    }
}
