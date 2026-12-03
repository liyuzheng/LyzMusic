package yz.li.core_player

/**
 * 与业务无关的播放项模型。
 *
 * 业务侧只需要提供播放地址、排序值和自定义字段；播放器不关心这些字段的业务含义。
 *
 * @param id 播放项唯一 id，用于外部指定播放顺序。
 * @param uri 音频播放地址。
 * @param title 通知栏标题。
 * @param artist 通知栏副标题。
 * @param artworkUri 通知栏封面地址。
 * @param order 默认排序值，数值越小越靠前。
 * @param extras 业务自定义字段，会随播放项在 MediaSession 中传递。
 */
data class PlayItem(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String? = null,
    val artworkUri: String? = null,
    val order: Int = 0,
    val extras: Map<String, Any?> = emptyMap()
)
