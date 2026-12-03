package yz.li.core_player

import androidx.media3.common.PlaybackException

/**
 * 通用播放器自定义错误。
 *
 * 业务侧通过 [CorePlayerClient.errors] 收集该错误流，
 * 根据不同的错误类型决定提示文案、重试策略或是否跳到下一首。
 */
sealed class CorePlayerError(
    val message: String,
    val cause: Throwable? = null
) {

    /** 连接 MediaSessionService 失败。 */
    class SessionConnectFailed(cause: Throwable) : CorePlayerError(
        message = "连接播放服务失败",
        cause = cause
    )

    /** 业务侧注入的播放列表不合法，例如播放地址为空。 */
    class InvalidPlaylist(reason: String) : CorePlayerError(
        message = "播放列表无效：$reason"
    )

    /** 网络连接失败或超时。 */
    class NetworkError(exception: PlaybackException) : CorePlayerError(
        message = "网络错误：${exception.errorCodeName}",
        cause = exception
    )

    /** 音频文件不存在、无权限或格式容器不支持。 */
    class SourceError(exception: PlaybackException) : CorePlayerError(
        message = "音源错误：${exception.errorCodeName}",
        cause = exception
    )

    /** 解码器初始化或解码失败。 */
    class DecodeError(exception: PlaybackException) : CorePlayerError(
        message = "解码失败：${exception.errorCodeName}",
        cause = exception
    )

    /** 其他 Media3 播放错误。 */
    class PlaybackError(exception: PlaybackException) : CorePlayerError(
        message = "播放失败：${exception.errorCodeName}",
        cause = exception
    )

    /** 未能归类的异常。 */
    class Unknown(cause: Throwable) : CorePlayerError(
        message = "未知播放错误",
        cause = cause
    )
}
