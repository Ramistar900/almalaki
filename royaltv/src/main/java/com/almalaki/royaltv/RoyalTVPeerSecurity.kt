package com.almalaki.royaltv

import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic primitives for the local ROYAL TV peer protocol.
 *
 * ECDH keys are ephemeral; the derived per-peer key is persisted only after
 * user confirmation and is wrapped by the app's Android Keystore AES-GCM key.
 */
internal object RoyalTVPeerSecurity {
    private const val CURVE = "secp256r1"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val HMAC = "HmacSHA256"
    private const val HKDF_INFO = "ROYAL-TV-LOCAL-PEER-V2"
    private val random = SecureRandom()

    data class EphemeralKey(val keyPair: KeyPair, val publicKey: String)

    fun newEphemeralKey(): EphemeralKey {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(CURVE), random)
        val pair = generator.generateKeyPair()
        return EphemeralKey(pair, encode(pair.public.encoded))
    }

    fun newNonce(): String = encode(ByteArray(32).also(random::nextBytes))

    fun deriveKey(
        privateKey: PrivateKey,
        remotePublicKey: String,
        initiatorNonce: String,
        responderNonce: String,
        initiatorId: String,
        responderId: String,
        tenantId: String
    ): ByteArray {
        val factory = KeyFactory.getInstance("EC")
        val publicKey = factory.generatePublic(
            X509EncodedKeySpec(decode(remotePublicKey))
        )
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(publicKey, true)
        val sharedSecret = agreement.generateSecret()
        try {
            val salt = MessageDigest.getInstance("SHA-256").digest(
                (initiatorNonce + ":" + responderNonce).toByteArray(Charsets.UTF_8)
            )
            val info = "$HKDF_INFO:$initiatorId:$responderId:$tenantId".toByteArray(Charsets.UTF_8)
            return hkdfSha256(sharedSecret, salt, info, 32)
        } finally {
            sharedSecret.fill(0)
        }
    }

    fun verificationCode(
        key: ByteArray,
        initiatorId: String,
        responderId: String,
        initiatorNonce: String,
        responderNonce: String,
        initiatorPublicKey: String,
        responderPublicKey: String,
        tenantId: String
    ): String {
        val transcript = listOf(
            "ROYAL-TV-PAIR-V2", initiatorId, responderId, tenantId,
            initiatorNonce, responderNonce, initiatorPublicKey, responderPublicKey
        ).joinToString("|").toByteArray(Charsets.UTF_8)
        val digest = hmac(key, transcript)
        val number = ByteBuffer.wrap(digest, 0, 4).int.toLong() and 0xffffffffL
        return (number % 1_000_000L).toString().padStart(6, '0')
    }

    fun proof(key: ByteArray, label: String, nonce: String): String =
        encode(hmac(key, "$label:$nonce".toByteArray(Charsets.UTF_8)))

    fun verifyProof(key: ByteArray, label: String, nonce: String, proof: String): Boolean {
        val expected = hmac(key, "$label:$nonce".toByteArray(Charsets.UTF_8))
        val actual = runCatching { decode(proof) }.getOrNull() ?: return false
        return MessageDigest.isEqual(expected, actual)
    }

    data class SealedMessage(val nonce: String, val ciphertext: String)

    fun encrypt(key: ByteArray, associatedData: ByteArray, plaintext: ByteArray): SealedMessage {
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(associatedData)
        return SealedMessage(encode(nonce), encode(cipher.doFinal(plaintext)))
    }

    fun decrypt(
        key: ByteArray,
        associatedData: ByteArray,
        nonce: String,
        ciphertext: String
    ): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(128, decode(nonce))
        )
        cipher.updateAAD(associatedData)
        return cipher.doFinal(decode(ciphertext))
    }

    fun wrapKey(key: ByteArray): String =
        RoyalTVDeviceAuthManager.encryptLocalPayload(encode(key))

    fun unwrapKey(wrapped: String): ByteArray =
        decode(RoyalTVDeviceAuthManager.decryptLocalPayload(wrapped))

    fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)

    fun decode(value: String): ByteArray =
        Base64.decode(value, Base64.NO_WRAP or Base64.URL_SAFE)

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC)
        mac.init(SecretKeySpec(key, HMAC))
        return mac.doFinal(data)
    }

    /** RFC 5869 HKDF-SHA-256. */
    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = hmac(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
        try {
            val output = ByteArray(length)
            var previous = ByteArray(0)
            var offset = 0
            var counter = 1
            while (offset < length) {
                val blockInput = previous + info + byteArrayOf(counter.toByte())
                previous = hmac(prk, blockInput)
                val count = minOf(previous.size, length - offset)
                System.arraycopy(previous, 0, output, offset, count)
                offset += count
                counter++
            }
            previous.fill(0)
            return output
        } finally {
            prk.fill(0)
        }
    }
}
