package yz.li.domain.network.auth.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import yz.li.domain.network.auth.AuthStore

/**
 * 修改原因：认证头注入逻辑从 core_network 移出，独立成 domain.network 中的拦截器；
 * token 只从本模块的 AuthStore 读取，core_network 不感知认证信息。
 */
internal class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // 修改原因：刷新 token 的接口不能带旧 Authorization，避免认证干扰。
        if (request.url.encodedPath.contains("/oauth/token")) {
            return chain.proceed(request)
        }
        val authorizedRequest = AuthStore.authorizationHeader?.let { header ->
            request.newBuilder().header("Authorization", header).build()
        } ?: request
        return chain.proceed(authorizedRequest)
    }
}
