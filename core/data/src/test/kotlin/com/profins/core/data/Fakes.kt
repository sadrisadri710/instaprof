package com.profins.core.data

import com.profins.core.data.auth.PendingLogin
import com.profins.core.data.auth.SessionStore
import com.profins.core.data.auth.StoredSession
import com.profins.core.data.security.SecretCipher
import com.profins.core.network.GraphApi
import com.profins.core.network.ProfinsBackendApi
import com.profins.core.network.dto.ExchangeCodeBody
import com.profins.core.network.dto.BusinessDiscoveryResponse
import com.profins.core.network.dto.IgMediaListDto
import com.profins.core.network.dto.IgProfileDto
import com.profins.core.network.dto.InstagramMeDto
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
    var instagramExchanges = mutableListOf<String>()
    var instagramRefreshes = 0
    override suspend fun exchangeCode(body: ExchangeCodeBody): TokenDto { exchangeCalls++; return exchange(body.code) }
    override suspend fun refreshToken(body: RefreshTokenBody): TokenDto = refresh(body.accessToken)
    override suspend fun exchangeInstagramCode(body: ExchangeCodeBody): TokenDto {
        instagramExchanges += body.code
        return TokenDto("ig-long-${body.code}", expiresIn = 5_184_000)
    }
    override suspend fun refreshInstagramToken(body: RefreshTokenBody): TokenDto {
        instagramRefreshes++
        return TokenDto("ig-fresh-${body.accessToken}", expiresIn = 5_184_000)
    }
}

class FakeGraph(var response: PagesResponse = PagesResponse()) : GraphApi {
    var lastAuthorization: String? = null
    var failure: Exception? = null
    var profileResult: suspend (String) -> IgProfileDto = { IgProfileDto(id = it, username = "me") }
    var mediaResult: suspend (String?) -> IgMediaListDto = { IgMediaListDto() }
    var storiesResult: suspend () -> IgMediaListDto = { IgMediaListDto() }
    var discoveryResult: suspend (String) -> BusinessDiscoveryResponse = { BusinessDiscoveryResponse() }
    val discoveryFields = mutableListOf<String>()
    val profileIds = mutableListOf<String>()
    var meResult: InstagramMeDto = InstagramMeDto(id = "app-scoped", userId = "1784ig", username = "atolye", name = "Atölye")

    override suspend fun pagesWithInstagramAccounts(authorization: String, fields: String): PagesResponse {
        lastAuthorization = authorization
        failure?.let { throw it }
        return response
    }
    override suspend fun profile(igUserId: String, authorization: String, fields: String): IgProfileDto {
        lastAuthorization = authorization
        profileIds += igUserId
        return profileResult(igUserId)
    }
    override suspend fun instagramMe(authorization: String, fields: String): InstagramMeDto {
        lastAuthorization = authorization
        return meResult
    }
    override suspend fun media(igUserId: String, authorization: String, after: String?, limit: Int, fields: String) = mediaResult(after)
    override suspend fun stories(igUserId: String, authorization: String, fields: String) = storiesResult()
    override suspend fun businessDiscovery(igUserId: String, authorization: String, fields: String): BusinessDiscoveryResponse {
        discoveryFields += fields
        return discoveryResult(fields)
    }
}

/** Testler için tersine çevrilebilir, gerçek olmayan şifreleme. */
class XorCipher : SecretCipher {
    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray) = plaintext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray) = encrypt(ciphertext, associatedData)
}
