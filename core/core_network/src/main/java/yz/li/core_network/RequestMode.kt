package yz.li.core_network

/**
 * 请求类型。
 * 修改原因：用 enum 替代原来的 Int 常量，避免任意整数被误传为请求类型。
 */
enum class RequestMode {
    GET,
    MULTIPART,
    POST,
    DELETE,
    PUT,
    DELETE_BODY
}
