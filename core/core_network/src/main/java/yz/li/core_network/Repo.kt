package yz.li.core_network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.FormBody
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

// 修改原因：移除全局可变 retrofitClient 注册，改为构造注入，避免无同步的静态 var 且便于注入测试客户端。
class Repo(private val retrofitClient: IRetrofitClient = RetrofitClient) {
    var req: BaseRequest = BaseRequest()

    private fun injectApiService(): Api {
        return retrofitClient.provideRetrofit().create(Api::class.java)
    }

    suspend fun execute() = withContext(Dispatchers.IO) {
        val request = req
        val params = request.reflectParameters()
        val apiService = injectApiService()

        // 修改原因：地址为空时尽早抛出明确异常，避免后续构造出无意义的请求。
        val api = request.api?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("repo 没有传入地址")
        when (request.requestMode) {
            RequestMode.MULTIPART -> {
                // 修改原因：显式校验文件必填；partName 由调用方配置，不再硬编码 "uploadFile"。
                val file = request.file
                    ?: throw IllegalArgumentException("execute MULTIPART 时，file 不能为空")
                val requestBody: RequestBody = file.asRequestBody(request.contentType)
                apiService.uploadFile(
                    api,
                    MultipartBody.Part.createFormData(
                        request.partName,
                        file.name,
                        requestBody
                    )
                )
            }

            RequestMode.POST -> {
                apiService.post(api, buildRequestBody(params, request.contentType))
            }

            RequestMode.GET -> {
                apiService.get(api, buildQueryMap(params))
            }

            RequestMode.PUT -> {
                apiService.put(api, buildRequestBody(params, request.contentType))
            }

            RequestMode.DELETE -> {
                apiService.delete(api, buildQueryMap(params))
            }

            RequestMode.DELETE_BODY -> {
                apiService.deleteBody(api, buildRequestBody(params, request.contentType))
            }
        }
    }

    /**
     * 过滤 GET / DELETE Query 参数中的 null 值，防止 Retrofit @QueryMap 报错。
     * 修改原因：入参改为只读快照，配合 BaseRequest.reflectParameters() 防止参数被外部修改。
     */
    private fun buildQueryMap(body: Map<String, Any?>): Map<String, Any?> {
        return body.filterValues { it != null }
    }

    /**
     * 根据 contentType 自动构建 FormBody (表单) 或 JSON RequestBody。
     * 修改原因：OAuth 接口要求 application/x-www-form-urlencoded，原来默认按 JSON 发送会导致换 token 失败。
     */
    private fun buildRequestBody(
        params: Map<String, Any?>,
        contentType: MediaType?
    ): RequestBody {
        val mediaType = contentType ?: "application/json; charset=utf-8".toMediaType()

        if (mediaType.type == "application" && mediaType.subtype == "x-www-form-urlencoded") {
            return FormBody.Builder().apply {
                params.forEach { (key, value) ->
                    if (value != null) {
                        add(key, value.toString())
                    }
                }
            }.build()
        }

        val jsonString = params.toJsonElement().toString()
        return jsonString.toRequestBody(mediaType)
    }

    private fun Any?.toJsonElement(): JsonElement {
        return when (this) {
            null -> JsonNull
            is JsonElement -> this
            is Boolean -> JsonPrimitive(this)
            is Number -> JsonPrimitive(this)
            is String -> JsonPrimitive(this)
            is Map<*, *> -> {
                val content = LinkedHashMap<String, JsonElement>()
                for ((k, v) in this) {
                    if (k != null) {
                        content[k.toString()] = v.toJsonElement()
                    }
                }
                JsonObject(content)
            }

            is Iterable<*> -> JsonArray(this.map { it.toJsonElement() })
            is Array<*> -> JsonArray(this.map { it.toJsonElement() })
            else -> JsonPrimitive(this.toString())
        }
    }
}
