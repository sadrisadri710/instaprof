package com.profins.core.domain.model

/** Tarayıcıda açılacak resmi Meta giriş adresi ve bu girişe özgü tek kullanımlık state değeri. */
data class LoginRequest(
    val url: String,
    val state: String,
)

/** Meta girişinden sonra uygulamaya dönen derin bağlantının içeriği. */
data class AuthRedirect(
    val code: String?,
    val state: String?,
    val error: String?,
)

sealed interface AuthError {
    /** Meta App ID veya backend adresi yapılandırılmamış. */
    data object NotConfigured : AuthError

    /** Kullanıcı Meta ekranında girişi iptal etti veya izin vermedi. */
    data object Cancelled : AuthError

    /** Dönen state başlatılan girişle eşleşmiyor (olası CSRF ya da eski bağlantı). */
    data object StateMismatch : AuthError

    /** Yetki kodu geçersiz veya süresi dolmuş. */
    data object InvalidCode : AuthError

    /** Kullanıcının Facebook Sayfasına bağlı bir Instagram profesyonel hesabı yok. */
    data object NoProfessionalAccount : AuthError

    /** İnternet bağlantısı yok veya sunucuya ulaşılamadı. */
    data object Network : AuthError

    data class Unknown(val message: String?) : AuthError
}

sealed interface LoginProgress {
    data object Idle : LoginProgress

    data object InProgress : LoginProgress

    data class Failed(val error: AuthError) : LoginProgress
}

sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>

    data class Failure(val error: AuthError) : AuthResult<Nothing>
}
