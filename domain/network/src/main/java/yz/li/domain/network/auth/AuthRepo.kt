package yz.li.domain.network.auth

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import timber.log.Timber
import yz.li.core_network.RequestMode
import yz.li.core_network.exts.repo
import yz.li.core_network.exts.request
import yz.li.core_network.onCancel
import yz.li.core_network.onCompletion
import yz.li.core_network.onFailure
import yz.li.core_network.onSuccess
import java.security.MessageDigest
import java.security.SecureRandom

object AuthRepo {
    // 修改原因：state 需要一次性消费，避免回调重放；加 Volatile 保证跨线程可见。
    @Volatile
    var AUTH_STATE = ""

    private const val CLIENT_ID = "ec5f04ce96d06c444d27a691bb4dfd19e4f51f4f"
    private const val REDIRECT_URI = "lyzmusic://oauth/callback"
    private const val TOKEN_URL = "https://api.audius.co/v1/oauth/token"
    private val stateLock = Any()
    private val refreshLock = Any()

    fun buildAuthUri(): Uri {
        val verifier = generateCodeVerifier()
        AuthStore.codeVerifier = verifier
        val challenge = generateCodeChallenge(verifier)
        val state = generateOAuthState()
        val authUri = Uri.Builder()
            .scheme("https")
            .authority("audius.co")
            .path("/oauth/auth")
            .appendQueryParameter("scope", "write")
            .appendQueryParameter("api_key", CLIENT_ID)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .build()
        // 修改原因：原日志会打印完整 authUri（含 state/challenge），这里只保留构建成功信息。
        Timber.v("AuthRepo: buildAuthUri")
        return authUri
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun generateOAuthState(byteLength: Int = 24): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        val state = Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        synchronized(stateLock) {
            AUTH_STATE = state
        }
        return state
    }

    // 修改原因：读取后立即清空 state，防止同一个回调被重复消费导致重放攻击。
    fun consumeAuthState(): String = synchronized(stateLock) {
        val state = AUTH_STATE
        AUTH_STATE = ""
        state
    }

    fun exchangeCodeForToken(code: String, coroutineScope: CoroutineScope) {
        val codeVerifier = AuthStore.codeVerifier
        if (codeVerifier.isBlank()) {
            Timber.e("codeVerifier 为空，无法换取 token")
            return
        }
        repo {
            api(TOKEN_URL)
            requestMode(RequestMode.POST)
            // 修改原因：Audius OAuth 接口要求 application/x-www-form-urlencoded，原来按 JSON 发送会失败。
            contentType { "application/x-www-form-urlencoded".toMediaType() }
            params { "grant_type" to "authorization_code" }
            params { "code" to code }
            params { "code_verifier" to codeVerifier }
            params { "client_id" to CLIENT_ID }
            params { "redirect_uri" to REDIRECT_URI }
        }.request<TokenModel>(coroutineScope) { result ->
            result.onSuccess(AuthStore::save)
            result.onCancel {
                Timber.v("onCancel :onCancel")
            }
            result.onFailure {
                Timber.e("error :$it")
            }
            result.onCompletion {
                Timber.v("onCompletion :onCompletion")
            }
        }
    }

    // 修改原因：补充 token 刷新能力，供 domain.network 自己的 TokenAuthenticator 在 401 时调用。
    suspend fun refreshAccessToken(): String? {
        val refreshToken = AuthStore.refreshToken.takeIf { it.isNotBlank() }
            ?: return null
        return try {
            val token = repo {
                api(TOKEN_URL)
                requestMode(RequestMode.POST)
                // 修改原因：刷新 token 同样必须使用表单编码。
                contentType { "application/x-www-form-urlencoded".toMediaType() }
                params { "grant_type" to "refresh_token" }
                params { "refresh_token" to refreshToken }
                params { "client_id" to CLIENT_ID }
            }.request<TokenModel>()
            AuthStore.save(token)
            token.accessToken.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Timber.e(t, "刷新 token 失败")
            null
        }
    }

    // 修改原因：Authenticator 运行在 OkHttp 工作线程；加锁保证并发 401 只刷新一次。
    internal fun refreshAccessTokenBlocking(): String? = synchronized(refreshLock) {
        runBlocking { refreshAccessToken() }
    }
}
