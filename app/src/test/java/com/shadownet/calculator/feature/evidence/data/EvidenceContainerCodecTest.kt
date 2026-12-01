package com.shadownet.calculator.feature.evidence.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.security.SecureRandom
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * JVM tests for the chunked AES-256-GCM evidence container (SNET-07 WP10/WP29).
 * Covers round-trip, nonce uniqueness, wrong-key rejection, ciphertext tamper,
 * truncation, chunk reorder/duplication, version rejection and large files.
 */
class EvidenceContainerCodecTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val random = SecureRandom()
    private val chunkSize = 64

    private fun seal(
        plain: ByteArray,
        key: javax.crypto.spec.SecretKeySpec,
        size: Int = chunkSize
    ): File {
        val file = tmp.newFile("blob-${random.nextInt()}.ev")
        RandomAccessFile(file, "rw").use { raf ->
            EvidenceContainerCodec.sealToFile(
                ByteArrayInputStream(plain), raf, key, size
            )
        }
        return file
    }

    private fun openBytes(
        file: File,
        key: javax.crypto.spec.SecretKeySpec
    ): ByteArray {
        val out = ByteArrayOutputStream()
        file.inputStream().use { input ->
            EvidenceContainerCodec.open(input, key, out)
        }
        return out.toByteArray()
    }

    private fun randomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

    @Test
    fun roundTripMultiChunk() {
        val key = EvidenceContainerCodec.generateKey()
        val plain = randomBytes(1000) // ~16 chunks at 64B
        val file = seal(plain, key)
        val opened = openBytes(file, key)
        assertArrayEquals(plain, opened)
    }

    @Test
    fun roundTripEmpty() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(ByteArray(0), key)
        assertEquals(0, openBytes(file, key).size)
    }

    @Test
    fun roundTripLargeFile() {
        val key = EvidenceContainerCodec.generateKey()
        // ~4 MiB plaintext -> exercises many chunks without huge test memory.
        val plain = randomBytes(4 * 1024 * 1024 + 123)
        val file = seal(plain, key, EvidenceContainerCodec.DEFAULT_CHUNK_SIZE)
        val opened = openBytes(file, key)
        assertArrayEquals(plain, opened)
        file.delete()
    }

    @Test
    fun uniqueNoncesAcrossSeals() {
        val key = EvidenceContainerCodec.generateKey()
        val plain = randomBytes(256)
        val a = seal(plain, key).readBytes()
        val b = seal(plain, key).readBytes()
        assertNotEquals(a.toList(), b.toList())
        // Same plaintext must still decrypt identically.
        assertArrayEquals(openBytes(seal(plain, key), key), plain)
    }

    @Test
    fun wrongKeyRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val other = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(300), key)
        try {
            openBytes(file, other)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        }
    }

    @Test
    fun tamperedCiphertextRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(300), key)
        RandomAccessFile(file, "rw").use { raf ->
            // First chunk body starts at HEADER_LENGTH + NONCE_LENGTH.
            raf.seek((EvidenceContainerCodec.HEADER_LENGTH +
                EvidenceContainerCodec.NONCE_LENGTH).toLong())
            val b = raf.read()
            raf.seek((EvidenceContainerCodec.HEADER_LENGTH +
                EvidenceContainerCodec.NONCE_LENGTH).toLong())
            raf.write(b xor 0xFF)
        }
        try {
            openBytes(file, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        }
    }

    @Test
    fun truncatedFileRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(500), key)
        val bytes = file.readBytes()
        File(file.parentFile, "trunc.ev").writeBytes(bytes.copyOf(bytes.size - 20))
        val trunc = File(file.parentFile, "trunc.ev")
        try {
            openBytes(trunc, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        } finally {
            trunc.delete()
        }
    }

    @Test
    fun reorderedChunksRejected() {
        val key = EvidenceContainerCodec.generateKey()
        // 4 full chunks + 1 partial at chunkSize=64 -> 200 bytes.
        val plain = randomBytes(200)
        val file = seal(plain, key)
        val bytes = file.readBytes()
        val recLen = chunkSize + EvidenceContainerCodec.NONCE_LENGTH +
            EvidenceContainerCodec.TAG_BYTES
        val first = EvidenceContainerCodec.HEADER_LENGTH
        val second = first + recLen
        // Swap chunk records 0 and 1.
        val swapped = bytes.copyOf()
        for (i in 0 until recLen) {
            val tmp = swapped[first + i]
            swapped[first + i] = swapped[second + i]
            swapped[second + i] = tmp
        }
        val reordered = File(file.parentFile, "reorder.ev")
        reordered.writeBytes(swapped)
        try {
            openBytes(reordered, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        } finally {
            reordered.delete()
        }
    }

    @Test
    fun trailingDataRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(100), key)
        file.appendBytes(byteArrayOf(1, 2, 3))
        try {
            openBytes(file, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        }
    }

    @Test
    fun badVersionRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(100), key)
        RandomAccessFile(file, "rw").use { it.seek(4); it.write(0x7F) }
        try {
            openBytes(file, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            assertTrue(e.message!!.contains("version"))
        }
    }

    @Test
    fun badMagicRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(100), key)
        RandomAccessFile(file, "rw").use { it.seek(0); it.write("XXXX".toByteArray()) }
        try {
            openBytes(file, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        }
    }

    @Test
    fun tamperedHeaderLengthRejected() {
        val key = EvidenceContainerCodec.generateKey()
        val file = seal(randomBytes(300), key)
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(9) // plaintextLength u64
            raf.writeLong(raf.length())
        }
        try {
            openBytes(file, key)
            fail("expected EvidenceContainerException")
        } catch (e: EvidenceContainerCodec.EvidenceContainerException) {
            // expected
        }
    }

    @Test
    fun infoReportsDigest() {
        val key = EvidenceContainerCodec.generateKey()
        val plain = randomBytes(150)
        val file = seal(plain, key)
        val info = java.io.FileInputStream(file).use { input ->
            EvidenceContainerCodec.open(input, key, null)
        }
        assertEquals(150L, info.plaintextLength)
        assertEquals(3, info.chunkCount) // 64+64+22
        assertEquals(64, info.chunkSize)
        assertEquals(32, info.sha256.size)
        assertTrue(info.sha256.contentEquals(
            java.security.MessageDigest.getInstance("SHA-256").digest(plain)
        ))
    }
}
