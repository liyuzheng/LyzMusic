package yz.li.core_network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * desc:
 * createed by liyuzheng on 2023/8/24 19:58
 */
abstract class BaseResponse

data class StringBaseResponse(val str: String) : BaseResponse() {
    override fun toString(): String {
        return str
    }
}

// 修改原因：统一用 kotlinx.serialization 解析错误体，兼容嵌套 error.code/message 与扁平 code/mes 两种结构。
@Serializable
data class ErrorResponse(
    @SerialName("code") val code: Int? = null,
    @SerialName("mes") val mes: String? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("error") val error: ErrorDetail? = null
) : BaseResponse()

@Serializable
data class ErrorDetail(
    @SerialName("code") val code: Int? = null,
    @SerialName("message") val message: String? = null
)
