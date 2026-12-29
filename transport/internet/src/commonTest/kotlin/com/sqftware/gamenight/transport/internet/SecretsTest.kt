package com.sqftware.gamenight.transport.internet

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** Each kind of phone has them from a library of its own, and has to come to what is published. */
class SecretsTest {
    // Case 16 of the paper that GCM is from
    private val key = "feffe9928665731c6d6a8f9467308308feffe9928665731c6d6a8f9467308308".hexToByteArray()
    private val nonce = "cafebabefacedbaddecaf888".hexToByteArray()
    private val beside = "feedfacedeadbeeffeedfacedeadbeefabaddad2".hexToByteArray()
    private val open = "d9313225f88406e5a55909c5aff5269a86a7a9531534f7da2e4c303d8a318a721c3c0c95956809532fcf0e2449a6b525b16aedf5aa0de657ba637b39".hexToByteArray()
    private val sealed = ("522dc1f099567d07f47f37a32a84427d643a8cdcbfe5c0c97598a2bd2555d1aa8cb08e48590dbb3da7b08b1056828838c5f61e6393ba7a0abcc9f662" + "76fc6ece0f4e1768cddf8853bb2d551b").hexToByteArray()

    @Test
    fun whatIsEncryptedIsAsPublished() {
        assertContentEquals(sealed, encrypted(key, nonce, open, beside))
        assertContentEquals(open, decrypted(key, nonce, sealed, beside))
    }

    @Test
    fun whatWasChangedIsNotOpened() {
        for (at in sealed.indices) assertNull(decrypted(key, nonce, sealed.changedAt(at), beside), "byte $at")

        assertNull(decrypted(key, nonce, sealed, beside.changedAt(0)))
        assertNull(decrypted(key, nonce.changedAt(11), sealed, beside))
        assertNull(decrypted(key.changedAt(0), nonce, sealed, beside))
        assertNull(decrypted(key, nonce, sealed.copyOf(15), beside))
    }

    private fun ByteArray.changedAt(at: Int) = copyOf().also { it[at] = (it[at].toInt() xor 1).toByte() }

    @Test
    fun anyLengthIsOpenedAgain() {
        for (size in listOf(0, 1, 15, 16, 17, 100_000)) {
            val bytes = ByteArray(size) { it.toByte() }
            assertContentEquals(bytes, decrypted(key, nonce, encrypted(key, nonce, bytes)), "$size bytes")
        }
    }

    @Test
    fun aSignatureIsAsPublished() {
        // The second case of RFC 4231
        assertEquals("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843", signature("Jefe".encodeToByteArray(), "what do ya want for nothing?".encodeToByteArray()).toHexString())
    }

    @Test
    fun bothEndsAgreeOnOneSecret() {
        val (one, other) = newAgreement() to newAgreement()

        assertEquals(65, one.said.size)
        assertEquals(4, one.said.first())
        assertContentEquals(one.secret(other.said), other.secret(one.said))
        assertEquals(32, one.secret(other.said).size)
        assertNotEquals(one.secret(other.said).toList(), newAgreement().secret(other.said).toList())
    }
}
