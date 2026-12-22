package com.profins.core.data.auth

import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.profins.core.data.security.SecretCipher
import com.profins.core.domain.model.AuthToken
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.LoginProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class StoredSession(val token: AuthToken, val account: ConnectedAccount)

data class PendingLogin(
    val state: String,
    val createdAtEpochSeconds: Long,
    val provider: LoginProvider = LoginProvider.FACEBOOK,
)

interface SessionStore {
    val session: Flow<StoredSession?>

    suspend fun save(session: StoredSession)

    suspend fun clear()

    suspend fun savePendingLogin(pending: PendingLogin)

    /** Bekleyen girişi döndürür ve siler; state değeri yalnızca bir kez kullanılabilir. */
    suspend fun consumePendingLogin(): PendingLogin?
}

/** Oturum, [SecretCipher] ile şifrelenmiş JSON olarak DataStore'da tutulur. */
class EncryptedSessionStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
    private val encoder: (ByteArray) -> String = { Base64.encodeToString(it, Base64.NO_WRAP) },
    private val decoder: (String) -> ByteArray = { Base64.decode(it, Base64.NO_WRAP) },
) : SessionStore {
    private val json = Json { ignoreUnknownKeys = true }

    override val session: Flow<StoredSession?> = dataStore.data.map { prefs ->
        prefs[PAYLOAD]?.let(::decryptOrNull)
    }

    override suspend fun save(session: StoredSession) {
        val payload = json.encodeToString(SessionPayload.serializer(), SessionPayload.from(session))
        val encrypted = encoder(cipher.encrypt(payload.encodeToByteArray(), ASSOCIATED_DATA))
        dataStore.edit { it[PAYLOAD] = encrypted }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(PAYLOAD) }
    }

    override suspend fun savePendingLogin(pending: PendingLogin) {
        dataStore.edit {
            it[PENDING_STATE] = pending.state
            it[PENDING_CREATED] = pending.createdAtEpochSeconds
            it[PENDING_PROVIDER] = pending.provider.name
        }
    }

    override suspend fun consumePendingLogin(): PendingLogin? {
        val prefs = dataStore.data.first()
        val state = prefs[PENDING_STATE] ?: return null
        val created = prefs[PENDING_CREATED] ?: 0L
        val provider = prefs[PENDING_PROVIDER].toProvider()
        dataStore.edit {
            it.remove(PENDING_STATE)
            it.remove(PENDING_CREATED)
            it.remove(PENDING_PROVIDER)
        }
        return PendingLogin(state, created, provider)
    }

    private fun decryptOrNull(encoded: String): StoredSession? = runCatching {
        val plain = cipher.decrypt(decoder(encoded), ASSOCIATED_DATA).decodeToString()
        json.decodeFromString(SessionPayload.serializer(), plain).toSession()
    }.getOrNull() // Anahtar silindiyse (ör. uygulama verisi geri yüklendi) oturum yok sayılır.

    @Serializable
    private data class SessionPayload(
        val accessToken: String,
        val expiresAt: Long? = null,
        val igUserId: String,
        val username: String,
        val name: String? = null,
        val profilePictureUrl: String? = null,
        val pageName: String? = null,
        // Eski oturumlarda alan yok: Facebook girişi sayılır.
        val provider: String? = null,
    ) {
        fun toSession() = StoredSession(
            AuthToken(accessToken, expiresAt),
            ConnectedAccount(igUserId, username, name, profilePictureUrl, pageName, provider.toProvider()),
        )

        companion object {
            fun from(s: StoredSession) = SessionPayload(
                accessToken = s.token.accessToken,
                expiresAt = s.token.expiresAtEpochSeconds,
                igUserId = s.account.instagramUserId,
                username = s.account.username,
                name = s.account.name,
                profilePictureUrl = s.account.profilePictureUrl,
                pageName = s.account.facebookPageName,
                provider = s.account.provider.name,
            )
        }
    }

    private companion object {
        val PAYLOAD = stringPreferencesKey("session_payload")
        val PENDING_STATE = stringPreferencesKey("pending_oauth_state")
        val PENDING_CREATED = longPreferencesKey("pending_oauth_created")
        val PENDING_PROVIDER = stringPreferencesKey("pending_oauth_provider")
        val ASSOCIATED_DATA = "profins.session.v1".encodeToByteArray()
    }
}

private fun String?.toProvider(): LoginProvider =
    LoginProvider.entries.firstOrNull { it.name == this } ?: LoginProvider.FACEBOOK
