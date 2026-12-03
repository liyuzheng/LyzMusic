package yz.li.core_network

import androidx.annotation.Keep

/**
 * desc:
 * createed by liyuzheng on 2023/3/9 14:52
 */
@Keep
open class ResponseException(
    val code: Int,
    message: String?,
    // 修改原因：保留原始异常，避免错误被包装后丢失堆栈和根因。
    cause: Throwable? = null
) : Exception(message, cause)