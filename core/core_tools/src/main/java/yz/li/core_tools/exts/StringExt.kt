package yz.li.core_tools.exts

import kotlinx.serialization.json.Json

/**
 * desc:
 * createed by liyuzheng on 2023/8/24 20:40
 */
val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
    coerceInputValues = true
}

// 修改原因：原实现会打印完整响应体，可能泄露 code/token 等敏感信息，已移除日志。
inline fun <reified T> String?.toObject(): T? {
    this ?: return null
    return json.decodeFromString(this)
}

fun Any.toJson(): String = json.encodeToString(this.toString())

