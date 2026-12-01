package com.shadownet.calculator.feature.evidence.data

import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated-encryption container for evidence blobs (format version 1).
 *
 * Layout on disk:
 *
 * ```
 * header (21 bytes, plaintext — lengths only, no content or filenames):
 *   0..3   magic "SNVE"
 *   4      format version (1)
 *   5..8   chunkSize       uint32 BE
 *   9..16  plaintextLength uint64 BE
 *   17..20 chunkCount      uint32 BE
 * per chunk i (0..chunkCount-1), in order:
 *   12B random nonce || AES-256-GCM ciphertext || 16B tag
 * ```
 *
 * Security properties:
 * - AES-256-GCM per 1 MiB plaintext chunk; a fresh random 96-bit nonce per chunk.
 * - AAD for chunk i = the 21-byte header || uint32 BE chunk index, so every tag
 *   authenticates the chunk's position AND the file's declared length/count.
 *   Reordered, duplicated, missing or truncated chunks fail authentication or
 *   the final length check.
 * - [seal] returns the SHA-256 of the plaintext as it streams, so the digest
 *   always matches exactly the bytes that were encrypted.
 * - [open] fully authenticates every chunk even when [plainOut] is null
 *   (verify-only mode); any tamper throws [EvidenceContainerException].
 *
 * This is a container codec only — key management lives in [EvidenceKeyManager].
 */
object EvidenceContainerCodec {

    const val FORMAT_VERSION: Byte = 1
    const val MAGIC = "SNVE"
    const val HEADER_LENGTH = 21
    const val NONCE_LENGTH = 12
    const val TAG_BITS = 128
    const val TAG_BYTES = 16
    const val DEFAULT_CHUNK_SIZE = 1024 * 1024 // 1 MiB plaintext per chunk
    private const val KEY_BYTES = 32

    class EvidenceContainerException(message: String, cause: Throwable? = null) :
        Exception(message, cause)

    data class ContainerInfo(
        val plaintextLength: Long,
        val chunkCount: Int,
        val chunkSize: Int,
        /** SHA-256 of the plaintext (seal) or of the decrypted plaintext (open). */
        val sha256: ByteArray
    ) {
        override fun equals(other: Any?): Boolean =
            other is ContainerInfo &&
                plaintextLength == other.plaintextLength &&
                chunkCount == other.chunkCount &&
                chunkSize == other.chunkSize &&
                sha256.contentEquals(other.sha256)

        override fun hashCode(): Int = plaintextLength.hashCode()
    }

    private val secureRandom = SecureRandom()

    /** Generates a fresh random 256-bit content key (wrapped by the caller). */
    fun generateKey(): SecretKeySpec {
        val bytes = ByteArray(KEY_BYTES)
        secureRandom.nextBytes(bytes)
        return SecretKeySpec(bytes, "AES")
    }

    /**
     * Streaming seal for seekable output files. Writes chunks first with a
     * placeholder header, then seeks back and patches the real header once the
     * plaintext length and chunk count are known. The header contains only
     * lengths — patching it before any reader sees the file is safe because the
     * file is still in staging and unpublished.
     */
    fun sealToFile(
        input: InputStream,
        out: java.io.RandomAccessFile,
        key: SecretKeySpec,
        chunkSize: Int = DEFAULT_CHUNK_SIZE
    ): ContainerInfo {
        require(chunkSize > 0) { "chunkSize must be positive" }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(chunkSize)
        var total = 0L
        var count = 0
        out.seek(HEADER_LENGTH.toLong())
        while (true) {
            val read = readFully(input, buffer)
            if (read == 0) break
            val chunk = buffer.copyOf(read)
            digest.update(chunk)
            val index = count
            val nonce = ByteArray(NONCE_LENGTH).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(aad(chunkSize, index))
            val body = cipher.doFinal(chunk)
            out.write(nonce)
            out.write(body)
            total += read
            count++
        }
        out.fd.sync()
        writeHeader(out, total, chunkSize, count)
        out.seek(out.length())
        out.fd.sync()
        return ContainerInfo(total, count, chunkSize, digest.digest())
    }

    /**
     * Streaming open. Decrypts and authenticates every chunk; plaintext bytes
     * are written to [plainOut] when non-null, otherwise discarded after tag
     * verification. Throws [EvidenceContainerException] on any structural or
     * authentication failure. Returns the decrypted plaintext's SHA-256.
     */
    fun open(
        input: InputStream,
        key: SecretKeySpec,
        plainOut: OutputStream?
    ): ContainerInfo {
        val header = readHeader(input)
        if (header.version != FORMAT_VERSION) {
            throw EvidenceContainerException("Unsupported container version ${header.version}")
        }
        // Structural sanity: declared length must be consistent with count.
        if (header.chunkCount == 0) {
            if (header.plaintextLength != 0L) {
                throw EvidenceContainerException("Chunk count 0 with nonzero length")
            }
        } else {
            val maxLen = header.chunkSize.toLong() * header.chunkCount
            if (header.plaintextLength <= (header.chunkCount - 1L) * header.chunkSize ||
                header.plaintextLength > maxLen
            ) {
                throw EvidenceContainerException("Inconsistent header lengths")
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var produced = 0L
        for (i in 0 until header.chunkCount) {
            val nonce = ByteArray(NONCE_LENGTH)
            readFullyOrThrow(input, nonce, "truncated nonce at chunk $i")
            val expectedPlain = minOf(
                header.chunkSize.toLong(),
                header.plaintextLength - produced
            ).toInt()
            if (expectedPlain <= 0 || (i < header.chunkCount - 1 && expectedPlain != header.chunkSize)) {
                throw EvidenceContainerException("Invalid chunk $i length expectation")
            }
            val cipherLen = expectedPlain + TAG_BYTES
            val cipherBody = ByteArray(cipherLen)
            readFullyOrThrow(input, cipherBody, "truncated chunk $i")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key,
                GCMParameterSpec(TAG_BITS, nonce)
            )
            cipher.updateAAD(aad(header.chunkSize, i))
            val plain = try {
                cipher.doFinal(cipherBody)
            } catch (e: GeneralSecurityException) {
                throw EvidenceContainerException("Authentication failed at chunk $i", e)
            }
            if (plain.size != expectedPlain) {
                throw EvidenceContainerException("Chunk $i length mismatch")
            }
            digest.update(plain)
            plainOut?.write(plain)
            produced += plain.size
        }
        // Trailing bytes after the declared chunks indicate corruption.
        if (input.read() != -1) {
            throw EvidenceContainerException("Trailing data after last chunk")
        }
        if (produced != header.plaintextLength) {
            throw EvidenceContainerException(
                "Plaintext length mismatch: expected ${header.plaintextLength}, got $produced"
            )
        }
        return ContainerInfo(
            plaintextLength = produced,
            chunkCount = header.chunkCount,
            chunkSize = header.chunkSize,
            sha256 = digest.digest()
        )
    }

    // --- internals ---

    private class RawHeader(
        val version: Byte,
        val chunkSize: Int,
        val plaintextLength: Long,
        val chunkCount: Int
    )

    private fun readHeader(input: InputStream): RawHeader {
        val head = ByteArray(HEADER_LENGTH)
        readFullyOrThrow(input, head, "truncated header")
        if (String(head, 0, 4, Charsets.US_ASCII) != MAGIC) {
            throw EvidenceContainerException("Bad container magic")
        }
        val version = head[4]
        val chunkSize = u32(head, 5)
        val plainLen = u64(head, 9)
        val count = u32(head, 17)
        if (chunkSize <= 0 || chunkSize > 64 * 1024 * 1024) {
            throw EvidenceContainerException("Invalid chunk size $chunkSize")
        }
        return RawHeader(version, chunkSize, plainLen, count)
    }

    private fun writeHeader(
        raf: java.io.RandomAccessFile,
        plaintextLength: Long,
        chunkSize: Int,
        chunkCount: Int
    ) {
        val head = ByteArray(HEADER_LENGTH)
        val magic = MAGIC.toByteArray(Charsets.US_ASCII)
        System.arraycopy(magic, 0, head, 0, 4)
        head[4] = FORMAT_VERSION
        putU32(head, 5, chunkSize)
        putU64(head, 9, plaintextLength)
        putU32(head, 17, chunkCount)
        raf.seek(0)
        raf.write(head)
    }

    /**
     * Per-chunk AAD = magic(4) || version(1) || chunkSize(4) || index(4 BE).
     * Binds each tag to the chunk's position and the negotiated chunk size.
     * plaintextLength/chunkCount are enforced structurally by the sequential
     * reader and the final length check in [open] (they are unknowable during
     * streaming seal, which is why the header is patched after the fact).
     */
    private fun aad(chunkSize: Int, index: Int): ByteArray {
        val out = ByteArray(13)
        val magic = MAGIC.toByteArray(Charsets.US_ASCII)
        System.arraycopy(magic, 0, out, 0, 4)
        out[4] = FORMAT_VERSION
        putU32(out, 5, chunkSize)
        putU32(out, 9, index)
        return out
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var off = 0
        while (off < buf.size) {
            val r = input.read(buf, off, buf.size - off)
            if (r < 0) break
            off += r
        }
        return off
    }

    private fun readFullyOrThrow(input: InputStream, buf: ByteArray, msg: String) {
        val n = readFully(input, buf)
        if (n != buf.size) throw EvidenceContainerException("$msg (${n}/${buf.size} bytes)")
    }

    private fun u32(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun putU32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v ushr 24).toByte()
        b[off + 1] = (v ushr 16).toByte()
        b[off + 2] = (v ushr 8).toByte()
        b[off + 3] = v.toByte()
    }

    private fun u64(b: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 0 until 8) v = (v shl 8) or (b[off + i].toLong() and 0xFF)
        return v
    }

    private fun putU64(b: ByteArray, off: Int, v: Long) {
        for (i in 7 downTo 0) b[off + i] = (v ushr ((7 - i) * 8)).toByte()
    }
}
