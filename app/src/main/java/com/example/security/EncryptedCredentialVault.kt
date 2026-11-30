package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.model.ProviderType
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface CredentialLookup {
    fun hasProviderKey(providerType: ProviderType): Boolean
}

class EncryptedCredentialVault(context: Context) : CredentialLookup {

    override fun hasProviderKey(providerType: ProviderType): Boolean =
        hasKey(slotForProvider(providerType))

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun saveApiKey(slot: String, rawSecret: String) {
        val trimmed = rawSecret.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(slot).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
        prefs.edit().putString(slot, encoded).commit()
    }

    fun getApiKey(slot: String): String? {
        val encoded = prefs.getString(slot, null) ?: return null
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLength = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLength)
            val encrypted = combined.copyOfRange(1 + ivLength, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun hasKey(slot: String): Boolean = !getApiKey(slot).isNullOrBlank()

    fun getMaskedPreview(slot: String): String {
        val secret = getApiKey(slot) ?: return "Not configured"
        return if (secret.length <= 8) {
            "••••••••"
        } else {
            "${secret.take(4)}••••••••${secret.takeLast(4)}"
        }
    }

    fun clearKey(slot: String) {
        prefs.edit().remove(slot).commit()
    }

    fun slotForProvider(providerType: ProviderType): String = "api_key_${providerType.name}"

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "yt_agent_studio_vault_key_v1"
        private const val PREFS_NAME = "yt_agent_studio_encrypted_vault"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val SLOT_YOUTUBE_TOKEN = "youtube_analytics_token"
    }
}
