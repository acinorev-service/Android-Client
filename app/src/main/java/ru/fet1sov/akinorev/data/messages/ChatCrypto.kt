package ru.fet1sov.akinorev.data.messages

import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class E2eEnvelope(
    val ciphertext: String,
    val iv: String,
)

data class EncryptedBinary(
    val bytes: ByteArray,
    val iv: String,
)

class ChatCrypto(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val random = SecureRandom()
    private val parameters: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC").run {
            init(ECGenParameterSpec(CurveName))
            getParameterSpec(ECParameterSpec::class.java)
        }
    }
    private val publicKeyCache = HashMap<String, PublicKey>()
    private val privateKeyCache = HashMap<String, PrivateKey>()

    fun generateKeyPair(): E2eKeyMaterial {
        val generator = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec(CurveName), random)
        }
        val pair = generator.generateKeyPair()
        val x = (pair.public as java.security.interfaces.ECPublicKey).w
        val d = (pair.private as java.security.interfaces.ECPrivateKey).s
        val publicJwk = publicJwk(x, d)
        val privateJwk = json.encodeToString(
            JsonObject.serializer(),
            JsonObject(
                mapOf(
                    "kty" to literal("EC"),
                    "crv" to literal(CurveJwk),
                    "x" to literal(encodeUrl(x.affineX)),
                    "y" to literal(encodeUrl(x.affineY)),
                    "d" to literal(encodeUrl(d)),
                ),
            ),
        )
        return E2eKeyMaterial(privateJwk = privateJwk, publicJwk = publicJwk)
    }

    fun publicJwkFromPrivate(privateJwk: String): String {
        val body = runCatching { json.parseToJsonElement(privateJwk) as JsonObject }.getOrNull()
            ?: return ""
        val x = body["x"]?.jsonPrimitive?.content ?: return ""
        val y = body["y"]?.jsonPrimitive?.content ?: return ""
        return json.encodeToString(
            JsonObject.serializer(),
            JsonObject(
                mapOf(
                    "kty" to literal("EC"),
                    "crv" to literal(CurveJwk),
                    "x" to literal(x),
                    "y" to literal(y),
                ),
            ),
        )
    }

    fun encrypt(
        myPrivateJwk: String,
        peerPublicJwk: String,
        recipientId: String,
        plaintext: String,
    ): E2eEnvelope {
        val key = deriveKey(myPrivateJwk, peerPublicJwk, recipientId)
        val iv = ByteArray(IvSize).also(random::nextBytes)
        val cipher = Cipher.getInstance(Transformation).apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TagBits, iv))
        }
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return E2eEnvelope(
            ciphertext = encode(encrypted),
            iv = encode(iv),
        )
    }

    fun decrypt(
        myPrivateJwk: String,
        senderPublicJwk: String,
        myId: String,
        ciphertext: String,
        iv: String,
    ): String {
        if (ciphertext.isBlank() || iv.isBlank()) return ""
        return runCatching {
            val key = deriveKey(myPrivateJwk, senderPublicJwk, myId)
            val cipher = Cipher.getInstance(Transformation).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TagBits, decode(iv)))
            }
            String(cipher.doFinal(decode(ciphertext)), Charsets.UTF_8)
        }.getOrDefault("")
    }

    // Групповой ключ — просто 32 случайных байта в base64, как в вебе.
    fun generateGroupKey(): String =
        Base64.encodeToString(ByteArray(KeySize).also(random::nextBytes), Base64.NO_WRAP)

    fun encryptGroup(plaintext: String, keyB64: String): E2eEnvelope {
        val iv = ByteArray(IvSize).also(random::nextBytes)
        val cipher = Cipher.getInstance(Transformation).apply {
            init(Cipher.ENCRYPT_MODE, groupKey(keyB64), GCMParameterSpec(TagBits, iv))
        }
        return E2eEnvelope(
            ciphertext = encode(cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))),
            iv = encode(iv),
        )
    }

    fun decryptGroup(ciphertext: String, iv: String, keyB64: String): String {
        if (ciphertext.isBlank() || iv.isBlank() || keyB64.isBlank()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(Transformation).apply {
                init(Cipher.DECRYPT_MODE, groupKey(keyB64), GCMParameterSpec(TagBits, decode(iv)))
            }
            String(cipher.doFinal(decode(ciphertext)), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun encryptBinaryGroup(data: ByteArray, keyB64: String): EncryptedBinary {
        val iv = ByteArray(IvSize).also(random::nextBytes)
        val cipher = Cipher.getInstance(Transformation).apply {
            init(Cipher.ENCRYPT_MODE, groupKey(keyB64), GCMParameterSpec(TagBits, iv))
        }
        return EncryptedBinary(bytes = cipher.doFinal(data), iv = encode(iv))
    }

    fun decryptBinaryGroup(data: ByteArray, iv: String, keyB64: String): ByteArray? = runCatching {
        val cipher = Cipher.getInstance(Transformation).apply {
            init(Cipher.DECRYPT_MODE, groupKey(keyB64), GCMParameterSpec(TagBits, decode(iv)))
        }
        cipher.doFinal(data)
    }.getOrNull()

    private fun groupKey(keyB64: String) = SecretKeySpec(decode(keyB64), "AES")

    fun encryptBinary(
        myPrivateJwk: String,
        peerPublicJwk: String,
        recipientId: String,
        data: ByteArray,
    ): EncryptedBinary {
        val key = deriveKey(myPrivateJwk, peerPublicJwk, recipientId)
        val iv = ByteArray(IvSize).also(random::nextBytes)
        val cipher = Cipher.getInstance(Transformation).apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TagBits, iv))
        }
        return EncryptedBinary(bytes = cipher.doFinal(data), iv = encode(iv))
    }

    fun decryptBinary(
        myPrivateJwk: String,
        senderPublicJwk: String,
        myId: String,
        data: ByteArray,
        iv: String,
    ): ByteArray? = runCatching {
        val key = deriveKey(myPrivateJwk, senderPublicJwk, myId)
        val cipher = Cipher.getInstance(Transformation).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TagBits, decode(iv)))
        }
        cipher.doFinal(data)
    }.getOrNull()

    private fun deriveKey(
        myPrivateJwk: String,
        peerPublicJwk: String,
        recipientId: String,
    ): SecretKeySpec {
        val privateKey = privateKeyCache.getOrPut(myPrivateJwk) { parsePrivateKey(myPrivateJwk) }
        val publicKey = publicKeyCache.getOrPut(peerPublicJwk) { parsePublicKey(peerPublicJwk) }
        val agreement = KeyAgreement.getInstance("ECDH").apply {
            init(privateKey)
            doPhase(publicKey, true)
        }
        val shared = agreement.generateSecret()
        val info = "acinorev-dm:$recipientId".toByteArray(Charsets.UTF_8)
        val derived = hkdfSha256(
            inputKeyMaterial = shared,
            salt = ByteArray(SaltSize),
            info = info,
            length = KeySize,
        )
        return SecretKeySpec(derived, "AES")
    }

    private fun parsePublicKey(jwk: String): PublicKey {
        val body = json.parseToJsonElement(jwk) as JsonObject
        val x = BigInteger(1, decodeUrl(body.require("x")))
        val y = BigInteger(1, decodeUrl(body.require("y")))
        val spec = ECPublicKeySpec(ECPoint(x, y), parameters)
        return KeyFactory.getInstance("EC").generatePublic(spec)
    }

    private fun parsePrivateKey(jwk: String): PrivateKey {
        val body = json.parseToJsonElement(jwk) as JsonObject
        val d = BigInteger(1, decodeUrl(body.require("d")))
        val spec = ECPrivateKeySpec(d, parameters)
        return KeyFactory.getInstance("EC").generatePrivate(spec)
    }

    private fun publicJwk(point: ECPoint, @Suppress("UNUSED_PARAMETER") d: BigInteger): String =
        json.encodeToString(
            JsonObject.serializer(),
            JsonObject(
                mapOf(
                    "kty" to literal("EC"),
                    "crv" to literal(CurveJwk),
                    "x" to literal(encodeUrl(point.affineX)),
                    "y" to literal(encodeUrl(point.affineY)),
                ),
            ),
        )

    private fun JsonObject.require(name: String): String =
        this[name]?.jsonPrimitive?.content ?: error("missing $name in jwk")

    private fun literal(value: String) = kotlinx.serialization.json.JsonPrimitive(value)

    private companion object {
        const val CurveName = "secp256r1"
        const val CurveJwk = "P-256"
        const val Transformation = "AES/GCM/NoPadding"
        const val TagBits = 128
        const val IvSize = 12
        const val SaltSize = 16
        const val KeySize = 32

        fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

        fun decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)

        fun encodeUrl(value: BigInteger): String {
            val bytes = value.toByteArray().let { raw ->
                when {
                    raw.isEmpty() -> byteArrayOf(0)
                    raw.size > 1 && raw[0] == 0.toByte() -> raw.copyOfRange(1, raw.size)
                    else -> raw
                }
            }
            val padded = when {
                bytes.size >= 32 -> bytes
                else -> ByteArray(32 - bytes.size) + bytes
            }
            return Base64.encodeToString(
                padded,
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
            )
        }

        fun decodeUrl(value: String): ByteArray =
            Base64.decode(value, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

        fun hkdfSha256(
            inputKeyMaterial: ByteArray,
            salt: ByteArray,
            info: ByteArray,
            length: Int,
        ): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(salt, "HmacSHA256"))
            val prk = mac.doFinal(inputKeyMaterial)

            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            val output = ByteArray(length)
            var previous = ByteArray(0)
            var offset = 0
            var counter = 1
            while (offset < length) {
                mac.reset()
                mac.update(previous)
                mac.update(info)
                mac.update(counter.toByte())
                previous = mac.doFinal()
                val chunk = minOf(previous.size, length - offset)
                previous.copyInto(output, offset, 0, chunk)
                offset += chunk
                counter += 1
            }
            return output
        }
    }
}

data class E2eKeyMaterial(
    val privateJwk: String,
    val publicJwk: String,
)
