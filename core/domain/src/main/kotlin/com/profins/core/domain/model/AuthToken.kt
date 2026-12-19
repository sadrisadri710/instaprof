package com.profins.core.domain.model

/**
 * Meta kullanıcı erişim token'ı. Yalnızca cihazda, şifreli olarak saklanır.
 *
 * @property expiresAtEpochSeconds Token'ın sona erdiği an. Meta bazen süre döndürmez; o durumda null.
 */
data class AuthToken(
    val accessToken: String,
    val expiresAtEpochSeconds: Long?,
) {
    fun isExpired(nowEpochSeconds: Long): Boolean =
        expiresAtEpochSeconds != null && nowEpochSeconds >= expiresAtEpochSeconds

    /** Süresinin dolmasına [thresholdSeconds] saniyeden az kaldıysa yenilenmeli. */
    fun needsRefresh(nowEpochSeconds: Long, thresholdSeconds: Long = REFRESH_THRESHOLD_SECONDS): Boolean =
        expiresAtEpochSeconds != null && expiresAtEpochSeconds - nowEpochSeconds < thresholdSeconds

    override fun toString(): String = "AuthToken(accessToken=***, expiresAtEpochSeconds=$expiresAtEpochSeconds)"

    companion object {
        /** Uzun ömürlü token yaklaşık 60 gün geçerli; son 7 günde yenilenir. */
        const val REFRESH_THRESHOLD_SECONDS: Long = 7L * 24 * 60 * 60
    }
}
