package com.profins.core.data.auth

import com.profins.core.network.AppConfig
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject

/** Resmi Facebook Login (manuel akış) adresini oluşturur. Giriş Meta'nın kendi sayfasında, tarayıcıda yapılır. */
class FacebookLoginUrlBuilder @Inject constructor(private val config: AppConfig) {
    fun build(state: String): String {
        val params = linkedMapOf(
            "client_id" to config.metaAppId,
            "redirect_uri" to config.oauthRedirectUri,
            "state" to state,
            "response_type" to "code",
            "scope" to SCOPES.joinToString(","),
        )
        val query = params.entries.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        return "${config.facebookWebBaseUrl.trimEnd('/')}/${config.graphApiVersion}/dialog/oauth?$query"
    }

    companion object {
        /**
         * instagram_basic + pages_show_list: bağlı Instagram profesyonel hesabını ve medyasını okumak.
         * pages_read_engagement + business_management: Business Discovery ve Business Manager'daki sayfalar.
         * Liste Meta App Review başvurusunda yeniden doğrulanacak.
         */
        val SCOPES = listOf("instagram_basic", "pages_show_list", "pages_read_engagement", "business_management")

        private val random = SecureRandom()

        fun newState(): String {
            val bytes = ByteArray(32).also(random::nextBytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}
