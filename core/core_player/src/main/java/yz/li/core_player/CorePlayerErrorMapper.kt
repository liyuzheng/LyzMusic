package yz.li.core_player

import androidx.media3.common.PlaybackException

/**
 * 错误映射器。
 *
 * 把 Media3 的 [PlaybackException] 按 errorCode 归类成业务可识别的 [CorePlayerError]，
 * 避免错误分类逻辑散落在播放器客户端中。
 */
internal object CorePlayerErrorMapper {

    fun map(exception: PlaybackException): CorePlayerError {
        return when (exception.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> {
                CorePlayerError.NetworkError(exception)
            }

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> {
                CorePlayerError.SourceError(exception)
            }

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> {
                CorePlayerError.DecodeError(exception)
            }

            else -> CorePlayerError.PlaybackError(exception)
        }
    }
}
