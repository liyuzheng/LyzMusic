package yz.li.core_network

import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import yz.li.core_tools.exts.debug
import yz.li.core_tools.exts.release
import java.io.IOException
import java.util.concurrent.TimeUnit

// 修改原因：补充 429/5xx 和 IO 异常退避重试，原 retryOnConnectionFailure 只覆盖连接失败。
private class RetryInterceptor(private val maxRetries: Int = 2) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        var attempt = 0
        while (true) {
            try {
                val response = chain.proceed(request)
                if (attempt >= maxRetries || !shouldRetry(request, response.code)) {
                    return response
                }
                response.close()
            } catch (e: IOException) {
                if (attempt >= maxRetries || !isIdempotent(request)) throw e
            }
            attempt++
            backoff(attempt)
        }
    }

    // 修改原因：只对幂等请求重试，避免重复提交 POST。
    private fun shouldRetry(request: Request, code: Int): Boolean {
        return isIdempotent(request) && code in RETRYABLE_CODES
    }

    private fun isIdempotent(request: Request): Boolean {
        return request.method == "GET" || request.method == "HEAD"
    }

    private fun backoff(attempt: Int) {
        Thread.sleep(200L * (1L shl (attempt - 1)))
    }

    private companion object {
        val RETRYABLE_CODES = setOf(429, 500, 502, 503, 504)
    }
}

// 修改原因：单例化 Retrofit/OkHttp，复用连接池和配置，避免每次请求都新建客户端。
object RetrofitClient : IRetrofitClient {
    // 修改原因：原 BASE_URL 没有结尾 "/"，且指向 webpage 域名；这里补 "/" 并指向实际 API host。
    private const val BASE_URL = "https://api.audius.co/"

    private val registrationLock = Any()
    private val applicationInterceptors = mutableListOf<Interceptor>()
    private var authenticator: Authenticator? = null
    private var clientCreated = false

    // 修改原因：core_network 不再持有 token 或认证逻辑；认证拦截器由 domain.network 在初始化时注入。
    fun addInterceptor(interceptor: Interceptor) {
        synchronized(registrationLock) {
            check(!clientCreated) { "OkHttpClient 已创建，不能再添加拦截器" }
            applicationInterceptors += interceptor
        }
    }

    // 修改原因：401 刷新同样属于业务认证逻辑，由 domain.network 提供 Authenticator。
    fun setAuthenticator(authenticator: Authenticator) {
        synchronized(registrationLock) {
            check(!clientCreated) { "OkHttpClient 已创建，不能再设置 Authenticator" }
            this.authenticator = authenticator
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        val (interceptors, auth) = synchronized(registrationLock) {
            clientCreated = true
            applicationInterceptors.toList() to authenticator
        }
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .apply { interceptors.forEach(::addInterceptor) }
            .addInterceptor(RetryInterceptor())
            .addInterceptor(HttpLoggingInterceptor().apply {
                debug {
                    // 修改原因：BODY 日志会打印 code/token 等敏感信息，降级为 BASIC 并脱敏 Authorization。
                    level = HttpLoggingInterceptor.Level.BASIC
                    redactHeader("Authorization")
                }
                release {
                    level = HttpLoggingInterceptor.Level.NONE
                }
            })
            .apply { auth?.let(::authenticator) }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .client(okHttpClient)
            .baseUrl(BASE_URL)
            .addConverterFactory(StringConverterFactory())
            .build()
    }

    override fun provideRetrofit(): Retrofit = retrofit
}
