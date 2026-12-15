package br.com.meuassistenteia

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureVault(context: Context) {
    private val preferences = context.getSharedPreferences("secure_vault", Context.MODE_PRIVATE)
    private val alias = "br.com.meuassistenteia.credentials.v1"

    suspend fun save(id: String, secret: String) = withContext(Dispatchers.IO) {
        require(id.matches(Regex("[A-Za-z0-9_.:-]{1,100}"))) { "Identificador de credencial inválido." }
        require(secret.length <= 8192) { "A credencial excede o limite permitido." }
        if (secret.isBlank()) {
            check(preferences.edit().remove(id).commit()) { "Não foi possível remover a credencial." }
        } else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
            val combined = cipher.iv + encrypted
            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            check(preferences.edit().putString(id, encoded).commit()) { "Não foi possível salvar a credencial." }
        }
    }

    suspend fun get(id: String): String? = withContext(Dispatchers.IO) {
        val encoded = preferences.getString(id, null) ?: return@withContext null
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > 12) { "Credencial armazenada inválida." }
        val iv = combined.copyOfRange(0, 12)
        val encrypted = combined.copyOfRange(12, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        preferences.edit().remove(id).commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
