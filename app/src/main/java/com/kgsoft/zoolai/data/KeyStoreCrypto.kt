/*
zool-ai KeyStore Crypto
Derived from OpenDroidChat (Copyright (C) 2025-2026 HOE Team, MIT License).
*/
package com.kgsoft.zoolai.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEY_ALIAS = "zool_ai_api_key_master_key"
private const val GCM_TAG_LENGTH = 128

/**
 * Encrypts the user's API key with an AES-256-GCM key that never leaves the
 * Android Keystore. The stored form is "base64(ciphertext):base64(iv)".
 */
class KeyStoreCrypto {

    private val keyStore: KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private val secretKey: SecretKey
        get() {
            if (!keyStore.containsAlias(KEY_ALIAS)) generateNewKey()
            return keyStore.getKey(KEY_ALIAS, null) as SecretKey
        }

    private fun generateNewKey() {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        generator.generateKey()
    }

    fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        return Base64.encodeToString(ciphertext, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(iv, Base64.NO_WRAP)
    }

    fun decrypt(storageString: String): String {
        val parts = storageString.split(":")
        require(parts.size == 2) { "Invalid storage string" }
        val ciphertext = Base64.decode(parts[0], Base64.NO_WRAP)
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}
