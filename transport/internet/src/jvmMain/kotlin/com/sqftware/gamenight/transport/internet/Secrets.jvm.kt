package com.sqftware.gamenight.transport.internet

import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val TAG_BITS = 128

/** How many bytes a point on the curve takes. */
private const val POINT = 65

internal actual fun randomBytes(count: Int): ByteArray = ByteArray(count).also(SecureRandom()::nextBytes)

internal actual fun signature(key: ByteArray, bytes: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
    init(SecretKeySpec(key, algorithm))
    doFinal(bytes)
}

internal actual fun encrypted(key: ByteArray, nonce: ByteArray, bytes: ByteArray, beside: ByteArray): ByteArray = aes(Cipher.ENCRYPT_MODE, key, nonce, beside).doFinal(bytes)

internal actual fun decrypted(key: ByteArray, nonce: ByteArray, bytes: ByteArray, beside: ByteArray): ByteArray? = try {
    aes(Cipher.DECRYPT_MODE, key, nonce, beside).doFinal(bytes)
} catch (forged: GeneralSecurityException) {
    null
}

private fun aes(mode: Int, key: ByteArray, nonce: ByteArray, beside: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").apply {
    init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
    updateAAD(beside)
}

internal actual fun newAgreement(): Agreement = object : Agreement {
    private val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    // Ends with the point. What comes before it names the curve, alike for every key
    private val written = pair.public.encoded
    private val before = written.size - POINT

    override val said: ByteArray = written.copyOfRange(before, written.size)

    override fun secret(other: ByteArray): ByteArray = KeyAgreement.getInstance("ECDH").run {
        init(pair.private)
        doPhase(KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(written.copyOf(before) + other)), true)
        generateSecret()
    }
}
