package yz.li.domain.network.auth

import com.tencent.mmkv.MMKV
import yz.li.core_tools.utils.MMKVReadWrite

/**
 * 修改原因：原 AuthMMKV 只负责持久化、AuthTokenStore 只负责内存 token 状态，两套状态容易不同步；
 * 这里合并为单一 AuthStore，MMKV 持久化字段同时作为认证信息的唯一数据源。
 */
object AuthStore {
    private val mmkv by lazy {
        MMKV.mmkvWithID("AuthStore")
    }

    var codeVerifier by AuthStoreMMKV("pkce_verifier", "")
    var accessToken by AuthStoreMMKV("access_token", "")
    var refreshToken by AuthStoreMMKV("refresh_token", "")
    var expiresIn by AuthStoreMMKV("expires_in", 0)
    var refreshExpiresIn by AuthStoreMMKV("refresh_expires_in", 0)
    var tokenType by AuthStoreMMKV("token_type", "")

    val authorizationHeader: String?
        get() = accessToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }

    fun save(token: TokenModel) {
        refreshToken = token.refreshToken
        accessToken = token.accessToken
        expiresIn = token.expiresIn
        refreshExpiresIn = token.refreshExpiresIn
        tokenType = token.tokenType
    }

    fun clear() {
        accessToken = ""
        refreshToken = ""
        expiresIn = 0
        refreshExpiresIn = 0
        tokenType = ""
    }

    private class AuthStoreMMKV<T>(key: String, defaultValue: T) :
        MMKVReadWrite<T>(key, defaultValue) {
        override fun getMMKV(): MMKV = mmkv
    }
}
