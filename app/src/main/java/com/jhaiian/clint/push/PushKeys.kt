package com.jhaiian.clint.push

import org.json.JSONObject
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.security.spec.PKCS8EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.experimental.xor

internal class PushKeys(val publicKey: ByteArray, val privateKey: ByteArray, val secret: ByteArray) {

    fun decrypt(body: ByteArray, headers: JSONObject): ByteArray = when (val encoding = headers.optString("encoding")) {
        "aes128gcm" -> decryptCurrent(body)
        "aesgcm" -> decryptLegacy(
            body,
            salt = headerValue(headers.optString("encryption"), "salt").fromBase64Url(),
            senderKey = headerValue(headers.optString("crypto_key"), "dh").fromBase64Url(),
            recordSize = headerValueOrNull(headers.optString("encryption"), "rs")?.toInt() ?: LEGACY_RECORD_SIZE
        )
        else -> error(encoding)
    }

    private fun decryptCurrent(body: ByteArray): ByteArray {
        val input = ByteBuffer.wrap(body)
        val salt = ByteArray(SALT_BYTES).also { input.get(it) }
        val recordSize = input.int
        val senderKey = ByteArray(input.get().toInt() and 0xFF).also { input.get(it) }
        val content = ByteArray(input.remaining()).also { input.get(it) }
        val material = expand(hmac(secret, agree(senderKey)), "WebPush: info\u0000".encodeToByteArray() + publicKey + senderKey, HASH_BYTES)
        val base = hmac(salt, material)
        val key = expand(base, "Content-Encoding: aes128gcm\u0000".encodeToByteArray(), KEY_BYTES)
        val nonce = expand(base, "Content-Encoding: nonce\u0000".encodeToByteArray(), NONCE_BYTES)
        return openRecords(content, recordSize, key, nonce) { record ->
            record.copyOf(record.indexOfLast { it != 0.toByte() })
        }
    }

    private fun decryptLegacy(body: ByteArray, salt: ByteArray, senderKey: ByteArray, recordSize: Int): ByteArray {
        val material = expand(hmac(secret, agree(senderKey)), "Content-Encoding: auth\u0000".encodeToByteArray(), HASH_BYTES)
        val base = hmac(salt, material)
        val context = "P-256\u0000".encodeToByteArray() + withLength(publicKey) + withLength(senderKey)
        val key = expand(base, "Content-Encoding: aesgcm\u0000".encodeToByteArray() + context, KEY_BYTES)
        val nonce = expand(base, "Content-Encoding: nonce\u0000".encodeToByteArray() + context, NONCE_BYTES)
        return openRecords(body, recordSize + TAG_BYTES, key, nonce) { record ->
            val padding = ByteBuffer.wrap(record).short.toInt() and 0xFFFF
            record.copyOfRange(Short.SIZE_BYTES + padding, record.size)
        }
    }

    private fun openRecords(
        content: ByteArray,
        recordSize: Int,
        key: ByteArray,
        nonce: ByteArray,
        unpad: (ByteArray) -> ByteArray
    ): ByteArray {
        require(recordSize > TAG_BYTES)
        var opened = ByteArray(0)
        for ((index, start) in (content.indices step recordSize).withIndex()) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, recordNonce(nonce, index)))
            opened += unpad(cipher.doFinal(content, start, minOf(recordSize, content.size - start)))
        }
        return opened
    }

    private fun recordNonce(nonce: ByteArray, index: Int): ByteArray {
        val counter = ByteBuffer.allocate(NONCE_BYTES).putInt(NONCE_BYTES - Int.SIZE_BYTES, index).array()
        return ByteArray(NONCE_BYTES) { nonce[it] xor counter[it] }
    }

    private fun agree(senderKey: ByteArray): ByteArray {
        require(senderKey.size == PUBLIC_KEY_BYTES)
        val factory = KeyFactory.getInstance("EC")
        val own = factory.generatePrivate(PKCS8EncodedKeySpec(privateKey)) as ECPrivateKey
        val x = BigInteger(1, senderKey.copyOfRange(1, 1 + COORDINATE_BYTES))
        val y = BigInteger(1, senderKey.copyOfRange(1 + COORDINATE_BYTES, PUBLIC_KEY_BYTES))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(own)
        agreement.doPhase(factory.generatePublic(ECPublicKeySpec(ECPoint(x, y), own.params)), true)
        return agreement.generateSecret()
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(data)
        }

    private fun expand(key: ByteArray, info: ByteArray, size: Int): ByteArray = hmac(key, info + 1.toByte()).copyOf(size)

    private fun withLength(key: ByteArray): ByteArray =
        ByteBuffer.allocate(Short.SIZE_BYTES + key.size).putShort(key.size.toShort()).put(key).array()

    private fun headerValue(header: String, name: String): String = requireNotNull(headerValueOrNull(header, name))

    private fun headerValueOrNull(header: String, name: String): String? =
        header.split(';', ',').map { it.trim() }.firstOrNull { it.startsWith("$name=") }?.substringAfter('=')?.trim('"')

    companion object {
        private const val SALT_BYTES = 16
        private const val SECRET_BYTES = 16
        private const val HASH_BYTES = 32
        private const val KEY_BYTES = 16
        private const val NONCE_BYTES = 12
        private const val TAG_BYTES = 16
        private const val COORDINATE_BYTES = 32
        private const val PUBLIC_KEY_BYTES = 65
        private const val LEGACY_RECORD_SIZE = 4096
        private const val UNCOMPRESSED_POINT: Byte = 4

        fun generate(): PushKeys {
            val pair = KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec("secp256r1"))
                generateKeyPair()
            }
            val point = (pair.public as ECPublicKey).w
            return PushKeys(
                publicKey = byteArrayOf(UNCOMPRESSED_POINT) + coordinate(point.affineX) + coordinate(point.affineY),
                privateKey = pair.private.encoded,
                secret = ByteArray(SECRET_BYTES).also { SecureRandom().nextBytes(it) }
            )
        }

        private fun coordinate(value: BigInteger): ByteArray {
            val bytes = value.toByteArray().takeLast(COORDINATE_BYTES).toByteArray()
            return ByteArray(COORDINATE_BYTES - bytes.size) + bytes
        }
    }
}
