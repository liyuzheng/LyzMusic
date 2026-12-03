package yz.li.core_player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import timber.log.Timber

/**
 * 音频焦点管理类。
 *
 * 与业务无关，只负责：
 * 1. 播放前申请长久音频焦点；
 * 2. 用户主动暂停后释放焦点；
 * 3. 短暂失去焦点时暂停播放，并在焦点恢复后自动续播；
 * 4. 允许 ducking 的场景降低音量而不是直接暂停；
 * 5. 永久失去焦点时彻底暂停并释放焦点。
 *
 * 具体播放行为通过构造参数回调给播放器服务，避免该类直接依赖 ExoPlayer。
 */
class CorePlayerAudioFocusManager(
    context: Context,
    private val onResume: () -> Unit,
    private val onPause: () -> Unit,
    private val onDuck: (ducked: Boolean) -> Unit,
    private val onFocusDenied: () -> Unit
) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var focusRequest: AudioFocusRequest? = null
    private var focusGranted = false
    private var waitingForTransientGain = false

    /** 是否正在等待短暂焦点恢复；等待期间不应主动 abandon 焦点。 */
    val isWaitingForTransientGain: Boolean
        get() = waitingForTransientGain

    /** 音频焦点变化回调；所有分支都只做状态维护和动作转发。 */
    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        Timber.tag(TAG).d(
            "onAudioFocusChange: %s, waitingForTransientGain=%s",
            focusChangeName(focusChange),
            waitingForTransientGain
        )
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                focusGranted = true
                onDuck(false)
                if (waitingForTransientGain) {
                    waitingForTransientGain = false
                    Timber.tag(TAG).i("focus regained, resume playback")
                    onResume()
                } else {
                    Timber.tag(TAG).d("focus gain handled, no pending resume")
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // 短暂丢失：暂停并记住状态，等 GAIN 后自动恢复。
                waitingForTransientGain = true
                onDuck(false)
                Timber.tag(TAG).i("transient focus loss, pause and wait for gain")
                onPause()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // 允许 ducking：只降低音量，不暂停。
                Timber.tag(TAG).i("transient focus loss may duck, lower volume")
                onDuck(true)
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                // 永久丢失：不再自动恢复。
                focusGranted = false
                waitingForTransientGain = false
                onDuck(false)
                Timber.tag(TAG).w("permanent focus loss, pause without auto resume")
                onPause()
            }
        }
    }

    /**
     * 申请音频焦点。
     * @return true 表示已获得焦点；false 表示被拒绝或延迟授予。
     */
    fun requestFocus(): Boolean {
        if (focusGranted) {
            Timber.tag(TAG).d("requestFocus skipped, already granted")
            return true
        }

        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(createAudioAttributes())
                // 允许延迟获得焦点；真正获得时会走 AUDIOFOCUS_GAIN 回调。
                .setAcceptsDelayedFocusGain(true)
                // 使用 ducking 回调自行降音量，而不是让系统暂停我们。
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }

        focusGranted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        Timber.tag(TAG).i("requestFocus result=%d, granted=%s", result, focusGranted)
        if (!focusGranted) {
            waitingForTransientGain = false
            Timber.tag(TAG).w("focus denied, pause playback")
            onFocusDenied()
        }
        return focusGranted
    }

    /** 主动释放焦点；短暂等待恢复期间调用会破坏 GAIN 回调，因此服务侧需先判断状态。 */
    fun abandonFocus() {
        if (!focusGranted && focusRequest == null && !waitingForTransientGain) {
            Timber.tag(TAG).d("abandonFocus skipped, no focus held")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusChangeListener)
        }

        focusRequest = null
        focusGranted = false
        waitingForTransientGain = false
        onDuck(false)
        Timber.tag(TAG).i("focus abandoned")
    }

    /** 声明媒体播放用途的音频属性，供系统做焦点仲裁。 */
    private fun createAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    /** 把系统焦点常量转成可读日志文本。 */
    private fun focusChangeName(focusChange: Int): String = when (focusChange) {
        AudioManager.AUDIOFOCUS_GAIN -> "GAIN"
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> "GAIN_TRANSIENT"
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> "GAIN_TRANSIENT_MAY_DUCK"
        AudioManager.AUDIOFOCUS_LOSS -> "LOSS"
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> "LOSS_TRANSIENT"
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> "LOSS_TRANSIENT_CAN_DUCK"
        else -> "UNKNOWN($focusChange)"
    }

    private companion object {
        const val TAG = "CorePlayerAudioFocusManager"
    }
}
