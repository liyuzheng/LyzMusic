package yz.li.core_player

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import timber.log.Timber
import java.util.concurrent.ExecutionException

/**
 * 通用播放器客户端。
 *
 * 业务侧只负责注入 [PlayItem] 列表和可选播放顺序，客户端负责：
 * 1. 连接 [CorePlayerService]；
 * 2. 把业务数据转换成 MediaItem；
 * 3. 播放/暂停/上下首/进度控制；
 * 4. 通过 [state] 暴露播放器状态，通过 [errors] 暴露自定义错误。
 *
 * 关键方法和 Player 回调均使用 Timber 打印日志，tag 为 CorePlayerClient。
 */
class CorePlayerClient(context: Context) {

    private val appContext = context.applicationContext

    /** 所有播放器回调都切回主线程，业务侧无需额外切线程更新 UI。 */
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    /** 进度轮询器；高频进度刷新不打印日志，避免刷屏。 */
    private val progressHandler = Handler(Looper.getMainLooper())

    /** 对外暴露的不可变播放状态。 */
    private val _state = MutableStateFlow(CorePlayerState())
    val state: StateFlow<CorePlayerState> = _state.asStateFlow()

    /** 对外暴露的错误流；replay=1 保证新订阅者也能拿到最近一次错误。 */
    private val _errors = MutableSharedFlow<CorePlayerError>(
        replay = 1,
        extraBufferCapacity = 8
    )
    val errors: SharedFlow<CorePlayerError> = _errors.asSharedFlow()

    private var controller: MediaController? = null

    /** Controller 连接是异步的；连接完成前设置的播放列表会暂存到这里。 */
    private var pendingPlaylist: (() -> Unit)? = null

    private val controllerFuture: ListenableFuture<MediaController>

    init {
        Timber.tag(TAG).d("init: build MediaController future")
        val token = SessionToken(
            appContext,
            ComponentName(appContext, CorePlayerService::class.java)
        )
        controllerFuture = MediaController.Builder(appContext, token)
            .setApplicationLooper(Looper.getMainLooper())
            .buildAsync()
        controllerFuture.addListener(
            {
                try {
                    controller = controllerFuture.get()
                    controller?.addListener(playerListener)
                    Timber.tag(TAG).i(
                        "MediaController connected, pendingPlaylist=%s",
                        pendingPlaylist != null
                    )
                    // 补发连接前注入的播放列表。
                    pendingPlaylist?.invoke()
                    pendingPlaylist = null
                    syncStateFromController()
                    startProgressTicker()
                } catch (throwable: Throwable) {
                    Timber.tag(TAG).e(throwable, "MediaController connect failed")
                    reportError(
                        CorePlayerError.SessionConnectFailed(throwable.unwrapExecutionException())
                    )
                }
            },
            mainExecutor
        )
    }

    /** 当前播放项；自定义字段可从 [PlayItem.extras] 读取。 */
    val currentPlayItem: PlayItem?
        get() = _state.value.currentItem

    /** 当前播放项在队列中的索引；-1 表示没有播放项。 */
    val currentIndex: Int
        get() = _state.value.currentIndex

    /** 当前是否正在播放。 */
    val isPlaying: Boolean
        get() = _state.value.isPlaying

    /**
     * 注入播放列表。
     *
     * @param items 播放项列表；必须提供非空播放地址，否则发射 [CorePlayerError.InvalidPlaylist]。
     * @param orderIds 可选播放顺序，传入 id 列表即可覆盖 [PlayItem.order]。
     * @param startIndex 起始播放位置，越界时会自动收敛到合法范围。
     * @param startPositionMs 起始播放进度。
     * @param autoPlay 设置完成后是否立即播放。
     */
    fun setPlaylist(
        items: List<PlayItem>,
        orderIds: List<String>? = null,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = false
    ) {
        Timber.tag(TAG).i(
            "setPlaylist: items=%d, orderIds=%s, startIndex=%d, startPositionMs=%d, autoPlay=%s",
            items.size,
            orderIds?.joinToString(),
            startIndex,
            startPositionMs,
            autoPlay
        )

        if (items.any { it.uri.isBlank() }) {
            Timber.tag(TAG).w("setPlaylist rejected: blank uri found")
            reportError(CorePlayerError.InvalidPlaylist("存在空播放地址"))
            return
        }

        // 顺序解析独立交给 PlaylistOrderResolver，客户端只消费结果。
        val orderedItems = PlaylistOrderResolver.resolve(items, orderIds)
        Timber.tag(TAG).d("playlist resolved: orderedItems=%s", orderedItems.map { it.id })

        val action: () -> Unit = {
            _state.update { it.copy(playlist = orderedItems) }
            val mediaItems = orderedItems.map(PlayItemMapper::toMediaItem)
            if (mediaItems.isEmpty()) {
                Timber.tag(TAG).w("mediaItems is empty, clear controller items")
                controller?.clearMediaItems()
            } else {
                val safeIndex = startIndex.coerceIn(0, mediaItems.lastIndex)
                Timber.tag(TAG).d(
                    "setMediaItems: size=%d, safeIndex=%d, startPositionMs=%d",
                    mediaItems.size,
                    safeIndex,
                    startPositionMs
                )
                controller?.setMediaItems(mediaItems, safeIndex, startPositionMs)
                if (autoPlay) {
                    Timber.tag(TAG).d("autoPlay=true, call play")
                    controller?.play()
                }
            }
            syncStateFromController()
        }

        if (controller != null) {
            action()
        } else {
            Timber.tag(TAG).d("controller not ready, save pending playlist")
            pendingPlaylist = action
        }
    }

    /** 开始播放。 */
    fun play() {
        Timber.tag(TAG).d("play() called, controllerReady=%s", controller != null)
        controller?.play()
    }

    /** 暂停播放。 */
    fun pause() {
        Timber.tag(TAG).d("pause() called, controllerReady=%s", controller != null)
        controller?.pause()
    }

    /** 播放下一首；通知栏下一首按钮最终也走这个能力，队列会自动前进。 */
    fun skipNext() {
        Timber.tag(TAG).d("skipNext() called, currentIndex=%d", currentIndex)
        controller?.seekToNext()
    }

    /** 播放上一首。 */
    fun skipPrevious() {
        Timber.tag(TAG).d("skipPrevious() called, currentIndex=%d", currentIndex)
        controller?.seekToPrevious()
    }

    /** 跳转到指定队列位置和进度。 */
    fun seekTo(index: Int, positionMs: Long = 0L) {
        Timber.tag(TAG).d("seekTo: index=%d, positionMs=%d", index, positionMs)
        controller?.seekTo(index, positionMs)
    }

    /** 开启或关闭随机播放。 */
    fun setShuffleModeEnabled(enabled: Boolean) {
        Timber.tag(TAG).d("setShuffleModeEnabled: %s", enabled)
        controller?.shuffleModeEnabled = enabled
    }

    /** 设置循环模式：关闭、单曲循环或列表循环。 */
    fun setRepeatMode(@Player.RepeatMode repeatMode: Int) {
        Timber.tag(TAG).d("setRepeatMode: %d", repeatMode)
        controller?.repeatMode = repeatMode
    }

    /** 释放与 MediaController 的连接；不会停止已经进入后台的播放服务。 */
    fun release() {
        Timber.tag(TAG).i("release() called")
        progressHandler.removeCallbacks(progressRunnable)
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(controllerFuture)
        controller = null
        pendingPlaylist = null
        _state.update { CorePlayerState() }
    }

    /** 监听 Player 变化，统一刷新 state 或发射 error。 */
    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            Timber.tag(TAG).d(
                "onMediaItemTransition: mediaId=%s, reason=%d, index=%d",
                mediaItem?.mediaId,
                reason,
                controller?.currentMediaItemIndex
            )
            syncStateFromController()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            Timber.tag(TAG).d("onIsPlayingChanged: %s", isPlaying)
            syncStateFromController()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            Timber.tag(TAG).d("onPlaybackStateChanged: %d", playbackState)
            syncStateFromController()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            Timber.tag(TAG).d(
                "onPositionDiscontinuity: reason=%d, oldIndex=%d, newIndex=%d, oldPos=%d, newPos=%d",
                reason,
                oldPosition.mediaItemIndex,
                newPosition.mediaItemIndex,
                oldPosition.positionMs,
                newPosition.positionMs
            )
            syncStateFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            Timber.tag(TAG).d("onShuffleModeEnabledChanged: %s", shuffleModeEnabled)
            syncStateFromController()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            Timber.tag(TAG).d("onRepeatModeChanged: %d", repeatMode)
            syncStateFromController()
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.tag(TAG).e(error, "onPlayerError: code=%s", error.errorCodeName)
            reportError(CorePlayerErrorMapper.map(error))
        }
    }

    /** 进度轮询任务。 */
    private val progressRunnable = object : Runnable {
        override fun run() {
            // 高频回调，刻意不打印日志。
            updateProgress()
            progressHandler.postDelayed(this, PROGRESS_INTERVAL_MS)
        }
    }

    private fun startProgressTicker() {
        progressHandler.removeCallbacks(progressRunnable)
        progressHandler.postDelayed(progressRunnable, PROGRESS_INTERVAL_MS)
    }

    /** 读取 Player 完整状态并更新 StateFlow。 */
    private fun syncStateFromController() {
        val current = controller ?: return
        _state.update { previous -> PlayerStateMapper.map(current, previous.playlist) }
    }

    /** 只刷新进度，避免每次轮询重建整个状态对象。 */
    private fun updateProgress() {
        val current = controller ?: return
        _state.update { previous -> PlayerStateMapper.mapProgress(current, previous) }
    }

    private fun reportError(error: CorePlayerError) {
        Timber.tag(TAG).e("emit error: %s, message=%s", error.javaClass.simpleName, error.message)
        _errors.tryEmit(error)
    }

    /** 拆掉 Future 的 ExecutionException 外壳，保留真实异常。 */
    private fun Throwable.unwrapExecutionException(): Throwable {
        return if (this is ExecutionException) cause ?: this else this
    }

    private companion object {
        const val TAG = "CorePlayerClient"
        const val PROGRESS_INTERVAL_MS = 500L
    }
}
