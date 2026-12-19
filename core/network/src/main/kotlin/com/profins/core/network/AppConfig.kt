package com.profins.core.network

/**
 * Derleme sırasında gelen yapılandırma. Meta App ID herkese açıktır; App Secret burada yoktur ve olmamalıdır.
 */
data class AppConfig(
    val metaAppId: String,
    val backendBaseUrl: String,
    val graphApiVersion: String,
    val graphBaseUrl: String = "https://graph.facebook.com/",
    val facebookWebBaseUrl: String = "https://www.facebook.com/",
) {
    val isConfigured: Boolean
        get() = metaAppId.isNotBlank() && backendBaseUrl.startsWith("https://") && !backendBaseUrl.contains(".invalid")

    /** Meta panelinde kayıtlı yönlendirme adresi; backend kodu uygulamaya aktarır. */
    val oauthRedirectUri: String
        get() = backendBaseUrl.trimEnd('/') + "/auth/callback"

    val graphVersionedBaseUrl: String
        get() = graphBaseUrl.trimEnd('/') + "/" + graphApiVersion + "/"

    companion object {
        fun fromBuildConfig() = AppConfig(
            metaAppId = BuildConfig.META_APP_ID,
            backendBaseUrl = BuildConfig.BACKEND_URL.let { if (it.endsWith('/')) it else "$it/" },
            graphApiVersion = BuildConfig.GRAPH_API_VERSION.ifBlank { "v27.0" },
        )
    }
}
