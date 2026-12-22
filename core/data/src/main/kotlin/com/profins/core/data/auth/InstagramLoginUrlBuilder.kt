package com.profins.core.data.auth

import com.profins.core.network.AppConfig
import java.net.URLEncoder
import javax.inject.Inject

/**
 * Resmi Instagram girişi (Business Login for Instagram) adresi. Giriş instagram.com'da, tarayıcıda yapılır;
 * Facebook Sayfası gerekmez. Bu yolla başka hesapları arama (Business Discovery) yapılamaz.
 */
class InstagramLoginUrlBuilder @Inject constructor(private val config: AppConfig) {
    fun build(state: String): String {
        val params = linkedMapOf(
            "client_id" to config.instagramAppId,
            "redirect_uri" to config.instagramRedirectUri,
            "response_type" to "code",
            "scope" to SCOPES.joinToString(","),
            "state" to state,
            // Instagram hesabıyla giriş ekranı açılır; Facebook ile devam etme seçeneği gösterilmez.
            "enable_fb_login" to "false",
        )
        val query = params.entries.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        return "${config.instagramWebBaseUrl.trimEnd('/')}/oauth/authorize?$query"
    }

    companion object {
        /** Yalnızca okuma: profil, gönderiler ve hikâyeler. Yayımlama, yorum veya mesaj izni istenmez. */
        val SCOPES = listOf("instagram_business_basic")
    }
}
