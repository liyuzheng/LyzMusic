package yz.li.core_player

import androidx.media3.common.Player

/**
 * 播放器对外暴露的不可变状态。
 *
 * 业务侧收集 [CorePlayerClient.state] 后，
 * 可以直接根据 [currentIndex] 做页面自动翻页。
 */
data class CorePlayerState(
    val playlist: List<PlayItem> = emptyList(),
    val currentItem: PlayItem? = null,
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackState: Int = Player.STATE_IDLE,
    val shuffleModeEnabled: Boolean = false,
    @Player.RepeatMode val repeatMode: Int = Player.REPEAT_MODE_OFF
)
