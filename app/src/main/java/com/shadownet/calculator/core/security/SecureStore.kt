package com.shadownet.calculator.core.security

import android.content.Context
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted key-value store for private feature data (incident journal, trusted
 * contacts, alert drafts).
 *
 * Values are sealed with AES-256-GCM using a random 256-bit data key that is itself
 * wrapped by [PinBlobProtector] (Android Keystore). Ciphertext lives in an app-private
 * file under filesDir and is excluded from backup by the manifest/data-extraction rules.
 *
 * This is a storage boundary, not a repository: feature repositories own serialization
 * and domain mapping on top of [SecureStore].
 */
interface SecureStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun remove(key: String)
    fun clear()

    /**
     * Monotonic counter incremented by every [clear] call. Repositories may
     * snapshot it before a read-modify-write and compare before persisting, so a
     * mutation that spans a privacy wipe cannot recreate deleted records.
     * Implementations that do not track wipes return 0 (stale-write protection is
     * then the repository's own responsibility, e.g. journal timestamp guards).
     */
    fun wipeGeneration(): Long = 0L
}

/**
 * File-backed [SecureStore]. Layout: `filesDir/secure_store/<key>` files containing
 * `nonce || ciphertext || tag`. The wrapping key is stored alongside as
 * `filesDir/secure_store/.wrapkey`.
 *
 * Fail-closed: unreadable/corrupt entries return null or throw; callers must treat a
 * decrypt failure as missing data, never as plaintext fallback.
 */
class FileSecureStore(
    context: Context,
    private val protector: PinBlobProtector = AndroidKeystoreAesProtector(
        keyAlias = AndroidKeystoreAesProtector.DEFAULT_KEY_ALIAS + "_store"
    )
) : SecureStore {

    private val dir: File = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val wrapKeyFile = File(dir, WRAP_KEY_FILE)

    private val generations = java.util.concurrent.atomic.AtomicLong(0)

    @Volatile
    private var dataKey: SecretKeySpec? = null

    override fun wipeGeneration(): Long = generations.get()

    private fun currentDataKey(): SecretKeySpec =
        dataKey ?: loadOrCreateDataKey().also { dataKey = it }

    override fun read(key: String): String? {
        val file = entryFile(key) ?: return null
        if (!file.exists()) return null
        return try {
            val blob = file.readBytes()
            String(open(blob), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    override fun write(key: String, value: String) {
        val file = entryFile(key) ?: error("Invalid secure-store key")
        file.writeBytes(seal(value.toByteArray(Charsets.UTF_8)))
    }

    override fun remove(key: String) {
        entryFile(key)?.delete()
    }

    override fun clear() {
        dir.listFiles()?.forEach { it.delete() }
        // The wrapped data key file is gone; drop the cached key so the next
        // write generates a fresh keypair instead of sealing under a key that
        // can no longer be unwrapped after process restart.
        dataKey = null
        generations.incrementAndGet()
    }

    private fun entryFile(key: String): File? {
        if (key.isBlank() || key.contains('/') || key.contains('\\') || key == WRAP_KEY_FILE) {
            return null
        }
        return File(dir, key)
    }

    private fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, currentDataKey())
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun open(blob: ByteArray): ByteArray {
        require(blob.size > GCM_IV_LENGTH) { "Blob too short" }
        val iv = blob.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = blob.copyOfRange(GCM_IV_LENGTH, blob.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, currentDataKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun loadOrCreateDataKey(): SecretKeySpec {
        if (wrapKeyFile.exists()) {
            return SecretKeySpec(protector.open(wrapKeyFile.readBytes()), KEY_ALGORITHM)
        }
        val keyBytes = ByteArray(KEY_BYTES).also { java.security.SecureRandom().nextBytes(it) }
        wrapKeyFile.writeBytes(protector.seal(keyBytes))
        return SecretKeySpec(keyBytes, KEY_ALGORITHM)
    }

    private companion object {
        const val DIR_NAME = "secure_store"
        const val WRAP_KEY_FILE = ".wrapkey"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_ALGORITHM = "AES"
        const val KEY_BYTES = 32
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
    }
}
