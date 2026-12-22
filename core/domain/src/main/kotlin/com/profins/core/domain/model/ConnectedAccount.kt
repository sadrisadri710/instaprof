package com.profins.core.domain.model

/** Girişin hangi resmi yoldan yapıldığı. */
enum class LoginProvider {
    /** Facebook Login: Sayfaya bağlı hesap; kendi arşivin + başka hesapları arama (Business Discovery). */
    FACEBOOK,

    /** Instagram Login: Facebook Sayfası gerekmez; yalnızca kendi hesabının arşivi. */
    INSTAGRAM,
}

/** Bağlanan Instagram profesyonel hesabı. */
data class ConnectedAccount(
    val instagramUserId: String,
    val username: String,
    val name: String?,
    val profilePictureUrl: String?,
    val facebookPageName: String?,
    val provider: LoginProvider = LoginProvider.FACEBOOK,
) {
    /** Başka hesapları arama ve favori takibi yalnızca Facebook girişiyle mümkün. */
    val canDiscover: Boolean
        get() = provider == LoginProvider.FACEBOOK
}
