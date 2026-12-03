package yz.li.core_network

import okhttp3.MediaType
import java.io.File

class BaseRequest {
    var api: String? = null

    // 修改原因：原来是 Int 常量，任意整数都能传进来；改为枚举后编译期即可防止误传。
    var requestMode: RequestMode = RequestMode.GET

    var file: File? = null

    var contentType: MediaType? = null

    // 修改原因：multipart 字段名原先硬编码在 Repo，这里开放配置以适配不同接口。
    var partName: String = "uploadFile"

    private val params = mutableMapOf<String, Any?>()

    fun api(value: String) {
        api = value
    }

    fun requestMode(value: RequestMode) {
        requestMode = value
    }

    fun file(init: () -> File) {
        file = init()
    }

    fun params(init: () -> Pair<String, Any?>) {
        val p = init()
        params[p.first] = p.second
    }

    fun contentType(init: () -> MediaType?) {
        contentType = init()
    }

    fun partName(value: String) {
        partName = value
    }

    // 修改原因：返回副本，避免调用方拿到内部可变 Map 后在请求过程中篡改参数。
    fun reflectParameters(): Map<String, Any?> = params.toMap()
}
