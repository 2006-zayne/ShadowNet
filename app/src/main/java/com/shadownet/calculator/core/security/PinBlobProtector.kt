package com.shadownet.calculator.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Protects small sensitive byte blobs (e.g. the serialized PIN verifier, secure-store
 * payloads) with a non-exportable Android Keystore AES-256-GCM key.
 *
 * The protector is an encryption boundary, not authentication. Verification of the PIN
 * still happens against [PinVerifier] after decryption; a failed decrypt is treated as
 * corrupt/missing credential state and must fail closed.
 */
interface PinBlobProtector {
    /** Returns nonce || ciphertext || tag. */
    fun seal(plain: ByteArray): ByteArray

    /** Reverses [seal]. Throws [SecurityException] on tamper/keystore failure. */
    fun open(blob: ByteArray): ByteArray
}

class AndroidKeystoreAesProtector(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : PinBlobProtector {

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    override fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ciphertext = cipher.doFinal(plain)
        return cipher.iv + ciphertext
    }

    override fun open(blob: ByteArray): ByteArray {
        require(blob.size > GCM_IV_LENGTH) { "Blob too short" }
        val iv = blob.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = blob.copyOfRange(GCM_IV_LENGTH, blob.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun secretKey(): SecretKey {
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        const val DEFAULT_KEY_ALIAS = "shadownet_pin_protector_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
    }
}
