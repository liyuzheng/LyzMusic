package yz.li.domain.network

import yz.li.core_network.RetrofitClient
import yz.li.domain.network.auth.interceptor.AuthInterceptor
import yz.li.domain.network.auth.interceptor.TokenAuthenticator
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * @Description: 
 * @Author: yuzhe
 * @CreateDate: 2026/12/3 20:30
 */
object Network {
    @OptIn(ExperimentalAtomicApi::class)
    private val interceptorsInstalled = AtomicBoolean(false)

    @OptIn(ExperimentalAtomicApi::class)
    fun installNetworkInterceptors() {
        if (interceptorsInstalled.compareAndSet(expectedValue = false, newValue = true)) {
            // 修改原因：AuthStore 直接读取 MMKV，持久化字段即认证状态，无需单独 restore。
            RetrofitClient.addInterceptor(AuthInterceptor())
            RetrofitClient.setAuthenticator(TokenAuthenticator())
        }
    }
}