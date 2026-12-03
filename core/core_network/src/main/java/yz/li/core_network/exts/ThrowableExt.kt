package yz.li.core_network.exts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import yz.li.core_network.ErrorResponse
import yz.li.core_network.NetworkExceptionConstantCode
import yz.li.core_network.ResponseException
import yz.li.core_tools.exts.toObject
import java.io.IOException

suspend fun Throwable.toPair(): Pair<Int, String> {
    return when (this) {
        // 修改原因：协程取消不是业务错误，必须重新抛出，否则作用域取消会被误判成请求失败。
        is CancellationException -> throw this
        is HttpException -> parseHttpError(this)
        // 修改原因：IOException 原来被错误映射成 CANCEL，导致网络失败在 UI 上显示为取消。
        is IOException -> Pair(
            NetworkExceptionConstantCode.NETWORK_ERROR,
            message.orEmpty().ifBlank { "network error" }
        )

        is SerializationException -> Pair(
            NetworkExceptionConstantCode.JSON_SYNTAX_EXCEPTION,
            message.orEmpty().ifBlank { "json error" }
        )

        else -> Pair(
            NetworkExceptionConstantCode.UN_KNOWN,
            message.orEmpty().ifBlank { "unknown error" }
        )
    }
}

// 修改原因：统一用 kotlinx.serialization 兼容嵌套/扁平错误体，消除 Gson 与 kotlinx 混用导致的解析失败。
private suspend fun parseHttpError(e: HttpException): Pair<Int, String> {
    val httpCode = e.code()
    val errorJson = withContext(Dispatchers.IO) {
        runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    }
    val errorRsp = errorJson?.let { json ->
        runCatching { json.toObject<ErrorResponse>() }.getOrNull()
    }
    val code = errorRsp?.error?.code ?: errorRsp?.code ?: httpCode
    val message = errorRsp?.error?.message
        ?: errorRsp?.message
        ?: errorRsp?.mes
        ?: e.message().orEmpty().ifBlank { "HTTP $httpCode" }
    return Pair(code, message)
}

// 修改原因：异常包装时保留 cause；改为 suspend 以便把 errorBody 的阻塞读取放到 IO 调度器。
suspend fun Throwable.toResponseException(): ResponseException {
    if (this is CancellationException) throw this
    val pair = toPair()
    return ResponseException(pair.first, pair.second, this)
}
