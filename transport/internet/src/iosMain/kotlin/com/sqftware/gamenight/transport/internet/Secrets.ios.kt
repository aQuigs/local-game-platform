package com.sqftware.gamenight.transport.internet

import kotlin.experimental.xor
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.refTo
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.io.Buffer
import kotlinx.io.readByteArray
import platform.CoreCrypto.CCCrypt
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.kCCAlgorithmAES
import platform.CoreCrypto.kCCEncrypt
import platform.CoreCrypto.kCCHmacAlgSHA256
import platform.CoreCrypto.kCCOptionECBMode
import platform.CoreCrypto.kCCSuccess
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Security.SecKeyCopyExternalRepresentation
import platform.Security.SecKeyCopyKeyExchangeResult
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyCreateRandomKey
import platform.Security.SecKeyCreateWithData
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPublic
import platform.Security.kSecAttrKeySizeInBits
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeECSECPrimeRandom
import platform.Security.kSecKeyAlgorithmECDHKeyExchangeStandard
import platform.Security.kSecRandomDefault

/** How many bytes AES takes at a time, which is also how long what GCM ends with is. */
private const val BLOCK = 16

@OptIn(ExperimentalForeignApi::class)
internal actual fun randomBytes(count: Int): ByteArray = ByteArray(count).also { check(SecRandomCopyBytes(kSecRandomDefault, count.convert(), it.refTo(0)) == 0) { "No random bytes" } }

@OptIn(ExperimentalForeignApi::class)
internal actual fun signature(key: ByteArray, bytes: ByteArray): ByteArray =
    ByteArray(CC_SHA256_DIGEST_LENGTH).also { CCHmac(kCCHmacAlgSHA256, key.refTo(0), key.size.convert(), bytes.refTo(0), bytes.size.convert(), it.refTo(0)) }

internal actual fun encrypted(key: ByteArray, nonce: ByteArray, bytes: ByteArray, beside: ByteArray): ByteArray = Gcm(key, nonce).run { counted(bytes).let { it + tag(it, beside) } }

internal actual fun decrypted(key: ByteArray, nonce: ByteArray, bytes: ByteArray, beside: ByteArray): ByteArray? {
    if (bytes.size < BLOCK) return null
    val sealed = bytes.copyOf(bytes.size - BLOCK)

    return Gcm(key, nonce).run { if (tag(sealed, beside).contentEquals(bytes.copyOfRange(sealed.size, bytes.size))) counted(sealed) else null }
}

/** AES-GCM as NIST SP 800-38D has it, for a [nonce] of 12 bytes, out of the plain AES that is all Apple gives to other than Swift. */
private class Gcm(private val key: ByteArray, private val nonce: ByteArray) {
    /** Seals what is open and opens what is sealed. */
    fun counted(bytes: ByteArray) = bytes xor noise(from = 2, blocks = (bytes.size + BLOCK - 1) / BLOCK)

    fun tag(sealed: ByteArray, beside: ByteArray): ByteArray {
        val factor = Buffer().apply { write(aes(ByteArray(BLOCK))) }.run { Product(readLong(), readLong()) }
        val sum = Product(0, 0)
        val all = Buffer().apply {
            for (part in listOf(beside, sealed)) {
                write(part)
                write(ByteArray(-part.size and BLOCK - 1))
            }
            writeLong(beside.size * 8L)
            writeLong(sealed.size * 8L)
        }

        while (!all.exhausted()) sum.add(all.readLong(), all.readLong(), factor)

        return Buffer().apply {
            writeLong(sum.high)
            writeLong(sum.low)
        }.readByteArray() xor noise(from = 1, blocks = 1)
    }

    private fun noise(from: Int, blocks: Int) = aes(Buffer().apply {
        repeat(blocks) {
            write(nonce)
            writeInt(from + it)
        }
    }.readByteArray())

    @OptIn(ExperimentalForeignApi::class)
    private fun aes(blocks: ByteArray): ByteArray {
        if (blocks.isEmpty()) return blocks
        val made = ByteArray(blocks.size)
        val result = CCCrypt(kCCEncrypt, kCCAlgorithmAES, kCCOptionECBMode, key.refTo(0), key.size.convert(), null, blocks.refTo(0), blocks.size.convert(), made.refTo(0), made.size.convert(), null)

        check(result == kCCSuccess) { "AES failed with $result" }
        return made
    }
}

/** A number of GF(2^128), whose bits GCM counts from the highest. */
private class Product(var high: Long, var low: Long) {
    /** Adds a number to this one, and multiplies that by [factor]. */
    fun add(high: Long, low: Long, factor: Product) {
        val (x, y) = (this.high xor high) to (this.low xor low)
        var (v, w) = factor.high to factor.low
        this.high = 0
        this.low = 0

        for (bit in 0..<128) {
            if ((if (bit < 64) x ushr (63 - bit) else y ushr (127 - bit)) and 1 == 1L) {
                this.high = this.high xor v
                this.low = this.low xor w
            }
            val over = w and 1
            w = w ushr 1 or (v shl 63)
            v = v ushr 1 xor (over * (0xE1L shl 56))
        }
    }
}

private infix fun ByteArray.xor(other: ByteArray) = ByteArray(size) { this[it] xor other[it] }

@OptIn(ExperimentalForeignApi::class)
internal actual fun newAgreement(): Agreement = object : Agreement {
    private val own = checkNotNull(SecKeyCreateRandomKey(curve(), null)) { "No key" }

    override val said = checkNotNull(SecKeyCopyExternalRepresentation(SecKeyCopyPublicKey(own), null)).bytes()

    override fun secret(other: ByteArray): ByteArray {
        val point = other.asUByteArray().usePinned { CFDataCreate(null, it.addressOf(0), other.size.convert()) }
        val theirs = checkNotNull(SecKeyCreateWithData(point, curve(kSecAttrKeyClass to kSecAttrKeyClassPublic), null)) { "Not a point" }

        return checkNotNull(SecKeyCopyKeyExchangeResult(own, kSecKeyAlgorithmECDHKeyExchangeStandard, theirs, CFDictionaryCreateMutable(null, 0, null, null), null)) { "No secret" }.bytes()
    }

    private fun curve(vararg more: Pair<CFStringRef?, CFStringRef?>) = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr).also { all ->
        CFDictionaryAddValue(all, kSecAttrKeyType, kSecAttrKeyTypeECSECPrimeRandom)
        CFDictionaryAddValue(all, kSecAttrKeySizeInBits, intArrayOf(256).usePinned { CFNumberCreate(null, kCFNumberIntType, it.addressOf(0)) })
        for ((name, value) in more) CFDictionaryAddValue(all, name, value)
    }

    private fun CFDataRef.bytes() = CFDataGetBytePtr(this)!!.reinterpret<ByteVar>().readBytes(CFDataGetLength(this).convert())
}
