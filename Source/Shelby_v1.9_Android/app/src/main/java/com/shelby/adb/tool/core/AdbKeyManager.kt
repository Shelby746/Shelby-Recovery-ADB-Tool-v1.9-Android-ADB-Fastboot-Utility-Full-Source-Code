package com.shelby.adb.tool.core

import android.util.Base64
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec

/**
 * Persistent ADB authentication identity.
 *
 * The device only remembers us if the public key stays stable across launches, so the PKCS#8
 * blob is written to the app's private storage once and reused forever after.
 */
class AdbKeyManager(private val filesDir: File) {

    private var keyPair: KeyPair? = null

    fun keyPair(): KeyPair {
        keyPair?.let { return it }
        val loaded = load() ?: generate()
        keyPair = loaded
        return loaded
    }

    private fun keyFile(): File = File(filesDir, Config.ADB_KEY_FILE)

    private fun load(): KeyPair? {
        val file = keyFile()
        if (!file.exists()) return null
        return runCatching {
            val pem = file.readText()
            val body = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replace("\\s".toRegex(), "")
            val der = Base64.decode(body, Base64.DEFAULT)
            val spec = PKCS8EncodedKeySpec(der)
            val factory = KeyFactory.getInstance("RSA")
            val privateKey = factory.generatePrivate(spec)
            val publicKey = derivePublic(privateKey)
            KeyPair(publicKey, privateKey)
        }.getOrNull()
    }

    private fun generate(): KeyPair {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        val pair = generator.generateKeyPair()
        runCatching {
            val encoded = Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP)
            val pem = buildString {
                appendLine("-----BEGIN PRIVATE KEY-----")
                encoded.chunked(64).forEach { appendLine(it) }
                appendLine("-----END PRIVATE KEY-----")
            }
            keyFile().writeText(pem)
        }
        return pair
    }

    /** Recover the public half from a PKCS#8 private key (Android's provider stores the CRT params). */
    private fun derivePublic(privateKey: PrivateKey): java.security.PublicKey {
        val rsa = privateKey as java.security.interfaces.RSAPrivateCrtKey
        return KeyFactory.getInstance("RSA").generatePublic(
            java.security.spec.RSAPublicKeySpec(rsa.modulus, rsa.publicExponent)
        )
    }

    /**
     * The `adb` wire format for a public key:
     *   struct RSAPublicKey { uint32 len; uint32 n0inv; uint8 n[64*4]; uint8 rr[64*4]; uint32 exp; }
     * then base64, then " user@host\0".
     */
    fun publicKeyAdbString(): String {
        val publicKey = keyPair().public as RSAPublicKey
        val modulus = publicKey.modulus
        val bitLen = modulus.bitLength()
        val wordCount = (bitLen + 31) / 32

        val n0inv = modulus
            .and(BigInteger.ONE.shiftLeft(32).subtract(BigInteger.ONE))
            .modInverse(BigInteger.ONE.shiftLeft(32))
        val n0invNeg = BigInteger.ONE.shiftLeft(32).subtract(n0inv)

        val rr = BigInteger.ONE.shiftLeft(bitLen * 2).mod(modulus)

        val out = java.io.ByteArrayOutputStream()
        writeLe32(out, bitLen)
        writeLe32(out, n0invNeg.toLong().toInt())
        writeWords(out, modulus, wordCount)
        writeWords(out, rr, wordCount)
        writeLe32(out, publicKey.publicExponent.toInt())

        val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "$encoded shelby@android"
    }

    private fun writeWords(out: java.io.ByteArrayOutputStream, value: BigInteger, wordCount: Int) {
        for (i in 0 until wordCount) {
            val word = value.shiftRight(32 * i).and(BigInteger.ONE.shiftLeft(32).subtract(BigInteger.ONE))
            writeLe32(out, word.toLong().toInt())
        }
    }

    private fun writeLe32(out: java.io.ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }
}
