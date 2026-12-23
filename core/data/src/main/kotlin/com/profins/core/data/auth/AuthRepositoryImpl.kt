package com.profins.core.data.auth

import android.util.Log
import com.profins.core.data.TimeSource
import com.profins.core.domain.model.AuthError
import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.AuthToken
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginProvider
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.network.AppConfig
import com.profins.core.network.GraphApi
import com.profins.core.network.ProfinsBackendApi
import com.profins.core.network.di.InstagramGraph
import com.profins.core.network.dto.ExchangeCodeBody
import com.profins.core.network.dto.RefreshTokenBody
import com.profins.core.network.dto.TokenDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import retrofit2.HttpException
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val config: AppConfig,
    private val backend: ProfinsBackendApi,
    private val graph: GraphApi,
    private val store: SessionStore,
    private val urlBuilder: FacebookLoginUrlBuilder,
    private val time: TimeSource,
    @InstagramGraph private val instagramGraph: GraphApi,
    private val instagramUrlBuilder: InstagramLoginUrlBuilder,
) : AuthRepository {

    private val progress = MutableStateFlow<LoginProgress>(LoginProgress.Idle)
    override val loginProgress: StateFlow<LoginProgress> = progress.asStateFlow()

    override val session: Flow<SessionState> = store.session
        .map { stored ->
            when {
                stored == null -> SessionState.SignedOut
                stored.token.isExpired(time.nowEpochSeconds()) -> SessionState.SignedOut
                else -> SessionState.SignedIn(stored.account)
            }
        }
        .onStart { emit(SessionState.Loading) }
        .distinctUntilChanged()

    override fun isProviderAvailable(provider: LoginProvider): Boolean = when (provider) {
        LoginProvider.FACEBOOK -> true
        LoginProvider.INSTAGRAM -> config.isInstagramConfigured
    }

    override suspend fun createLoginRequest(provider: LoginProvider): AuthResult<LoginRequest> {
        val configured = when (provider) {
            LoginProvider.FACEBOOK -> config.isConfigured
            LoginProvider.INSTAGRAM -> config.isInstagramConfigured
        }
        if (!configured) return fail(AuthError.NotConfigured)
        val state = FacebookLoginUrlBuilder.newState()
        store.savePendingLogin(PendingLogin(state, time.nowEpochSeconds(), provider))
        progress.value = LoginProgress.Idle
        val url = when (provider) {
            LoginProvider.FACEBOOK -> urlBuilder.build(state)
            LoginProvider.INSTAGRAM -> instagramUrlBuilder.build(state)
        }
        return AuthResult.Success(LoginRequest(url, state))
    }

    override suspend fun completeLogin(redirect: AuthRedirect): AuthResult<ConnectedAccount> {
        progress.value = LoginProgress.InProgress
        val pending = store.consumePendingLogin()
        val returnedState = redirect.state
        val stateValid = pending != null &&
            returnedState != null &&
            constantTimeEquals(pending.state, returnedState) &&
            time.nowEpochSeconds() - pending.createdAtEpochSeconds <= STATE_TTL_SECONDS
        if (!stateValid) return fail(AuthError.StateMismatch)

        redirect.error?.let { error ->
            return fail(if (error in CANCEL_ERRORS) AuthError.Cancelled else AuthError.Unknown("meta: $error"))
        }
        val code = redirect.code?.takeIf { it.isNotBlank() } ?: return fail(AuthError.InvalidCode)

        // Hangi adımda hata çıktığı, ayrıntı metnine eklenir ("token", "hesap").
        var stage = "token"
        return try {
            val account: ConnectedAccount
            val token: AuthToken
            when (pending.provider) {
                LoginProvider.FACEBOOK -> {
                    token = backend.exchangeCode(ExchangeCodeBody(code)).toDomain()
                    stage = "hesap"
                    account = findInstagramAccount(token) ?: return fail(AuthError.NoProfessionalAccount)
                }
                LoginProvider.INSTAGRAM -> {
                    // Instagram, yönlendirmede kodun sonuna "#_" ekleyebilir.
                    token = backend.exchangeInstagramCode(ExchangeCodeBody(code.removeSuffix("#_"))).toDomain()
                    stage = "hesap"
                    account = instagramAccount(token) ?: return fail(AuthError.NoProfessionalAccount)
                }
            }
            store.save(StoredSession(token, account))
            progress.value = LoginProgress.Idle
            AuthResult.Success(account)
        } catch (e: CancellationException) {
            progress.value = LoginProgress.Idle
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Giriş $stage adımında başarısız", e)
            fail(mapError(e, stage))
        }
    }

    override suspend fun refreshTokenIfNeeded() {
        val stored = store.session.first() ?: return
        val now = time.nowEpochSeconds()
        if (stored.token.isExpired(now)) {
            store.clear()
            return
        }
        if (!stored.token.needsRefresh(now)) return
        try {
            val body = RefreshTokenBody(stored.token.accessToken)
            val fresh = when (stored.account.provider) {
                LoginProvider.FACEBOOK -> backend.refreshToken(body)
                LoginProvider.INSTAGRAM -> backend.refreshInstagramToken(body)
            }.toDomain()
            store.save(stored.copy(token = fresh))
        } catch (e: HttpException) {
            if (e.code() == 401) store.clear() // Meta token'ı geçersiz saydı (şifre değişti, izin kaldırıldı)
        } catch (_: IOException) {
            // Çevrimdışı: mevcut token süresi dolana kadar kullanılmaya devam eder.
        }
    }

    override fun clearLoginError() {
        if (progress.value is LoginProgress.Failed) progress.value = LoginProgress.Idle
    }

    override suspend fun signOut() {
        store.clear()
        progress.value = LoginProgress.Idle
    }

    private suspend fun findInstagramAccount(token: AuthToken): ConnectedAccount? {
        val pages = graph.pagesWithInstagramAccounts(GraphApi.bearer(token.accessToken)).data
        val page = pages.firstOrNull { it.instagramAccount?.username != null } ?: return null
        val ig = page.instagramAccount!!
        return ConnectedAccount(
            instagramUserId = ig.id,
            username = ig.username!!,
            name = ig.name,
            profilePictureUrl = ig.profilePictureUrl,
            facebookPageName = page.name,
        )
    }

    private suspend fun instagramAccount(token: AuthToken): ConnectedAccount? {
        val me = instagramGraph.instagramMe(GraphApi.bearer(token.accessToken))
        val username = me.username ?: return null
        return ConnectedAccount(
            instagramUserId = me.userId ?: me.id ?: return null,
            username = username,
            name = me.name,
            profilePictureUrl = me.profilePictureUrl,
            facebookPageName = null,
            provider = LoginProvider.INSTAGRAM,
        )
    }

    private fun TokenDto.toDomain() = AuthToken(
        accessToken = accessToken,
        expiresAtEpochSeconds = expiresIn?.let { time.nowEpochSeconds() + it },
    )

    private fun fail(error: AuthError): AuthResult.Failure {
        progress.value = LoginProgress.Failed(error)
        return AuthResult.Failure(error)
    }

    private fun mapError(e: Exception, stage: String): AuthError = when {
        // 400/401/503 yalnızca kendi sunucumuzdan (token adımı) gelirse bu anlamlara sahiptir.
        e is HttpException && stage == "token" && e.code() in setOf(400, 401) -> AuthError.InvalidCode
        e is HttpException && stage == "token" && e.code() == 503 -> AuthError.NotConfigured
        e is HttpException -> AuthError.Unknown("$stage: HTTP ${e.code()} ${metaErrorMessage(e).orEmpty()}".trim())
        e is IOException -> AuthError.Network
        else -> AuthError.Unknown("$stage: ${e::class.java.simpleName}: ${e.message.orEmpty()}".take(200))
    }

    /** Meta/sunucu hata gövdesindeki kısa açıklamayı okur; token içermez. */
    private fun metaErrorMessage(e: HttpException): String? = try {
        e.response()?.errorBody()?.string()?.take(160)
    } catch (_: IOException) {
        null
    }

    private fun constantTimeEquals(a: String, b: String) =
        MessageDigest.isEqual(a.encodeToByteArray(), b.encodeToByteArray())

    companion object {
        private const val TAG = "ProfinsAuth"
        const val STATE_TTL_SECONDS = 10L * 60
        private val CANCEL_ERRORS = setOf("user_denied", "access_denied")
    }
}
