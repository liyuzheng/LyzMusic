package yz.li.domain.network.auth.interceptor

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import yz.li.domain.network.auth.AuthRepo
import yz.li.domain.network.auth.AuthStore

/**
 * 修改原因：401 刷新逻辑从 core_network 移出，独立成 domain.network 中的 Authenticator；
 * 刷新实现直接调用本模块的 AuthRepo，token 状态由 AuthStore 管理。
 */
internal class TokenAuthenticator : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.code != 401) return null
        if (response.request.url.encodedPath.contains("/oauth/token")) return null

        var prior = response.priorResponse
        var refreshedCount = 0
        while (prior != null) {
            if (prior.code == 401) refreshedCount++
            prior = prior.priorResponse
        }
        if (refreshedCount >= 1) {
            AuthStore.clear()
            return null
        }

        val usedHeader = response.request.header("Authorization")
        AuthStore.authorizationHeader?.let { currentHeader ->
            if (currentHeader != usedHeader) {
                return response.request.newBuilder()
                    .header("Authorization", currentHeader)
                    .build()
            }
        }

        val newToken = AuthRepo.refreshAccessTokenBlocking()
        if (newToken.isNullOrBlank()) {
            AuthStore.clear()
            return null
        }
        return response.request.newBuilder()
            .header("Authorization", "Bearer $newToken")
            .build()
    }
}
