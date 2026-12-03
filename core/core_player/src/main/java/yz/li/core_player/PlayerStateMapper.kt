package yz.li.core_player

import androidx.media3.common.C
import androidx.media3.common.Player

/**
 * Player 状态映射器。
 *
 * 把 Media3 [Player] 的当前状态转换成对业务友好的不可变状态 [CorePlayerState]。
 * 单独拆分后，CorePlayerClient 不需要关心 Media3 的 TIME_UNSET、
 * currentMediaItem 等细节。
 */
internal object PlayerStateMapper {

    /** 从 Player 读取完整状态，用于切换、播放状态变化等场景。 */
    fun map(player: Player, playlist: List<PlayItem>): CorePlayerState {
        return CorePlayerState(
            playlist = playlist,
            currentItem = player.currentMediaItem?.let(PlayItemMapper::fromMediaItem),
            currentIndex = player.currentMediaItemIndex,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = readDuration(player),
            playbackState = player.playbackState,
            shuffleModeEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode
        )
    }

    /** 只刷新进度，用于 500ms 定时轮询，避免重建整个状态对象。 */
    fun mapProgress(player: Player, previous: CorePlayerState): CorePlayerState {
        return previous.copy(
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = readDuration(player)
        )
    }

    private fun readDuration(player: Player): Long {
        return player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
    }
}
