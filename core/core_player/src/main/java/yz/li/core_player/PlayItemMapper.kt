package yz.li.core_player

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/**
 * [PlayItem] 与 Media3 [MediaItem] 之间的转换器。
 *
 * 自定义字段统一放进 Bundle 并挂在 MediaItem.tag 上，
 * 这样 MediaSession / 通知栏 / 业务侧回调都能拿到同一份数据。
 */
internal object PlayItemMapper {

    private const val KEY_ID = "core_player_id"
    private const val KEY_URI = "core_player_uri"
    private const val KEY_ORDER = "core_player_order"
    private const val KEY_EXTRAS = "core_player_extras"

    fun toMediaItem(item: PlayItem): MediaItem {
        val extrasBundle = Bundle().apply {
            item.extras.forEach { (key, value) -> putValue(key, value) }
        }
        val payload = Bundle().apply {
            putString(KEY_ID, item.id)
            putString(KEY_URI, item.uri)
            putInt(KEY_ORDER, item.order)
            putBundle(KEY_EXTRAS, extrasBundle)
        }

        return MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.uri)
            .setTag(payload)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.artist)
                    .setArtworkUri(item.artworkUri?.let(Uri::parse))
                    .build()
            )
            .build()
    }

    @Suppress("DEPRECATION")
    fun fromMediaItem(mediaItem: MediaItem): PlayItem? {
        val payload = mediaItem.localConfiguration?.tag as? Bundle ?: return null
        val id = payload.getString(KEY_ID)
            ?: mediaItem.mediaId.takeIf { it.isNotBlank() }
            ?: return null
        val uri = payload.getString(KEY_URI)
            ?: mediaItem.localConfiguration?.uri?.toString().orEmpty()
        if (uri.isBlank()) return null

        val extras = payload.getBundle(KEY_EXTRAS)?.let { bundle ->
            bundle.keySet().associateWith { key -> bundle.get(key) }
        } ?: emptyMap()

        return PlayItem(
            id = id,
            uri = uri,
            title = mediaItem.mediaMetadata.title?.toString() ?: id,
            artist = mediaItem.mediaMetadata.artist?.toString(),
            artworkUri = mediaItem.mediaMetadata.artworkUri?.toString(),
            order = payload.getInt(KEY_ORDER, 0),
            extras = extras
        )
    }

    private fun Bundle.putValue(key: String, value: Any?) {
        when (value) {
            is String -> putString(key, value)
            is Int -> putInt(key, value)
            is Long -> putLong(key, value)
            is Boolean -> putBoolean(key, value)
            is Float -> putFloat(key, value)
            is Double -> putDouble(key, value)
            is Bundle -> putBundle(key, value)
            null -> putString(key, null)
        }
    }
}
