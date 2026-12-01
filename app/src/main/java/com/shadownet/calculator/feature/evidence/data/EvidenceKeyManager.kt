package com.shadownet.calculator.feature.evidence.data

import android.content.Context
import com.shadownet.calculator.core.security.AndroidKeystoreAesProtector
import com.shadownet.calculator.core.security.PinBlobProtector
import java.io.File
import javax.crypto.spec.SecretKeySpec

/** Provides the AES-256 content key used by the evidence container codec. */
fun interface EvidenceKeyProvider {
    fun key(): SecretKeySpec
}

/**
 * Android implementation of [EvidenceKeyProvider].
 *
 * Lifecycle (mirrors FileSecureStore):
 * - A random 256-bit AES key is generated once and wrapped by a non-exportable
 *   Android Keystore key ([AndroidKeystoreAesProtector] with a dedicated alias,
 *   so evidence keys are independent of the PIN-blob and secure-store keys).
 * - The wrapped blob is stored at `<filesDir>/evidence/.datakey`. It is NOT
 *   inside `secure_store/`, so `SecureStore.clear()` alone cannot orphan it;
 *   the full private-data wipe deletes the whole evidence directory instead.
 * - The unwrapped key is cached in memory only; it is never written to
 *   preferences, logs or the repository index.
 * - Keystore invalidation (lockscreen change, biometric reset) makes the wrap
 *   blob unreadable: [key] then throws and evidence becomes unavailable rather
 *   than silently decrypting under a different key. This is fail-closed.
 */
class AndroidEvidenceKeyManager(
    context: Context,
    private val protector: PinBlobProtector = AndroidKeystoreAesProtector(
        keyAlias = AndroidKeystoreAesProtector.DEFAULT_KEY_ALIAS + "_evidence"
    )
) : EvidenceKeyProvider {

    private val wrapKeyFile: File =
        File(File(context.applicationContext.filesDir, DIR_NAME), WRAP_KEY_FILE)

    @Volatile
    private var cached: SecretKeySpec? = null

    override fun key(): SecretKeySpec =
        cached ?: loadOrCreate().also { cached = it }

    /** Drops the cached key and destroys the wrapped blob (private-data wipe). */
    fun destroy() {
        cached = null
        wrapKeyFile.delete()
    }

    private fun loadOrCreate(): SecretKeySpec {
        if (wrapKeyFile.exists()) {
            val bytes = protector.open(wrapKeyFile.readBytes())
            require(bytes.size == KEY_BYTES) { "Invalid evidence key blob" }
            return SecretKeySpec(bytes, "AES")
        }
        val key = EvidenceContainerCodec.generateKey()
        wrapKeyFile.parentFile?.mkdirs()
        wrapKeyFile.writeBytes(protector.seal(key.encoded))
        return key
    }

    private companion object {
        const val DIR_NAME = "evidence"
        const val WRAP_KEY_FILE = ".datakey"
        const val KEY_BYTES = 32
    }
}
