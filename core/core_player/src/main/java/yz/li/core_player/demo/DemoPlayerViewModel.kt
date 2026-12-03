package yz.li.core_player.demo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.Player
import yz.li.core_player.CorePlayerClient
import yz.li.core_player.PlayItem

/**
 * 播放器示例 ViewModel。
 *
 * 展示推荐的接入方式：
 * 1. 在 ViewModel 中持有唯一的 [CorePlayerClient]；
 * 2. 对外直接暴露 [state] 和 [errors] 两条 Flow；
 * 3. ViewModel 销毁时释放播放器客户端。
 *
 * 该 ViewModel 只用于演示，不属于播放器核心能力。
 */
class DemoPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val player = CorePlayerClient(application)

    /** 播放状态流，包含当前项、索引、进度、播放状态、队列、随机与循环模式。 */
    val state = player.state

    /** 自定义错误流，包含连接失败、网络、音源、解码等错误。 */
    val errors = player.errors

    /** 注入示例播放列表、播放顺序和自定义字段。 */
    fun preparePlaylist() {
        val items = listOf(
            PlayItem(
                id = "song_1",
                uri = "https://example.com/audio/1.mp3",
                title = "歌曲 1",
                artist = "歌手 A",
                artworkUri = "https://example.com/cover/1.jpg",
                order = 2,
                extras = mapOf(
                    "albumId" to "album_001",
                    "durationMs" to 210000L,
                    "isVip" to false,
                    "score" to 9.5
                )
            ),
            PlayItem(
                id = "song_2",
                uri = "https://example.com/audio/2.mp3",
                title = "歌曲 2",
                artist = "歌手 B",
                artworkUri = "https://example.com/cover/2.jpg",
                order = 1,
                extras = mapOf(
                    "albumId" to "album_002",
                    "tag" to "推荐"
                )
            ),
            PlayItem(
                id = "song_3",
                uri = "https://example.com/audio/3.mp3",
                title = "歌曲 3",
                artist = "歌手 C",
                order = 3
            )
        )

        player.setPlaylist(
            items = items,
            // orderIds 优先级高于 PlayItem.order，可用于业务动态注入播放顺序。
            orderIds = listOf("song_2", "song_1", "song_3"),
            startIndex = 0,
            startPositionMs = 0L,
            autoPlay = false
        )
    }

    fun playOrPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun next() = player.skipNext()

    fun previous() = player.skipPrevious()

    fun seekTo(positionMs: Long) {
        player.seekTo(player.currentIndex, positionMs)
    }

    fun setShuffle(enabled: Boolean) {
        player.setShuffleModeEnabled(enabled)
    }

    fun cycleRepeatMode() {
        val nextMode = when (state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.setRepeatMode(nextMode)
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
