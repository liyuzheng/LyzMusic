package yz.li.core_network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.QueryMap
import retrofit2.http.Url

/**
 * desc:
 * created by liyuzheng on 2023/8/24 20:00
 * 修改原因：@QueryMap 使用 Map 接收 Repo 返回的只读参数快照，避免外部持有可变引用。
 */
interface Api {
    @GET
    suspend fun get(
        @Url url: String,
        @QueryMap body: Map<String, Any?>,
    ): String

    @POST
    suspend fun post(
        @Url url: String,
        @Body body: RequestBody,
    ): String

    @Multipart
    @POST
    suspend fun uploadFile(
        @Url url: String,
        @Part file: MultipartBody.Part,
    ): String

    @PUT
    suspend fun put(
        @Url url: String,
        @Body body: RequestBody,
    ): String

    @DELETE
    suspend fun delete(
        @Url url: String,
        @QueryMap body: Map<String, Any?>,
    ): String

    @HTTP(method = "DELETE", hasBody = true)
    suspend fun deleteBody(
        @Url url: String,
        @Body body: RequestBody,
    ): String
}
