package com.profins.app

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** ACTION_SEND / ACTION_SEND_MULTIPLE ile gelen fotoğraf ve video adresleri. */
object SharedMediaIntent {
    /**
     * [ownPackage] verilirse uygulamanın kendi sağlayıcılarına işaret eden adresler reddedilir:
     * kötü niyetli bir uygulama, Profins'in özel dosyalarını galeriye kopyalatmaya çalışabilir.
     */
    fun uris(intent: Intent?, ownPackage: String? = null): List<Uri> {
        if (intent == null) return emptyList()
        val type = intent.type.orEmpty()
        if (!type.startsWith("image/") && !type.startsWith("video/") && type != "*/*") return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }.filter { uri ->
            uri.scheme == "content" && (ownPackage == null || uri.authority?.startsWith(ownPackage) != true)
        }
    }
}
