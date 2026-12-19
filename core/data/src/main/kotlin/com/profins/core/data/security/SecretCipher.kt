package com.profins.core.data.security

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Hassas veriyi (token) diske yazmadan önce şifreler. */
interface SecretCipher {
    fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray

    fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray
}

/**
 * Tink AES-256-GCM. Anahtar seti, Android Keystore'daki donanım destekli ana anahtarla şifrelenerek saklanır;
 * ana anahtar cihazdan dışarı çıkarılamaz.
 */
@Singleton
class TinkSecretCipher @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SecretCipher {
    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREFS)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
        aead.encrypt(plaintext, associatedData)

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray =
        aead.decrypt(ciphertext, associatedData)

    private companion object {
        const val KEYSET_NAME = "profins_session_keyset"
        const val KEYSET_PREFS = "profins_secure_prefs"
        const val MASTER_KEY_URI = "android-keystore://profins_master_key"
    }
}
