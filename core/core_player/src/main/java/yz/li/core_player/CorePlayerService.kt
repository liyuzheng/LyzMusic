package yz.li.core_player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import timber.log.Timber

/**
 * 通用播放服务。
 *
 * 职责：
 * 1. 持有唯一的 ExoPlayer 实例；
 * 2. 通过 MediaSession 对外暴露标准播放能力；
 * 3. 委托 [CorePlayerNotificationManager] 管理通知栏；
 * 4. 委托 [CorePlayerAudioFocusManager] 管理音频焦点；
 * 5. 通知栏点击“下一首”时，MediaSession 会把命令转发给 ExoPlayer，
 *    Player 队列自动前进到下一项，并通过 [CorePlayerClient.state] 通知业务翻页。
 *
 * 该服务不包含任何业务字段含义，业务数据通过 [PlayItem] 注入。
 */
class CorePlayerService : MediaSessionService() {

    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null

    /** 通知栏相关逻辑独立封装，服务只负责创建和注入。 */
    private val notificationManager by lazy { CorePlayerNotificationManager(this) }

    /**
     * 音频焦点管理器。
     * 所有焦点动作最终转化为对 ExoPlayer 的播放/暂停/音量控制。
     */
    private val audioFocusManager by lazy {
        CorePlayerAudioFocusManager(
            context = this,
            onResume = {
                if (::player.isInitialized && !player.isPlaying) {
                    player.play()
                }
            },
            onPause = {
                if (::player.isInitialized && player.isPlaying) {
                    player.pause()
                }
            },
            onDuck = { ducked ->
                if (::player.isInitialized) {
                    player.volume = if (ducked) DUCK_VOLUME else NORMAL_VOLUME
                }
            },
            onFocusDenied = {
                // 焦点被拒绝时不强行播放，避免与其他音频应用抢占。
                if (::player.isInitialized && player.isPlaying) {
                    player.pause()
                }
            }
        )
    }

    /** 监听播放状态，在真正开始播放时申请焦点，停止播放时释放焦点。 */
    private val playerFocusListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            Timber.tag(TAG).d(
                "onIsPlayingChanged: isPlaying=%s, waitingForTransientGain=%s",
                isPlaying,
                audioFocusManager.isWaitingForTransientGain
            )
            if (isPlaying) {
                audioFocusManager.requestFocus()
            } else if (!audioFocusManager.isWaitingForTransientGain) {
                // 短暂失焦导致的暂停不能 abandon，否则收不到后续 GAIN 回调。
                audioFocusManager.abandonFocus()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val playing = ::player.isInitialized && player.isPlaying
            Timber.tag(TAG).d(
                "onMediaItemTransition: mediaId=%s, reason=%d, isPlaying=%s",
                mediaItem?.mediaId,
                reason,
                playing
            )
            // 切歌时如果仍在播放，确保焦点仍然持有。
            if (playing) {
                audioFocusManager.requestFocus()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Timber.tag(TAG).i("onCreate")

        // 安装通知栏提供者：Media3 会根据 MediaMetadata 自动生成播放控制通知。
        setMediaNotificationProvider(notificationManager.createProvider())
        Timber.tag(TAG).d("MediaNotificationProvider installed")

        // 创建唯一播放器实例，并把它交给 MediaSession 对外暴露。
        player = ExoPlayer.Builder(this).build()
        player.addListener(playerFocusListener)
        Timber.tag(TAG).d("ExoPlayer created")

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(notificationManager.createSessionActivity())
            .build()
        Timber.tag(TAG).i("MediaSession built, package=%s", packageName)
    }

    /** 允许受信任的客户端连接到当前 MediaSession。 */
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        Timber.tag(TAG).i("onGetSession: package=%s", controllerInfo.packageName)
        return mediaSession
    }

    override fun onDestroy() {
        Timber.tag(TAG).i("onDestroy")
        // 先解绑监听并释放焦点，再释放 Session 与 Player。
        if (::player.isInitialized) {
            player.removeListener(playerFocusListener)
        }
        audioFocusManager.abandonFocus()
        mediaSession?.release()
        mediaSession = null
        if (::player.isInitialized) {
            player.release()
        }
        super.onDestroy()
    }

    private companion object {
        const val TAG = "CorePlayerService"
        const val DUCK_VOLUME = 0.2f
        const val NORMAL_VOLUME = 1f
    }
}
