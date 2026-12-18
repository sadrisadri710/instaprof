package com.profins.core.data

import com.profins.core.data.auth.PendingLogin
import com.profins.core.data.auth.SessionStore
import com.profins.core.data.auth.StoredSession
import com.profins.core.data.security.SecretCipher
import com.profins.core.network.GraphApi
import com.profins.core.network.ProfinsBackendApi
import com.profins.core.network.dto.ExchangeCodeBody
import com.profins.core.network.dto.PagesResponse
import com.profins.core.network.dto.RefreshTokenBody
import com.profins.core.network.dto.TokenDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeTime(var now: Long = 1_000_000L) : TimeSource {
    override fun nowEpochSeconds() = now
}

class FakeSessionStore : SessionStore {
    val state = MutableStateFlow<StoredSession?>(null)
    var pending: PendingLogin? = null
    override val session: Flow<StoredSession?> = state
    override suspend fun save(session: StoredSession) { state.value = session }
    override suspend fun clear() { state.value = null }
    override suspend fun savePendingLogin(pending: PendingLogin) { this.pending = pending }
    override suspend fun consumePendingLogin(): PendingLogin? = pending.also { pending = null }
}

class FakeBackend : ProfinsBackendApi {
    var exchange: suspend (String) -> TokenDto = { TokenDto("long-$it", expiresIn = 5_184_000) }
    var refresh: suspend (String) -> TokenDto = { TokenDto("fresh-$it", expiresIn = 5_184_000) }
    var exchangeCalls = 0
    override suspend fun exchangeCode(body: ExchangeCodeBody): TokenDto { exchangeCalls++; return exchange(body.code) }
    override suspend fun refreshToken(body: RefreshTokenBody): TokenDto = refresh(body.accessToken)
}

class FakeGraph(var response: PagesResponse = PagesResponse()) : GraphApi {
    var lastAuthorization: String? = null
    override suspend fun pagesWithInstagramAccounts(authorization: String, fields: String): PagesResponse {
        lastAuthorization = authorization
        return response
    }
}

/** Testler için tersine çevrilebilir, gerçek olmayan şifreleme. */
class XorCipher : SecretCipher {
    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray) = plaintext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray) = encrypt(ciphertext, associatedData)
}
